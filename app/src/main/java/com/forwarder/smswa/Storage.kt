package com.forwarder.smswa

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** User settings. */
object Prefs {
    const val PKG_WHATSAPP = "com.whatsapp"
    const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Recipient in international format, digits only, e.g. 923001234567. */
    fun recipient(c: Context): String = sp(c).getString("recipient", "") ?: ""
    fun setRecipient(c: Context, v: String) =
        sp(c).edit().putString("recipient", v.filter { it.isDigit() }).apply()

    fun isEnabled(c: Context): Boolean = sp(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("enabled", v).apply()

    /** Screenshot demo mode; only honoured in debug builds (see Setup.read). */
    fun isDemo(c: Context): Boolean = sp(c).getBoolean("demo", false)

    fun isOnboarded(c: Context): Boolean = sp(c).getBoolean("onboarded", false)
    fun setOnboarded(c: Context, v: Boolean) = sp(c).edit().putBoolean("onboarded", v).apply()

    /** Set when the last attempt to open WhatsApp was blocked by the system (e.g. MIUI). */
    fun isLaunchBlocked(c: Context): Boolean = sp(c).getBoolean("launch_blocked", false)
    fun setLaunchBlocked(c: Context, v: Boolean) {
        if (isLaunchBlocked(c) != v) sp(c).edit().putBoolean("launch_blocked", v).apply()
    }

    fun waPackage(c: Context): String = sp(c).getString("wa_pkg", PKG_WHATSAPP) ?: PKG_WHATSAPP
    fun setWaPackage(c: Context, v: String) = sp(c).edit().putString("wa_pkg", v).apply()
}

data class PendingMessage(val id: Int, val text: String)

/**
 * Persistent FIFO of SMS waiting to be sent to WhatsApp. It survives the process
 * being killed, so nothing is lost while the phone stays locked.
 */
object MessageQueue {
    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("queue", Context.MODE_PRIVATE)

    /** Queues an incoming SMS and records it in [History]. */
    fun add(c: Context, from: String, body: String): PendingMessage {
        val msg = add(c, "SMS from $from:\n$body")
        History.add(c, msg.id, from, body)
        return msg
    }

    @Synchronized
    fun add(c: Context, text: String): PendingMessage {
        val prefs = sp(c)
        val id = prefs.getInt("next_id", 1)
        val msg = PendingMessage(id, text)
        val arr = load(prefs)
        arr.put(JSONObject().put("id", id).put("text", text))
        prefs.edit().putInt("next_id", if (id >= 1_000_000) 1 else id + 1)
            .putString("items", arr.toString()).apply()
        return msg
    }

    @Synchronized
    fun all(c: Context): List<PendingMessage> {
        val arr = load(sp(c))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            PendingMessage(o.getInt("id"), o.getString("text"))
        }
    }

    @Synchronized
    fun peek(c: Context): PendingMessage? = all(c).firstOrNull()

    @Synchronized
    fun remove(c: Context, id: Int) {
        val prefs = sp(c)
        val arr = load(prefs)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getInt("id") != id) out.put(o)
        }
        prefs.edit().putString("items", out.toString()).apply()
    }

    private fun load(prefs: SharedPreferences): JSONArray =
        try { JSONArray(prefs.getString("items", "[]")) } catch (e: Exception) { JSONArray() }
}

enum class Status { QUEUED, WAITING_UNLOCK, SENT, NEEDS_TAP, OPENED }

data class HistoryEntry(
    val id: Int,
    val from: String,
    val body: String,
    val time: Long,
    val status: Status,
)

/** The last [MAX] forwarded messages and what happened to each, newest first. */
object History {
    const val PREFS = "history"
    private const val MAX = 50

    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun add(c: Context, id: Int, from: String, body: String) {
        val list = all(c).filter { it.id != id }.toMutableList()
        list.add(0, HistoryEntry(id, from, body, System.currentTimeMillis(), Status.QUEUED))
        save(c, list.take(MAX))
    }

    @Synchronized
    fun update(c: Context, id: Int, status: Status) {
        val list = all(c)
        if (list.none { it.id == id && it.status != status }) return
        save(c, list.map { if (it.id == id) it.copy(status = status) else it })
    }

    @Synchronized
    fun all(c: Context): List<HistoryEntry> {
        val arr = try { JSONArray(sp(c).getString("items", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull {
            val o = arr.getJSONObject(it)
            try {
                HistoryEntry(
                    o.getInt("id"), o.getString("from"), o.getString("body"),
                    o.getLong("time"), Status.valueOf(o.getString("status")),
                )
            } catch (e: Exception) { null }
        }
    }

    @Synchronized
    fun clear(c: Context) = sp(c).edit().putString("items", "[]").apply()

    private fun save(c: Context, list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("from", it.from).put("body", it.body)
                    .put("time", it.time).put("status", it.status.name)
            )
        }
        sp(c).edit().putString("items", arr.toString()).apply()
    }
}
