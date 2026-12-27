package com.forwarder.smswa

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/** Invisible activity opened by the fallback notification. */
class TapToSendActivity : Activity() {
    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_TEXT = "text"
        const val EXTRA_TO = "to"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(EXTRA_ID, -1)
        val text = intent.getStringExtra(EXTRA_TEXT)
        val to = intent.getStringExtra(EXTRA_TO)?.takeIf { it.isNotBlank() } ?: Prefs.recipient(this)
        if (id != -1 && text != null && to.isNotBlank()) {
            // Remove it from the auto queue so it is not sent twice.
            MessageQueue.remove(this, id)
            Notifier.cancel(this, id)
            History.update(this, id, Status.OPENED)
            val msg = PendingMessage(id, text, to)
            val svc = ForwarderAccessibilityService.instance
            if (svc != null) {
                svc.sendFromNotification(msg) // opens WhatsApp and taps Send for you
            } else {
                try {
                    startActivity(WhatsApp.chatIntent(this, text, to)) // you tap Send
                } catch (e: Exception) {
                    Toast.makeText(this, R.string.toast_no_whatsapp, Toast.LENGTH_LONG).show()
                }
            }
        }
        finish()
    }
}
