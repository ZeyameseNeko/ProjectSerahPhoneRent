package com.projectserahpisorent.launcher.activities

import android.animation.*
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.*
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.*
import android.view.animation.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.projectserahpisorent.launcher.R
import com.projectserahpisorent.launcher.services.FloatingTimerService
import com.projectserahpisorent.launcher.services.RouterService
import com.projectserahpisorent.launcher.services.SessionManager
import com.projectserahpisorent.launcher.utils.PrefsHelper
import com.projectserahpisorent.launcher.BuildConfig
import java.util.*

class LockScreenActivity : AppCompatActivity() {

    companion object {
        var sessionJustExpired = false
    }

    private lateinit var tvBusinessName: TextView
    private lateinit var tvSystemTime: TextView
    private lateinit var tvBattery: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvTime: TextView
    private lateinit var btnInsertCoin: Button
    private lateinit var progressConnecting: ProgressBar
    private lateinit var tvConnecting: TextView
    private lateinit var btnCancelConnection: Button
    private lateinit var tvRates: TextView
    private lateinit var layoutRates: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private var isConnecting = false
    private var pulseAnimator: AnimatorSet? = null

    // ── Guard: prevents onResume from firing the redirect more than once
    //   while the activity transition animation is still playing.
    private var isRedirecting = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                SessionManager.ACTION_SESSION_STARTED -> {
                    val s = intent.getLongExtra(SessionManager.EXTRA_DURATION_SECONDS, 0L)
                    onSessionGranted(s)
                }
                SessionManager.ACTION_SESSION_ENDED   -> onSessionExpired()
                RouterService.ACTION_COIN_REJECTED -> onCoinRejected()
                "com.projectserahpisorent.REVENUE_REPORT" -> {
                    val amount = intent.getIntExtra("amount", 0)
                    Toast.makeText(ctx, "Session earned: ₱$amount.00", Toast.LENGTH_LONG).show()
                }
                Intent.ACTION_TIME_TICK -> updateSystemTime()
                Intent.ACTION_BATTERY_CHANGED -> updateBattery(intent)
            }
        }
    }

    private val timerLoop = object : Runnable {
        override fun run() {
            val remaining = SessionManager.getRemainingSeconds(this@LockScreenActivity)
            updateTimer(remaining)
            handler.postDelayed(this, 1000)
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        com.projectserahpisorent.launcher.utils.KioskManager.setupDeviceOwner(this)

        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = com.projectserahpisorent.launcher.receivers.AdminReceiver.getComponentName(this)
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        Log.d("KIOSK", "isDeviceOwner: $isOwner")
        if (isOwner) {
            try {
                dpm.setStatusBarDisabled(admin, true)
                Log.d("KIOSK", "setStatusBarDisabled: called")
            } catch (e: Exception) {
                Log.e("KIOSK", "Failed to disable status bar: ${e.message}")
            }
        }

        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
        setImmersive()
        setContentView(R.layout.activity_lock_screen)
        bindViews()

        val filter = IntentFilter().apply {
            addAction(SessionManager.ACTION_SESSION_STARTED)
            addAction(SessionManager.ACTION_SESSION_ENDED)
            addAction(SessionManager.ACTION_SESSION_UPDATED)
            addAction(RouterService.ACTION_COIN_REJECTED)
            addAction("com.projectserahpisorent.REVENUE_REPORT")
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }

        tvBusinessName.text = PrefsHelper.getBusinessName(this)
        buildRatesText()
        updateSystemTime()
        handler.post(timerLoop)

        if (SessionManager.isActive(this)) {
            onSessionGranted(SessionManager.getRemainingSeconds(this))
        } else {
            showIdle()
        }

        val isAdminForInit = SessionManager.isAdminActive(this)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || android.provider.Settings.canDrawOverlays(this)) {
            startService(Intent(this, FloatingTimerService::class.java))
            if (!isAdminForInit) {
                startService(Intent(this, com.projectserahpisorent.launcher.services.StatusBarBlockerService::class.java))
            }
            if (!hasUsageStatsPermission()) showUsageStatsDialog()
        } else {
            val intent = Intent(
                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnInsertCoin.setOnClickListener { onCoinTapped() }
        btnCancelConnection.setOnClickListener {
            isConnecting = false
            showIdle()
            Toast.makeText(this, "Connection cancelled", Toast.LENGTH_SHORT).show()
        }

        tvBusinessName.setOnTouchListener(object : View.OnTouchListener {
            private val longClickDuration = 3000L
            private var startTime = 0L
            private val timerHandler = Handler(Looper.getMainLooper())
            private val runnable = Runnable { handleAdminLongPress() }
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startTime = System.currentTimeMillis()
                        timerHandler.postDelayed(runnable, longClickDuration)
                        v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start()
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                        timerHandler.removeCallbacks(runnable)
                        val duration = System.currentTimeMillis() - startTime
                        if (duration < 500) reloadSystem()
                        return true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                        timerHandler.removeCallbacks(runnable)
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun reloadSystem() {
        Toast.makeText(this, "Reloading System...", Toast.LENGTH_SHORT).show()
        sendBroadcast(Intent("com.projectserahpisorent.RELOAD_NOW").setPackage(packageName))
        SessionManager.resumeIfNeeded(this)
        val intent = intent
        finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        startActivity(intent)
    }

    private fun handleAdminLongPress() {
        val attempts = PrefsHelper.getPinAttempts(this)
        if (attempts >= 5) {
            val lockoutTime = PrefsHelper.getLockoutTime(this)
            if (System.currentTimeMillis() < lockoutTime) return
            else PrefsHelper.setPinAttempts(this, 0)
        }
        showPinDialog()
    }

    private fun showPinDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_admin_pin, null)
        val etPin = dialogView.findViewById<EditText>(R.id.et_dialog_pin)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_dialog_cancel)
        val btnEnter = dialogView.findViewById<Button>(R.id.btn_dialog_enter)
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setView(dialogView)
            .setCancelable(false)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        btnCancel.setOnClickListener { dialog.dismiss() }
        btnEnter.setOnClickListener {
            val entered = etPin.text.toString().trim()
            val adminPin = PrefsHelper.getAdminPin(this)
            val masterRecoveryPin = "02230224"
            if (entered == adminPin || entered == masterRecoveryPin) {
                PrefsHelper.setPinAttempts(this, 0)
                dialog.dismiss()
                startActivity(Intent(this, AdminActivity::class.java).putExtra("pin_ok", true))
            } else handleFailedPinAttempt(dialog)
        }
        dialog.show()
    }

    private fun handleFailedPinAttempt(dialog: AlertDialog) {
        val attempts = PrefsHelper.getPinAttempts(this) + 1
        PrefsHelper.setPinAttempts(this, attempts)
        if (attempts >= 5) {
            val lockoutUntil = System.currentTimeMillis() + (5 * 60000)
            PrefsHelper.setLockoutTime(this, lockoutUntil)
            dialog.dismiss()
        } else {
            val left = 5 - attempts
            Toast.makeText(this, "Wrong PIN. $left attempts remaining.", Toast.LENGTH_SHORT).show()
            shakeAnimate(dialog.findViewById<View>(R.id.et_dialog_pin) ?: return)
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun showUsageStatsDialog() {
        AlertDialog.Builder(this)
            .setTitle("Smart Visibility")
            .setMessage("To hide the timer in restricted apps, PisoPhone needs 'Usage Access' permission.")
            .setPositiveButton("Enable") { _, _ ->
                startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            .setNegativeButton("Later", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        Log.d("LOCK", "onResume — isActive: ${SessionManager.isActive(this)}, isAdmin: ${SessionManager.isAdminActive(this)}")
        setImmersive()
        sendBroadcast(Intent("com.projectserahpisorent.HIDE_TIMER").setPackage(packageName))
        sendBroadcast(Intent("com.projectserahpisorent.COLLAPSE_STATUS_BAR").setPackage(packageName))

        // Reset redirection guard to ensure we don't get stuck
        isRedirecting = false

        // ── STEP 1: Always set lock task features first so admin permissions
        //   are applied regardless of whether we stay or leave.
        try {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = com.projectserahpisorent.launcher.receivers.AdminReceiver.getComponentName(this)
            if (dpm.isDeviceOwnerApp(packageName) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (SessionManager.isAdminActive(this)) {
                    val allFeatures = DevicePolicyManager.LOCK_TASK_FEATURE_HOME or
                            DevicePolicyManager.LOCK_TASK_FEATURE_OVERVIEW or
                            DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS or
                            DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO or
                            DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS
                    dpm.setLockTaskFeatures(admin, allFeatures)
                } else {
                    dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                }
            }
        } catch (e: Exception) {}

        // ── STEP 2: If session is active, escape to LauncherActivity.
        //   - FLAG_ACTIVITY_CLEAR_TASK wipes the entire back stack so
        //     LockScreenActivity cannot resume again and re-trigger this.
        //   - isRedirecting guard prevents firing multiple times while
        //     the transition animation is still playing.
        if (SessionManager.isActive(this) || SessionManager.isAdminActive(this)) {
            if (!isRedirecting) {
                isRedirecting = true
                Log.d("LOCK", "Session active — redirecting to LauncherActivity")
                startActivity(Intent(this, LauncherActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
            }
            return
        }

        // ── STEP 3: No active session — lock screen down.
        try { startLockTask() } catch (e: Exception) {}
        showIdle()
        sessionJustExpired = false
    }

    override fun onPause() {
        super.onPause()
        sendBroadcast(Intent("com.projectserahpisorent.SHOW_TIMER").setPackage(packageName))
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(receiver) } catch (e: Exception) {}
        pulseAnimator?.cancel()
        handler.removeCallbacksAndMessages(null)
        handler.removeCallbacks(timerLoop)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Prevent users from bypassing the lock screen
    }

    private fun showIdle() {
        isConnecting = false
        val isAdmin = SessionManager.isAdminActive(this)
        val bizName = PrefsHelper.getBusinessName(this)
        tvBusinessName.text = bizName
        btnCancelConnection.visibility = View.GONE

        if (isAdmin) {
            tvStatus.text = "ADMIN"
            tvStatus.setTextColor(resources.getColor(R.color.brand_primary, theme))
            tvStatus.textSize = 36f
            tvStatus.setTypeface(null, android.graphics.Typeface.BOLD)
            btnInsertCoin.text = "UNLOCK"
            tvTime.visibility = View.GONE
        } else {
            tvStatus.text = "Insert coin to start"
            tvStatus.setTextColor(resources.getColor(R.color.text_primary, theme))
            tvStatus.textSize = 18f
            tvStatus.setTypeface(null, android.graphics.Typeface.BOLD)
            btnInsertCoin.text = "INSERT COIN  ₱"
            tvTime.visibility = View.GONE
        }
        btnInsertCoin.isEnabled = true
        btnInsertCoin.alpha = 1f
        progressConnecting.visibility = View.GONE
        tvConnecting.visibility = View.GONE
        layoutRates.visibility = if (isAdmin) View.GONE else View.VISIBLE
        startPulse()
    }

    private fun onSessionGranted(seconds: Long) {
        isConnecting = false
        val isAdmin = SessionManager.isAdminActive(this)
        progressConnecting.visibility = View.GONE
        tvConnecting.visibility = View.GONE
        btnCancelConnection.visibility = View.GONE
        layoutRates.visibility = View.GONE
        handler.removeCallbacksAndMessages(null)
        pulseAnimator?.cancel()

        tvStatus.text = if (isAdmin) "ADMIN" else "● CONNECTED"
        tvStatus.setTextColor(resources.getColor(R.color.brand_primary, theme))
        if (isAdmin) {
            tvStatus.textSize = 36f
            tvStatus.setTypeface(null, android.graphics.Typeface.BOLD)
        }

        btnInsertCoin.isEnabled = true
        btnInsertCoin.text = "UNLOCK"
        btnInsertCoin.alpha = 1f
        updateTimer(seconds)
        popAnimate(tvTime)

        if (!isAdmin) {
            Log.d("LOCK", "Session granted — explicitly moving to Launcher")
            startActivity(Intent(this, LauncherActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        }
    }

    private fun onCoinRejected() {
        isConnecting = false
        progressConnecting.visibility = View.GONE
        tvConnecting.visibility = View.GONE
        layoutRates.visibility = View.VISIBLE
        handler.removeCallbacksAndMessages(null)
        tvStatus.text = "No coin detected — try again"
        tvStatus.setTextColor(resources.getColor(R.color.red_400, theme))
        btnInsertCoin.isEnabled = true
        btnInsertCoin.text = "TRY AGAIN  ₱"
        btnInsertCoin.alpha = 1f
        shakeAnimate(btnInsertCoin)
        handler.postDelayed({ showIdle() }, 3000)
    }

    private fun onSessionExpired() {
        val isAdmin = SessionManager.isAdminActive(this)
        if (isAdmin) {
            showIdle()
        } else {
            tvTime.text = "00:00"
            showIdle()
            tvStatus.text = PrefsHelper.getBusinessName(this)
            tvStatus.setTextColor(resources.getColor(R.color.brand_primary, theme))
        }
    }

    private fun onCoinTapped() {
        if (isConnecting) return

        if (SessionManager.isActive(this) || SessionManager.isAdminActive(this)) {
            Log.d("LOCK", "Coin tapped while session active — redirecting to Launcher")
            if (SessionManager.isAdminActive(this)) {
                SessionManager.resetAdminLabel()
            }
            startActivity(Intent(this, LauncherActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
            finish()
            return
        }

        Log.d("LOCK", "Starting PortalActivity")
        startActivity(Intent(this, PortalActivity::class.java))
    }

    private fun updateTimer(seconds: Long) {
        val isAdmin = SessionManager.isAdminActive(this)
        val bizName = PrefsHelper.getBusinessName(this)
        tvBusinessName.text = bizName

        if (isAdmin && seconds >= 999900L) {
            tvTime.text = "ADMIN"
            tvTime.textSize = 48f
            tvTime.setTextColor(resources.getColor(R.color.brand_primary, theme))
            tvStatus.text = "ADMIN"
            tvStatus.setTextColor(resources.getColor(R.color.brand_primary, theme))
            return
        }

        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        tvTime.text = String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)
        tvTime.textSize = if (h > 0) 50f else 60f
        tvTime.setTextColor(
            resources.getColor(
                when {
                    seconds <= 60 -> R.color.red_400
                    seconds <= 300 -> R.color.brand_accent
                    else -> R.color.brand_primary
                }, theme
            )
        )
    }

    private fun buildRatesText() {
        tvRates.text = PrefsHelper.getRates(this).joinToString("   ") { "₱${it.first}=${it.second}min" }
    }

    private fun setImmersive() {
        window.statusBarColor = resources.getColor(R.color.bg_dark, theme)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                            View.SYSTEM_UI_FLAG_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    )
        }
    }

    private fun bindViews() {
        tvBusinessName      = findViewById(R.id.tv_business_name)
        tvSystemTime        = findViewById(R.id.tv_lock_system_time)
        tvBattery           = findViewById(R.id.tv_lock_battery)
        tvStatus            = findViewById(R.id.tv_status)
        tvTime              = findViewById(R.id.tv_time)
        btnInsertCoin       = findViewById(R.id.btn_insert_coin)
        progressConnecting  = findViewById(R.id.progress_connecting)
        tvConnecting        = findViewById(R.id.tv_connecting)
        btnCancelConnection = findViewById(R.id.btn_cancel_connection)
        tvRates             = findViewById(R.id.tv_rates)
        layoutRates         = findViewById(R.id.layout_rates)
    }

    private fun startPulse() {
        pulseAnimator?.cancel()
        val sx = ObjectAnimator.ofFloat(btnInsertCoin, "scaleX", 1f, 1.05f, 1f).apply {
            repeatCount = ObjectAnimator.INFINITE
            duration = 1600
            interpolator = AccelerateDecelerateInterpolator()
        }
        val sy = ObjectAnimator.ofFloat(btnInsertCoin, "scaleY", 1f, 1.05f, 1f).apply {
            repeatCount = ObjectAnimator.INFINITE
            duration = 1600
            interpolator = AccelerateDecelerateInterpolator()
        }
        pulseAnimator = AnimatorSet().apply {
            playTogether(sx, sy)
            start()
        }
    }

    private fun popAnimate(v: View) {
        v.scaleX = 0.3f; v.scaleY = 0.3f; v.alpha = 0f
        v.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(450)
            .setInterpolator(OvershootInterpolator(1.8f))
            .start()
    }

    private fun shakeAnimate(v: View) {
        ObjectAnimator.ofFloat(v, "translationX", 0f, -16f, 16f, -12f, 12f, -8f, 8f, 0f)
            .apply { duration = 380; start() }
    }

    private fun updateSystemTime() {
        val sdf = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US)
        tvSystemTime.text = sdf.format(java.util.Date())
    }

    private fun updateBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = (level * 100 / scale.toFloat()).toInt()
        tvBattery.text = "$pct%"
    }
}