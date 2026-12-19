package com.x.myview.ui.vitality

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.data.CompeteMember
import com.x.myview.data.CompeteRoom
import com.x.myview.data.CompeteStore
import com.x.myview.data.ProfileStore
import com.x.myview.data.WeekStats
import com.x.myview.run.RunRecord
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.MiniBar
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.screens.ChoiceChip
import com.x.myview.ui.theme.VitalityAmber
import com.x.myview.ui.theme.VitalityBlue
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.util.Qr
import com.x.myview.util.formatSteps
import com.x.myview.util.weekStart
import java.util.Locale

/** This week's (Monday to Sunday) walk, run and ride distance and steps. */
fun myWeekStats(runs: List<RunRecord>, steps: Map<Long, Int>, today: Long): Pair<Long, WeekStats> {
    val ws = weekStart(today)
    val range = ws..(ws + 6)
    var walk = 0.0
    var run = 0.0
    var ride = 0.0
    runs.forEach { r ->
        if (dayOf(r.startedAt) in range) {
            val km = r.distanceM / 1000.0
            if (r.cycle) ride += km else if (r.walk) walk += km else run += km
        }
    }
    val st = range.sumOf { steps[it] ?: 0 }
    return ws to WeekStats(walk.toFloat(), run.toFloat(), ride.toFloat(), st)
}

// ---------------------------------------------------------------------------------------------
//  Room list
// ---------------------------------------------------------------------------------------------

