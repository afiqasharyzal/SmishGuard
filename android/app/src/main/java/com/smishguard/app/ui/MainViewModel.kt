package com.smishguard.app.ui

import android.Manifest
import android.app.Application
import android.net.Uri
import com.smishguard.app.data.writeMessageCsv
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smishguard.app.data.GlobalStats
import com.smishguard.app.data.LocalStore
import com.smishguard.app.data.Prefs
import com.smishguard.app.data.ScanApi
import com.smishguard.app.data.ScanResult
import com.smishguard.app.data.SmsItem
import com.smishguard.app.data.SmsRepository
import com.smishguard.app.sms.Notifier
import com.smishguard.app.sms.SmsSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val darkMode: Boolean = false,
    val connected: Boolean? = null,
    val exporting: Boolean = false,
    val exportStatus: String = "",
    val hasPermission: Boolean = false,                // READ_SMS
    val canSend: Boolean = false,                      // SEND_SMS
    val canNotify: Boolean = false,                    // POST_NOTIFICATIONS
    val messages: List<SmsItem> = emptyList(),
    val scans: Map<String, ScanResult> = emptyMap(),   // key = Prefs.keyFor(body)
    val scanning: Boolean = false,
    val status: String = "",
    val serverInfo: String = "Checking scanner…",
    val serverUrl: String = Prefs.DEFAULT_URL,
    val testResult: String = "",
    val openRequest: String? = null,                   // thread to open after a message arrives
    val displayName: String = "",
    val alertSuspicious: Boolean = true,
    val global: GlobalStats? = null,                   // community totals from the server
    val globalLive: Boolean = false,                   // false = cached copy, server not reachable
)

private fun canSendSms(ctx: Context) = SmsSender.hasPermission(ctx)

