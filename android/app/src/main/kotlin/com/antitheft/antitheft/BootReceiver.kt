package com.antitheft.antitheft

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        Log.i(TAG, "Boot/replace received — syncing protection watch")
        if (Prefs.isProtectionEnabled(context)) {
            ProtectionWatchService.start(context)
        }
    }

    companion object {
        private const val TAG = "GuardShotBoot"
    }
}
