package com.forwarder.smswa

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings

/** Snapshot of everything the forwarder needs from the phone. */
data class SetupState(
    val smsGranted: Boolean,
    val notificationsGranted: Boolean,
    val autoSendOn: Boolean,
    val isXiaomi: Boolean,
    /** null = could not be read on this phone. */
    val backgroundOpenAllowed: Boolean?,
    val batteryUnrestricted: Boolean,
    val whatsAppInstalled: Boolean,
    val launchBlocked: Boolean,
    /** Apps were picked for notification forwarding. */
    val appsChosen: Boolean = false,
    val notificationAccessOn: Boolean = true,
    /** Missed-call alerts are turned on. */
    val callsWanted: Boolean = false,
    val callsGranted: Boolean = true,
    val maker: Maker = Maker.OTHER,
    val makerSettingDone: Boolean = true,
) {
    /** Xiaomi pop-up permission: trust the system value, else the service's last observation. */
    val backgroundOpenOk: Boolean get() = !isXiaomi || (backgroundOpenAllowed ?: !launchBlocked)

    /** Things that stop forwarding from working automatically, in fix order. */
    val problems: List<SetupItem>
        get() = buildList {
            if (!whatsAppInstalled) add(SetupItem.WHATSAPP)
            if (!smsGranted) add(SetupItem.SMS)
            if (!autoSendOn) add(SetupItem.AUTO_SEND)
            if (!backgroundOpenOk) add(SetupItem.BACKGROUND_OPEN)
            if (!notificationsGranted) add(SetupItem.NOTIFICATIONS)
            if (appsChosen && !notificationAccessOn) add(SetupItem.APP_NOTIFICATIONS)
            if (callsWanted && !callsGranted) add(SetupItem.CALLS)
        }
}

enum class SetupItem {
    WHATSAPP, SMS, NOTIFICATIONS, AUTO_SEND, BACKGROUND_OPEN, BATTERY, MAKER, APP_NOTIFICATIONS, CALLS
}

/** Phone makers whose own battery managers stop background apps, each with its own setting. */
enum class Maker { OPPO, SAMSUNG, VIVO, HUAWEI, OTHER;
    companion object {
        fun current(): Maker = when (Build.MANUFACTURER.lowercase()) {
            "oppo", "realme", "oneplus" -> OPPO
            "samsung" -> SAMSUNG
            "vivo", "iqoo" -> VIVO
            "huawei", "honor" -> HUAWEI
            else -> OTHER
        }
    }
}

object Setup {
    private const val MIUI_OP_BACKGROUND_START = 10021

    fun read(c: Context): SetupState {
        // Debug builds only: everything reads as set up, for screenshots on an emulator.
        if (BuildConfig.DEBUG && Prefs.isDemo(c)) {
            return SetupState(
                smsGranted = true, notificationsGranted = true, autoSendOn = true,
                isXiaomi = false, backgroundOpenAllowed = true, batteryUnrestricted = true,
                whatsAppInstalled = true, launchBlocked = false,
            )
        }
        val xiaomi = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")
        return SetupState(
            smsGranted = granted(c, Manifest.permission.RECEIVE_SMS),
            notificationsGranted = Notifier.canPost(c),
            autoSendOn = autoSendEnabled(c),
            isXiaomi = xiaomi,
            backgroundOpenAllowed = if (xiaomi) miuiBackgroundStartAllowed(c) else true,
            batteryUnrestricted = c.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(c.packageName),
            whatsAppInstalled = WhatsApp.isInstalled(c, Prefs.waPackage(c)),
            launchBlocked = Prefs.isLaunchBlocked(c),
            appsChosen = Prefs.notifApps(c).isNotEmpty(),
            notificationAccessOn = AppNotificationListener.isEnabled(c),
            callsWanted = Prefs.missedCalls(c),
            callsGranted = callPermissions().all { granted(c, it) },
            maker = Maker.current(),
            makerSettingDone = Prefs.makerSettingDone(c),
        )
    }

    /** Needed for missed-call alerts: call state, and the caller's number. */
    fun callPermissions(): Array<String> =
        arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)

    private fun granted(c: Context, p: String) =
        c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    fun autoSendEnabled(c: Context): Boolean {
        val me = ComponentName(c, ForwarderAccessibilityService::class.java)
        val list = Settings.Secure.getString(
            c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return list.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    /** MIUI's "Display pop-up windows while running in the background". Hidden API, so best effort. */
    private fun miuiBackgroundStartAllowed(c: Context): Boolean? = try {
        val ops = c.getSystemService(AppOpsManager::class.java)
        val m = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow",
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java
        )
        (m.invoke(ops, MIUI_OP_BACKGROUND_START, Process.myUid(), c.packageName) as Int) ==
            AppOpsManager.MODE_ALLOWED
    } catch (e: Throwable) {
        null
    }

    fun permissionsToRequest(): Array<String> = buildList {
        add(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    /** Accessibility settings, scrolled to and highlighting this app's service where supported. */
    fun autoSendSettings(c: Context): Intent {
        val key = ComponentName(c, ForwarderAccessibilityService::class.java).flattenToString()
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", key)
            .putExtra(":settings:show_fragment_args", Bundle().apply {
                putString(":settings:fragment_args_key", key)
            })
    }

    fun appDetails(c: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))

    /** MIUI's per-app permission editor ("Other permissions"). */
    fun miuiPermissions(c: Context): Intent =
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName(
                "com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity"
            )
            .putExtra("extra_pkgname", c.packageName)

    @SuppressLint("BatteryLife") // Sideloaded utility that must keep running.
    fun batterySettings(c: Context): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${c.packageName}")
        )

    /** Starts [primary], falling back to the app's details page if the phone doesn't have it. */
    fun open(c: Context, primary: Intent) {
        try {
            c.startActivity(primary)
        } catch (e: Exception) {
            c.startActivity(appDetails(c))
        }
    }

    /** Queues a test message to every recipient and returns the first one's id (to follow it in [History]). */
    fun sendTest(c: Context): Int =
        Forwarder.forward(c, Kind.TEST, c.getString(R.string.test_from), c.getString(R.string.test_body)) ?: -1

    /** Re-sends a history entry the way the fallback notification does. */
    fun sendNow(c: Context, e: HistoryEntry) {
        val text = e.text.ifEmpty { Forwarder.compose(c, e.kind, e.from, e.body, null) }
        c.startActivity(
            Intent(c, TapToSendActivity::class.java)
                .putExtra(TapToSendActivity.EXTRA_ID, e.id)
                .putExtra(TapToSendActivity.EXTRA_TEXT, text)
                .putExtra(TapToSendActivity.EXTRA_TO, e.to)
        )
    }

    /**
     * "+923001234567" → "+92 300 1234567" (international grouping), kept left-to-right so it
     * reads correctly inside Urdu or Arabic text.
     */
    fun displayNumber(digits: String): String {
        if (digits.isBlank()) return ""
        val e164 = "+$digits"
        val formatted = (android.telephony.PhoneNumberUtils.formatNumber(e164, "US") ?: e164)
            .replace(' ', '\u00A0') // never split a number across lines
        return "\u2066$formatted\u2069" // LEFT-TO-RIGHT ISOLATE ... POP DIRECTIONAL ISOLATE
    }
}
