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
    private const val CHANNEL_STATUS = "status"
    /** Fixed id for the "auto-send is off" notice; message ids never reach it. */
    private const val ID_AUTO_SEND_OFF = Int.MAX_VALUE - 1

    private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun ensureChannel(c: Context) {
        nm(c).createNotificationChannel(
            NotificationChannel(CHANNEL, c.getString(R.string.channel_fallback), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = c.getString(R.string.channel_fallback_desc) }
        )
        nm(c).createNotificationChannel(
            NotificationChannel(CHANNEL_STATUS, c.getString(R.string.channel_status), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = c.getString(R.string.channel_status_desc) }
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
            .putExtra(TapToSendActivity.EXTRA_TO, msg.to)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            c, msg.id, tap,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val title = if (Prefs.recipients(c).size > 1) {
            c.getString(R.string.notif_tap_title_to, Setup.displayNumber(msg.to))
        } else {
            c.getString(R.string.notif_tap_title)
        }
        val n = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_forward)
            .setContentTitle(title)
            .setContentText(msg.text)
            .setStyle(Notification.BigTextStyle().bigText(msg.text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .build()
        nm(c).notify(msg.id, n)
    }

    /** Shown when a text arrives but the system has switched Hop's auto-send off. */
    fun showAutoSendOff(c: Context) {
        if (!canPost(c)) return
        ensureChannel(c)
        val pi = PendingIntent.getActivity(
            c, ID_AUTO_SEND_OFF,
            Setup.autoSendSettings(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(c, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_forward)
            .setContentTitle(c.getString(R.string.notif_auto_send_off_title))
            .setContentText(c.getString(R.string.notif_auto_send_off_text))
            .setStyle(Notification.BigTextStyle().bigText(c.getString(R.string.notif_auto_send_off_text)))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        nm(c).notify(ID_AUTO_SEND_OFF, n)
    }

    fun cancelAutoSendOff(c: Context) = nm(c).cancel(ID_AUTO_SEND_OFF)

    fun cancel(c: Context, id: Int) = nm(c).cancel(id)
}
