@file:OptIn(ExperimentalMaterial3Api::class)

package com.smishguard.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Mint = Color(0xFF53E4C1)
private val Amber = Color(0xFFFFC358)
private val Coral = Color(0xFFFF7979)

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp), color = Panel,
        border = BorderStroke(1.dp, BubbleBorder), modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun HomeScreen(state: UiState, onOpenThread: (String) -> Unit, onTrySample: () -> Unit, onMessages: () -> Unit) {
    val stats = remember(state.messages, state.scans) { computeUserStats(state.messages, state.scans) }

    LazyColumn(
        Modifier.fillMaxWidth().fillMaxHeight(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScanOverview(stats, state.displayName) }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent detections", color = Ink, fontWeight = FontWeight.Bold,
                    fontSize = 18.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onMessages) { Text("View inbox") }
            }
        }
        if (stats.recent.isEmpty()) {
            item {
                SectionCard("Nothing flagged yet") {
                    Text("Messages that look like scams will appear here.", color = Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onTrySample, colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                        Text("Try a sample message")
                    }
                }
            }
        } else {
            items(stats.recent) { d -> DetectionRow(d) { onOpenThread(d.address) } }
        }

        item {
            SectionCard("Flagged in the last 7 days") {
                BarChart(stats.perDay, stats.dayLabels, Blue)
                Spacer(Modifier.height(6.dp))
                Text("Counts include sample messages.", color = Muted, fontSize = 12.sp)
            }
        }

        // ---- global
        item {
            SectionCard("Community activity") {
                val g = state.global
                if (g == null) {
                    Text("Connect to the scan server to see community statistics.", color = Muted, fontSize = 14.sp)
                } else {
                    val pct = if (g.scanned == 0) 0 else g.flagged * 100 / g.scanned
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Scanned", g.scanned, Blue, BlueSoft, Modifier.weight(1f))
                        StatTile("Flagged", g.flagged, DangerFg, DangerBg, Modifier.weight(1f))
                        StatTile("Flagged %", pct, WarnFg, WarnBg, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Flagged per day, last 7 days", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    BarChart(g.days.map { it.flagged }, g.days.map { it.label }, BlueDark)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (state.globalLive) "All phones connected to your scan server." else "Last known figures (scanner offline).",
                        color = Muted, fontSize = 12.sp,
                    )
                }
            }
        }


    }
}

@Composable
fun StatTile(label: String, value: Int, fg: Color, bg: Color, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = modifier) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = fg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun BarChart(values: List<Int>, labels: List<String>, barColor: Color) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(108.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEachIndexed { i, v ->
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text("$v", fontSize = 11.sp, color = Muted)
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier.width(22.dp).height(maxOf(3f, v.toFloat() / max * 58f).dp)
                        .clip(RoundedCornerShape(4.dp)).background(if (v > 0) barColor else Line)
                )
                Spacer(Modifier.height(4.dp))
                Text(labels.getOrElse(i) { "" }, fontSize = 11.sp, color = Muted)
            }
        }
    }
}

@Composable
fun DetectionRow(d: Detection, onClick: () -> Unit) {
    val danger = d.level == "danger"
    val fg = if (danger) DangerFg else WarnFg
    val bg = if (danger) DangerBg else WarnBg
    Surface(
        onClick = onClick, shape = RoundedCornerShape(14.dp), color = Panel,
        border = BorderStroke(1.dp, BubbleBorder), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Warning, contentDescription = if (danger) "High risk" else "Suspicious",
                    tint = fg, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.address, color = Ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    d.body.replace("\n", " "), color = Muted, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                Text(
                    "${(d.risk * 100).toInt()}%", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ScanOverview(stats: UserStats, name: String) {
    val segments = listOf(
        Triple("High risk", stats.danger, Coral),
        Triple("Suspicious", stats.suspicious, Amber),
        Triple("Low risk", stats.safe, Mint),
    )
    val numberStyle = TextStyle(fontFeatureSettings = "tnum")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF142E61), Color(0xFF204DA5))))
            .padding(20.dp),
    ) {
        if (name.isNotBlank()) {
            Text("Hi, $name", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                val high by animateFloatAsState(stats.danger.toFloat(), tween(380), label = "High risk")
                val mid by animateFloatAsState(stats.suspicious.toFloat(), tween(380), label = "Suspicious")
                val low by animateFloatAsState(stats.safe.toFloat(), tween(380), label = "Low risk")
                Canvas(Modifier.size(108.dp)) {
                    val stroke = Stroke(10.dp.toPx())
                    drawCircle(Color.White.copy(alpha = 0.12f), style = stroke)
                    var angle = -90f
                    val total = (high + mid + low).coerceAtLeast(1f)
                    listOf(high, mid, low).forEachIndexed { index, count ->
                        val sweep = 360f * count / total
                        val gap = if (sweep < 360f) minOf(4f, sweep / 4) else 0f
                        drawArc(segments[index].third, angle, sweep - gap, false, style = stroke)
                        angle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${stats.scanned}", color = Color.White, fontSize = 28.sp,
                        fontWeight = FontWeight.Bold, style = numberStyle)
                    Text("Scanned", color = Color(0xFFDCE8FF), fontSize = 12.sp)
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                segments.forEach { (label, count, color) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(color, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(label, Modifier.weight(1f), color = Color.White, fontSize = 14.sp)
                        Text("$count", style = numberStyle, color = Color.White,
                            fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.2f)))
        Spacer(Modifier.height(12.dp))
        val summary = when (stats.flagged) {
            0 -> if (stats.scanned == 0) "No scans yet" else "No messages flagged"
            1 -> "1 message flagged for review"
            else -> "${stats.flagged} messages flagged for review"
        }
        Text(summary, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
