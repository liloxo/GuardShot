package com.antitheft.antitheft

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Sticky low-priority foreground service while protection is armed.
 * Keeps the process alive when USB/`flutter run` is disconnected so
 * Device Admin callbacks can start capture on Honor and other OEMs.
 */
class ProtectionWatchService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfSafely()
                return START_NOT_STICKY
            }
            ACTION_CAPTURE -> {
                ensureForeground()
                val trigger = intent.getStringExtra(EXTRA_TRIGGER) ?: "failed_unlock"
                Log.i(TAG, "Capture requested from watch service ($trigger)")
                Handler(Looper.getMainLooper()).post {
                    try {
                        LockScreenCaptureActivity.start(this, trigger)
                    } catch (e: Exception) {
                        Log.w(TAG, "Activity from watch failed, starting service", e)
                        try {
                            CaptureService.start(this, trigger)
                        } catch (e2: Exception) {
                            Log.e(TAG, "CaptureService from watch failed", e2)
                        }
                    }
                }
                return START_STICKY
            }
        }

        if (!Prefs.isProtectionEnabled(this) || !isAdminActive()) {
            Log.i(TAG, "Protection not armed — stopping watch service")
            stopSelfSafely()
            return START_NOT_STICKY
        }

        ensureForeground()
        Log.i(TAG, "Protection watch running")
        return START_STICKY
    }

    private fun ensureForeground() {
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun isAdminActive(): Boolean {
        val dpm =
            getSystemService(DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager
        val component =
            android.content.ComponentName(this, IntruderDeviceAdminReceiver::class.java)
        return dpm.isAdminActive(component)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.watch_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.watch_channel_desc)
                setShowBadge(false)
            },
        )
    }

    private fun buildNotification(): Notification {
        val open =
            PendingIntent.getActivity(
                this,
                3,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.watch_notification_title))
            .setContentText(getString(R.string.watch_notification_body))
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun stopSelfSafely() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    companion object {
        private const val TAG = "GuardShotWatch"
        private const val CHANNEL_ID = "guardshot_watch"
        private const val NOTIF_ID = 1004
        private const val ACTION_STOP = "com.antitheft.antitheft.STOP_WATCH"
        private const val ACTION_CAPTURE = "com.antitheft.antitheft.WATCH_CAPTURE"
        private const val EXTRA_TRIGGER = "trigger"

        fun start(context: Context) {
            if (!Prefs.isProtectionEnabled(context)) return
            val intent = Intent(context, ProtectionWatchService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start watch service", e)
            }
        }

        fun requestCapture(context: Context, trigger: String) {
            val intent =
                Intent(context, ProtectionWatchService::class.java).apply {
                    action = ACTION_CAPTURE
                    putExtra(EXTRA_TRIGGER, trigger)
                }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent =
                Intent(context, ProtectionWatchService::class.java).apply {
                    action = ACTION_STOP
                }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
            context.stopService(Intent(context, ProtectionWatchService::class.java))
        }

        fun sync(context: Context) {
            if (Prefs.isProtectionEnabled(context)) {
                start(context)
            } else {
                stop(context)
            }
        }
    }
}
