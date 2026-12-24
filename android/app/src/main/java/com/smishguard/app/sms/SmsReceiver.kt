package com.smishguard.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.smishguard.app.data.Prefs
import com.smishguard.app.data.ScanApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Scans each incoming SMS the moment it arrives and warns if it looks malicious. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts.isNullOrEmpty()) return

        val sender = parts[0].displayOriginatingAddress ?: "Unknown"
        val body = parts.joinToString("") { it.displayMessageBody ?: "" }
        if (body.isBlank()) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = Prefs(context)
                if (prefs.serverUrl.isBlank()) return@launch
                val result = withTimeout(8_000) { ScanApi.scan(prefs.serverUrl, body) }
                prefs.saveScan(body, result)
                if (result.level == "danger" || (result.level == "suspicious" && prefs.alertSuspicious)) {
                    Notifier.warn(context, sender, result)
                }
            } catch (_: Exception) {
                // Server offline or too slow: the app will scan this message when opened.
            } finally {
                pending.finish()
            }
        }
    }
}
