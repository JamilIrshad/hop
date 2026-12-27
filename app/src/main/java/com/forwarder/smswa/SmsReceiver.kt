package com.forwarder.smswa

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sim = Sim.label(context, intent)
        // A long SMS arrives as several parts: join them per sender.
        parts.groupBy { it.originatingAddress ?: context.getString(R.string.unknown_sender) }
            .forEach { (from, pieces) ->
                val body = pieces.joinToString("") { it.messageBody ?: "" }
                Forwarder.forward(context, Kind.SMS, from, body, sim)
            }
    }
}

/** Which SIM a text arrived on, for dual-SIM phones. */
object Sim {
    private const val EXTRA_SUBSCRIPTION_INDEX = "android.telephony.extra.SUBSCRIPTION_INDEX"

    fun label(c: Context, intent: Intent): String? {
        if (!Prefs.simLabel(c)) return null
        return try {
            val tm = c.getSystemService(TelephonyManager::class.java) ?: return null
            @Suppress("DEPRECATION")
            val slots = if (Build.VERSION.SDK_INT >= 30) tm.activeModemCount else tm.phoneCount
            if (slots < 2) return null
            val subId = intent.getIntExtra(EXTRA_SUBSCRIPTION_INDEX, intent.getIntExtra("subscription", -1))
            if (subId < 0) return null

            var carrier: String? = null
            var slot = if (Build.VERSION.SDK_INT >= 29) SubscriptionManager.getSlotIndex(subId) else -1
            val canRead = c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED
            if (canRead) {
                val sm = c.getSystemService(SubscriptionManager::class.java)
                // With only one SIM in use there is nothing to tell apart.
                if (sm.activeSubscriptionInfoCount < 2) return null
                val info = sm.getActiveSubscriptionInfo(subId)
                carrier = info?.displayName?.toString()?.takeIf { it.isNotBlank() }
                if (slot < 0) slot = info?.simSlotIndex ?: -1
            }
            when {
                slot < 0 -> carrier
                carrier != null -> c.getString(R.string.sim_label_named, slot + 1, carrier)
                else -> c.getString(R.string.sim_label, slot + 1)
            }
        } catch (e: Exception) {
            null
        }
    }
}

object Forwarder {

    /**
     * Forwards one message to every recipient: checks the filter, lays out the text, records
     * it in [History] and queues it. Returns the id of the first queued item, or null if
     * nothing was queued.
     */
    fun forward(c: Context, kind: Kind, from: String, body: String, sim: String? = null): Int? {
        val recipients = Prefs.recipients(c)
        if (recipients.isEmpty()) return null
        if (kind != Kind.TEST && !Prefs.isEnabled(c)) return null

        if (kind == Kind.SMS || kind == Kind.APP) {
            val ok = Rules.allows(
                Prefs.filterMode(c), Prefs.filterSenders(c), Prefs.filterKeywords(c),
                from, body, isApp = kind == Kind.APP,
            )
            if (!ok) {
                History.add(
                    c, HistoryEntry(MessageQueue.nextId(c), from, body, now(), Status.SKIPPED, kind = kind)
                )
                return null
            }
        }

        val text = compose(c, kind, from, body, sim)
        var first: Int? = null
        recipients.forEach { to ->
            val msg = MessageQueue.add(c, text, to)
            if (first == null) first = msg.id
            History.add(c, HistoryEntry(msg.id, from, body, now(), Status.QUEUED, to, text, kind))
        }
        dispatch(c)
        return first
    }

    fun compose(c: Context, kind: Kind, from: String, body: String, sim: String?): String {
        val code = if (Prefs.codeLine(c) && (kind == Kind.SMS || kind == Kind.APP)) Rules.findCode(body) else null
        val header = when (kind) {
            Kind.SMS -> if (sim != null) c.getString(R.string.msg_header_sms_sim, from, sim)
                else c.getString(R.string.msg_header_sms, from)
            Kind.APP -> c.getString(R.string.msg_header_app, from)
            Kind.CALL -> if (sim != null) c.getString(R.string.msg_missed_call_sim, from, sim)
                else c.getString(R.string.msg_missed_call, from)
            Kind.ALERT -> c.getString(R.string.msg_header_alert)
            Kind.TEST -> c.getString(R.string.msg_header_test)
        }
        return Rules.compose(header, if (kind == Kind.CALL) "" else body, code)
    }

    /** Auto-send through the accessibility service if it is on, else post one-tap notifications. */
    fun dispatch(c: Context) {
        val svc = ForwarderAccessibilityService.instance
        if (svc != null) {
            svc.kick()
        } else {
            MessageQueue.all(c).forEach {
                History.update(c, it.id, Status.NEEDS_TAP)
                Notifier.showFallback(c, it)
            }
            if (!Setup.autoSendEnabled(c)) Notifier.showAutoSendOff(c)
        }
    }

    private fun now() = System.currentTimeMillis()
}
