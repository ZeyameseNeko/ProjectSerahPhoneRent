package com.projectserahpisorent.launcher.activities

import android.animation.*
import android.app.AlertDialog
import android.content.*
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.*
import android.view.animation.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.projectserahpisorent.launcher.R
import com.projectserahpisorent.launcher.services.SessionManager
import com.projectserahpisorent.launcher.services.StatusBarBlockerService
import com.projectserahpisorent.launcher.utils.PrefsHelper

class LauncherActivity : AppCompatActivity() {

    private lateinit var tvTimer: TextView
    private lateinit var tvLargeTimer: TextView
    private lateinit var layoutProfessionalTimer: View
    private lateinit var tvHours: TextView
    private lateinit var tvMins: TextView
    private lateinit var tvSecs: TextView
    private lateinit var layoutHours: View
    private lateinit var tvColon1: View
    private lateinit var btnAddMoreTime: Button
    private lateinit var gridApps: GridView
    private lateinit var swipeRefresh: androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    private lateinit var tvNoApps: TextView
    private lateinit var tvPhoneName: TextView
    private lateinit var tvSystemTime: TextView
    private lateinit var tvBattery: TextView
    private lateinit var btnAdminSettings: ImageButton
    private lateinit var btnLockDevice: ImageButton
    private lateinit var btnUnlockToHome: ImageButton

    private var totalSeconds = 0L
    private var adminTapCount = 0
    private var lastTapTime = 0L
    private var pulseAnimator: AnimatorSet? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                SessionManager.ACTION_SESSION_UPDATED -> {
                    val remaining = intent.getLongExtra(SessionManager.EXTRA_REMAINING_SECONDS, 0L)
                    updateUIPrecise(remaining)
                }

