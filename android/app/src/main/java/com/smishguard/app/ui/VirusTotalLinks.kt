package com.smishguard.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.util.PatternsCompat
import com.smishguard.app.data.ScanApi
import com.smishguard.app.data.Samples
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private fun linksIn(body: String) = buildSet {
    if (body.endsWith(Samples.trainingUrl)) add(Samples.trainingUrl)
    val matcher = PatternsCompat.AUTOLINK_WEB_URL.matcher(body)
    while (matcher.find()) {
        if (matcher.start() > 0 && body[matcher.start() - 1] == '@') continue
        val link = matcher.group().trimEnd('.', ',', '!', '?', ';', ':')
        when {
            link.startsWith("https://", true) || link.startsWith("http://", true) -> add(link)
            "://" !in link -> add("https://$link")
        }
    }
}

@Composable
fun VirusTotalLinks(body: String, serverUrl: String) {
    val links = remember(body) { linksIn(body) }
    if (links.isEmpty()) return
    Column(Modifier.widthIn(max = 300.dp).padding(top = 6.dp)) {
        Text("Scanning shares the full link with VirusTotal. Skip private or sign-in links.",
            color = Muted, fontSize = 12.sp)
        links.forEach { url ->
            key(serverUrl, url) { LinkCheck(serverUrl, url) }
        }
    }
}

@Composable
private fun LinkCheck(serverUrl: String, url: String) {
    // Keep the historical indicator disabled on screen. Only the scanner receives the URL.
    val scanUrl = if (url == Samples.trainingUrl) {
        url.replace("hxxps:", "https:").replace("[.]", ".")
    } else url
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var report by rememberSaveable(serverUrl, url) { mutableStateOf("") }
    val result = remember(report) { if (report.isEmpty()) null else JSONObject(report) }
    Text(url, color = Ink, fontSize = 13.sp)
    if (result != null) {
        val flagged = result.optInt("malicious") > 0 || result.optInt("suspicious") > 0
        Text(describe(result), color = if (flagged) DangerFg else Ink, fontSize = 13.sp)
    }
    OutlinedButton(enabled = !busy, onClick = {
        busy = true
        scope.launch {
            try {
                var response = ScanApi.checkLink(serverUrl, scanUrl)
                for (wait in listOf(5000L, 10000L)) {
                    if (response.optString("status") != "pending") break
                    delay(wait)
                    response = ScanApi.checkLink(serverUrl, scanUrl)
                }
                report = response.toString()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                report = JSONObject().put("status", "offline").toString()
            } finally {
                busy = false
            }
        }
    }) {
        Text(when {
            busy -> "Checking VirusTotal…"
            result == null -> "Scan with VirusTotal"
            else -> "Check VirusTotal again"
        })
    }
}

private fun describe(result: JSONObject): String = when (result.optString("status")) {
    "complete" -> "VirusTotal · ${result.getInt("malicious")} malicious · " +
        "${result.getInt("suspicious")} suspicious · ${result.getInt("harmless")} harmless · " +
        "${result.getInt("undetected")} undetected"
    "pending" -> "VirusTotal is still analyzing this link. Check again shortly."
    "limited" -> "VirusTotal request limit reached. Try again later."
    "busy" -> "Another link is being checked. Try again shortly."
    "invalid" -> "This link cannot be submitted."
    "unconfigured" -> "Set VIRUSTOTAL_API_KEY on the scan server and restart it."
    "denied" -> "VirusTotal denied access. Check the server API key."
    "offline" -> "Couldn’t reach the link scanner. Check the server in Account."
    else -> "VirusTotal report unavailable. Try again later."
}
