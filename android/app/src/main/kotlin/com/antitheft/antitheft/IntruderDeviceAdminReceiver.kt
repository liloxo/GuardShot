package com.antitheft.antitheft

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log

class IntruderDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device admin enabled")
        Prefs.setProtectionEnabled(context, true)
        ProtectionWatchService.start(context)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device admin disabled")
        Prefs.setProtectionEnabled(context, false)
        Prefs.setFailCount(context, 0)
        ProtectionWatchService.stop(context)
    }

    override fun onPasswordFailed(context: Context, intent: Intent) {
        // Keep the process alive after this callback returns — critical when the
        // app was cold-started after USB/`flutter run` disconnect.
        val pendingResult = goAsync()

        if (!Prefs.isProtectionEnabled(context)) {
            Log.i(TAG, "Protection off — ignoring failed unlock")
            pendingResult.finish()
            return
        }

        val count = Prefs.incrementFailCount(context)
        val threshold = Prefs.failThreshold(context)
        Log.i(TAG, "Failed unlock #$count (threshold=$threshold)")

        if (count < threshold) {
            DetectionNotifier.notifyFailedUnlock(
                context,
                "Failed attempt $count of $threshold — capture armed after $threshold.",
            )
            pendingResult.finish()
            return
        }

        Prefs.setFailCount(context, 0)
        DetectionNotifier.notifyFailedUnlock(
            context,
            "Capturing intruder selfie…",
        )

        try {
            CaptureTrigger.start(context, trigger = "failed_unlock")
        } catch (e: Exception) {
            Log.e(TAG, "CaptureTrigger failed", e)
        }

        // Allow activity/service startup time before releasing the receiver.
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                pendingResult.finish()
            } catch (_: Exception) {
            }
        }, 12_000)
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent) {
        Prefs.setFailCount(context, 0)
    }

    companion object {
        private const val TAG = "GuardShotAdmin"
    }
}
