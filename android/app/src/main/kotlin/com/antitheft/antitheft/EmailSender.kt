package com.antitheft.antitheft

import android.content.Context
import android.util.Log
import java.util.Properties
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart
import java.io.File

/**
 * Sends alert mail via Gmail SMTP using an App Password.
 * Optional — local evidence still works without email.
 */
object EmailSender {
    private const val TAG = "GuardShotEmail"

    fun sendIfConfigured(context: Context, event: IntruderEvent) {
        if (!Prefs.isEmailEnabled(context)) return

        val to = Prefs.alertEmail(context)
        val appPassword = Prefs.smtpPassword(context)
        if (to.isBlank() || appPassword.isBlank()) {
            Log.w(TAG, "Email enabled but missing address or app password")
            return
        }

        try {
            val props = Properties().apply {
                put("mail.smtp.auth", "true")
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.host", "smtp.gmail.com")
                put("mail.smtp.port", "587")
            }

            val session = Session.getInstance(
                props,
                object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication =
                        PasswordAuthentication(to, appPassword)
                },
            )

            val locationLine =
                when {
                    event.address != null -> event.address
                    event.latitude != null && event.longitude != null ->
                        "${event.latitude}, ${event.longitude}"
                    else -> "Location unavailable"
                }

            val mapsLink =
                if (event.latitude != null && event.longitude != null) {
                    "https://maps.google.com/?q=${event.latitude},${event.longitude}"
                } else {
                    null
                }

            val body =
                buildString {
                    appendLine("GuardShot detected a failed unlock attempt on your phone.")
                    appendLine()
                    appendLine("Time: ${java.util.Date(event.timestampMs)}")
                    appendLine("Trigger: ${event.trigger}")
                    appendLine("Location: $locationLine")
                    if (mapsLink != null) appendLine("Map: $mapsLink")
                    appendLine()
                    appendLine("Photo attached.")
                }

            val textPart = MimeBodyPart().apply { setText(body) }
            val multipart = MimeMultipart().apply { addBodyPart(textPart) }

            val photo = File(event.photoPath)
            if (photo.exists()) {
                val imagePart = MimeBodyPart().apply {
                    attachFile(photo)
                    fileName = photo.name
                }
                multipart.addBodyPart(imagePart)
            }

            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(to))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(to))
                subject = "GuardShot: failed unlock attempt"
                setContent(multipart)
            }

            Transport.send(message)
            Log.i(TAG, "Alert email sent to $to")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send alert email", e)
        }
    }
}
