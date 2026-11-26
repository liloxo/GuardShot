package com.antitheft.antitheft

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager

/**
 * Tiny unlock-visible activity so Android allows starting the camera
 * foreground service after a failed PIN (blocked when started only from background).
 */
class LockScreenCaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Soft request — does not unlock; helps some OEMs allow camera briefly.
        try {
            val kg = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                kg.requestDismissKeyguard(this, null)
            }
        } catch (_: Exception) {
        }

        val trigger = intent.getStringExtra(EXTRA_TRIGGER) ?: "failed_unlock"
        Log.i(TAG, "Starting capture from lock-screen activity ($trigger)")

        try {
            CaptureService.start(this, trigger)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start CaptureService", e)
        }

        // Give the service time to call startForeground, then leave.
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 2_500)
    }

    companion object {
        private const val TAG = "GuardShotLockCapture"
        const val EXTRA_TRIGGER = "trigger"

        fun start(context: Context, trigger: String) {
            val intent =
                Intent(context, LockScreenCaptureActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                    addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    putExtra(EXTRA_TRIGGER, trigger)
                }
            context.startActivity(intent)
        }
    }
}