                SessionManager.ACTION_SESSION_ENDED -> {
                    enableStatusBar()
                    startActivity(
                        Intent(
                            this@LauncherActivity,
                            LockScreenActivity::class.java
                        ).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    finish()
                }

                "com.projectserahpisorent.REVENUE_REPORT" -> {
                    val amount = intent.getIntExtra("amount", 0)
                    Toast.makeText(ctx, "Session earned: ₱$amount.00", Toast.LENGTH_LONG).show()
                }

                Intent.ACTION_TIME_TICK -> updateSystemTime()
                "com.projectserahpisorent.ALLOWED_APPS_CHANGED" -> loadApps()
                "com.projectserahpisorent.RELOAD_NOW" -> loadApps()
                Intent.ACTION_BATTERY_CHANGED -> updateBattery(intent)
            }
        }
    }

    private val timerLoop = object : Runnable {
        override fun run() {
            val remaining = SessionManager.getRemainingSeconds(this@LauncherActivity)
            val isAdmin = SessionManager.isAdminActive(this@LauncherActivity)
            val isActive = SessionManager.isActive(this@LauncherActivity)

            Log.d("LAUNCHER_TIMER", "Loop: remaining=$remaining, isActive=$isActive, isAdmin=$isAdmin")

            if (remaining <= 0 && !isAdmin) {
                if (isActive) {
                    Log.d("LAUNCHER_TIMER", "Session active but time expired. Ending session.")
                    SessionManager.endSession(this@LauncherActivity)
                    LockScreenActivity.sessionJustExpired = true
                    enableStatusBar()
                    startActivity(
                        Intent(
                            this@LauncherActivity,
                            LockScreenActivity::class.java
                        ).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                } else {
                    Log.d("LAUNCHER_TIMER", "No active session and time is 0. Finishing Launcher.")
                }
                finish()
                return
            }

            updateTimer(remaining)
            handler.postDelayed(this, 1000)
        }
    }

    private fun updateUIPrecise(remaining: Long) {
        updateTimer(remaining)
    }

    private val handler = Handler(Looper.getMainLooper())

    // ─── Status bar helpers ───────────────────────────────────────────────────
    private fun disableStatusBar() {
        try {
            val dpm =
                getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val admin =
                com.projectserahpisorent.launcher.receivers.AdminReceiver.getComponentName(this)
            if (dpm.isDeviceOwnerApp(packageName)) {
                try {
                    dpm.setStatusBarDisabled(admin, true)
                    Log.d(
                        "KIOSK",
                        "Status bar DISABLED via DevicePolicyManager.setStatusBarDisabled(true)"
                    )
                    return
                } catch (e: Exception) {
                    Log.e("KIOSK", "setStatusBarDisabled(true) failed: ${e.message}")
                }
                // Fallback to global setting only if the above failed
                try {
                    dpm.setGlobalSetting(admin, "policy_disable_status_bar", "1")
                    Log.d("KIOSK", "Status bar DISABLED via setGlobalSetting")
                } catch (e: Exception) {
                    Log.e("KIOSK", "setGlobalSetting disable failed: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e("KIOSK", "Failed to disable status bar: ${e.message}")
        }
    }

    fun enableStatusBar() {
        try {
            // Method 1: Try ContentResolver delete (Device Owner can do this)
            android.provider.Settings.Global.putString(
                contentResolver,
                "policy_disable_status_bar",
                null
            )
            Log.d("KIOSK", "Status bar ENABLED via ContentResolver null")
        } catch (e: Exception) {
            Log.e("KIOSK", "ContentResolver failed: ${e.message}")
            // Method 2: Fallback - set to empty
            try {
                val dpm =
                    getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
                val admin =
                    com.projectserahpisorent.launcher.receivers.AdminReceiver.getComponentName(this)
                if (dpm.isDeviceOwnerApp(packageName)) {
                    dpm.setGlobalSetting(admin, "policy_disable_status_bar", "0")
                }
            } catch (e2: Exception) {
                Log.e("KIOSK", "Fallback failed: ${e2.message}")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Double-check session before building UI
        val isActive = SessionManager.isActive(this)
        val isAdmin = SessionManager.isAdminActive(this)
        Log.d("LAUNCHER", "onCreate: isActive=$isActive, isAdmin=$isAdmin")
        
        if (!isActive && !isAdmin) {
            Log.d("LAUNCHER", "No active session in onCreate, redirecting to LockScreen")
            startActivity(Intent(this, LockScreenActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }

        try {
            stopLockTask()
        } catch (e: Exception) {
        }

        window.statusBarColor = resources.getColor(R.color.bg_dark, theme)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        setContentView(R.layout.activity_launcher)

        if (!SessionManager.isAdminActive(this)) {
            disableStatusBar()
            startService(Intent(this, StatusBarBlockerService::class.java))
        }

        tvTimer = findViewById(R.id.tv_timer)
        tvLargeTimer = findViewById(R.id.tv_large_timer)
        layoutProfessionalTimer = findViewById(R.id.layout_professional_timer)
        tvHours = findViewById(R.id.tv_hours)
        tvMins = findViewById(R.id.tv_mins)
        tvSecs = findViewById(R.id.tv_secs)
        layoutHours = findViewById(R.id.layout_hours)
        tvColon1 = findViewById(R.id.tv_colon_1)
        btnAddMoreTime = findViewById(R.id.btn_add_more_time)
        swipeRefresh = findViewById(R.id.swipe_refresh_apps)
        gridApps = findViewById(R.id.grid_apps)
        tvNoApps = findViewById(R.id.tv_no_apps)
        tvPhoneName = findViewById(R.id.tv_phone_name)
        tvSystemTime = findViewById(R.id.tv_system_time)
        tvBattery = findViewById(R.id.tv_battery)
        btnAdminSettings = findViewById(R.id.btn_admin_settings)
        btnLockDevice = findViewById(R.id.btn_lock_device)
        btnUnlockToHome = findViewById(R.id.btn_unlock_to_home)

        tvPhoneName.text = PrefsHelper.getBusinessName(this)
        totalSeconds = SessionManager.getRemainingSeconds(this)

        btnAddMoreTime.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    PortalActivity::class.java
                )
            )
        }
        tvLargeTimer.setOnClickListener { onTimerClicked() }
        layoutProfessionalTimer.setOnClickListener { onTimerClicked() }

        tvPhoneName.setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastTapTime > 2000) adminTapCount = 0
            lastTapTime = now
            if (++adminTapCount >= 5) {
                adminTapCount = 0
                try {
                    stopLockTask()
                } catch (e: Exception) {
                }
                startActivity(Intent(this, AdminActivity::class.java))
            }
        }

        tvPhoneName.setOnLongClickListener {
            try {
                stopLockTask()
            } catch (e: Exception) {
            }
            startActivity(Intent(this, AdminActivity::class.java))
            true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, IntentFilter().apply {
                addAction(SessionManager.ACTION_SESSION_UPDATED)
                addAction(SessionManager.ACTION_SESSION_ENDED)
                addAction("com.projectserahpisorent.REVENUE_REPORT")
                addAction("com.projectserahpisorent.ALLOWED_APPS_CHANGED")
                addAction("com.projectserahpisorent.RELOAD_NOW")
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            }, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, IntentFilter().apply {
                addAction(SessionManager.ACTION_SESSION_UPDATED)
                addAction(SessionManager.ACTION_SESSION_ENDED)
                addAction("com.projectserahpisorent.REVENUE_REPORT")
                addAction("com.projectserahpisorent.ALLOWED_APPS_CHANGED")
                addAction("com.projectserahpisorent.RELOAD_NOW")
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            })
        }

        loadApps()
        updateSystemTime()
        // The loop is now started/stopped in onResume/onPause for better resource management

        // Setup Swipe Refresh (Chrome-style)
        swipeRefresh.setColorSchemeColors(resources.getColor(R.color.brand_primary, theme))
        swipeRefresh.setOnRefreshListener {
            loadApps()
        }

        btnUnlockToHome.setOnClickListener {
            if (SessionManager.isAdminActive(this)) {
                try {
                    val intent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                    }
                    val resolveInfo = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                    val realHome = resolveInfo.firstOrNull { it.activityInfo.packageName != packageName }

                    if (realHome != null) {
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            setClassName(realHome.activityInfo.packageName, realHome.activityInfo.name)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                    } else {
                        Toast.makeText(this, "No alternative launcher found", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "Error opening system home", Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnAdminSettings.setOnClickListener {
            enableStatusBar()
            startActivity(Intent(this, AdminActivity::class.java).apply {
                putExtra(
                    "pin_ok",
                    true
                )
            })
        }
        btnLockDevice.setOnClickListener {
            if (SessionManager.isAdminActive(this)) {
                enableStatusBar()
                startActivity(Intent(this, LockScreenActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                })
            } else {
                SessionManager.endSession(this)
            }
            finish()
        }

    }

            override fun onWindowFocusChanged(hasFocus: Boolean) {
                super.onWindowFocusChanged(hasFocus)
                if (hasFocus && SessionManager.isAdminActive(this)) {
                    enableStatusBar()
                    Log.d("KIOSK", "enableStatusBar called from onWindowFocusChanged")
                }
            }

            override fun onResume() {
        super.onResume()
        // Immediately notify service to remove overlay for responsiveness
        sendBroadcast(Intent("com.projectserahpisorent.UNLOCK").setPackage(packageName))

        // Exit LockTask mode in the launcher so apps can be launched and appear in Recents
        try { stopLockTask() } catch (e: Exception) {}

        val isActive = SessionManager.isActive(this)
        val isAdmin = SessionManager.isAdminActive(this)
        Log.d("LAUNCHER", "onResume: isActive=$isActive, isAdmin=$isAdmin")

        if (!isActive && !isAdmin) {
            Log.d("LAUNCHER", "No active session in onResume, redirecting to LockScreen")
            startActivity(Intent(this, LockScreenActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }
        updateSystemTime()

        // Start the timer loop when activity comes to foreground
        handler.removeCallbacks(timerLoop)
        handler.post(timerLoop)
    }

    override fun onPause() {
        super.onPause()
        pulseAnimator?.cancel()
        // Stop the timer loop when activity goes to background to prevent redundancy
        handler.removeCallbacks(timerLoop)
    }

            override fun onDestroy() {
                super.onDestroy()
                try {
                    unregisterReceiver(receiver)
                } catch (e: Exception) {
                    // Receiver was never registered — safe to ignore
                }
            }

            private fun loadApps() {
                val allowed = PrefsHelper.getAllowedApps(this)
                val pm = packageManager
                val apps = allowed.mapNotNull { pkg ->
                    try {
                        val info = pm.getApplicationInfo(pkg, 0)
                        if (pm.getLaunchIntentForPackage(pkg) != null) {
                            Triple(
                                pm.getApplicationLabel(info).toString(),
                                pkg,
                                pm.getApplicationIcon(info)
                            )
                        } else null
                    } catch (e: PackageManager.NameNotFoundException) {
                        null
                    }
                }.sortedBy { it.first.lowercase() }

                if (apps.isEmpty()) {
                    tvNoApps.visibility = View.VISIBLE
                    gridApps.visibility = View.GONE
                    swipeRefresh.isRefreshing = false
                    return
                }
                tvNoApps.visibility = View.GONE
                gridApps.visibility = View.VISIBLE
                gridApps.adapter = AppGridAdapter(this, apps)
                swipeRefresh.isRefreshing = false
                gridApps.setOnItemClickListener { _, _, pos, _ ->
                    if (!SessionManager.isActive(this)) {
                        finish(); return@setOnItemClickListener
                    }
                    
                    packageManager.getLaunchIntentForPackage(apps[pos].second)?.let {
                        startActivity(it.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                    } ?: Toast.makeText(this, "Cannot open app", Toast.LENGTH_SHORT).show()
                }
            }

            private fun updateTimer(remaining: Long) {
                val isAdmin = SessionManager.isAdminActive(this)
                val isLabelState = isAdmin && remaining >= 999900L

                if (isLabelState) {
                    tvTimer.text = "ADMIN"; tvTimer.textSize = 18f
                    tvTimer.setTextColor(resources.getColor(R.color.brand_primary, theme))
                    tvLargeTimer.text = "ADMIN"; tvLargeTimer.textSize = 48f
                    tvLargeTimer.setTextColor(resources.getColor(R.color.brand_primary, theme))
                    tvLargeTimer.visibility = View.VISIBLE
                    findViewById<View>(R.id.layout_professional_timer).visibility = View.GONE
                    findViewById<View>(R.id.tv_label_remaining).visibility = View.GONE
                    btnAdminSettings.visibility = View.VISIBLE
                    btnUnlockToHome.visibility = View.VISIBLE
                    btnAddMoreTime.visibility = View.GONE
                    return
                }

                btnAdminSettings.visibility = if (isAdmin) View.VISIBLE else View.GONE
                btnUnlockToHome.visibility = if (isAdmin) View.VISIBLE else View.GONE
                if (isAdmin || remaining <= 0) {
                    btnAddMoreTime.visibility = View.GONE
                } else {
                    btnAddMoreTime.visibility = View.VISIBLE
                }
                tvLargeTimer.visibility = View.GONE
                findViewById<View>(R.id.layout_professional_timer).visibility = View.VISIBLE
                findViewById<View>(R.id.tv_label_remaining).visibility = View.VISIBLE
                tvTimer.textSize = 20f
                val h = remaining / 3600
                val m = (remaining % 3600) / 60
                val s = remaining % 60
                if (h > 0) {
                    layoutHours.visibility = View.VISIBLE
                    tvColon1.visibility = View.VISIBLE
                    tvHours.text = String.format(java.util.Locale.US, "%02d", h)
                } else {
                    layoutHours.visibility = View.GONE
                    tvColon1.visibility = View.GONE
                }
                tvMins.text = String.format(java.util.Locale.US, "%02d", m)
                tvSecs.text = String.format(java.util.Locale.US, "%02d", s)
                val color = resources.getColor(
                    when {
                        remaining <= 60 -> R.color.red_400
                        remaining <= 300 -> R.color.brand_accent
                        else -> R.color.brand_primary
                    }, theme
                )
                tvTimer.setTextColor(color)
                tvHours.setTextColor(color)
                tvMins.setTextColor(color)
                tvSecs.setTextColor(color)
            }

            private fun onTimerClicked() {
                if (SessionManager.isAdminActive(this)) showMaintenanceTimerDialog()
            }

            private fun showMaintenanceTimerDialog() {
                val dialogView =
                    LayoutInflater.from(this).inflate(R.layout.dialog_maintenance_timer, null)
                val etHrs = dialogView.findViewById<EditText>(R.id.et_maint_hours)
                val etMins = dialogView.findViewById<EditText>(R.id.et_maint_mins)
                val etSecs = dialogView.findViewById<EditText>(R.id.et_maint_secs)
                val cbRemoveAdmin = dialogView.findViewById<CheckBox>(R.id.cb_remove_admin)
                val btnCancel = dialogView.findViewById<Button>(R.id.btn_maint_cancel)
                val btnSet = dialogView.findViewById<Button>(R.id.btn_maint_set)
                val btnReset = dialogView.findViewById<Button>(R.id.btn_maint_reset_admin)

                val dialog = AlertDialog.Builder(
                    this,
                    android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                )
                    .setView(dialogView)
                    .create()
                    .apply { window?.setBackgroundDrawableResource(android.R.color.transparent) }

                btnCancel.setOnClickListener { dialog.dismiss() }
                btnSet.setOnClickListener {
                    val h = etHrs.text.toString().toLongOrNull() ?: 0L
                    val m = etMins.text.toString().toLongOrNull() ?: 0L
                    val s = etSecs.text.toString().toLongOrNull() ?: 0L
                    val totalSeconds = (h * 3600) + (m * 60) + s
                    if (totalSeconds > 0) {
                        val keepAdmin = !cbRemoveAdmin.isChecked
                        SessionManager.setSession(this, totalSeconds, 0, keepAdmin)
                        Toast.makeText(
                            this,
                            "Timer set: ${
                                String.format(
                                    java.util.Locale.US,
                                    "%02d:%02d:%02d",
                                    h,
                                    m,
                                    s
                                )
                            }",
                            Toast.LENGTH_SHORT
                        ).show()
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

            private fun updateBattery(intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val pct = (level * 100 / scale.toFloat()).toInt()
                tvBattery.text = "$pct%"
            }

            private fun startPulse() {
                pulseAnimator?.cancel()
                val sx = ObjectAnimator.ofFloat(btnAddMoreTime, "scaleX", 1f, 1.05f, 1f).apply {
                    repeatCount = ObjectAnimator.INFINITE
                    duration = 1600
                    interpolator = AccelerateDecelerateInterpolator()
                }
                val sy = ObjectAnimator.ofFloat(btnAddMoreTime, "scaleY", 1f, 1.05f, 1f).apply {
                    repeatCount = ObjectAnimator.INFINITE
                    duration = 1600
                    interpolator = AccelerateDecelerateInterpolator()
                }
                pulseAnimator = AnimatorSet().apply { playTogether(sx, sy); start() }
            }

            private fun updateSystemTime() {
                val sdf = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US)
                tvSystemTime.text = sdf.format(java.util.Date())
            }
        }