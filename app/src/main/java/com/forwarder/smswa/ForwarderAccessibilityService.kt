package com.forwarder.smswa

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.telephony.TelephonyManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Sends queued SMS through the WhatsApp app on this phone:
 *  1. opens the recipient's chat with the text typed in (api.whatsapp.com/send link)
 *  2. waits for WhatsApp's Send button to appear and taps it
 *  3. checks the message box emptied, then leaves WhatsApp
 *
 * If the phone is locked, the messages wait in the queue (with one-tap notifications)
 * and go out as soon as the phone is unlocked. If WhatsApp does not show a Send button
 * within [TIMEOUT_MS] (for example after a WhatsApp update), that message falls back to
 * a one-tap notification.
 */
class ForwarderAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "SmsToWa"
        private const val TIMEOUT_MS = 15_000L
        /** If WhatsApp has not come to the front by then, the launch was blocked (e.g. by MIUI). */
        private const val OPEN_CHECK_MS = 4_000L
        private const val VERIFY_DELAY_MS = 900L

        @Volatile
        var instance: ForwarderAccessibilityService? = null
            private set
    }

    private val handler = Handler(Looper.getMainLooper())

    /** The message whose chat we opened and whose Send button we are waiting to tap. */
    private var armed: PendingMessage? = null
    /** True when [armed] came from the queue (not from a notification tap). */
    private var armedFromQueue = false
    private var clicked = false
    private var sawWhatsApp = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = kick()
    }

    /** Sends a WhatsApp message when the battery runs low (at most once every 6 hours). */
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!Prefs.batteryAlert(context)) return
            val now = System.currentTimeMillis()
            if (now - Prefs.lastBatteryAlert(context) < 6 * 60 * 60 * 1000L) return
            Prefs.setLastBatteryAlert(context, now)
            val level = Health.batteryLevel(context)
            Log.i(TAG, "Battery low ($level%)")
            Forwarder.forward(context, Kind.ALERT, getString(R.string.app_name),
                getString(R.string.alert_battery_low, level))
        }
    }

    /** Ringing that ends without being answered is a missed call. */
    private val callReceiver = object : BroadcastReceiver() {
        private var ringing = false
        private var answered = false
        private var number: String? = null

        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
                TelephonyManager.EXTRA_STATE_RINGING -> {
                    if (!ringing) { ringing = true; answered = false; number = null }
                    @Suppress("DEPRECATION")
                    intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                        ?.takeIf { it.isNotBlank() }?.let { number = it }
                }
                TelephonyManager.EXTRA_STATE_OFFHOOK -> if (ringing) answered = true
                TelephonyManager.EXTRA_STATE_IDLE -> {
                    val missed = ringing && !answered
                    val from = number ?: getString(R.string.unknown_caller)
                    ringing = false; answered = false; number = null
                    if (missed && Prefs.missedCalls(context)) {
                        Log.i(TAG, "Missed call")
                        Forwarder.forward(context, Kind.CALL, from, "")
                    }
                }
            }
        }
    }

    private val openCheck = Runnable {
        val msg = armed ?: return@Runnable
        if (!sawWhatsApp) {
            Log.w(TAG, "WhatsApp did not open (launch blocked?) for msg ${msg.id}. " +
                "On MIUI allow 'Display pop-up windows while running in the background'.")
            Prefs.setLaunchBlocked(this, true)
            fail(msg)
        }
    }

    private val timeout = Runnable {
        val msg = armed ?: return@Runnable
        Log.w(TAG, "Timed out waiting for WhatsApp Send button (msg ${msg.id})")
        fail(msg)
    }

    override fun onServiceConnected() {
        instance = this
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(unlockReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(unlockReceiver, filter)
        }
        registerSystem(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_LOW))
        registerSystem(callReceiver, IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED))
        Notifier.cancelAutoSendOff(this)
        kick() // send anything that queued up while the service was off
    }

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        if (instance !== this) return
        instance = null
        handler.removeCallbacksAndMessages(null)
        for (r in listOf(unlockReceiver, batteryReceiver, callReceiver)) {
            try { unregisterReceiver(r) } catch (_: IllegalArgumentException) {}
        }
    }

    /** Registers for a broadcast sent by the system. */
    private fun registerSystem(r: BroadcastReceiver, f: IntentFilter) {
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, f, Context.RECEIVER_EXPORTED)
        else registerReceiver(r, f)
    }

    override fun onInterrupt() {}

    /** Process the queue (safe to call from any thread). */
    fun kick() {
        handler.post { processNext() }
    }

    /** Called when the user taps a fallback notification: open the chat and auto-tap Send. */
    fun sendFromNotification(msg: PendingMessage) {
        handler.post {
            if (armed != null) {
                // Busy with another message: just open the chat for the user to send.
                openChat(msg)
                return@post
            }
            arm(msg, fromQueue = false)
        }
    }

    private fun deviceUnlocked(): Boolean {
        val pm = getSystemService(PowerManager::class.java)
        val km = getSystemService(KeyguardManager::class.java)
        return pm.isInteractive && !km.isKeyguardLocked
    }

    private fun processNext() {
        if (armed != null) return
        if (Prefs.recipients(this).isEmpty()) return
        val next = MessageQueue.peek(this) ?: return
        if (!deviceUnlocked()) {
            // Leave them queued; they go out on unlock. Show one-tap notifications meanwhile.
            MessageQueue.all(this).forEach {
                History.update(this, it.id, Status.WAITING_UNLOCK)
                Notifier.showFallback(this, it)
            }
            return
        }
        arm(next, fromQueue = true)
    }

    private fun arm(msg: PendingMessage, fromQueue: Boolean) {
        armed = msg
        armedFromQueue = fromQueue
        clicked = false
        sawWhatsApp = false
        if (!openChat(msg)) {
            fail(msg)
            return
        }
        handler.postDelayed(openCheck, OPEN_CHECK_MS)
        handler.postDelayed(timeout, TIMEOUT_MS)
    }

    private fun openChat(msg: PendingMessage): Boolean = try {
        startActivity(WhatsApp.chatIntent(this, msg.text, msg.to))
        true
    } catch (e: ActivityNotFoundException) {
        Log.e(TAG, "WhatsApp not installed", e)
        false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val msg = armed ?: return
        if (clicked) return
        val pkg = Prefs.waPackage(this)
        if (event.packageName?.toString() != pkg) return
        sawWhatsApp = true
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        // Only send if the message box holds our text (so we never send something else).
        val entry = root.findAccessibilityNodeInfosByViewId("$pkg:id/entry").firstOrNull()
        if (entry != null && !sameText(entry.text, msg.text)) return

        val send = findSendButton(root, pkg) ?: return
        if (!send.isEnabled) return
        if (send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            clicked = true
            handler.removeCallbacks(timeout)
            handler.removeCallbacks(openCheck)
            handler.postDelayed({ verifySent(msg) }, VERIFY_DELAY_MS)
        }
    }

    private fun verifySent(msg: PendingMessage) {
        val pkg = Prefs.waPackage(this)
        val root = rootInActiveWindow
        val entry = root?.takeIf { it.packageName?.toString() == pkg }
            ?.findAccessibilityNodeInfosByViewId("$pkg:id/entry")?.firstOrNull()
        if (entry != null && sameText(entry.text, msg.text)) {
            Log.w(TAG, "Text still in message box after tapping Send (msg ${msg.id})")
            fail(msg)
            return
        }
        succeed(msg)
    }

    private fun succeed(msg: PendingMessage) {
        Log.i(TAG, "Sent msg ${msg.id}")
        MessageQueue.remove(this, msg.id)
        Notifier.cancel(this, msg.id)
        History.update(this, msg.id, Status.SENT)
        Prefs.setLaunchBlocked(this, false)
        armed = null
        leaveWhatsApp()
    }

    private fun fail(msg: PendingMessage) {
        handler.removeCallbacks(timeout)
        handler.removeCallbacks(openCheck)
        // Take it out of the auto queue so it is not retried forever; the notification keeps it.
        MessageQueue.remove(this, msg.id)
        Notifier.showFallback(this, msg)
        History.update(this, msg.id, Status.NEEDS_TAP)
        armed = null
        handler.postDelayed({ processNext() }, 1_000)
    }

    /** Back out of the chat; if WhatsApp is still in front, go home. Then send the next one. */
    private fun leaveWhatsApp() {
        val pkg = Prefs.waPackage(this)
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({
            if (rootInActiveWindow?.packageName?.toString() == pkg) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            handler.postDelayed({ processNext() }, 800)
        }, 700)
    }

    private fun findSendButton(root: AccessibilityNodeInfo, pkg: String): AccessibilityNodeInfo? {
        val node = root.findAccessibilityNodeInfosByViewId("$pkg:id/send").firstOrNull()
            ?: findByDescription(root, "Send")
            ?: return null
        var n: AccessibilityNodeInfo? = node
        while (n != null && !n.isClickable) n = n.parent
        return n
    }

    private fun findByDescription(node: AccessibilityNodeInfo, desc: String): AccessibilityNodeInfo? {
        if (node.contentDescription?.toString().equals(desc, ignoreCase = true)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findByDescription(child, desc)?.let { return it }
        }
        return null
    }

    /** Loose comparison: whitespace-normalised, first 40 characters. */
    private fun sameText(actual: CharSequence?, expected: String): Boolean {
        fun norm(s: String) = s.replace(Regex("\\s+"), " ").trim().take(40)
        val a = actual?.toString() ?: return false
        return a.isNotBlank() && norm(a) == norm(expected)
    }
}
