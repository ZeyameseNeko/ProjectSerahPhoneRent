package com.projectserahpisorent.launcher.utils

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.projectserahpisorent.launcher.receivers.AdminReceiver

class PisoDeviceAdmin : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Log.d("PisoAdmin", "Device admin enabled")
        LockdownHelper.applyLockdown(context)
    }
}

object LockdownHelper {
    private const val TAG = "Lockdown"

    fun applyLockdown(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = AdminReceiver.getComponentName(context)

        val isOwner = dpm.isDeviceOwnerApp(context.packageName)
        if (!isOwner) {
            Log.w(TAG, "Not device owner — full DPM lockdown unavailable. Applying overlay-only lockdown.")
        }

        try {
            if (isOwner) {
                dpm.addUserRestriction(admin, "no_config_wifi")
                dpm.addUserRestriction(admin, "no_config_mobile_networks")
                dpm.addUserRestriction(admin, "no_config_tethering")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm.addUserRestriction(admin, "no_airplane_mode")
                }
                dpm.addUserRestriction(admin, "no_factory_reset")
                dpm.addUserRestriction(admin, "no_install_unknown_sources")
                dpm.addUserRestriction(admin, "no_add_user")

                // Disable the status bar (device-owner only)
                try {
                    dpm.setStatusBarDisabled(admin, true)
                } catch (e: Exception) {
                    Log.e(TAG, "setStatusBarDisabled Error: ${e.message}")
                }

                // Attempt to disable keyguard and enable lock task/home if supported
                try {
                    dpm.setKeyguardDisabled(admin, true)
                    dpm.setLockTaskPackages(admin, arrayOf(context.packageName))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        // Explicitly EXCLUDE LOCK_TASK_FEATURE_NOTIFICATIONS for customers
                        dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_HOME)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Lock task / keyguard setup failed: ${e.message}")
                }
            }

            // Always start the overlay guard as a fallback for pull-down blocking
            try {
                context.startService(Intent(context, com.projectserahpisorent.launcher.services.StatusBarBlockerService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start StatusBarBlockerService: ${e.message}")
            }

            Log.d(TAG, "Lockdown applied (deviceOwner=$isOwner)")
        } catch (e: Exception) {
            Log.e(TAG, "Apply Error: ${e.message}")
        }
    }

    fun removeLockdown(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = AdminReceiver.getComponentName(context)

        val isOwner = dpm.isDeviceOwnerApp(context.packageName)

        try {
            if (isOwner) {
                dpm.clearUserRestriction(admin, "no_config_wifi")
                dpm.clearUserRestriction(admin, "no_config_mobile_networks")
                dpm.clearUserRestriction(admin, "no_config_tethering")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm.clearUserRestriction(admin, "no_airplane_mode")
                }
                dpm.clearUserRestriction(admin, "no_factory_reset")
                dpm.clearUserRestriction(admin, "no_install_unknown_sources")
                dpm.clearUserRestriction(admin, "no_add_user")

                // Re-enable status bar and keyguard
                try {
                    dpm.setStatusBarDisabled(admin, false)
                    dpm.setKeyguardDisabled(admin, false)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        // Re-enable all features including notifications for Admin
                        val allFeatures = DevicePolicyManager.LOCK_TASK_FEATURE_HOME or
                                DevicePolicyManager.LOCK_TASK_FEATURE_OVERVIEW or
                                DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS or
                                DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
                        dpm.setLockTaskFeatures(admin, allFeatures)
                    }
                } catch (e: Exception) { Log.e(TAG, "Error re-enabling DPM features: ${e.message}") }

                // Clear lock task packages
                try {
                    dpm.setLockTaskPackages(admin, arrayOf())
                } catch (e: Exception) { }
            } else {
                // Non-owner fallback: stop overlay and attempt to clear global flag
                try {
                    android.provider.Settings.Global.putString(context.contentResolver, "policy_disable_status_bar", null)
                } catch (e: Exception) {
                    Log.w(TAG, "Cannot clear global policy_disable_status_bar: ${e.message}")
                }
            }

            try {
                context.stopService(Intent(context, com.projectserahpisorent.launcher.services.StatusBarBlockerService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Failed to stop StatusBarBlockerService: ${e.message}")
            }

            Log.d(TAG, "Lockdown removed (deviceOwner=$isOwner)")
        } catch (e: Exception) {
            Log.e(TAG, "Remove Error: ${e.message}")
        }
    }
}
