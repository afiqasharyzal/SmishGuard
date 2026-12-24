package com.smishguard.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.LocalDate

import androidx.compose.foundation.background
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AccountScreen(state: UiState, vm: MainViewModel, onRequestPermission: () -> Unit, onClear: () -> Unit) {
    var name by rememberSaveable(state.displayName) { mutableStateOf(state.displayName) }
    var url by remember(state.serverUrl) { mutableStateOf(state.serverUrl) }
    var editingName by rememberSaveable { mutableStateOf(false) }
    val stats = remember(state.messages, state.scans) { computeUserStats(state.messages, state.scans) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard("Profile") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(BlueSoft, CircleShape), contentAlignment = Alignment.Center) {
                    if (state.displayName.isBlank()) {
                        Icon(Icons.Filled.Person, null, tint = Blue)
                    } else {
                        Text(state.displayName.take(1).uppercase(), color = Blue, fontSize = 20.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.displayName.ifBlank { "Add your name" }, color = Ink,
                        fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("Saved on this phone", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClick = {
                    name = state.displayName
                    editingName = !editingName
                }) { Text(if (editingName) "Cancel" else "Edit") }
            }
            if (editingName) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Display name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { vm.setDisplayName(name); editingName = false }) { Text("Save name") }
            }
        }

        SectionCard("Preferences") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Dark mode", color = Ink, modifier = Modifier.weight(1f))
                Switch(checked = state.darkMode, onCheckedChange = vm::setDarkMode)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Line)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Suspicious message alerts", color = Ink)
                    Text("High-risk alerts stay on.", color = Muted, fontSize = 12.sp)
                }
                Switch(checked = state.alertSuspicious, onCheckedChange = vm::setAlertSuspicious)
            }
        }

        SectionCard("My protection") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Scanned", stats.scanned, Blue, BlueSoft, Modifier.weight(1f))
                StatTile("Flagged", stats.flagged, DangerFg, DangerBg, Modifier.weight(1f))
                StatTile("Low risk", stats.safe, LowRiskFg, LowRiskBg, Modifier.weight(1f))
            }
        }

        ExportCard(state, vm)

        SectionCard("Permissions") {
            PermRow("Read SMS", state.hasPermission)
            PermRow("Send SMS (replies)", state.canSend)
            PermRow("Notifications", state.canNotify)
            if (!(state.hasPermission && state.canSend && state.canNotify)) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = onRequestPermission, colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                    Text("Allow missing permissions")
                }
            }
        }

        SectionCard("Scan server") {
            Text(
                "Enter the address shown by server.py on the same Wi-Fi. Saving sends incoming SMS text, including recent messages, to that server. HTTP sends text unencrypted.",
                color = Muted, fontSize = 13.sp,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Server URL") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { vm.saveServerUrl(url) }, colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                    Text("Save and rescan")
                }
                OutlinedButton(onClick = { vm.testServer(url) }) { Text("Test connection", color = Blue) }
            }
            if (state.testResult.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(state.testResult, color = Ink, fontSize = 14.sp)
            }
        }

        OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
            Text("Clear demo messages", color = DangerFg)
        }
        Text(
            "SmishGuard 1.0", color = Muted, fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun ExportCard(state: UiState, vm: MainViewModel) {
    var includeContent by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        vm.exportCsv(uri, includeContent)
        includeContent = false
    }
    SectionCard("Export my data") {
        val count = state.messages.size
        Text(
            if (count == 0) "No messages available to export."
            else "$count messages, including any demo conversations. Includes timestamps, direction, risk scores and model votes.",
            color = Muted, fontSize = 13.sp,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Include phone numbers and message text", Modifier.weight(1f), color = Ink, fontSize = 14.sp)
            Switch(checked = includeContent, enabled = !state.exporting && count > 0,
                onCheckedChange = { includeContent = it })
        }
        Button(
            enabled = count > 0 && !state.exporting,
            onClick = {
                vm.prepareExport()
                picker.launch("SmishGuard-${LocalDate.now()}.csv")
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (state.exporting) "Exporting…" else "Export CSV") }
        if (state.exportStatus.isNotEmpty()) {
            Text(state.exportStatus, color = Ink, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PermRow(label: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(if (ok) "✓ Allowed" else "Not allowed", color = if (ok) Blue else WarnFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
