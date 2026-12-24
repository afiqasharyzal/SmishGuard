package com.smishguard.app.data

import android.content.Context
import com.smishguard.app.BuildConfig

/** Server address and a cache of scan results (so each message is scanned once). */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("smishguard", Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = sp.getBoolean("dark_mode", false)
        set(value) = sp.edit().putBoolean("dark_mode", value).apply()

    fun contactLabel(address: String): String? = sp.getString("contact_$address", null)

    fun labelContact(address: String, label: String) {
        sp.edit().putString("contact_$address", label).apply()
    }

    var serverUrl: String
        get() = sp.getString("server_url", DEFAULT_URL) ?: DEFAULT_URL
        set(value) = sp.edit().putString("server_url", value.trim()).apply()

    var displayName: String
        get() = sp.getString("display_name", "") ?: ""
        set(value) = sp.edit().putString("display_name", value.trim()).apply()

    /** Also alert for "suspicious" messages, not only "likely smishing". */
    var alertSuspicious: Boolean
        get() = sp.getBoolean("alert_suspicious", true)
        set(value) = sp.edit().putBoolean("alert_suspicious", value).apply()

    fun cachedGlobal(): GlobalStats? =
        sp.getString("global_stats", null)?.let { runCatching { GlobalStats.fromJson(it) }.getOrNull() }

    fun saveGlobal(stats: GlobalStats) {
        sp.edit().putString("global_stats", stats.raw).apply()
    }

    fun cachedScan(body: String): ScanResult? =
        sp.getString(keyFor(body), null)?.let { runCatching { ScanResult.fromJson(it) }.getOrNull() }

    fun saveScan(body: String, result: ScanResult) {
        if (result.models.none { it.name == "Decision Tree" }) {
            sp.edit().putString(keyFor(body), result.raw).apply()
        }
    }

    companion object {
        val DEFAULT_URL = if (BuildConfig.DEBUG) "http://10.0.2.2:5000" else ""
        fun keyFor(body: String) = "scan_v2_" + body.hashCode()
    }
}
