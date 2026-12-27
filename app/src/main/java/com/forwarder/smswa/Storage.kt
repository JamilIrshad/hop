package com.forwarder.smswa

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Which incoming texts get forwarded. */
enum class FilterMode { ALL, CODES, ONLY, EXCEPT }

/** User settings. */
object Prefs {
    const val PKG_WHATSAPP = "com.whatsapp"
    const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val MAX_RECIPIENTS = 3

    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private fun list(c: Context, key: String): List<String> =
        (sp(c).getString(key, "") ?: "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    private fun putList(c: Context, key: String, v: List<String>) =
        sp(c).edit().putString(key, v.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")).apply()

    /** Every chat texts go to, in international format, digits only. The first is the main one. */
    fun recipients(c: Context): List<String> {
        val all = list(c, "recipients")
        if (all.isNotEmpty()) return all
        // Versions up to 2.2 stored a single number.
        return listOfNotNull(sp(c).getString("recipient", null)?.takeIf { it.isNotBlank() })
    }

    fun setRecipients(c: Context, v: List<String>) {
        val clean = v.map { n -> n.filter { it.isDigit() } }.filter { it.isNotEmpty() }
            .distinct().take(MAX_RECIPIENTS)
        sp(c).edit()
            .putString("recipients", clean.joinToString("\n"))
            .putString("recipient", clean.firstOrNull() ?: "")
            .apply()
    }

    /** The main recipient. */
    fun recipient(c: Context): String = recipients(c).firstOrNull() ?: ""

    /** Replaces the main recipient and keeps any others. */
    fun setRecipient(c: Context, v: String) =
        setRecipients(c, listOf(v) + recipients(c).drop(1))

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

    // ---- What to forward ----

    fun filterMode(c: Context): FilterMode =
        runCatching { FilterMode.valueOf(sp(c).getString("filter_mode", null) ?: "ALL") }
            .getOrDefault(FilterMode.ALL)
    fun setFilterMode(c: Context, v: FilterMode) = sp(c).edit().putString("filter_mode", v.name).apply()

    /** Sender names or numbers for [FilterMode.ONLY] and [FilterMode.EXCEPT]. */
    fun filterSenders(c: Context): List<String> = list(c, "filter_senders")
    fun setFilterSenders(c: Context, v: List<String>) = putList(c, "filter_senders", v)

    /** If not empty, a text must contain one of these words to be forwarded. */
    fun filterKeywords(c: Context): List<String> = list(c, "filter_keywords")
    fun setFilterKeywords(c: Context, v: List<String>) = putList(c, "filter_keywords", v)

    // ---- Message format ----

    /** Put a one-time code on its own first line. */
    fun codeLine(c: Context): Boolean = sp(c).getBoolean("code_line", true)
    fun setCodeLine(c: Context, v: Boolean) = sp(c).edit().putBoolean("code_line", v).apply()

    /** Say which SIM a text came in on, on dual-SIM phones. */
    fun simLabel(c: Context): Boolean = sp(c).getBoolean("sim_label", true)
    fun setSimLabel(c: Context, v: Boolean) = sp(c).edit().putBoolean("sim_label", v).apply()

    // ---- Other things to forward ----

    /** Apps whose notifications are forwarded too. */
    fun notifApps(c: Context): Set<String> = list(c, "notif_apps").toSet()
    fun setNotifApps(c: Context, v: Set<String>) = putList(c, "notif_apps", v.sorted())

    fun missedCalls(c: Context): Boolean = sp(c).getBoolean("missed_calls", false)
    fun setMissedCalls(c: Context, v: Boolean) = sp(c).edit().putBoolean("missed_calls", v).apply()

    fun batteryAlert(c: Context): Boolean = sp(c).getBoolean("battery_alert", true)
    fun setBatteryAlert(c: Context, v: Boolean) = sp(c).edit().putBoolean("battery_alert", v).apply()

    fun lastBatteryAlert(c: Context): Long = sp(c).getLong("battery_alert_at", 0)
    fun setLastBatteryAlert(c: Context, v: Long) = sp(c).edit().putLong("battery_alert_at", v).apply()

    fun checkIn(c: Context): Boolean = sp(c).getBoolean("check_in", false)
    fun setCheckIn(c: Context, v: Boolean) = sp(c).edit().putBoolean("check_in", v).apply()

    /** The user confirmed they changed their phone maker's background setting. */
    fun makerSettingDone(c: Context): Boolean = sp(c).getBoolean("maker_setting_done", false)
    fun setMakerSettingDone(c: Context, v: Boolean) =
        sp(c).edit().putBoolean("maker_setting_done", v).apply()
}

data class PendingMessage(val id: Int, val text: String, val to: String)

/**
 * Persistent FIFO of messages waiting to be sent to WhatsApp, one item per recipient. It
 * survives the process being killed, so nothing is lost while the phone stays locked.
 */
object MessageQueue {
    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("queue", Context.MODE_PRIVATE)

    /** A fresh id, shared by queue items and history entries. */
    @Synchronized
    fun nextId(c: Context): Int {
        val prefs = sp(c)
        val id = prefs.getInt("next_id", 1)
        prefs.edit().putInt("next_id", if (id >= 1_000_000) 1 else id + 1).apply()
        return id
    }

    @Synchronized
    fun add(c: Context, text: String, to: String): PendingMessage {
        val msg = PendingMessage(nextId(c), text, to)
        val prefs = sp(c)
        val arr = load(prefs)
        arr.put(JSONObject().put("id", msg.id).put("text", text).put("to", to))
        prefs.edit().putString("items", arr.toString()).apply()
        return msg
    }

    @Synchronized
    fun all(c: Context): List<PendingMessage> {
        val arr = load(sp(c))
        val fallbackTo = Prefs.recipient(c)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            PendingMessage(o.getInt("id"), o.getString("text"), o.optString("to").ifEmpty { fallbackTo })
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

enum class Status { QUEUED, WAITING_UNLOCK, SENT, NEEDS_TAP, OPENED, SKIPPED }

/** Where a forwarded message came from. */
enum class Kind { SMS, APP, CALL, ALERT, TEST }

data class HistoryEntry(
    val id: Int,
    val from: String,
    val body: String,
    val time: Long,
    val status: Status,
    /** The recipient's digits; empty for skipped texts. */
    val to: String = "",
    /** The exact text sent to WhatsApp, for "Send now". */
    val text: String = "",
    val kind: Kind = Kind.SMS,
)

/** The last [MAX] forwarded messages and what happened to each, newest first. */
object History {
    const val PREFS = "history"
    private const val MAX = 50

    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun add(c: Context, e: HistoryEntry) {
        val list = all(c).filter { it.id != e.id }.toMutableList()
        list.add(0, e)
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
                    id = o.getInt("id"),
                    from = o.getString("from"),
                    body = o.getString("body"),
                    time = o.getLong("time"),
                    status = Status.valueOf(o.getString("status")),
                    to = o.optString("to"),
                    text = o.optString("text"),
                    kind = runCatching { Kind.valueOf(o.optString("kind", "SMS")) }.getOrDefault(Kind.SMS),
                )
            } catch (e: Exception) { null }
        }
    }

    /** Entries forwarded (sent) since [since], for the daily check-in. */
    fun sentSince(c: Context, since: Long): Int =
        all(c).count { it.time >= since && it.status == Status.SENT && it.kind != Kind.ALERT }

    @Synchronized
    fun clear(c: Context) = sp(c).edit().putString("items", "[]").apply()

    private fun save(c: Context, list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("from", it.from).put("body", it.body)
                    .put("time", it.time).put("status", it.status.name)
                    .put("to", it.to).put("text", it.text).put("kind", it.kind.name)
            )
        }
        sp(c).edit().putString("items", arr.toString()).apply()
    }
}
