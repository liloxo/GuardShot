package com.antitheft.antitheft

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private const val NAME = "guardshot_prefs"

    const val KEY_PROTECTION = "protection_enabled"
    const val KEY_THRESHOLD = "fail_threshold"
    const val KEY_FAIL_COUNT = "fail_count"
    const val KEY_ALERT_EMAIL = "alert_email"
    const val KEY_SMTP_PASSWORD = "smtp_app_password"
    const val KEY_EMAIL_ENABLED = "email_enabled"

    fun get(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun isProtectionEnabled(context: Context): Boolean =
        get(context).getBoolean(KEY_PROTECTION, true)

    fun setProtectionEnabled(context: Context, enabled: Boolean) {
        get(context).edit().putBoolean(KEY_PROTECTION, enabled).apply()
    }

    fun failThreshold(context: Context): Int =
        get(context).getInt(KEY_THRESHOLD, 1).coerceIn(1, 10)

    fun setFailThreshold(context: Context, value: Int) {
        get(context).edit().putInt(KEY_THRESHOLD, value.coerceIn(1, 10)).apply()
    }

    fun failCount(context: Context): Int =
        get(context).getInt(KEY_FAIL_COUNT, 0)

    fun setFailCount(context: Context, value: Int) {
        get(context).edit().putInt(KEY_FAIL_COUNT, value).apply()
    }

    fun incrementFailCount(context: Context): Int {
        val next = failCount(context) + 1
        setFailCount(context, next)
        return next
    }

    fun alertEmail(context: Context): String =
        get(context).getString(KEY_ALERT_EMAIL, "") ?: ""

    fun setAlertEmail(context: Context, email: String) {
        get(context).edit().putString(KEY_ALERT_EMAIL, email.trim()).apply()
    }

    fun smtpPassword(context: Context): String =
        get(context).getString(KEY_SMTP_PASSWORD, "") ?: ""

    fun setSmtpPassword(context: Context, password: String) {
        get(context).edit().putString(KEY_SMTP_PASSWORD, password).apply()
    }

    fun isEmailEnabled(context: Context): Boolean =
        get(context).getBoolean(KEY_EMAIL_ENABLED, false)

    fun setEmailEnabled(context: Context, enabled: Boolean) {
        get(context).edit().putBoolean(KEY_EMAIL_ENABLED, enabled).apply()
    }
}
