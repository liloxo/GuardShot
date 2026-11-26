package com.antitheft.antitheft

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Starts an intruder capture even when the app was cold-started from a
 * Device Admin callback (typical after USB/`flutter run` disconnect).
 *
 * Tries, in order:
 * 1. Ask the already-running protection FGS to launch capture
 * 2. Full-screen intent (reliable over the lock screen from background)
 * 3. Direct lock-screen activity
 * 4. Direct CaptureService
 */
object CaptureTrigger {
    private const val TAG = "GuardShotTrigger"
    private const val CHANNEL_ID = "guardshot_fullscreen"
    private const val NOTIF_ID = 1005

    fun start(context: Context, trigger: String) {
        val app = context.applicationContext
        holdWakeLock(app)

        // Keep / restart the watch FGS so future attempts stay warm.
        ProtectionWatchService.start(app)

        var started = false

        // 1) Prefer starting from the sticky protection service (FGS → FGS allowed).
        try {
            ProtectionWatchService.requestCapture(app, trigger)
            started = true
            Log.i(TAG, "Capture requested via ProtectionWatchService")
        } catch (e: Exception) {
            Log.w(TAG, "Watch-service capture request failed", e)
        }

        // 2) Full-screen intent — works when process was just woken for the receiver.
        try {
            postFullScreenCapture(app, trigger)
            started = true
            Log.i(TAG, "Full-screen capture notification posted")
        } catch (e: Exception) {
            Log.w(TAG, "Full-screen intent failed", e)
        }

        // 3/4) Direct fallbacks (often blocked in background, but cheap to try).
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                LockScreenCaptureActivity.start(app, trigger)
                Log.i(TAG, "LockScreenCaptureActivity started")
            } catch (e: Exception) {
                Log.w(TAG, "Activity start failed, trying CaptureService", e)
                try {
                    CaptureService.start(app, trigger)
                } catch (e2: Exception) {
                    Log.e(TAG, "All capture start paths failed", e2)
                    if (!started) {
                        DetectionNotifier.notifyFailedUnlock(
                            app,
                            "Detected wrong unlock but camera could not start. Open GuardShot once, keep the protecting notification visible, then retry.",
                        )
                    }
                }
            }
        }, 350)
    }

    private fun holdWakeLock(context: Context) {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "guardshot:capture_trigger",
            ).apply {
                setReferenceCounted(false)
                acquire(45_000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "WakeLock failed", e)
        }
    }

    private fun postFullScreenCapture(context: Context, trigger: String) {
        createChannel(context)

        val launch =
            Intent(context, LockScreenCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra(LockScreenCaptureActivity.EXTRA_TRIGGER, trigger)
            }

        val fullScreen =
            PendingIntent.getActivity(
                context,
                NOTIF_ID,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val openApp =
            PendingIntent.getActivity(
                context,
                NOTIF_ID + 1,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle(context.getString(R.string.capture_notification_title))
                .setContentText("Wrong unlock — capturing…")
                .setContentIntent(openApp)
                .setFullScreenIntent(fullScreen, true)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setTimeoutAfter(15_000)
                .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIF_ID, notification)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Urgent capture",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Used to wake the camera after a failed unlock"
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }
}
