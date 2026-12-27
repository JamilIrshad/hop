package com.forwarder.smswa

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.Log
import java.util.Calendar

/** Battery level and the optional daily check-in message. */
object Health {
    private const val CHECK_IN_HOUR = 9

    fun batteryLevel(c: Context): Int =
        c.getSystemService(BatteryManager::class.java)
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1

    private fun checkInIntent(c: Context): PendingIntent =
        PendingIntent.getBroadcast(
            c, 0, Intent(c, CheckInReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Schedules (or cancels) the daily check-in to match the setting. Inexact, so no special permission. */
    fun scheduleCheckIn(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java) ?: return
        val pi = checkInIntent(c)
        am.cancel(pi)
        if (!Prefs.checkIn(c)) return
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, CHECK_IN_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    /** "Hop is running. Battery 76%. 3 forwarded in the last day." */
    fun checkInText(c: Context): String {
        val day = 24 * 60 * 60 * 1000L
        val n = History.sentSince(c, System.currentTimeMillis() - day)
        val forwarded = c.resources.getQuantityString(R.plurals.check_in_forwarded, n, n)
        return c.getString(R.string.check_in_text, batteryLevel(c), forwarded)
    }
}

class CheckInReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs.checkIn(context)) return
        Log.i("SmsToWa", "Daily check-in")
        Forwarder.forward(context, Kind.ALERT, context.getString(R.string.app_name), Health.checkInText(context))
    }
}

/** Alarms don't survive a restart; set the check-in again after boot or an update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Health.scheduleCheckIn(context)
        }
    }
}