@Composable
fun CompeteScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val state by CompeteStore.state.collectAsState()
    val scheme = MaterialTheme.colorScheme
    var showCreate by remember { mutableStateOf(false) }
    var showPaste by remember { mutableStateOf(false) }

    fun handleCode(raw: String) {
        val room = CompeteStore.importCode(ctx, raw)
        if (room == null) Toast.makeText(ctx, "That is not a Flow compete code.", Toast.LENGTH_LONG).show() else onOpen("room:$room")
    }

    Column(Modifier.fillMaxSize()) {
        BackHeader("Compete", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            VCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VBadge(Icons.Rounded.Groups, VitalityOrange, 44)
                        Spacer(Modifier.width(12.dp))
                        Text("Compete with friends", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Make a room, then show your QR to friends (or send them your code). Everyone's weekly walking, running and cycling distance and steps appear on one board. Only your nickname and those weekly numbers are shared, and only when you show or send your code. No internet or account is needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { showCreate = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                    ) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Create a room") }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                Qr.scan(ctx, onResult = { handleCode(it) }, onError = { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() })
                            },
                            modifier = Modifier.weight(1f),
                        ) { Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Scan QR") }
                        OutlinedButton(onClick = { showPaste = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Paste code")
                        }
                    }
                }
            }
            if (state.rooms.isNotEmpty()) {
                Text("Your rooms", modifier = Modifier.padding(start = 22.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                state.rooms.sortedByDescending { it.createdAt }.forEach { r ->
                    val n = state.members.count { it.room == r.code } + 1
                    VCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth(), onClick = { onOpen("room:${r.code}") }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            VBadge(Icons.Rounded.Groups, VitalityBlue, 44)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Code ${r.code}  •  $n ${if (n == 1) "person" else "people"}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create a room") },
            text = { OutlinedTextField(name, { name = it.take(30) }, label = { Text("Room name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    val code = CompeteStore.createRoom(ctx, name)
                    showCreate = false
                    onOpen("room:$code")
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
    if (showPaste) PasteDialog(onDismiss = { showPaste = false }) { showPaste = false; handleCode(it) }
}

@Composable
private fun PasteDialog(onDismiss: () -> Unit, onCode: (String) -> Unit) {
    val clip = LocalClipboardManager.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste a friend's code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, label = { Text("Code starting with MVC1.") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                TextButton(onClick = { text = clip.getText()?.text ?: "" }) { Text("Paste from clipboard") }
            }
        },
        confirmButton = { TextButton(onClick = { onCode(text) }, enabled = text.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------------------------------------
//  One room: leaderboard and my card
// ---------------------------------------------------------------------------------------------

private class Row2(val id: String, val nick: String, val stats: WeekStats, val me: Boolean, val old: Boolean)

@Composable
fun RoomScreen(vm: MainViewModel, code: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val state by CompeteStore.state.collectAsState()
    val steps by vm.steps.collectAsState()
    val today by vm.today.collectAsState()
    val runs = rememberRuns()
    val profile by ProfileStore.profile.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val room: CompeteRoom? = state.rooms.firstOrNull { it.code == code }
    var tab by remember { mutableIntStateOf(0) }
    var showPaste by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (room == null) {
        Column(Modifier.fillMaxSize()) {
            BackHeader("Room", onBack)
            Text("This room was removed.", modifier = Modifier.padding(24.dp), color = scheme.onSurfaceVariant)
        }
        return
    }

    val (ws, mine) = remember(runs, steps, today) { myWeekStats(runs, steps, today) }
    val nick = profile.nickname.ifBlank { profile.name }.ifBlank { "Player" }
    val myCode = remember(room.code, nick, mine, ws) { CompeteStore.shareCode(ctx, room, nick, ws, mine) }
    val qr = remember(myCode) { Qr.bitmap(myCode, 560) }

    val others: List<CompeteMember> = state.members.filter { it.room == code }
    val rows = (listOf(Row2(state.myId, "$nick (you)", mine, true, false)) +
        others.map { Row2(it.id, it.nick, it.stats, false, it.weekStart != ws) })
    val labels = listOf("Distance", "Walk", "Run", "Ride", "Steps")
    fun value(s: WeekStats): Float = when (tab) {
        0 -> s.totalKm
        1 -> s.walkKm
        2 -> s.runKm
        3 -> s.rideKm
        else -> s.steps.toFloat()
    }
    val sorted = rows.sortedByDescending { if (it.old) -1f else value(it.stats) }
    val top = (sorted.firstOrNull { !it.old }?.let { value(it.stats) } ?: 0f).coerceAtLeast(0.0001f)
    fun fmt(v: Float): String = if (tab == 4) formatSteps(v.toInt()) else String.format(Locale.US, "%.1f km", v)

    Column(Modifier.fillMaxSize()) {
        BackHeader(room.name, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l -> ChoiceChip(l, tab == i, { tab = i }) }
            }
            Text(
                "This week, Monday to Sunday",
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            sorted.forEachIndexed { i, r ->
                val v = if (r.old) 0f else value(r.stats)
                VCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(34.dp).background(
                                when {
                                    r.old -> scheme.surfaceVariant
                                    i == 0 -> VitalityAmber
                                    i == 1 -> Color(0xFFB0B7C3)
                                    i == 2 -> Color(0xFFCD7F32)
                                    else -> scheme.surfaceVariant
                                },
                                CircleShape,
                            ),
                            contentAlignment = Alignment.Center,
                        ) { Text("${i + 1}", fontWeight = FontWeight.Bold, color = if (i < 3 && !r.old) Color.White else scheme.onSurface) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.nick, style = MaterialTheme.typography.titleSmall, fontWeight = if (r.me) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
                            if (r.old) Text("Old numbers. Ask for a fresh code.", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            else MiniBar(v / top, if (r.me) VitalityOrange else VitalityGreen, Modifier.padding(top = 6.dp), height = 5.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(if (r.old) "--" else fmt(v), fontWeight = FontWeight.Bold)
                        if (!r.me) {
                            TextButton(onClick = { CompeteStore.removeMember(ctx, code, r.id) }) { Text("Remove", fontSize = 11.sp) }
                        }
                    }
                }
            }
            if (others.isEmpty()) {
                Text(
                    "You are the only one here. Show the QR below to a friend, or send your code. Then scan or paste theirs to add them.",
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            // ---- My card ----
            Text("My card", modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Room code  ${room.code}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (qr != null) {
                        Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
                            Image(qr.asImageBitmap(), "My compete QR code", Modifier.size(210.dp))
                        }
                    }
                    Text(
                        "Friends scan this in Flow (Me > Compete > Scan QR). It holds only your nickname and this week's numbers. Show it again whenever you want to update your score.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Join my Flow room \"${room.name}\" (code ${room.code}). In Flow open Me > Compete > Paste code and paste this:\n$myCode")
                                }
                                try {
                                    ctx.startActivity(Intent.createChooser(send, "Share my code").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                } catch (_: Exception) {
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                        ) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Send code") }
                        OutlinedButton(onClick = { clip.setText(AnnotatedString(myCode)); Toast.makeText(ctx, "Code copied", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text("Copy") }
                    }
                }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        Qr.scan(
                            ctx,
                            onResult = { raw ->
                                val r = CompeteStore.importCode(ctx, raw)
                                Toast.makeText(ctx, if (r == null) "That is not a Flow compete code." else "Friend added.", Toast.LENGTH_SHORT).show()
                            },
                            onError = { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() },
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) { Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Scan friend") }
                OutlinedButton(onClick = { showPaste = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Paste code")
                }
            }
            TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Delete this room", color = scheme.error) }
        }
    }

    if (showPaste) PasteDialog(onDismiss = { showPaste = false }) { raw ->
        showPaste = false
        val r = CompeteStore.importCode(ctx, raw)
        Toast.makeText(ctx, if (r == null) "That is not a Flow compete code." else "Friend added.", Toast.LENGTH_SHORT).show()
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete room?") },
            text = { Text("This removes the room and the friends' numbers from this phone only.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; CompeteStore.deleteRoom(ctx, code); onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
