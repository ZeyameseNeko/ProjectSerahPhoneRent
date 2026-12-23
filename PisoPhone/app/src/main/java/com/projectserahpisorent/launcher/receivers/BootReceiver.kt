package com.projectserahpisorent.launcher.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.projectserahpisorent.launcher.activities.LockScreenActivity

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val i = Intent(context, LockScreenActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        }
    }
}
