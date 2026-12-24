package com.smishguard.app.data

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

data class SmsItem(
    val id: Long,
    val address: String,
    val body: String,
    val date: Long,
    val incoming: Boolean,
    val local: Boolean = false,      // stored by this app (demo messages and sent replies)
    val simulated: Boolean = false,  // fake conversation: replies never leave the app
)

data class ModelVote(val name: String, val label: String, val confidence: Double)

data class ScanResult(
    val risk: Double,          // 0..1 average malicious probability
    val level: String,         // "safe" | "suspicious" | "danger"
    val votes: Int,
    val total: Int,
    val models: List<ModelVote>,
    val demo: Boolean,
    val raw: String,           // original JSON, used for the cache
) {
    companion object {
        fun fromJson(raw: String): ScanResult {
            val o = JSONObject(raw)
            val per = o.optJSONObject("per_model")
            val votes = mutableListOf<ModelVote>()
            if (per != null) {
                for (name in per.keys()) {
                    val arr = per.getJSONArray(name)
                    votes.add(ModelVote(name, arr.getString(0), arr.getDouble(1)))
                }
            }
            return ScanResult(
                risk = o.getDouble("risk"),
                level = o.getString("level"),
                votes = o.optInt("votes"),
                total = o.optInt("total"),
                models = votes,
                demo = o.optBoolean("demo"),
                raw = raw,
            )
        }
    }
}

data class DayCount(val label: String, val flagged: Int)

/** Totals kept by server.py for every phone that uses it. */
data class GlobalStats(
    val scanned: Int,
    val flagged: Int,
    val danger: Int,
    val days: List<DayCount>,   // last 7 days, oldest first
    val raw: String,
) {
    companion object {
        fun fromJson(raw: String): GlobalStats {
            val o = JSONObject(raw)
            val parse = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val show = SimpleDateFormat("EEE", Locale.getDefault())
            val days = ArrayList<DayCount>()
            val arr = o.optJSONArray("last7")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val d = arr.getJSONObject(i)
                    val label = runCatching { show.format(parse.parse(d.getString("date"))!!) }.getOrDefault("")
                    days.add(DayCount(label, d.optInt("flagged")))
                }
            }
            return GlobalStats(o.optInt("scanned"), o.optInt("flagged"), o.optInt("danger"), days, raw)
        }
    }
}
