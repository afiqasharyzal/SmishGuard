@file:OptIn(ExperimentalMaterial3Api::class)

package com.smishguard.app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smishguard.app.data.Samples

/** Left to right in the bottom bar. */
enum class Tab(val label: String, val icon: ImageVector) {
    Messages("Messages", Icons.Filled.Email),
    Home("Home", Icons.Filled.Home),
    Account("Account", Icons.Filled.Person),
}

@Composable
fun SmishGuardApp(vm: MainViewModel, onRequestPermission: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var thread by rememberSaveable { mutableStateOf<String?>(null) }   // open conversation, inside the Messages tab
    var showReceive by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }

    fun openThread(address: String) {
        tab = Tab.Messages
        thread = address
    }

    BackHandler(enabled = thread != null) { thread = null }
    BackHandler(enabled = thread == null && tab != Tab.Home) { tab = Tab.Home }

    // A message arrived (Samples / Receive message): jump to its conversation.
    LaunchedEffect(state.openRequest) {
        state.openRequest?.let {
            openThread(it)
            vm.consumeOpenRequest()
        }
    }
    // Leave a conversation that no longer exists (e.g. after clearing demo messages).
    LaunchedEffect(state.messages) {
        val t = thread
        if (t != null && state.messages.none { it.address == t }) thread = null
    }

    val openedThread = thread
    val onMessagesList = tab == Tab.Messages && openedThread == null
    var label by remember(openedThread) { mutableStateOf(openedThread?.let(vm::contactLabel)) }
    var choosing by rememberSaveable(openedThread) { mutableStateOf(openedThread != null && label == null) }
    val title = when {
        openedThread != null -> openedThread
        tab == Tab.Home -> "SmishGuard"
        else -> tab.label
    }

    Scaffold(
        containerColor = ChatBg,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (openedThread != null) {
                        IconButton(onClick = { thread = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Blue)
                        }
                    } else if (tab == Tab.Home) {
                        ShieldMark()
                    }
                },
                actions = {
                    if (openedThread != null && !choosing) {
                        TextButton(onClick = { choosing = true }) {
                            Text(label ?: "Label contact", color = if (label == "Malicious") DangerFg else Blue)
                        }
                    }
                    if (onMessagesList) {
                        var samplesOpen by remember { mutableStateOf(false) }
                        Box {
                            TextButton(onClick = { samplesOpen = true }) { Text("Samples ▾", color = Blue) }
                            DropdownMenu(expanded = samplesOpen, onDismissRequest = { samplesOpen = false }) {
                                Samples.list.forEach { (sender, text) ->
                                    DropdownMenuItem(
                                        text = { Text("$sender: ${text.take(36)}…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        onClick = { samplesOpen = false; vm.deliver(sender, text) },
                                    )
                                }
                            }
                        }
                        var moreOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { moreOpen = true }) {
                                Icon(Icons.Filled.MoreVert, "Message options", tint = Ink)
                            }
                            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                                DropdownMenuItem(text = { Text("Rescan messages") }, onClick = { moreOpen = false; vm.refresh() })
                                DropdownMenuItem(text = { Text("Clear demo messages") }, onClick = { moreOpen = false; showClear = true })
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ChatBg, titleContentColor = Ink),
            )
        },
        floatingActionButton = {
            if (onMessagesList) {
                ExtendedFloatingActionButton(
                    onClick = { showReceive = true },
                    containerColor = Blue,
                    contentColor = OnBlue,
                ) {
                    Icon(Icons.Filled.Add, null)
                    Text("Receive message", Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
                }
            }
        },
        bottomBar = {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(Panel).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val dot = when (state.connected) {
                        true -> Color(0xFF16A765)
                        false -> Color(0xFFE13D48)
                        null -> Muted
                    }
                    Box(Modifier.size(10.dp).background(dot, CircleShape))
                    Text(state.serverInfo, color = Muted, fontSize = 12.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                }
                if (openedThread == null) {
                    NavigationBar(containerColor = Panel) {
                        Tab.values().forEach { t ->
                            NavigationBarItem(
                                selected = tab == t,
                                onClick = { tab = t },
                                icon = { Icon(t.icon, contentDescription = t.label) },
                                label = { Text(t.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Blue, selectedTextColor = Blue, indicatorColor = BlueSoft,
                                    unselectedIconColor = Muted, unselectedTextColor = Muted,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val banner = if (state.scanning) "Scanning messages…" else state.status
            if (banner.isNotEmpty()) {
                Text(
                    banner, color = if (state.scanning) Blue else WarnFg, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().background(if (state.scanning) BlueSoft else WarnBg)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (openedThread != null) {
                if (choosing) {
                    ContactSuggestion(
                        onLater = { choosing = false },
                        onSelect = { value ->
                            vm.labelContact(openedThread, value)
                            label = value
                            choosing = false
                        },
                    )
                }
                ThreadScreen(openedThread, state) { vm.sendReply(openedThread, it) }
            } else {
                when (tab) {
                    Tab.Messages -> InboxScreen(state, onRequestPermission) { thread = it }
                    Tab.Home -> HomeScreen(
                        state = state,
                        onOpenThread = { openThread(it) },
                        onMessages = { tab = Tab.Messages },
                        onTrySample = { Samples.list[1].let { vm.deliver(it.first, it.second) } },
                    )
                    Tab.Account -> AccountScreen(state, vm, onRequestPermission) { showClear = true }
                }
            }
        }
    }

    if (showReceive) {
        ReceiveDialog(
            onDismiss = { showReceive = false },
            onReceive = { sender, text -> showReceive = false; vm.deliver(sender, text) },
        )
    }
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            containerColor = Panel,
            title = { Text("Clear demo messages?", fontWeight = FontWeight.Bold) },
            text = { Text("This removes demo messages and replies sent from SmishGuard. Your real SMS are not touched.") },
            confirmButton = { TextButton(onClick = { showClear = false; vm.clearLocal() }) { Text("Clear", color = DangerFg) } },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("Cancel", color = Muted) } },
        )
    }
}

@Composable
private fun ContactSuggestion(onLater: () -> Unit, onSelect: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = Panel,
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Trust this contact?", Modifier.weight(1f), color = Ink,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { onSelect("Malicious") }) {
                Icon(Icons.Filled.Close, contentDescription = "Mark malicious",
                    modifier = Modifier.background(DangerBg, CircleShape).padding(6.dp), tint = DangerFg)
            }
            IconButton(onClick = { onSelect("Trusted") }) {
                Icon(Icons.Filled.Check, contentDescription = "Trust contact",
                    modifier = Modifier.background(LowRiskBg, CircleShape).padding(6.dp), tint = LowRiskFg)
            }
            TextButton(onClick = onLater) { Text("Later", color = Blue) }
        }
    }
}

@Composable
private fun ShieldMark() {
    val color = Blue
    Box(Modifier.padding(start = 12.dp).size(32.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(32.dp)) {
            val w = size.width
            val shield = Path().apply {
                moveTo(w * .5f, 0f)
                lineTo(w * .94f, w * .16f)
                cubicTo(w * .94f, w * .64f, w * .85f, w * .8f, w * .5f, w)
                cubicTo(w * .15f, w * .8f, w * .06f, w * .64f, w * .06f, w * .16f)
                close()
            }
            drawPath(shield, color)
        }
        Icon(Icons.Filled.Check, null, tint = OnBlue, modifier = Modifier.size(20.dp))
    }
}
