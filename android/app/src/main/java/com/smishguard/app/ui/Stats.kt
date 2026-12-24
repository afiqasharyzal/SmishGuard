package com.smishguard.app.ui

import com.smishguard.app.data.Prefs
import com.smishguard.app.data.ScanResult
import com.smishguard.app.data.SmsItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class Detection(val address: String, val body: String, val level: String, val risk: Double, val date: Long)

/** "My history": everything computed from the messages on this phone and their scan results. */
data class UserStats(
    val scanned: Int,
    val danger: Int,
    val suspicious: Int,
    val safe: Int,
    val perDay: List<Int>,        // flagged per day, last 7 days, oldest first
    val dayLabels: List<String>,
    val recent: List<Detection>,
) {
    val flagged: Int get() = danger + suspicious
}

fun computeUserStats(messages: List<SmsItem>, scans: Map<String, ScanResult>): UserStats {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val starts = (6 downTo 0).map { k ->
        (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -k) }.timeInMillis
    }
    val labelFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val labels = starts.map { labelFormat.format(it) }
    val perDay = IntArray(7)

    var danger = 0
    var suspicious = 0
    var safe = 0
    val detections = ArrayList<Detection>()

    for (m in messages) {
        if (!m.incoming) continue
        val scan = scans[Prefs.keyFor(m.body)] ?: continue
        when (scan.level) {
            "danger" -> danger++
            "suspicious" -> suspicious++
            "safe" -> safe++
            else -> continue
        }
        if (scan.level == "danger" || scan.level == "suspicious") {
            detections.add(Detection(m.address, m.body, scan.level, scan.risk, m.date))
            val bucket = starts.indexOfLast { m.date >= it }
            if (bucket >= 0) perDay[bucket]++
        }
    }
    return UserStats(
        scanned = danger + suspicious + safe,
        danger = danger,
        suspicious = suspicious,
        safe = safe,
        perDay = perDay.toList(),
        dayLabels = labels,
        recent = detections.sortedByDescending { it.date }.take(6),
    )
}
