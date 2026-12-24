package com.smishguard.app.data

import java.io.Writer
import java.time.Instant
import java.util.Locale

// Quote every field and prevent spreadsheets from interpreting SMS text as formulas.
private fun csvField(value: Any?): String {
    val text = value?.toString().orEmpty()
    val prefix = when (text.trimStart().firstOrNull()) {
        '=', '+', '-', '@', '＝', '＋', '－', '＠' -> "'"
        else -> ""
    }
    return "\"" + prefix + text.replace("\"", "\"\"") + "\""
}

fun writeMessageCsv(
    writer: Writer,
    messages: List<SmsItem>,
    scans: Map<String, ScanResult>,
    includeContent: Boolean,
) {
    // UTF-8 signature for Excel, including non-Latin text and emoji.
    writer.write("\uFEFF")
    writer.write("timestamp_utc,direction,simulated,scan_type,level,risk_percent,flagged_votes,total_votes")
    if (includeContent) writer.write(",address,message")
    writer.write("\r\n")
    for (message in messages) {
        val scan = if (message.incoming) scans[Prefs.keyFor(message.body)] else null
        val type = when {
            !message.incoming -> "not_applicable"
            scan == null -> "unscanned"
            scan.demo -> "keyword"
            else -> "ml"
        }
        val fields = listOf(
            Instant.ofEpochMilli(message.date),
            if (message.incoming) "incoming" else "outgoing",
            message.simulated, type, scan?.level,
            scan?.let { String.format(Locale.ROOT, "%.2f", it.risk * 100) },
            scan?.votes, scan?.total,
        )
        writer.write(fields.joinToString(",", transform = ::csvField))
        if (includeContent) writer.write(",${csvField(message.address)},${csvField(message.body)}")
        writer.write("\r\n")
    }
}
