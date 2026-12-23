package com.projectserahpisorent.launcher.services

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.projectserahpisorent.launcher.db.AppDatabase
import com.projectserahpisorent.launcher.db.TransactionEntity
import com.projectserahpisorent.launcher.utils.PrefsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SessionManager {
    const val ACTION_SESSION_STARTED = "com.projectserahpisorent.SESSION_STARTED"
    const val ACTION_SESSION_ENDED   = "com.projectserahpisorent.SESSION_ENDED"
    const val ACTION_SESSION_UPDATED = "com.projectserahpisorent.SESSION_UPDATED"
    const val EXTRA_DURATION_SECONDS = "duration_seconds"
    const val EXTRA_REMAINING_SECONDS = "remaining_seconds"

    private const val PREFS = "session_prefs"
    private const val KEY_START = "start_time"
    private const val KEY_TOTAL = "total_seconds"
    private const val KEY_ACTIVE = "is_active"
    private const val KEY_ADMIN  = "admin_active"
    private const val KEY_GRACE_END = "grace_end_time"

    private var currentSeconds = 0L
    private var graceSeconds = 0L

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val graceTask = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            val end = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_GRACE_END, 0L)
            val left = (end - System.currentTimeMillis()) / 1000
            
            if (left <= 0) {
                cancelGrace(ctx)
                endSession(ctx)
            } else {
                graceSeconds = left
                broadcastUpdate()
                handler.postDelayed(this, 1000)
            }
        }
    }

    private val countdownTask = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            val remaining = getRemainingSeconds(ctx)
            
            if (remaining <= 0 && !isAdminActive(ctx)) {
                endSession(ctx)
            } else {
                currentSeconds = remaining
                broadcastUpdate()
                handler.postDelayed(this, 1000)
            }
        }
    }

    fun startGrace(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(KEY_GRACE_END, 0L) > 0) return

        appContext = context.applicationContext
        val end = System.currentTimeMillis() + (60 * 1000)
        prefs.edit()
            .putLong(KEY_GRACE_END, end)
            .putBoolean(KEY_ACTIVE, true)
            .commit()
            
        handler.removeCallbacks(countdownTask)
        handler.post(graceTask)
    }

    fun cancelGrace(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_GRACE_END)
            .commit()
        handler.removeCallbacks(graceTask)
        graceSeconds = 0
    }

    fun isInGrace(): Boolean = graceSeconds > 0
    fun getRemainingGraceSeconds(): Long = graceSeconds

    private fun broadcastUpdate() {
        val intent = Intent(ACTION_SESSION_UPDATED)
        intent.putExtra(EXTRA_REMAINING_SECONDS, currentSeconds)
        appContext?.sendBroadcast(intent)
    }

    fun startSession(context: Context, seconds: Long, amountPeso: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val isExtending = prefs.getBoolean(KEY_ACTIVE, false)
        val isAdmin = prefs.getBoolean(KEY_ADMIN, false)
        
        val newTotal = if (isExtending) {
            val remaining = getRemainingSeconds(context)
            if (isAdmin && remaining >= 999900L) {
                seconds
            } else {
                remaining + seconds
            }
        } else {
            seconds
        }

        appContext = context.applicationContext
        prefs.edit()
            .putLong(KEY_START, System.currentTimeMillis())
            .putLong(KEY_TOTAL, newTotal)
            .putBoolean(KEY_ACTIVE, true)
            .remove(KEY_GRACE_END)
            .commit()

        cancelGrace(context)
        currentSeconds = newTotal
        
        context.sendBroadcast(Intent(ACTION_SESSION_STARTED).apply {
            putExtra(EXTRA_DURATION_SECONDS, newTotal)
        })

        if (amountPeso > 0) {
            logTransaction(context, amountPeso, (seconds / 60).toInt())
        }

        handler.removeCallbacks(countdownTask)
        handler.post(countdownTask)
    }

    fun setSession(context: Context, seconds: Long, amountPeso: Int = 0, keepAdmin: Boolean = true) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        
        prefs.edit()
            .putLong(KEY_START, System.currentTimeMillis())
            .putLong(KEY_TOTAL, seconds)
            .putBoolean(KEY_ACTIVE, true)
            .putBoolean(KEY_ADMIN, keepAdmin)
            .remove(KEY_GRACE_END)
            .commit()

        cancelGrace(context)
        currentSeconds = seconds
        
        context.sendBroadcast(Intent(ACTION_SESSION_STARTED).apply {
            putExtra(EXTRA_DURATION_SECONDS, seconds)
        })

        if (amountPeso > 0) {
            logTransaction(context, amountPeso, (seconds / 60).toInt())
        }

        if (keepAdmin) {
            context.stopService(Intent(context, StatusBarBlockerService::class.java))
            try { context.sendBroadcast(Intent("com.projectserahpisorent.UNLOCK")) } catch (e: Exception) {}
            try { com.projectserahpisorent.launcher.utils.LockdownHelper.removeLockdown(context) } catch (e: Exception) {}
        } else {
            context.startService(Intent(context, StatusBarBlockerService::class.java))
            try { context.sendBroadcast(Intent("com.projectserahpisorent.LOCKDOWN")) } catch (e: Exception) {}
            // Force apply lockdown shortly after to handle cases where admin UI is still foreground
            try {
                handler.postDelayed({
                    try { context.sendBroadcast(Intent("com.projectserahpisorent.FORCE_LOCKDOWN")) } catch (e: Exception) {}
                }, 300)
            } catch (e: Exception) { }
            // Also attempt to apply lockdown via DPM/LockdownHelper immediately
            try {
                com.projectserahpisorent.launcher.utils.LockdownHelper.applyLockdown(context)
            } catch (e: Exception) { }
        }

        handler.removeCallbacks(countdownTask)
        handler.post(countdownTask)
    }

    fun startAdminSession(context: Context) {
        appContext = context.applicationContext
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_START, System.currentTimeMillis())
            .putLong(KEY_TOTAL, 999999L) // Flag for infinite
            .putBoolean(KEY_ACTIVE, true)
            .putBoolean(KEY_ADMIN, true)
            .remove(KEY_GRACE_END)
            .commit()
            
        currentSeconds = 999999L
        context.sendBroadcast(Intent(ACTION_SESSION_STARTED).apply {
            putExtra(EXTRA_DURATION_SECONDS, 999999L)
        })
        
        context.stopService(Intent(context, StatusBarBlockerService::class.java))
        try { com.projectserahpisorent.launcher.utils.LockdownHelper.removeLockdown(context) } catch (e: Exception) {}
        
        handler.removeCallbacks(countdownTask)
        handler.post(countdownTask)
    }

    fun isAdminActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ADMIN, false)

    fun resetAdminLabel() {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putLong(KEY_TOTAL, 999999L)
            ?.putLong(KEY_START, System.currentTimeMillis())
            ?.commit()
    }

    fun isActive(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ACTIVE, false)

    fun getRemainingSeconds(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return 0
        
        val graceEnd = prefs.getLong(KEY_GRACE_END, 0L)
        if (graceEnd > 0) {
            return (graceEnd - System.currentTimeMillis()) / 1000
        }

        val isAdmin = prefs.getBoolean(KEY_ADMIN, false)
        val total = prefs.getLong(KEY_TOTAL, 0)
        
        // If Admin and total is the infinite flag, always return the flag value
        if (isAdmin && total >= 999999L) return 999999L

        val start = prefs.getLong(KEY_START, 0)
        val elapsed = (System.currentTimeMillis() - start) / 1000
        return (total - elapsed).coerceAtLeast(0)
    }

    fun resumeIfNeeded(context: Context) {
        if (isActive(context)) {
            appContext = context.applicationContext
            val remaining = getRemainingSeconds(context)
            if (remaining > 0 || isAdminActive(context)) {
                currentSeconds = remaining
                handler.removeCallbacks(countdownTask)
                handler.post(countdownTask)
            } else {
                endSession(context)
            }
        }
    }

    fun updateRemaining(context: Context, newRemaining: Long) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return

        val current = getRemainingSeconds(context)
        // Dampen small time jumps (less than 5 seconds difference)
        // This prevents the UI from "jittering" when the scraper and local timer are slightly out of sync.
        if (Math.abs(current - newRemaining) < 5) return

        prefs.edit()
            .putLong(KEY_START, System.currentTimeMillis())
            .putLong(KEY_TOTAL, newRemaining)
            .commit()
            
        currentSeconds = newRemaining
        broadcastUpdate()
    }

    fun endSession(context: Context, silent: Boolean = false) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val wasActive = prefs.getBoolean(KEY_ACTIVE, false)
        val isAdmin = prefs.getBoolean(KEY_ADMIN, false)

        prefs.edit()
            .putBoolean(KEY_ACTIVE, false)
            .putBoolean(KEY_ADMIN, false)
            .putLong(KEY_TOTAL, 0)
            .remove(KEY_GRACE_END)
            .commit()

        handler.removeCallbacks(countdownTask)
        handler.removeCallbacks(graceTask)
        currentSeconds = 0
        graceSeconds = 0

        if (wasActive && !silent) {
            context.sendBroadcast(Intent(ACTION_SESSION_ENDED))
        }

        context.startService(Intent(context, StatusBarBlockerService::class.java))

        // Auto-disconnect from router if not admin
        if (!isAdmin) {
            disconnectRouter(context)
        }

        // Ensure LockScreen is shown immediately when session ends and not admin
        try {
            if (!isAdmin) {
                val i = Intent(context, com.projectserahpisorent.launcher.activities.LockScreenActivity::class.java)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(i)
            }
        } catch (e: Exception) { }
    }

    private fun disconnectRouter(context: Context) {
        // Logic to tell router to kick this MAC address
        // This is usually handled by the portal but we can trigger it
    }

    fun logTransaction(context: Context, amount: Int, mins: Int) {
        scope.launch {
            val db = AppDatabase.get(context)
            val tx = TransactionEntity(
                amountPeso = amount,
                durationMinutes = mins,
                timestamp = System.currentTimeMillis(),
                phoneName = PrefsHelper.getPhoneName(context) // or a hardcoded string
            )
            withContext(Dispatchers.IO) { db.transactionDao().insert(tx) }
        }
    }

    private fun logSession(context: Context, start: Long, end: Long, duration: Long, amount: Int) {
        // Advanced logging if needed
    }
}
