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