private fun canNotify(ctx: Context) =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val local = LocalStore(app)
    private val _state = MutableStateFlow(
        UiState(
            darkMode = prefs.darkMode,
            hasPermission = SmsRepository.hasPermission(app),
            canSend = canSendSms(app),
            canNotify = canNotify(app),
            serverUrl = prefs.serverUrl,
            displayName = prefs.displayName,
            alertSuspicious = prefs.alertSuspicious,
            global = prefs.cachedGlobal(),
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var job: Job? = null

    private fun withPermissions(s: UiState): UiState {
        val ctx = getApplication<Application>()
        return s.copy(hasPermission = SmsRepository.hasPermission(ctx), canSend = canSendSms(ctx), canNotify = canNotify(ctx))
    }

    fun onPermissionResult() {
        _state.update { withPermissions(it) }
        refresh()
    }

    fun consumeOpenRequest() = _state.update { it.copy(openRequest = null) }

    /** Real SMS (if allowed) plus this app's demo messages and replies, oldest first. */
    private fun loadMerged(): List<SmsItem> {
        val ctx = getApplication<Application>()
        val real = if (SmsRepository.hasPermission(ctx)) SmsRepository.readAll(ctx) else emptyList()
        return (real + local.all()).sortedBy { it.date }
    }

    private fun shouldAlert(result: ScanResult) =
        result.level == "danger" || (result.level == "suspicious" && prefs.alertSuspicious)

    /** Reloads messages, shows cached results at once, checks the server, then scans what is new. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            val messages = withContext(Dispatchers.IO) { loadMerged() }
            val cached = HashMap<String, ScanResult>()
            for (m in messages) {
                if (!m.incoming) continue
                prefs.cachedScan(m.body)?.let { cached[Prefs.keyFor(m.body)] = it }
            }
            _state.update { withPermissions(it).copy(messages = messages, scans = cached, status = "") }
            if (prefs.serverUrl.isBlank()) {
                _state.update {
                    it.copy(connected = false, serverInfo = "Scanner offline", globalLive = false,
                        status = "Set up your scanner in Account → Scan server.")
                }
            } else if (checkServer()) {
                loadGlobal()
                scanPending(messages, cached.keys)
                loadGlobal()
            } else {
                _state.update {
                    it.copy(globalLive = false, status = "Can't reach the scanner at ${prefs.serverUrl}. Start server.py and check Account > Scan server.")
                }
            }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        prefs.darkMode = enabled
        _state.update { it.copy(darkMode = enabled) }
    }

    fun contactLabel(address: String) = prefs.contactLabel(address)

    fun labelContact(address: String, label: String) = prefs.labelContact(address, label)

    suspend fun checkServer(): Boolean {
        val url = prefs.serverUrl
        return try {
            val info = ScanApi.health(url)
            if (url != prefs.serverUrl) return false
            _state.update { it.copy(serverInfo = info, connected = true) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (url == prefs.serverUrl) _state.update { it.copy(serverInfo = "Scanner offline", connected = false) }
            false
        }
    }

    private suspend fun loadGlobal() {
        try {
            val g = ScanApi.stats(prefs.serverUrl)
            prefs.saveGlobal(g)
            _state.update { it.copy(global = g, globalLive = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(globalLive = false) }
        }
    }

    private suspend fun scanPending(messages: List<SmsItem>, done: Set<String>) {
        val todo = messages
            .filter { it.incoming && Prefs.keyFor(it.body) !in done && it.body.isNotBlank() }
            .sortedByDescending { it.date }
            .distinctBy { Prefs.keyFor(it.body) }
            .take(60)
        if (todo.isEmpty()) return

        _state.update { it.copy(scanning = true) }
        try {
            for (m in todo) {
                val result = ScanApi.scan(prefs.serverUrl, m.body)
                prefs.saveScan(m.body, result)
                _state.update { it.copy(scans = it.scans + (Prefs.keyFor(m.body) to result)) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(status = "Scanning stopped: ${e.message ?: "scanner not reachable"}") }
        } finally {
            _state.update { it.copy(scanning = false) }
        }
    }

    // ------------------------------------------------------------ messages

    /** Simulates an incoming SMS (Samples menu / Receive message). It is scanned and alerts like a real one. */
    fun deliver(sender: String, text: String) {
        val address = sender.trim()
        val body = text.trim()
        if (address.isEmpty() || body.isEmpty()) return
        val item = SmsItem(
            id = LocalStore.newId(), address = address, body = body, date = System.currentTimeMillis(),
            incoming = true, local = true, simulated = true,
        )
        viewModelScope.launch {
            val merged = withContext(Dispatchers.IO) { local.add(item); loadMerged() }
            _state.update { it.copy(messages = merged, openRequest = address) }
            scanOne(item)
        }
    }

    private suspend fun scanOne(item: SmsItem) {
        if (prefs.serverUrl.isBlank()) return
        _state.update { it.copy(scanning = true) }
        try {
            val result = prefs.cachedScan(item.body)
                ?: ScanApi.scan(prefs.serverUrl, item.body).also { prefs.saveScan(item.body, it) }
            _state.update { it.copy(scans = it.scans + (Prefs.keyFor(item.body) to result), status = "") }
            if (shouldAlert(result)) Notifier.warn(getApplication(), item.address, result)
            loadGlobal()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(status = "Can't reach the scanner at ${prefs.serverUrl}. Message saved; it will be scanned later.") }
        } finally {
            _state.update { it.copy(scanning = false) }
        }
    }

    /**
     * Replies in a thread. Real conversations get a real SMS; demo conversations stay inside the app.
     * Either way the reply is kept in this app's own store.
     */
    fun sendReply(address: String, text: String) {
        val body = text.trim()
        if (body.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val real = _state.value.messages.any { it.address == address && !it.simulated }
            if (real) {
                if (!SmsSender.hasPermission(ctx)) {
                    _state.update { it.copy(status = "Allow the SMS sending permission (Account tab) to reply to real contacts.") }
                    return@launch
                }
                try {
                    withContext(Dispatchers.IO) { SmsSender.send(ctx, address, body) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update { it.copy(status = "Couldn't send: ${e.message ?: "unknown error"}") }
                    return@launch
                }
            }
            val item = SmsItem(
                id = LocalStore.newId(), address = address, body = body, date = System.currentTimeMillis(),
                incoming = false, local = true, simulated = !real,
            )
            val merged = withContext(Dispatchers.IO) { local.add(item); loadMerged() }
            _state.update { it.copy(messages = merged, status = "") }
        }
    }

    /** Removes demo messages and replies sent from this app. Real SMS in your phone are never touched. */
    fun clearLocal() {
        viewModelScope.launch {
            val merged = withContext(Dispatchers.IO) { local.clear(); loadMerged() }
            _state.update { it.copy(messages = merged, status = "") }
        }
    }

    // ------------------------------------------------------------ account

    private var pendingExport: UiState? = null

    fun prepareExport() {
        pendingExport = state.value
        _state.update { it.copy(exporting = true, exportStatus = "") }
    }

    fun exportCsv(uri: Uri?, includeContent: Boolean) {
        val snapshot = pendingExport
        pendingExport = null
        if (uri == null || snapshot == null) {
            val status = if (uri == null) "" else "Export interrupted. Please try again."
            _state.update { it.copy(exporting = false, exportStatus = status) }
            return
        }
        viewModelScope.launch {
            val status = try {
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val stream = checkNotNull(resolver.openOutputStream(uri, "wt"))
                    stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writeMessageCsv(writer, snapshot.messages, snapshot.scans, includeContent)
                    }
                }
                "Saved ${snapshot.messages.size} messages to CSV."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Export failed. The file may be incomplete. Try another location."
            }
            _state.update { it.copy(exporting = false, exportStatus = status) }
        }
    }

    fun setDisplayName(name: String) {
        prefs.displayName = name
        _state.update { it.copy(displayName = prefs.displayName) }
    }

    fun setAlertSuspicious(on: Boolean) {
        prefs.alertSuspicious = on
        _state.update { it.copy(alertSuspicious = on) }
    }

    fun saveServerUrl(url: String) {
        prefs.serverUrl = url
        _state.update { it.copy(serverUrl = prefs.serverUrl, testResult = "Saved.", connected = null, serverInfo = "Checking scanner…") }
        refresh()
    }

    fun testServer(url: String) {
        _state.update { it.copy(testResult = "Testing…") }
        viewModelScope.launch {
            val msg = try {
                val info = ScanApi.health(url)
                if (url == prefs.serverUrl) _state.update { it.copy(serverInfo = info, connected = true) }
                "Connected. $info"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (url == prefs.serverUrl) _state.update { it.copy(serverInfo = "Scanner offline", connected = false) }
                "Can't reach $url (${e.message ?: e.javaClass.simpleName})"
            }
            _state.update { it.copy(testResult = msg) }
        }
    }
}
