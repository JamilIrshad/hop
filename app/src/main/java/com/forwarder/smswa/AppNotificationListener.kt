package com.forwarder.smswa

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Forwards notifications from the apps the user picked (banking, delivery, authenticator
 * apps...) to the same WhatsApp chats as texts. Everything else is ignored.
 */
class AppNotificationListener : NotificationListenerService() {

    /** The system's placeholder for hidden notification content, in the phone's language. */
    private val redacted: String? by lazy {
        val res = android.content.res.Resources.getSystem()
        val id = res.getIdentifier("redacted_notification_message", "string", "android")
        if (id != 0) runCatching { res.getString(id) }.getOrNull() else null
    }

    /** Last text forwarded per notification key, so updates to the same notification aren't sent twice. */
    private val lastByKey = LinkedHashMap<String, String>()
    /** Recently forwarded texts, to drop the same alert posted twice under different keys. */
    private val recent = ArrayDeque<Pair<Long, String>>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName || pkg in Apps.EXCLUDED) return
        if (pkg !in Prefs.notifApps(this)) return

        val n = sbn.notification ?: return
        if (sbn.isOngoing) return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.category in setOf(Notification.CATEGORY_PROGRESS, Notification.CATEGORY_SERVICE,
                Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_CALL)) return

        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return
        // Android 15+ hides sensitive notifications (such as codes) from apps like Hop. Sending
        // "Sensitive notification content hidden" on to WhatsApp would only be noise.
        if (redacted != null && (text == redacted || title == redacted)) {
            Log.i(TAG, "Skipped a notification from $pkg: the system hid its content")
            return
        }
        val body = listOf(title, text).filter { it.isNotEmpty() }.joinToString("\n")

        if (lastByKey[sbn.key] == body) return
        lastByKey[sbn.key] = body
        while (lastByKey.size > 100) lastByKey.remove(lastByKey.keys.first())

        val now = System.currentTimeMillis()
        recent.removeAll { now - it.first > 60_000 }
        if (recent.any { it.second == "$pkg|$body" }) return
        recent.addLast(now to "$pkg|$body")

        Log.i(TAG, "Notification from $pkg")
        Forwarder.forward(this, Kind.APP, Apps.label(this, pkg), body)
    }

    companion object {
        private const val TAG = "SmsToWa"

        fun isEnabled(c: Context): Boolean {
            val me = ComponentName(c, AppNotificationListener::class.java)
            val list = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        fun settingsIntent(c: Context): Intent {
            val me = ComponentName(c, AppNotificationListener::class.java)
            return if (android.os.Build.VERSION.SDK_INT >= 30) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, me.flattenToString())
            } else {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }
        }
    }
}

data class AppInfo(val pkg: String, val label: String)

/** Installed apps the user can pick for notification forwarding. */
object Apps {
    /** Never forwarded: WhatsApp itself (it would loop) and Hop. */
    val EXCLUDED = setOf(Prefs.PKG_WHATSAPP, Prefs.PKG_WHATSAPP_BUSINESS, "com.forwarder.smswa")

    fun label(c: Context, pkg: String): String = try {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg
    }

    /** Apps with a launcher icon, sorted by name. */
    fun launchable(c: Context): List<AppInfo> {
        val pm = c.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in EXCLUDED }
            .map { AppInfo(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    fun icon(c: Context, pkg: String) = try {
        c.packageManager.getApplicationIcon(pkg)
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }
}
