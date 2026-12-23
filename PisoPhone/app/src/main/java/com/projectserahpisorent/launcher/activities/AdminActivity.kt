package com.projectserahpisorent.launcher.activities

import android.app.AlertDialog
import android.os.CountDownTimer
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
// Removed Wi-Fi manager imports: feature removed per request
import com.projectserahpisorent.launcher.R
import com.projectserahpisorent.launcher.db.AppDatabase
import com.projectserahpisorent.launcher.services.SessionManager
import com.projectserahpisorent.launcher.utils.LockdownHelper
import com.projectserahpisorent.launcher.utils.PrefsHelper
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class AdminActivity : AppCompatActivity() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val client = OkHttpClient()

    // Earnings views
    private lateinit var tvTodayAmount: TextView
    private lateinit var tvTodayCount: TextView
    private lateinit var tvWeekAmount: TextView
    private lateinit var tvWeekCount: TextView
    private lateinit var tvMonthAmount: TextView
    private lateinit var tvMonthCount: TextView
    private lateinit var tvAllTimeAmount: TextView
    private lateinit var listTransactions: ListView
    private lateinit var tvNoTransactions: TextView

    // Apps views
    private lateinit var listApps: ListView
    private val allApps = mutableListOf<Triple<String, String, Boolean>>()
    private var initialSelectedApps = setOf<String>()

    // Settings views
    private lateinit var etBusinessName: EditText
    private lateinit var etPhoneName: EditText
    private lateinit var etRouterIp: EditText
    private lateinit var switchSoundAlert: androidx.appcompat.widget.SwitchCompat
    private lateinit var tvRatesSummary: TextView
    private lateinit var btnSave: Button
    private lateinit var btnUnlockAdmin: Button
    private lateinit var btnRemoveAdmin: Button
    private lateinit var btnSaveApps: Button
    private lateinit var btnChangePin: Button
    // Wi-Fi and direct session buttons removed per request
    private lateinit var btnClearData: Button
    // Lockdown buttons removed; admin mode toggles lockdown instead
    private lateinit var tvLockdownStatus: TextView
    private lateinit var btnAdminHome: ImageButton
    private lateinit var tvLinkedGmail: TextView
    private lateinit var btnLinkGmail: Button
    private lateinit var tvHeaderBusinessName: TextView

    // Tab views
    private lateinit var tabEarnings: TextView
    private lateinit var tabApps: TextView
    private lateinit var tabSettings: TextView
    private lateinit var panelEarnings: View
    private lateinit var panelApps: View
    private lateinit var panelSettings: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize layout first to avoid black screen background
        setContentView(R.layout.activity_admin)

        if (!intent.getBooleanExtra("pin_ok", false)) {
            // Hide the actual content view until authorized
            findViewById<View>(android.R.id.content).visibility = View.INVISIBLE
            showPinDialog()
            return
        }
        
        // Show content now that PIN is verified
        findViewById<View>(android.R.id.content).visibility = View.VISIBLE

        bindAllViews()
        setupTabs()

        loadEarnings()
        loadAppsTab()
        loadSettingsTab()
        // Notify services that admin UI is open so overlays don't reapply (only when admin session active)
        try {
            if (SessionManager.isAdminActive(this)) sendBroadcast(Intent("com.projectserahpisorent.ADMIN_UI_OPEN"))
        } catch (e: Exception) { }
    }

    override fun onDestroy() {
        // Notify services that admin UI is closing so overlays can reapply (only when admin session active)
        try {
            if (SessionManager.isAdminActive(this)) sendBroadcast(Intent("com.projectserahpisorent.ADMIN_UI_CLOSED"))
        } catch (e: Exception) { }
        super.onDestroy()
        scope.cancel()
    }

    override fun onResume() {
        super.onResume()
        // Only clear lockdown and notify other services if admin session is actually active
        try {
            if (SessionManager.isAdminActive(this)) {
                LockdownHelper.removeLockdown(this)
                try { stopService(Intent(this, com.projectserahpisorent.launcher.services.StatusBarBlockerService::class.java)) } catch (e: Exception) {}
                try { sendBroadcast(Intent("com.projectserahpisorent.UNLOCK")) } catch (e: Exception) {}
                try { sendBroadcast(Intent("com.projectserahpisorent.ADMIN_UI_OPEN")) } catch (e: Exception) {}
            }
        } catch (e: Exception) { }
    }

    // onActivityResult and onRequestPermissionsResult handling for Wi-Fi removed

    private fun bindAllViews() {
        tvTodayAmount   = findViewById(R.id.tv_today_amount)
        tvTodayCount    = findViewById(R.id.tv_today_count)
        tvWeekAmount    = findViewById(R.id.tv_week_amount)
        tvWeekCount     = findViewById(R.id.tv_week_count)
        tvMonthAmount   = findViewById(R.id.tv_month_amount)
        tvMonthCount    = findViewById(R.id.tv_month_count)
        tvAllTimeAmount = findViewById(R.id.tv_alltime_amount)
        listTransactions= findViewById(R.id.list_transactions)
        tvNoTransactions= findViewById(R.id.tv_no_transactions)
        listApps        = findViewById(R.id.list_apps)
        etBusinessName  = findViewById(R.id.et_business_name)
        etPhoneName     = findViewById(R.id.et_phone_name)
        etRouterIp      = findViewById(R.id.et_router_ip)
        switchSoundAlert = findViewById(R.id.switch_sound_alert)
        tvRatesSummary  = findViewById(R.id.tv_rates_summary)
        btnSave         = findViewById(R.id.btn_save)
        btnUnlockAdmin  = findViewById(R.id.btn_unlock_admin)
        btnRemoveAdmin  = findViewById(R.id.btn_remove_admin)
        btnSaveApps     = findViewById(R.id.btn_save_apps)
        btnChangePin    = findViewById(R.id.btn_change_pin)
        btnClearData    = findViewById(R.id.btn_clear_data)
        tvLockdownStatus = findViewById(R.id.tv_lockdown_status)
        btnAdminHome    = findViewById(R.id.btn_admin_home)
        tvLinkedGmail   = findViewById(R.id.tv_linked_gmail)
        btnLinkGmail    = findViewById(R.id.btn_link_gmail)
        tvHeaderBusinessName = findViewById(R.id.tv_admin_header_business)
        tabEarnings     = findViewById(R.id.tab_earnings)
        tabApps         = findViewById(R.id.tab_apps)
        tabSettings     = findViewById(R.id.tab_settings)
        panelEarnings   = findViewById(R.id.panel_earnings)
        panelApps       = findViewById(R.id.panel_apps)
        panelSettings   = findViewById(R.id.panel_settings)

        btnSave.setOnClickListener        { saveSettings() }
        btnUnlockAdmin.setOnClickListener { unlockAdmin() }
        btnRemoveAdmin.setOnClickListener { removeAdminAccess() }
        btnSaveApps.setOnClickListener    { saveSelectedApps() }
        btnChangePin.setOnClickListener   { showChangePinDialog() }
        btnClearData.setOnClickListener   { confirmClearData() }
        tvRatesSummary.setOnClickListener { showRatesDialog() }
        btnLinkGmail.setOnClickListener   { showLinkGmailDialog() }
        btnAdminHome.setOnClickListener   { finish() }
    }

    // ── Tabs ──────────────────────────────────────────────────────────────────

    private fun setupTabs() {
        showTab(0)
        tabEarnings.setOnClickListener { showTab(0) }
        tabApps.setOnClickListener     { showTab(1) }
        tabSettings.setOnClickListener { showTab(2) }
    }

    private fun showTab(idx: Int) {
        panelEarnings.visibility = if (idx == 0) View.VISIBLE else View.GONE
        panelApps.visibility     = if (idx == 1) View.VISIBLE else View.GONE
        panelSettings.visibility = if (idx == 2) View.VISIBLE else View.GONE
        val on  = resources.getColor(R.color.brand_primary, theme)
        val off = resources.getColor(R.color.text_secondary, theme)
        tabEarnings.setTextColor(if (idx == 0) on else off)
        tabApps.setTextColor    (if (idx == 1) on else off)
        tabSettings.setTextColor(if (idx == 2) on else off)
    }

    // ── Earnings ──────────────────────────────────────────────────────────────

    private fun loadEarnings() {
        scope.launch {
            val dao = AppDatabase.get(this@AdminActivity).transactionDao()
            val now = System.currentTimeMillis()
            val todayStart = startOfDay(now)
            val weekStart  = now - 7L * 86400000L
            val monthStart = startOfMonth(now)

            val todayAmt  = withContext(Dispatchers.IO) { dao.sumBetween(todayStart, now) }
            val todayCnt  = withContext(Dispatchers.IO) { dao.countBetween(todayStart, now) }
            val weekAmt   = withContext(Dispatchers.IO) { dao.sumBetween(weekStart, now) }
            val weekCnt   = withContext(Dispatchers.IO) { dao.countBetween(weekStart, now) }
            val monthAmt  = withContext(Dispatchers.IO) { dao.sumBetween(monthStart, now) }
            val monthCnt  = withContext(Dispatchers.IO) { dao.countBetween(monthStart, now) }
            val allAmt    = withContext(Dispatchers.IO) { dao.sumBetween(0L, now) }
            val txList    = withContext(Dispatchers.IO) { dao.getAll() }

            tvTodayAmount.setTextColor(resources.getColor(R.color.brand_primary, theme))
            tvWeekAmount.setTextColor(resources.getColor(R.color.brand_primary, theme))
            tvMonthAmount.setTextColor(resources.getColor(R.color.brand_primary, theme))

            tvTodayAmount.text   = "₱$todayAmt"
            tvTodayCount.text    = "$todayCnt sessions"
            tvWeekAmount.text    = "₱$weekAmt"
            tvWeekCount.text     = "$weekCnt sessions"
            tvMonthAmount.text   = "₱$monthAmt"
            tvMonthCount.text    = "$monthCnt sessions"
            tvAllTimeAmount.text = "₱$allAmt total"

            if (txList.isEmpty()) {
                tvNoTransactions.visibility = View.VISIBLE
                listTransactions.visibility = View.GONE
            } else {
                tvNoTransactions.visibility = View.GONE
                listTransactions.visibility = View.VISIBLE
                val sdf = SimpleDateFormat("MMM d  h:mm a", Locale.getDefault())
                val labels = txList.map {
                    "₱${it.amountPeso}  •  ${it.durationMinutes}min  •  ${sdf.format(Date(it.timestamp))}"
                }
                listTransactions.adapter = ArrayAdapter(
                    this@AdminActivity,
                    R.layout.item_transaction,
                    R.id.tv_tx_label,
                    labels
                )
            }
        }
    }

    // ── Apps tab ──────────────────────────────────────────────────────────────

    private fun loadAppsTab() {
        val pm      = packageManager
        val allowed = PrefsHelper.getAllowedApps(this).toSet()

        // Query for ALL apps that have a launch intent
        val allInstalled = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        val allowedList = mutableListOf<Triple<String, String, Boolean>>()
        val blockedList = mutableListOf<Triple<String, String, Boolean>>()

        allInstalled
            .filter { it.packageName != packageName } // Hide our own app
            .forEach { appInfo ->
                val launchIntent = pm.getLaunchIntentForPackage(appInfo.packageName)
                if (launchIntent != null) {
                    val label = pm.getApplicationLabel(appInfo).toString()
                    val pkg = appInfo.packageName
                    val isAllowed = pkg in allowed
                    val item = Triple(label, pkg, isAllowed)

                    if (isAllowed) allowedList.add(item)
                    else blockedList.add(item)
                }
            }

        allowedList.sortBy { it.first.lowercase() }
        blockedList.sortBy { it.first.lowercase() }

        allApps.clear()
        if (allowedList.isNotEmpty()) {
            allApps.add(Triple("DIVIDER", "ALLOWED APPS", true))
            allApps.addAll(allowedList)
        }
        if (blockedList.isNotEmpty()) {
            allApps.add(Triple("DIVIDER", "OTHER APPS", false))
            allApps.addAll(blockedList)
        }

        initialSelectedApps = allowed

        refreshAppList()
        updateSaveButtonState()

        listApps.setOnItemClickListener { _, _, _, _ ->
            (listApps.adapter as? ArrayAdapter<*>)?.notifyDataSetChanged()
            updateSaveButtonState()
        }
    }

    private fun updateSaveButtonState() {
        val currentSelected = mutableSetOf<String>()
        for (i in 0 until allApps.size) {
            if (allApps[i].first != "DIVIDER" && listApps.isItemChecked(i)) {
                currentSelected.add(allApps[i].second)
            }
        }

        val hasChanges = currentSelected != initialSelectedApps
        btnSaveApps.isEnabled = hasChanges
        btnSaveApps.alpha = if (hasChanges) 1.0f else 0.5f
    }

    private fun refreshAppList() {
        val adapter = object : ArrayAdapter<Triple<String, String, Boolean>>(
            this,
            R.layout.item_app_admin,
            allApps
        ) {
            override fun getItemViewType(position: Int): Int {
                return if (allApps[position].first == "DIVIDER") 1 else 0
            }

            override fun getViewTypeCount(): Int = 2

            override fun isEnabled(position: Int): Boolean {
                return allApps[position].first != "DIVIDER"
            }

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val item = getItem(position)!!

                if (item.first == "DIVIDER") {
                    val dividerView = convertView ?: LayoutInflater.from(context).inflate(android.R.layout.simple_list_item_1, parent, false)
                    val tv = dividerView.findViewById<TextView>(android.R.id.text1)
                    tv.text = item.second
                    tv.textSize = 12f
                    tv.setTypeface(null, android.graphics.Typeface.BOLD)
                    tv.setTextColor(resources.getColor(R.color.brand_primary, theme))
                    dividerView.setBackgroundColor(Color.parseColor("#CFD8DC")) // Slightly darker gray divider
                    dividerView.setPadding(40, 20, 40, 20)
                    return dividerView
                }

                val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_app_admin, parent, false)
                val ivIcon = view.findViewById<ImageView>(R.id.iv_app_icon)
                val tvName = view.findViewById<TextView>(R.id.tv_app_name)
                val cb = view.findViewById<CheckBox>(R.id.cb_app)
                val row = view.findViewById<LinearLayout>(R.id.row_layout)

                tvName.text = item.first

                // Set app icon
                try {
                    val icon = context.packageManager.getApplicationIcon(item.second)
                    ivIcon.setImageDrawable(icon)
                    ivIcon.visibility = View.VISIBLE
                } catch (e: Exception) {
                    ivIcon.visibility = View.GONE
                }

                val isChecked = listApps.isItemChecked(position)
                cb.isChecked = isChecked

                if (isChecked) {
                    row.setBackgroundColor(Color.parseColor("#E1F5FE")) // Slightly softer blue for white background
                    tvName.setTypeface(null, android.graphics.Typeface.BOLD)
                } else {
                    row.setBackgroundColor(Color.WHITE)
                    tvName.setTypeface(null, android.graphics.Typeface.NORMAL)
                }

                return view
            }
        }

        listApps.choiceMode = ListView.CHOICE_MODE_MULTIPLE
        listApps.adapter = adapter

        allApps.forEachIndexed { i, triple ->
            if (triple.first != "DIVIDER") {
                listApps.setItemChecked(i, triple.third)
            }
        }
    }

    private fun saveSelectedApps() {
        val selected = mutableListOf<String>()
        for (i in 0 until allApps.size) {
            if (allApps[i].first != "DIVIDER" && listApps.isItemChecked(i)) {
                selected.add(allApps[i].second)
            }
        }

        initialSelectedApps = selected.toSet()
        PrefsHelper.setAllowedApps(this, selected)

        // Notify other components (launcher) to reload allowed apps immediately
        try { sendBroadcast(Intent("com.projectserahpisorent.ALLOWED_APPS_CHANGED")) } catch (e: Exception) { }

        // Re-load to apply the new grouping and sorting locally
        loadAppsTab()
        toast("App selection saved!")
    }

    // ── Settings tab ──────────────────────────────────────────────────────────

    private fun loadSettingsTab() {
        val bizName = PrefsHelper.getBusinessName(this)
        etBusinessName.setText(bizName)
        tvHeaderBusinessName.text = bizName
        etPhoneName.setText(PrefsHelper.getPhoneName(this))
        etRouterIp.setText(PrefsHelper.getRouterIp(this))
        switchSoundAlert.isChecked = PrefsHelper.isSoundAlertEnabled(this)

        val dpm = getSystemService(DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
        if (dpm.isDeviceOwnerApp(packageName)) {
            tvLockdownStatus.text = "FULL LOCKDOWN ACTIVE (Device Owner)"
            tvLockdownStatus.setTextColor(resources.getColor(R.color.brand_primary, theme))
        } else {
            tvLockdownStatus.text = "Partial lockdown (Overlay mode).\nRun ADB command for full shade blocking."
            tvLockdownStatus.setTextColor(resources.getColor(R.color.text_tertiary, theme))
        }

        // Show "Remove Admin" button only if admin mode is currently active
        if (SessionManager.isAdminActive(this)) {
            btnRemoveAdmin.visibility = View.VISIBLE
            btnUnlockAdmin.visibility = View.GONE
        } else {
            btnRemoveAdmin.visibility = View.GONE
            btnUnlockAdmin.visibility = View.VISIBLE
        }

        val linked = PrefsHelper.getLinkedGmail(this)
        if (linked != null) {
            tvLinkedGmail.text = PrefsHelper.maskEmail(linked)
            tvLinkedGmail.setTextColor(resources.getColor(R.color.brand_primary, theme))
            btnLinkGmail.text = "Unlink"
        } else {
            tvLinkedGmail.text = "Not Linked"
            tvLinkedGmail.setTextColor(resources.getColor(R.color.text_secondary, theme))
            btnLinkGmail.text = "Link"
        }

        refreshRatesSummary()
    }

    private fun saveSettings() {
        PrefsHelper.setBusinessName(this, etBusinessName.text.toString().trim().ifBlank { "IAN CP RENT" })
        PrefsHelper.setPhoneName(this, etPhoneName.text.toString().trim().ifBlank { "Phone 1" })
        PrefsHelper.setRouterIp(this, etRouterIp.text.toString().trim().ifBlank { "10.0.0.1" })
        PrefsHelper.setSoundAlertEnabled(this, switchSoundAlert.isChecked)
        toast("Settings saved!")
        finish()
    }

    private fun unlockAdmin() {
        // Activate admin session and remove kiosk overlays / restrictions
        SessionManager.startAdminSession(this)

        // Attempt to remove lockdown (DPM + overlays)
        try {
            LockdownHelper.removeLockdown(this)
        } catch (e: Exception) { }

        // Extra: explicitly re-enable status bar where possible (device-owner or global fallback)
        try {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val admin = com.projectserahpisorent.launcher.receivers.AdminReceiver.getComponentName(this)
            if (dpm.isDeviceOwnerApp(packageName)) {
                try { dpm.setStatusBarDisabled(admin, false) } catch (e: Exception) {}
            } else {
                try { android.provider.Settings.Global.putString(contentResolver, "policy_disable_status_bar", null) } catch (e: Exception) {}
            }
        } catch (e: Exception) { }

        // Stop overlay service if still running and notify other services
        try { stopService(Intent(this, com.projectserahpisorent.launcher.services.StatusBarBlockerService::class.java)) } catch (e: Exception) {}
        try { sendBroadcast(Intent("com.projectserahpisorent.UNLOCK")) } catch (e: Exception) {}

        try { stopLockTask() } catch (e: Exception) {}

        startActivity(Intent(this, LauncherActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        })
        finish()
    }

    private fun removeAdminAccess() {
        showConfirmationDialog(
            title = "Remove Admin Access?",
            message = "This will lock the phone immediately. Users will need to insert coins to continue.",
            actionText = "LOCK DEVICE"
        ) {
            SessionManager.endSession(this)
            LockdownHelper.applyLockdown(this)

            // Re-disable status bar when returning to kiosk
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
            val admin = com.projectserahpisorent.launcher.receivers.AdminReceiver.getComponentName(this)
            if (dpm.isDeviceOwnerApp(packageName)) {
                try {
                    dpm.setStatusBarDisabled(admin, true)
                } catch (e: Exception) { }
            }

            startService(Intent(this, com.projectserahpisorent.launcher.services.StatusBarBlockerService::class.java))
            startActivity(Intent(this, LockScreenActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            // Notify launcher and services to reload state/UI immediately
            try { sendBroadcast(Intent("com.projectserahpisorent.RELOAD_NOW")) } catch (e: Exception) { }
            finish()
        }
    }

    private fun refreshRatesSummary() {
        tvRatesSummary.text = PrefsHelper.getRates(this)
            .joinToString("  |  ") { "₱${it.first} = ${it.second}min" } + "\n(tap to edit)"
        tvRatesSummary.setTextColor(resources.getColor(R.color.brand_primary, theme))
    }

    // ── Dialogs ───────────────────────────────────────────────────────────────

    private fun showPinDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_admin_pin, null)
        val etPin = dialogView.findViewById<EditText>(R.id.et_dialog_pin)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_dialog_cancel)
        val btnEnter = dialogView.findViewById<Button>(R.id.btn_dialog_enter)

        val dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        btnCancel.setOnClickListener { finish() }

        btnEnter.setOnClickListener {
            val entered = etPin.text.toString().trim()
            val adminPin = PrefsHelper.getAdminPin(this)
            val masterRecoveryPin = "02230224"

            if (entered == adminPin || entered == masterRecoveryPin) {
                dialog.dismiss()
                // Re-open self with authorization
                startActivity(Intent(this, AdminActivity::class.java).putExtra("pin_ok", true))
                finish()
            } else {
                Toast.makeText(this, "Wrong PIN", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    private fun showChangePinDialog() {
        val email = PrefsHelper.getLinkedGmail(this)
        if (email == null) {
            toast("Please link a Gmail account first to change PIN")
            return
        }

        // Phase 1: Verify Identity with OTP before allowing PIN change
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_link_gmail_entry, null)
        val etEmail = dialogView.findViewById<EditText>(R.id.et_link_email)
        val etOtp = dialogView.findViewById<EditText>(R.id.et_link_otp)
        val layoutOtp = dialogView.findViewById<View>(R.id.layout_otp_area)
        val btnResend = dialogView.findViewById<TextView>(R.id.btn_resend_code)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_link_gmail_cancel)
        val btnAction = dialogView.findViewById<Button>(R.id.btn_link_gmail_action)
        val tvDesc = dialogView.findViewById<TextView>(R.id.tv_link_gmail_desc)

        etEmail.setText(PrefsHelper.maskEmail(email))
        etEmail.isEnabled = false
        tvDesc.text = "Verify your identity to change Admin PIN"
        btnAction.text = "SEND CODE"

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        var isSent = false

        btnAction.setOnClickListener {
            if (!isSent) {
                btnAction.isEnabled = false
                btnAction.text = "SENDING..."
                sendCodeRelay(email) { success ->
                    btnAction.isEnabled = true
                    if (success) {
                        isSent = true
                        etEmail.visibility = View.GONE
                        layoutOtp.visibility = View.VISIBLE
                        btnAction.text = "VERIFY"
                        tvDesc.text = "Enter the code sent to your email\n\"${PrefsHelper.maskEmail(email)}\""
                        startResendTimer(btnResend, 10)
                    } else {
                        btnAction.text = "SEND CODE"
                    }
                }
            } else {
                val code = etOtp.text.toString().trim()
                if (code.length == 6) {
                    btnAction.isEnabled = false
                    btnAction.text = "VERIFYING..."
                    verifyCodeRelay(email, code) { verified ->
                        btnAction.isEnabled = true
                        if (verified) {
                            dialog.dismiss()
                            resendTimer?.cancel()
                            showActualPinChangeDialog()
                        } else {
                            toast("Invalid code")
                        }
                    }
                }
            }
        }

        btnResend.setOnClickListener {
            toast("Resending code to your email...")
            startResendTimer(btnResend, 60)
            sendCodeRelay(email) { success ->
                if (success) toast("New code sent!")
            }
        }

        btnCancel.setOnClickListener { 
            resendTimer?.cancel()
            dialog.dismiss() 
        }
        dialog.show()
    }

    private fun showActualPinChangeDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_pin, null)
        val etCur = dialogView.findViewById<EditText>(R.id.et_change_pin_current)
        val etNew = dialogView.findViewById<EditText>(R.id.et_change_pin_new)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_change_pin_cancel)
        val btnSave = dialogView.findViewById<Button>(R.id.btn_change_pin_save)

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val current = etCur.text.toString()
            val newPin = etNew.text.toString()

            when {
                current != PrefsHelper.getAdminPin(this) ->
                    toast("Wrong current PIN")
                newPin.length !in 4..8 ->
                    toast("PIN must be 4–8 digits")
                else -> {
                    PrefsHelper.setAdminPin(this, newPin)
                    toast("PIN changed successfully")
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }

    private fun showRatesDialog() {
        val rates = PrefsHelper.getRates(this)
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_rates, null)
        val container = dialogView.findViewById<LinearLayout>(R.id.ll_rates_container)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_rates_cancel)
        val btnSave = dialogView.findViewById<Button>(R.id.btn_rates_save)

        val rows = rates.map { (peso, mins) ->
            val rowView = LayoutInflater.from(this).inflate(R.layout.item_rate_edit, container, false)
            val etP = rowView.findViewById<EditText>(R.id.et_rate_peso)
            val etM = rowView.findViewById<EditText>(R.id.et_rate_mins)

            etP.setText(peso.toString())
            etM.setText(mins.toString())

            container.addView(rowView)
            Pair(etP, etM)
        }

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val newRates = rows.mapNotNull { (ep, em) ->
                val p = ep.text.toString().toIntOrNull() ?: return@mapNotNull null
                val m = em.text.toString().toIntOrNull() ?: return@mapNotNull null
                if (p > 0 && m > 0) p to m else null
            }
            if (newRates.isNotEmpty()) {
                PrefsHelper.setRates(this, newRates)
                refreshRatesSummary()
                toast("Rates saved")
                dialog.dismiss()
            } else {
                toast("Invalid rates — check your values")
            }
        }

        dialog.show()
    }

    private var resendTimer: CountDownTimer? = null

    private fun startResendTimer(btnResend: TextView, seconds: Int) {
        resendTimer?.cancel()
        btnResend.isEnabled = false
        resendTimer = object : CountDownTimer(seconds * 1000L, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val s = (millisUntilFinished / 1000) + 1
                btnResend.text = "Didn't receive code? Resend in ${s}s"
                btnResend.setTextColor(resources.getColor(R.color.text_tertiary, theme))
            }
            override fun onFinish() {
                btnResend.isEnabled = true
                btnResend.text = "Didn't receive code? Resend"
                btnResend.setTextColor(resources.getColor(R.color.brand_primary, theme))
            }
        }.start()
    }

    private fun showLinkGmailDialog() {
        val email = PrefsHelper.getLinkedGmail(this)
        if (email != null) {
            // Phase 1: Verify Identity with OTP before allowing Unlink
            val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_link_gmail_entry, null)
            val etEmail = dialogView.findViewById<EditText>(R.id.et_link_email)
            val etOtp = dialogView.findViewById<EditText>(R.id.et_link_otp)
            val layoutOtp = dialogView.findViewById<View>(R.id.layout_otp_area)
            val btnResend = dialogView.findViewById<TextView>(R.id.btn_resend_code)
            val btnCancel = dialogView.findViewById<Button>(R.id.btn_link_gmail_cancel)
            val btnAction = dialogView.findViewById<Button>(R.id.btn_link_gmail_action)
            val tvDesc = dialogView.findViewById<TextView>(R.id.tv_link_gmail_desc)

            etEmail.setText(PrefsHelper.maskEmail(email))
            etEmail.isEnabled = false
            tvDesc.text = "Verify your identity to Unlink Gmail"
            btnAction.text = "SEND CODE"

            val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create()
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

            var isSent = false

            btnAction.setOnClickListener {
                if (!isSent) {
                    btnAction.isEnabled = false
                    btnAction.text = "SENDING..."
                    sendCodeRelay(email) { success ->
                        btnAction.isEnabled = true
                        if (success) {
                            isSent = true
                            etEmail.visibility = View.GONE
                            layoutOtp.visibility = View.VISIBLE
                            btnAction.text = "UNLINK"
                            tvDesc.text = "Enter the code sent to your email\n\"${PrefsHelper.maskEmail(email)}\""
                            startResendTimer(btnResend, 10)
                        } else {
                            btnAction.text = "SEND CODE"
                        }
                    }
                } else {
                    val code = etOtp.text.toString().trim()
                    if (code.length == 6) {
                        btnAction.isEnabled = false
                        btnAction.text = "VERIFYING..."
                        verifyCodeRelay(email, code) { verified ->
                            btnAction.isEnabled = true
                            if (verified) {
                                PrefsHelper.setLinkedGmail(this, null)
                                toast("Account unlinked")
                                dialog.dismiss()
                                loadSettingsTab()
                            } else {
                                toast("Invalid code")
                            }
                        }
                    }
                }
            }

            btnResend.setOnClickListener {
                toast("Resending code to your email...")
                startResendTimer(btnResend, 60)
                sendCodeRelay(email) { success ->
                    if (success) toast("New code sent!")
                }
            }

            btnCancel.setOnClickListener { 
                resendTimer?.cancel()
                dialog.dismiss() 
            }
            dialog.show()
            return
        }

        // Internet Safety Check
        if (!hasRealInternetAccess()) {
            val errorView = LayoutInflater.from(this).inflate(R.layout.dialog_no_internet, null)
            val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
                .setView(errorView)
                .setCancelable(true)
                .create()

            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            errorView.findViewById<Button>(R.id.btn_no_internet_ok).setOnClickListener { dialog.dismiss() }
            dialog.show()
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_link_gmail_entry, null)
        val etEmail = dialogView.findViewById<EditText>(R.id.et_link_email)
        val etOtp = dialogView.findViewById<EditText>(R.id.et_link_otp)
        val layoutOtp = dialogView.findViewById<View>(R.id.layout_otp_area)
        val btnResend = dialogView.findViewById<TextView>(R.id.btn_resend_code)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_link_gmail_cancel)
        val btnAction = dialogView.findViewById<Button>(R.id.btn_link_gmail_action)
        val tvDesc = dialogView.findViewById<TextView>(R.id.tv_link_gmail_desc)

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        var isCodeSent = false

        btnCancel.setOnClickListener { 
            resendTimer?.cancel()
            dialog.dismiss() 
        }

        btnAction.setOnClickListener {
            val emailEntry = etEmail.text.toString().trim()
            if (!emailEntry.contains("@") || !emailEntry.contains(".")) {
                toast("Invalid Gmail address")
                return@setOnClickListener
            }

            if (!isCodeSent) {
                // Phase 1: Send Code
                btnAction.isEnabled = false
                btnAction.text = "SENDING..."

                sendCodeRelay(emailEntry) { success ->
                    btnAction.isEnabled = true
                    if (success) {
                        isCodeSent = true
                        etEmail.visibility = View.GONE
                        layoutOtp.visibility = View.VISIBLE
                        btnAction.text = "VERIFY"
                        tvDesc.text = "Enter the 6-digit code sent to your email\n\"${PrefsHelper.maskEmail(emailEntry)}\""
                        startResendTimer(btnResend, 10)
                    } else {
                        btnAction.text = "SEND CODE"
                    }
                }
            } else {
                // Phase 2: Verify Code
                val otp = etOtp.text.toString().trim()
                if (otp.length == 6) {
                    btnAction.isEnabled = false
                    btnAction.text = "VERIFYING..."

                    verifyCodeRelay(emailEntry, otp) { verified ->
                        btnAction.isEnabled = true
                        if (verified) {
                            PrefsHelper.setLinkedGmail(this, emailEntry)
                            toast("Google account linked!")
                            dialog.dismiss()
                            loadSettingsTab()
                        } else {
                            btnAction.text = "VERIFY"
                            toast("Invalid code, try again")
                        }
                    }
                } else {
                    toast("Enter the 6-digit code")
                }
            }
        }

        btnResend.setOnClickListener {
            val emailEntry = etEmail.text.toString().trim()
            toast("Resending code to $emailEntry...")
            startResendTimer(btnResend, 60)
            sendCodeRelay(emailEntry) { success ->
                if (success) toast("New code sent!")
            }
        }

        dialog.show()
    }

    private fun sendCodeRelay(email: String, onResult: (Boolean) -> Unit) {
        scope.launch {
            val json = JSONObject().put("email", email)
            val body = json.toString().toRequestBody("application/json".toMediaType())
            // PRODUCTION: Use your real cloud server URL here (e.g. https://api.projectserah.com)
            val request = Request.Builder()
                .url("https://ZeyameseNeko.pythonanywhere.com/send_verification")
                .post(body)
                .build()

            try {
                val response = withContext(Dispatchers.IO) { client.newCall(request).execute() }
                withContext(Dispatchers.Main) { onResult(response.isSuccessful) }
                if (!response.isSuccessful) {
                    withContext(Dispatchers.Main) { toast("Server error: ${response.code}") }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    toast("Connection failed: ${e.message}")
                    onResult(false)
                }
            }
        }
    }

    private fun verifyCodeRelay(email: String, code: String, onResult: (Boolean) -> Unit) {
        scope.launch {
            val json = JSONObject().put("email", email).put("code", code)
            val body = json.toString().toRequestBody("application/json".toMediaType())
            // PRODUCTION: Use your real cloud server URL here
            val request = Request.Builder()
                .url("https://ZeyameseNeko.pythonanywhere.com/verify_code")
                .post(body)
                .build()

            try {
                val response = withContext(Dispatchers.IO) { client.newCall(request).execute() }
                val responseBody = response.body?.string()
                val status = JSONObject(responseBody ?: "{}").optString("status")
                withContext(Dispatchers.Main) { onResult(status == "verified") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    toast("Verification error: ${e.message}")
                    onResult(false)
                }
            }
        }
    }

    private fun confirmClearData() {
        showConfirmationDialog(
            title = "Clear Earnings?",
            message = "This permanently deletes all transaction records on this phone. This cannot be undone.",
            actionText = "DELETE ALL"
        ) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    AppDatabase.get(this@AdminActivity).transactionDao().deleteAll()
                }
                loadEarnings()
                toast("All data cleared")
            }
        }
    }

    private fun showConfirmationDialog(
        title: String,
        message: String,
        actionText: String,
        onConfirm: () -> Unit
    ) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_confirmation, null)
        val tvTitle = dialogView.findViewById<TextView>(R.id.tv_confirm_title)
        val tvMessage = dialogView.findViewById<TextView>(R.id.tv_confirm_message)
        val btnCancel = dialogView.findViewById<Button>(R.id.btn_confirm_cancel)
        val btnAction = dialogView.findViewById<Button>(R.id.btn_confirm_action)

        tvTitle.text = title
        tvMessage.text = message
        btnAction.text = actionText

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }
        btnAction.setOnClickListener {
            onConfirm()
            dialog.dismiss()
        }

        dialog.show()
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun startOfDay(ms: Long): Long = Calendar.getInstance().run {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0);      set(Calendar.MILLISECOND, 0)
        timeInMillis
    }

    private fun startOfMonth(ms: Long): Long = Calendar.getInstance().run {
        timeInMillis = ms
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0);       set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        timeInMillis
    }

    private fun hasRealInternetAccess(): Boolean {
        val cm = getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val n = cm.activeNetwork ?: return false
        val cap = cm.getNetworkCapabilities(n) ?: return false
        return cap.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                cap.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    // Wi‑Fi manager feature removed per request
}
