package com.antitheft.antitheft

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class CaptureService : LifecycleService() {
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var imageCapture: ImageCapture? = null
    private var finished = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val trigger = intent?.getStringExtra(EXTRA_TRIGGER) ?: "failed_unlock"

        createChannels()
        val notification = buildCaptureNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_CAPTURE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_CAPTURE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA,
            )
        } else {
            startForeground(NOTIF_CAPTURE, notification)
        }

        // Hard stop so we never leave a dangling foreground service.
        Handler(Looper.getMainLooper()).postDelayed({ finishSafely() }, 25_000)

        // Multiple trigger paths may race after one failed unlock — only one photo.
        // Do not finishSafely() here: another onStartCommand would kill the in-flight capture.
        val now = System.currentTimeMillis()
        if (captureInFlight || now - lastCaptureStartedMs < 8_000L) {
            Log.i(TAG, "Skipping duplicate capture within debounce window")
            return START_NOT_STICKY
        }
        lastCaptureStartedMs = now
        captureInFlight = true

        if (!hasCameraPermission()) {
            Log.e(TAG, "Camera permission missing")
            finishSafely()
            return START_NOT_STICKY
        }

        bindCameraAndCapture(trigger)
        return START_NOT_STICKY
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun bindCameraAndCapture(trigger: String) {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener(
            {
                try {
                    val provider = future.get()
                    provider.unbindAll()

                    imageCapture =
                        ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()

                    val selector =
                        CameraSelector.Builder()
                            .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                            .build()

                    provider.bindToLifecycle(this, selector, imageCapture)
                    takePicture(provider, trigger)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to bind camera", e)
                    finishSafely()
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    private fun takePicture(provider: ProcessCameraProvider, trigger: String) {
        val capture = imageCapture ?: run {
            finishSafely()
            return
        }

        val photoFile = EvidenceStore.newPhotoFile(this)
        val output =
            ImageCapture.OutputFileOptions.Builder(photoFile).build()

        capture.takePicture(
            output,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    Log.i(TAG, "Photo saved: ${photoFile.absolutePath}")
                    val location = lastKnownLocation()
                    val address = reverseGeocode(location)
                    val event =
                        IntruderEvent(
                            id = UUID.randomUUID().toString(),
                            timestampMs = System.currentTimeMillis(),
                            photoPath = photoFile.absolutePath,
                            latitude = location?.latitude,
                            longitude = location?.longitude,
                            address = address,
                            trigger = trigger,
                        )
                    EvidenceStore.addEvent(this@CaptureService, event)
                    showIntruderNotification(event)
                    cameraExecutor.execute {
                        EmailSender.sendIfConfigured(this@CaptureService, event)
                    }
                    Handler(Looper.getMainLooper()).post {
                        try {
                            provider.unbindAll()
                        } catch (_: Exception) {
                        }
                        finishSafely()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Image capture failed", exception)
                    Handler(Looper.getMainLooper()).post { finishSafely() }
                }
            },
        )
    }

    private fun lastKnownLocation(): Location? {
        val fine =
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        val coarse =
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null

        val manager = getSystemService(LOCATION_SERVICE) as LocationManager
        val providers =
            listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            )

        var best: Location? = null
        for (provider in providers) {
            try {
                if (!manager.isProviderEnabled(provider)) continue
                val loc = manager.getLastKnownLocation(provider) ?: continue
                if (best == null || loc.accuracy < best.accuracy ||
                    (abs(loc.time - (best.time)) > 60_000 && loc.time > best.time)
                ) {
                    best = loc
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        return best
    }

    private fun reverseGeocode(location: Location?): String? {
        if (location == null) return null
        return try {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(this, Locale.getDefault())
            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocation(location.latitude, location.longitude, 1)
            results?.firstOrNull()?.getAddressLine(0)
        } catch (_: Exception) {
            null
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CAPTURE,
                getString(R.string.capture_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.capture_channel_desc)
            },
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERT,
                "Intruder alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    private fun buildCaptureNotification(): Notification {
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Builder(this, CHANNEL_CAPTURE)
            .setContentTitle(getString(R.string.capture_notification_title))
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun showIntruderNotification(event: IntruderEvent) {
        val open =
            PendingIntent.getActivity(
                this,
                1,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat.Builder(this, CHANNEL_ALERT)
                .setContentTitle(getString(R.string.intruder_notification_title))
                .setContentText(getString(R.string.intruder_notification_body))
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIF_ALERT, notification)
        Log.i(TAG, "Event recorded ${event.id}")
    }

    @Synchronized
    private fun finishSafely() {
        if (finished) return
        finished = true
        captureInFlight = false
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        cameraExecutor.shutdown()
        try {
            cameraExecutor.awaitTermination(2, TimeUnit.SECONDS)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GuardShotCapture"
        private const val CHANNEL_CAPTURE = "guardshot_capture"
        private const val CHANNEL_ALERT = "guardshot_alert"
        private const val NOTIF_CAPTURE = 1001
        private const val NOTIF_ALERT = 1002
        const val EXTRA_TRIGGER = "trigger"

        @Volatile
        private var lastCaptureStartedMs: Long = 0L

        @Volatile
        private var captureInFlight: Boolean = false

        fun start(context: Context, trigger: String) {
            val intent =
                Intent(context, CaptureService::class.java).apply {
                    putExtra(EXTRA_TRIGGER, trigger)
                }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.e(TAG, "startForegroundService failed", e)
                throw e
            }
        }
    }
}
