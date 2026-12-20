package com.forwarder.smswa

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/** The one-tap fallback: a notification that opens WhatsApp with the message ready. */
object Notifier {
    private const val CHANNEL = "fallback"

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun ensureChannel(c: Context) {
        nm(c).createNotificationChannel(
            NotificationChannel(CHANNEL, "Tap to forward", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "SMS that could not be sent to WhatsApp automatically" }
        )
    }

    fun canPost(c: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun showFallback(c: Context, msg: PendingMessage) {
        if (!canPost(c)) return
        ensureChannel(c)
        val tap = Intent(c, TapToSendActivity::class.java)
            .putExtra(TapToSendActivity.EXTRA_ID, msg.id)
            .putExtra(TapToSendActivity.EXTRA_TEXT, msg.text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            c, msg.id, tap,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_forward)
            .setContentTitle("Tap to forward SMS to WhatsApp")
            .setContentText(msg.text)
            .setStyle(Notification.BigTextStyle().bigText(msg.text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .build()
        nm(c).notify(msg.id, n)
    }

    fun cancel(c: Context, id: Int) = nm(c).cancel(id)
}
