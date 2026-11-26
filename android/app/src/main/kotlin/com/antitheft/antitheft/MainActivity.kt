package com.antitheft.antitheft

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private val channelName = "com.antitheft.antitheft/guardshot"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "isDeviceAdminActive" -> {
                        result.success(isAdminActive())
                    }

                    "requestDeviceAdmin" -> {
                        requestAdmin()
                        result.success(true)
                    }

                    "removeDeviceAdmin" -> {
                        removeAdmin()
                        result.success(true)
                    }

                    "isProtectionEnabled" -> {
                        result.success(Prefs.isProtectionEnabled(this) && isAdminActive())
                    }

                    "setProtectionEnabled" -> {
                        val enabled = call.argument<Boolean>("enabled") ?: false
                        Prefs.setProtectionEnabled(this, enabled)
                        if (enabled && !isAdminActive()) {
                            requestAdmin()
                        }
                        ProtectionWatchService.sync(this)
                        result.success(Prefs.isProtectionEnabled(this) && isAdminActive())
                    }

                    "getSettings" -> {
                        result.success(
                            mapOf(
                                "failThreshold" to Prefs.failThreshold(this),
                                "alertEmail" to Prefs.alertEmail(this),
                                "emailEnabled" to Prefs.isEmailEnabled(this),
                                "hasSmtpPassword" to Prefs.smtpPassword(this).isNotBlank(),
                                "protectionEnabled" to Prefs.isProtectionEnabled(this),
                                "deviceAdminActive" to isAdminActive(),
                                "batteryOptimized" to isBatteryOptimized(),
                            ),
                        )
                    }

                    "saveSettings" -> {
                        call.argument<Int>("failThreshold")?.let {
                            Prefs.setFailThreshold(this, it)
                        }
                        call.argument<String>("alertEmail")?.let {
                            Prefs.setAlertEmail(this, it)
                        }
                        call.argument<Boolean>("emailEnabled")?.let {
                            Prefs.setEmailEnabled(this, it)
                        }
                        call.argument<String>("smtpPassword")?.let {
                            if (it.isNotBlank()) Prefs.setSmtpPassword(this, it)
                        }
                        result.success(true)
                    }

                    "getEvents" -> {
                        val events =
                            EvidenceStore.loadEvents(this).map { event ->
                                mapOf(
                                    "id" to event.id,
                                    "timestampMs" to event.timestampMs,
                                    "photoPath" to event.photoPath,
                                    "latitude" to event.latitude,
                                    "longitude" to event.longitude,
                                    "address" to event.address,
                                    "trigger" to event.trigger,
                                )
                            }
                        result.success(events)
                    }

                    "deleteEvent" -> {
                        val id = call.argument<String>("id")
                        if (id == null) {
                            result.error("bad_args", "id required", null)
                        } else {
                            result.success(EvidenceStore.deleteEvent(this, id))
                        }
                    }

                    "clearEvents" -> {
                        EvidenceStore.clearAll(this)
                        result.success(true)
                    }

                    "testCapture" -> {
                        CaptureService.start(this, trigger = "manual_test")
                        result.success(true)
                    }

                    "openBatteryOptimizationSettings" -> {
                        openBatterySettings()
                        result.success(true)
                    }

                    "openAppSettings" -> {
                        startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", packageName, null),
                            ),
                        )
                        result.success(true)
                    }

                    else -> result.notImplemented()
                }
            }
    }

    private fun adminComponent(): ComponentName =
        ComponentName(this, IntruderDeviceAdminReceiver::class.java)

    private fun dpm(): DevicePolicyManager =
        getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private fun isAdminActive(): Boolean = dpm().isAdminActive(adminComponent())

    private fun requestAdmin() {
        val intent =
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent())
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    getString(R.string.device_admin_description),
                )
            }
        startActivity(intent)
    }

    private fun removeAdmin() {
        if (isAdminActive()) {
            dpm().removeActiveAdmin(adminComponent())
        }
        Prefs.setProtectionEnabled(this, false)
        ProtectionWatchService.stop(this)
    }

    override fun onResume() {
        super.onResume()
        // Re-assert the keep-alive service after USB disconnect / OEM kills.
        if (Prefs.isProtectionEnabled(this) && isAdminActive()) {
            ProtectionWatchService.start(this)
        }
    }

    private fun isBatteryOptimized(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        return !pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun openBatterySettings() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val intent =
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                startActivity(intent)
            }
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}
