package com.forwarder.smswa

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!Prefs.isEnabled(context) || Prefs.recipient(context).isBlank()) return

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        // A long SMS arrives as several parts: join them per sender.
        parts.groupBy { it.originatingAddress ?: "Unknown" }.forEach { (from, pieces) ->
            val body = pieces.joinToString("") { it.messageBody ?: "" }
            MessageQueue.add(context, from, body)
        }
        Forwarder.dispatch(context)
    }
}

object Forwarder {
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
        }
    }
}
