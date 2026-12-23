package com.projectserahpisorent.launcher.utils

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.projectserahpisorent.launcher.activities.LauncherActivity
import com.projectserahpisorent.launcher.receivers.AdminReceiver

object KioskManager {
    fun setupDeviceOwner(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = AdminReceiver.getComponentName(context)

        if (dpm.isDeviceOwnerApp(context.packageName)) {
            // 1. Apply restrictions
            dpm.addUserRestriction(admin, android.os.UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS)
            dpm.addUserRestriction(admin, android.os.UserManager.DISALLOW_FACTORY_RESET)
            dpm.addUserRestriction(admin, android.os.UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
            dpm.addUserRestriction(admin, android.os.UserManager.DISALLOW_ADD_USER)

            // 2. Whitelist for Lock Task Mode (Kiosk Mode)
            // Whitelist both package and specific activities if needed, but package is usually enough
            dpm.setLockTaskPackages(admin, arrayOf(context.packageName))

            // 3. FORCE AS DEFAULT LAUNCHER
            // This prevents the "Select a Home app" dialog from appearing
            try {
                val intentFilter = IntentFilter(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    addCategory(Intent.CATEGORY_DEFAULT)
                }
                // We set LauncherActivity as the persistent preferred activity for the Home intent
                val activityName = ComponentName(context, LauncherActivity::class.java)
                dpm.addPersistentPreferredActivity(admin, intentFilter, activityName)
                Log.d("KIOSK", "LauncherActivity set as persistent preferred Home activity")
            } catch (e: Exception) {
                Log.e("KIOSK", "Failed to set persistent Home activity: ${e.message}")
            }

            // 4. Set screen timeout (optional)
            try {
                dpm.setMaximumTimeToLock(admin, 60000L)
            } catch (e: Exception) {
                Log.e("KIOSK", "Failed to set screen timeout: ${e.message}")
            }
        }
    }
}