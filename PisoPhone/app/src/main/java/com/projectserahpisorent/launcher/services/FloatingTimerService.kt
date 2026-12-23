package com.projectserahpisorent.launcher.services

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.*
import android.graphics.PixelFormat
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import com.projectserahpisorent.launcher.R
import com.projectserahpisorent.launcher.utils.PrefsHelper
import kotlinx.coroutines.*
import java.util.*

class FloatingTimerService : Service() {

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null
    private var statusBarGuard: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var tvTimer: TextView? = null
    private var rootLayout: LinearLayout? = null
    private var isVisible = false
    private var forceHiddenByLockScreen = false
    private var lastWarningTime = 0L
    private var lastBeepSecond = -1L
    private var toneGenerator: ToneGenerator? = null

    companion object {
        const val ACTION_HIDE_TIMER = "com.projectserahpisorent.HIDE_TIMER"
        const val ACTION_SHOW_TIMER = "com.projectserahpisorent.SHOW_TIMER"
        const val ACTION_COLLAPSE_STATUS_BAR = "com.projectserahpisorent.COLLAPSE_STATUS_BAR"
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var connectivityManager: ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            super.onLost(network)
            if (!SessionManager.isAdminActive(this@FloatingTimerService)) {
                handler.post {
                    SessionManager.endSession(this@FloatingTimerService)
                    startActivity(Intent(this@FloatingTimerService, com.projectserahpisorent.launcher.activities.LockScreenActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
            }
        }
    }

    private val visibilityChecker = object : Runnable {
        override fun run() {
            val remaining = SessionManager.getRemainingSeconds(this@FloatingTimerService)
            val isAdmin = SessionManager.isAdminActive(this@FloatingTimerService)

            if (remaining <= 0 && SessionManager.isActive(this@FloatingTimerService)) {
                // If not on LockScreen, force it
                if (getForegroundApp() != packageName) {
                    if (!isAdmin) SessionManager.endSession(this@FloatingTimerService)
                    startActivity(Intent(this@FloatingTimerService, com.projectserahpisorent.launcher.activities.LockScreenActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
            }

            checkVisibility()
            collapseStatusBar()
            updateUI(remaining)
            handler.postDelayed(this, 500)
        }
    }

    @SuppressLint("WrongConstant")
    private fun collapseStatusBar() {
        if (SessionManager.isAdminActive(this)) return
        try {
            val statusBarService = getSystemService("statusbar")
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val collapse = statusBarManager.getMethod("collapsePanels")
            collapse.isAccessible = true
            collapse.invoke(statusBarService)
        } catch (e: Exception) { }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                SessionManager.ACTION_SESSION_UPDATED -> {
                    val remaining = intent.getLongExtra(SessionManager.EXTRA_REMAINING_SECONDS, 0L)
                    updateUI(remaining)
                }
                SessionManager.ACTION_SESSION_ENDED -> {
                    updateUI(0)
                    checkVisibility()
                }
                SessionManager.ACTION_SESSION_STARTED -> {
                    val duration = intent.getLongExtra(SessionManager.EXTRA_DURATION_SECONDS, 0L)
                    updateUI(duration)
                    checkVisibility()
                }
                "com.projectserahpisorent.LOCKDOWN" -> {
                    checkVisibility()
                    collapseStatusBar()
                }
                ACTION_COLLAPSE_STATUS_BAR -> {
                    collapseStatusBar()
                }
                "com.projectserahpisorent.UNLOCK" -> {
                    removeStatusBarGuard()
                    floatingView?.visibility = View.GONE
                }
                ACTION_HIDE_TIMER -> {
                    forceHiddenByLockScreen = true
                    if (!SessionManager.isAdminActive(this@FloatingTimerService)) {
                        floatingView?.visibility = View.GONE
                        isVisible = false
                    }
                    checkVisibility()
                }
                ACTION_SHOW_TIMER -> {
                    forceHiddenByLockScreen = false
                    checkVisibility()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundService()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        addFloatingView()
        addStatusBarGuard()
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
        val filter = IntentFilter().apply {
            addAction(SessionManager.ACTION_SESSION_UPDATED)
            addAction(SessionManager.ACTION_SESSION_ENDED)
            addAction(SessionManager.ACTION_SESSION_STARTED)
            addAction("com.projectserahpisorent.LOCKDOWN")
            addAction("com.projectserahpisorent.UNLOCK")
            addAction(ACTION_HIDE_TIMER)
            addAction(ACTION_SHOW_TIMER)
            addAction(ACTION_COLLAPSE_STATUS_BAR)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
        updateUI(SessionManager.getRemainingSeconds(this))
        handler.post(visibilityChecker)
    }

    private fun checkVisibility() {
        val currentApp = getForegroundApp()
        val allowedApps = PrefsHelper.getAllowedApps(this).toMutableSet()
        val isAdmin = SessionManager.isAdminActive(this)
        val isOurApp = currentApp == packageName
        val isOnLauncher = currentApp?.contains("launcher") == true
        val remaining = SessionManager.getRemainingSeconds(this)

        val shouldShowTimer = when {
            isOurApp || isOnLauncher -> false
            isAdmin -> true
            forceHiddenByLockScreen -> false
            !SessionManager.isActive(this) || remaining <= 0 -> false
            currentApp in allowedApps -> true
            else -> false
        }

        val finalShouldShow = if (isAdmin) true else shouldShowTimer

        if (finalShouldShow && !isVisible) {
            floatingView?.visibility = View.VISIBLE
            isVisible = true
        } else if (!finalShouldShow && isVisible) {
            floatingView?.visibility = View.GONE
            isVisible = false
        }

        // Ensure guard exists and is visible for active non-admin customer sessions.
        if (!isAdmin && SessionManager.isActive(this) && remaining > 0) {
            if (statusBarGuard == null) addStatusBarGuard()
            statusBarGuard?.visibility = View.VISIBLE
        } else {
            removeStatusBarGuard()
        }
    }

    private fun addStatusBarGuard() {
        // Don't add guard if admin is active
        if (SessionManager.isAdminActive(this)) {
            statusBarGuard = null
            return
        }

        statusBarGuard = View(this).apply {
            setBackgroundColor(android.graphics.Color.argb(3, 0, 0, 0))
            isClickable = true
            setOnTouchListener { _, _ -> true }
        }
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val guardHeight = getStatusBarHeight() + (2 * resources.displayMetrics.density).toInt()
        val guardParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            guardHeight,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
        }
        statusBarGuard?.setOnTouchListener { v, _ ->
            v.performClick()
            true
        }
        try {
            windowManager.addView(statusBarGuard, guardParams)
        } catch (e: Exception) {
            statusBarGuard = null
        }
    }

    private fun getStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (24 * resources.displayMetrics.density).toInt()
    }

    private fun removeStatusBarGuard() {
        try {
            if (statusBarGuard != null) {
                windowManager.removeView(statusBarGuard)
            }
        } catch (e: Exception) {
            // ignore
        }
        statusBarGuard = null
    }

    private fun getForegroundApp(): String? {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val procs = am.runningAppProcesses ?: return null
            for (proc in procs) {
                if (proc.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                    if (!proc.pkgList.isNullOrEmpty()) return proc.pkgList[0]
                }
            }
        } catch (e: Exception) { /* ignore and fallback */ }

        return try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val time = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 1000 * 10, time)
            if (stats != null && stats.isNotEmpty()) {
                val sortedStats = stats.sortedByDescending { it.lastTimeUsed }
                return sortedStats[0].packageName
            }
            null
        } catch (e: Exception) { null }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addFloatingView() {
        floatingView = LayoutInflater.from(this).inflate(R.layout.layout_floating_timer, null)
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 200
        }
        tvTimer = floatingView?.findViewById(R.id.tv_floating_timer)
        rootLayout = floatingView?.findViewById(R.id.root_view)
        floatingView?.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            @SuppressLint("ClickableViewAccessibility")
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params!!.x
                        initialY = params!!.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        v.alpha = 1.0f
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params!!.x = initialX + (event.rawX - initialTouchX).toInt()
                        params!!.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(floatingView, params)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        v.alpha = 0.4f
                        val deltaX = Math.abs(event.rawX - initialTouchX)
                        val deltaY = Math.abs(event.rawY - initialTouchY)
                        if (deltaX < 10 && deltaY < 10) {
                            v.performClick()
                            onTimerClicked()
                        }
                        return true
                    }
                }
                return false
            }
        })
        floatingView?.alpha = 0.4f
        windowManager.addView(floatingView, params)
    }

    private fun onTimerClicked() {
        if (SessionManager.isAdminActive(this)) {
            showMaintenanceTimerDialog()
        }
    }

    private fun showMaintenanceTimerDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_maintenance_timer, null)
        val etHrs = dialogView.findViewById<EditText>(R.id.et_maint_hours)
        val etMins = dialogView.findViewById<EditText>(R.id.et_maint_mins)
        val etSecs = dialogView.findViewById<EditText>(R.id.et_maint_secs)
        val cbRemoveAdmin = dialogView.findViewById<CheckBox>(R.id.cb_remove_admin)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_maint_cancel)
        val btnSet = dialogView.findViewById<Button>(R.id.btn_maint_set)
        val btnReset = dialogView.findViewById<Button>(R.id.btn_maint_reset_admin)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setView(dialogView)
            .create().apply {
                window?.setType(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE)
                window?.setBackgroundDrawableResource(android.R.color.transparent)
            }

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnSet.setOnClickListener {
            val h = etHrs.text.toString().toLongOrNull() ?: 0L
            val m = etMins.text.toString().toLongOrNull() ?: 0L
            val s = etSecs.text.toString().toLongOrNull() ?: 0L
            val totalSeconds = (h * 3600) + (m * 60) + s

            if (totalSeconds > 0) {
                val keepAdmin = !cbRemoveAdmin.isChecked
                SessionManager.setSession(this, totalSeconds, 0, keepAdmin)
                Toast.makeText(this, "Timer set: ${String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            } else {
                Toast.makeText(this, "Please enter a valid time", Toast.LENGTH_SHORT).show()
            }
        }
        btnReset.setOnClickListener {
            SessionManager.resetAdminLabel()
            Toast.makeText(this, "Timer removed, reset to ADMIN", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun updateUI(remaining: Long) {
        val isAdmin = SessionManager.isAdminActive(this)
        if (isAdmin) {
            // ALWAYS show ADMIN label for floating bubble regardless of test timer
            tvTimer?.text = "ADMIN"
            tvTimer?.setTextColor(android.graphics.Color.parseColor("#0288D1"))
            rootLayout?.setBackgroundResource(R.drawable.bg_floating_timer)

            // Still allow beeps for Admin if a test timer is running!
            if (remaining in 1..10 && PrefsHelper.isSoundAlertEnabled(this) && lastBeepSecond != remaining) {
                lastBeepSecond = remaining
                playAlertBeep()
            } else if (remaining in 55..60 && PrefsHelper.isSoundAlertEnabled(this) && lastBeepSecond != remaining) {
                lastBeepSecond = remaining
                playAlertBeep()
            }
        } else {
            val h = remaining / 3600
            val m = (remaining % 3600) / 60
            val s = remaining % 60
            tvTimer?.text = String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)
            tvTimer?.setTextColor(android.graphics.Color.WHITE)
            when {
                remaining <= 0 -> { rootLayout?.setBackgroundResource(R.drawable.bg_floating_timer_red) }
                remaining in 1..10 -> {
                    rootLayout?.setBackgroundResource(R.drawable.bg_floating_timer_red)
                    if (PrefsHelper.isSoundAlertEnabled(this) && lastBeepSecond != remaining) {
                        lastBeepSecond = remaining
                        playAlertBeep()
                    }
                }
                remaining in 55..60 -> {
                    rootLayout?.setBackgroundResource(R.drawable.bg_floating_timer_red)
                    if (PrefsHelper.isSoundAlertEnabled(this) && lastBeepSecond != remaining) {
                        lastBeepSecond = remaining
                        playAlertBeep()
                    }
                }
                remaining <= 120 -> { rootLayout?.setBackgroundResource(R.drawable.bg_floating_timer_yellow) }
                else -> { rootLayout?.setBackgroundResource(R.drawable.bg_floating_timer) }
            }
        }
    }

    private fun playAlertBeep() {
        scope.launch(Dispatchers.Default) {
            try {
                if (toneGenerator == null) {
                    toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
                }
                toneGenerator?.startTone(ToneGenerator.TONE_CDMA_HIGH_PBX_L, 150)
            } catch (e: Exception) {}
        }
    }

    private fun startForegroundService() {
        val channelId = "floating_timer_service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Kiosk Service", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("IAN CP RENT")
            .setContentText("Kiosk security active")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
        startForeground(1, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(visibilityChecker)
        connectivityManager.unregisterNetworkCallback(networkCallback)
        if (floatingView != null) windowManager.removeView(floatingView)
        if (statusBarGuard != null) windowManager.removeView(statusBarGuard)
        unregisterReceiver(receiver)
        toneGenerator?.release()
        toneGenerator = null
        scope.cancel()
    }
}
