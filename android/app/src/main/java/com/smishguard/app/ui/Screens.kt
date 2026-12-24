@file:OptIn(ExperimentalMaterial3Api::class)

package com.smishguard.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smishguard.app.data.Prefs
import com.smishguard.app.data.Samples
import com.smishguard.app.data.ScanResult
import com.smishguard.app.data.SmsItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- receive dialog

@Composable
fun ReceiveDialog(onDismiss: () -> Unit, onReceive: (String, String) -> Unit) {
    var sender by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Simulate an incoming SMS", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = sender, onValueChange = { sender = it }, label = { Text("From") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = body, onValueChange = { body = it }, label = { Text("Message") },
                    minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onReceive(sender, body) }, enabled = sender.isNotBlank() && body.isNotBlank()) {
                Text("Receive", color = Blue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } },
    )
}

// ---------------------------------------------------------------- inbox

@Composable
fun InboxScreen(state: UiState, onRequestPermission: () -> Unit, onOpen: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf("All") }
    val groups = remember(state.messages, state.scans) {
        state.messages.groupBy { it.address }.map { (address, list) ->
            val levels = list.filter { it.incoming }.mapNotNull { state.scans[Prefs.keyFor(it.body)]?.level }
            val worst = when {
                "danger" in levels -> "High risk"
                "suspicious" in levels -> "Suspicious"
                else -> ""
            }
            Triple(address, list.last(), worst)
        }.sortedByDescending { it.second.date }
    }
    val visible = if (filter == "All") groups else groups.filter { it.third == filter }
    Column(Modifier.fillMaxSize()) {
        if (!state.hasPermission) {
            Row(
                Modifier.fillMaxWidth().background(BlueSoft).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allow SMS access to scan your real messages.", color = Blue, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onRequestPermission) { Text("Allow", color = Blue, fontWeight = FontWeight.Bold) }
            }
        }
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No messages yet.\nTry Samples or + Receive message,\nor allow SMS access to scan your real inbox.",
                    color = Muted, textAlign = TextAlign.Center,
                )
            }
            return@Column
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "High risk", "Suspicious").forEach { option ->
                FilterChip(
                    selected = filter == option, onClick = { filter = option },
                    label = { Text(option) }, shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Blue, selectedLabelColor = OnBlue, labelColor = Ink,
                    ),
                )
            }
        }
        if (visible.isEmpty()) {
            Text("No conversations in this category.", Modifier.padding(24.dp), color = Muted)
        }
        LazyColumn(Modifier.fillMaxSize().background(Panel), contentPadding = PaddingValues(bottom = 96.dp)) {
            items(visible, key = { it.first }) { (address, last, worst) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(address) }.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val (bg, fg) = when (worst) {
                        "High risk" -> DangerBg to DangerFg
                        "Suspicious" -> WarnBg to WarnFg
                        else -> BlueSoft to Blue
                    }
                    Box(Modifier.size(48.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
                        val initials = address.takeLast(2).takeIf { it.all(Char::isDigit) } ?: address.take(1).uppercase()
                        Text(initials, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(address, Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                                color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(last.date)),
                                color = Muted, fontSize = 12.sp)
                        }
                        Text(last.body.replace("\n", " "), color = Muted, fontSize = 14.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (worst.isNotEmpty()) {
                            Text(worst, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                HorizontalDivider(color = Line, modifier = Modifier.padding(start = 72.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- thread

@Composable
fun ThreadScreen(address: String, state: UiState, onSend: (String) -> Unit) {
    val messages = remember(state.messages, address) { state.messages.filter { it.address == address } }
    val real = messages.any { !it.simulated }
    val flagged = messages.count { m ->
        val level = if (m.incoming) state.scans[Prefs.keyFor(m.body)]?.level else null
        level == "danger" || level == "suspicious"
    }
    val listState = rememberLazyListState()
    var draft by remember(address) { mutableStateOf("") }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize()) {
        Surface(color = Panel) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    "${messages.size} messages" + if (flagged > 0) ", $flagged flagged" else "",
                    color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (real) "Replies are sent as real SMS" else "Demo conversation: replies stay in the app",
                    color = Muted, fontSize = 12.sp,
                )
            }
        }
        HorizontalDivider(color = Line)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(messages, key = { it.id }) { m ->
                Bubble(m, state.scans[Prefs.keyFor(m.body)], state.scanning, state.serverUrl)
            }
        }
        HorizontalDivider(color = Line)
        Surface(color = Panel) {
            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it }, placeholder = { Text("Reply…") },
                    maxLines = 4, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSend(draft); draft = "" },
                    enabled = draft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue),
                ) { Text("Send") }
            }
        }
    }
}

@Composable
fun Bubble(m: SmsItem, scan: ScanResult?, scanning: Boolean, serverUrl: String) {
    var open by remember { mutableStateOf(false) }
    val out = !m.incoming
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (out) Alignment.End else Alignment.Start) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, if (out) 4.dp else 20.dp, if (out) 20.dp else 4.dp),
            color = if (out) Blue else Panel,
            border = if (out) null else BorderStroke(1.dp, BubbleBorder),
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(m.body, color = if (out) OnBlue else Ink, fontSize = 16.sp)
                Text(
                    SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date(m.date)),
                    color = if (out) OnBlue.copy(alpha = 0.8f) else Muted, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                )
            }
        }
        if (!out) {
            Spacer(Modifier.height(4.dp))
            ScanChip(scan, scanning) { open = !open }
            if (open && scan != null) ScanDetails(scan)
            VirusTotalLinks(m.body, serverUrl)
        }
    }
}

@Composable
fun ScanChip(scan: ScanResult?, scanning: Boolean, onClick: () -> Unit) {
    val risk = scan?.let { "${(it.risk * 100).toInt()}% risk" } ?: ""
    val (text, bg, fg) = when (scan?.level) {
        "danger" -> Triple("Likely smishing · $risk", DangerBg, DangerFg)
        "suspicious" -> Triple("Suspicious · $risk", WarnBg, WarnFg)
        "safe" -> Triple("Low text risk · $risk", LowRiskBg, LowRiskFg)
        else -> Triple(if (scanning) "Scanning…" else "Not scanned yet", BlueSoft, Muted)
    }
    Surface(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp), color = bg, enabled = scan != null) {
        Text(
            if (scan != null) "$text  ·  Details" else text,
            color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        )
    }
}

@Composable
fun ScanDetails(scan: ScanResult) {
    Surface(
        shape = RoundedCornerShape(12.dp), color = Panel,
        border = BorderStroke(1.dp, BubbleBorder),
        modifier = Modifier.padding(top = 6.dp).widthIn(max = 300.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "${scan.votes} of ${scan.total} models flagged this message",
                color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            )
            Spacer(Modifier.height(6.dp))
            scan.models.forEach { v ->
                Text("${v.name}: ${v.label} (${"%.1f".format(v.confidence)}%)", color = Muted, fontSize = 13.sp)
            }
            if (scan.demo) {
                Spacer(Modifier.height(6.dp))
                Text("Demo mode: keyword rules, not the trained models.", color = WarnFg, fontSize = 12.sp)
            }
        }
    }
}
