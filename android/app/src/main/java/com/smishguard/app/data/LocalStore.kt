package com.smishguard.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** Demo messages and replies sent from this app (the desktop app's messages.json). */
class LocalStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("smishguard_local", Context.MODE_PRIVATE)

    fun all(): List<SmsItem> {
        val raw = sp.getString("messages", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SmsItem(
                    id = o.getLong("id"),
                    address = o.getString("address"),
                    body = o.getString("body"),
                    date = o.getLong("date"),
                    incoming = o.getBoolean("incoming"),
                    local = true,
                    simulated = o.getBoolean("simulated"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun add(item: SmsItem) = save(all() + item)

    fun clear() {
        sp.edit().remove("messages").apply()
    }

    private fun save(items: List<SmsItem>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id).put("address", it.address).put("body", it.body)
                    .put("date", it.date).put("incoming", it.incoming).put("simulated", it.simulated)
            )
        }
        sp.edit().putString("messages", arr.toString()).apply()
    }

    companion object {
        /** Negative ids never clash with real SMS ids from the system provider. */
        fun newId(): Long = -Random.nextLong(1, Long.MAX_VALUE)
    }
}
