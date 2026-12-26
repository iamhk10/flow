package com.x.myview.ui.vitality

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.UpdateDialog
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.theme.LocalBottomInset
import com.x.myview.ui.theme.VitalityAmber
import com.x.myview.ui.theme.VitalityBlue
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.ui.theme.VitalityRed
import com.x.myview.ui.theme.VitalityViolet
import com.x.myview.util.UpdateChecker
import com.x.myview.util.UpdateInfo
import com.x.myview.util.formatSleep
import com.x.myview.util.formatSteps
import com.x.myview.util.timeOfDay
import com.x.myview.watch.BleHeartRate
import com.x.myview.watch.BleStatus
import com.x.myview.watch.HealthConnectSync
import com.x.myview.watch.QrPair
import com.x.myview.watch.QrPairResult
import com.x.myview.util.Qr
import com.x.myview.watch.WatchStore
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VitalityDevices(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val watch by WatchStore.data.collectAsState()
    val ble by BleHeartRate.state.collectAsState()
    var hcMsg by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(false) }
    val hcAvail = remember { try { HealthConnectSync.availability(ctx) } catch (_: Throwable) { 2 } }

    LaunchedEffect(watch.hcOn) {
        granted = if (hcAvail == 0) HealthConnectSync.grantedPermissions(ctx).isNotEmpty() else false
    }

    fun doSync() {
        syncing = true
        vm.syncWatch { msg ->
            syncing = false
            hcMsg = msg ?: "Synced just now"
        }
    }

    val hcLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { res ->
        granted = res.isNotEmpty()
        if (res.isNotEmpty()) doSync() else hcMsg = "Nothing was allowed. Tap again and allow at least Steps."
    }
    var pendingQr by remember { mutableStateOf<QrPairResult?>(null) }
    fun applyQr(r: QrPairResult) {
        when {
            r.address != null -> {
                BleHeartRate.connect(ctx, r.address, r.name ?: "Watch from QR")
                Toast.makeText(ctx, "Connecting to your watch...", Toast.LENGTH_SHORT).show()
            }
            r.name != null -> {
                BleHeartRate.scan(ctx, hint = r.name)
                Toast.makeText(ctx, "Looking for ${r.name}...", Toast.LENGTH_SHORT).show()
            }
            else -> Toast.makeText(ctx, "That QR code has no watch information.", Toast.LENGTH_LONG).show()
        }
    }
    val bleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) {
            val q = pendingQr
            pendingQr = null
            if (q != null) applyQr(q) else BleHeartRate.scan(ctx)
        } else Toast.makeText(ctx, "Bluetooth permission is needed to find your band", Toast.LENGTH_LONG).show()
    }
    val scanQr: () -> Unit = {
        if (!BleHeartRate.isSupported(ctx)) {
            Toast.makeText(ctx, "This phone has no Bluetooth LE", Toast.LENGTH_LONG).show()
        } else {
            Qr.scan(
                ctx,
                onResult = { raw ->
                    val r = QrPair.parse(raw)
                    if (BleHeartRate.hasPermission(ctx)) applyQr(r)
                    else {
                        pendingQr = r
                        bleLauncher.launch(BleHeartRate.neededPermissions())
                    }
                },
                onError = { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() },
            )
        }
    }
    val startScan: () -> Unit = {
        if (!BleHeartRate.isSupported(ctx)) {
            Toast.makeText(ctx, "This phone has no Bluetooth LE", Toast.LENGTH_LONG).show()
        } else if (BleHeartRate.hasPermission(ctx)) BleHeartRate.scan(ctx)
        else bleLauncher.launch(BleHeartRate.neededPermissions())
    }
    val connectHc: () -> Unit = {
        when {
            hcAvail == 0 && granted -> doSync()
            hcAvail == 0 -> hcLauncher.launch(HealthConnectSync.PERMISSIONS)
            else -> try {
                ctx.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${HealthConnectSync.PROVIDER}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Exception) {
                hcMsg = "Install or update Health Connect from the Play Store."
            }
        }
    }

    val liveBpm = if (ble.bpm > 0) ble.bpm else watch.hrNow
    val connectedName = when {
        ble.status == BleStatus.CONNECTED -> ble.name.ifBlank { "Heart-rate band" }
        watch.hcOn -> "Watch via Health Connect"
        else -> "No watch connected"
    }
    val connectedSub = when {
        ble.status == BleStatus.CONNECTED -> "Live heart rate over Bluetooth"
        ble.status == BleStatus.CONNECTING -> "Connecting to ${ble.name}..."
        watch.hcOn && watch.lastSync > 0 -> "Last sync ${timeOfDay(watch.lastSync)}"
        else -> "Connect below to record from your watch"
    }
    val isLinked = ble.status == BleStatus.CONNECTED || watch.hcOn

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = LocalBottomInset.current + 12.dp),
    ) {
        VTitle("Devices") {
            Box(
                Modifier.size(42.dp).bounceClick(startScan).background(scheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, "Find a band", tint = scheme.onSurface, modifier = Modifier.size(22.dp)) }
        }

        // ---- Watch card ----
        VCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(54.dp).background(VitalityOrange.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Watch, null, tint = VitalityOrange, modifier = Modifier.size(30.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(connectedName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(connectedSub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Icon(
                        if (isLinked) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                        null,
                        tint = if (isLinked) VitalityGreen else scheme.onSurfaceVariant,
                    )
                }
                if (liveBpm > 0) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Icon(Icons.Rounded.Favorite, null, tint = VitalityRed, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("$liveBpm", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        Text(" bpm", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    val chart = watch.samples.takeLast(60).map { it.bpm.toFloat() }
                    if (chart.size >= 2) {
                        Sparkline(chart, VitalityRed, Modifier.fillMaxWidth().height(56.dp), zigzag = true)
                    }
                    if (watch.hrMax > 0) {
                        Text(
                            "Today  min ${watch.hrMin}  •  avg ${watch.hrAvg}  •  max ${watch.hrMax}",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // ---- Ways to connect ----
        Text("Connect", modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
        VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Column {
                VRow(
                    Icons.Rounded.Sync, VitalityOrange, "Health Connect",
                    when {
                        syncing -> "Syncing..."
                        hcAvail == 1 -> "Install or update Health Connect"
                        hcAvail == 2 -> "Not available on this phone"
                        granted && watch.hcOn -> hcMsg ?: "Steps, heart rate, sleep and calories from your watch"
                        else -> "Works with Samsung, Fitbit, Garmin, Zepp, Mi Band, Wear OS and more"
                    },
                    if (granted && watch.hcOn) "Sync" else if (hcAvail == 0) "Allow" else null,
                    connectHc,
                )
                VDivider()
                VRow(
                    Icons.Rounded.Bluetooth, VitalityBlue, "Bluetooth heart-rate band",
                    when (ble.status) {
                        BleStatus.SCANNING -> "Looking for bands nearby..."
                        BleStatus.CONNECTING -> "Connecting..."
                        BleStatus.CONNECTED -> "Connected: live heart rate"
                        BleStatus.IDLE -> if (ble.message.isNotBlank()) ble.message else "Live heart rate from any band that shares it"
                    },
                    if (ble.status == BleStatus.CONNECTED) "Stop" else "Scan",
                ) { if (ble.status == BleStatus.CONNECTED) BleHeartRate.disconnect(ctx) else startScan() }
                VDivider()
                VRow(Icons.Rounded.QrCodeScanner, VitalityOrange, "Scan watch QR code", "Point the camera at the QR shown by your watch or its box", "Scan", scanQr)
                ble.found.forEach { d ->
                    VDivider()
                    VRow(Icons.Rounded.Watch, VitalityGreen, d.name, d.address, "Connect") { BleHeartRate.connect(ctx, d.address, d.name) }
                }
            }
        }
        if (hcMsg != null && hcAvail == 0 && !(granted && watch.hcOn)) {
            Text(hcMsg ?: "", modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }

        // ---- Numbers from the watch ----
        if (watch.hcOn) {
            Text("From your watch today", modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Column {
                    VRow(Icons.Rounded.DirectionsRun, VitalityOrange, "Steps", null, formatSteps(watch.steps))
                    VDivider()
                    VRow(Icons.Rounded.LocalFireDepartment, VitalityAmber, "Calories", null, "${formatSteps(watch.kcal)} kcal")
                    VDivider()
                    VRow(Icons.Rounded.Place, VitalityGreen, "Distance", null, String.format(Locale.US, "%.2f km", watch.distM / 1000f))
                    VDivider()
                    VRow(Icons.Rounded.Bedtime, VitalityViolet, "Sleep", null, if (watch.sleepMin > 0) formatSleep(watch.sleepMin) else "--")
                    VDivider()
                    VRow(Icons.Rounded.FitnessCenter, VitalityRed, "Workout time", null, "${watch.exerciseMin} min")
                }
            }
        }

        // ---- Help ----
        Text("How to connect any watch", modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
        VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Help("1", "Open your watch's own app (Samsung Health, Zepp, Mi Fitness, Garmin Connect, Fitbit, Galaxy Wearable, Wear OS ...).")
                Help("2", "In its settings turn on “Health Connect” sync and allow it to share steps, heart rate, sleep and calories.")
                Help("3", "Come back here, tap Health Connect above and allow Flow. Your watch data then fills the rings and widgets.")
                Help("4", "For a live heart rate, switch on “heart rate broadcast” on the watch and use the Bluetooth option.")
                Help("5", "Or tap Scan watch QR code. If the QR holds the watch's Bluetooth address or name, Flow connects to it for live heart rate.")
                Text(
                    "Every watch brand uses its own private Bluetooth protocol, so Flow cannot pair with every watch directly. Health Connect is the way they all share data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Help(n: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(24.dp).background(VitalityOrange, CircleShape), contentAlignment = Alignment.Center) {
            Text(n, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------------------------------------
//  Me tab: profile and every other part of the app
// ---------------------------------------------------------------------------------------------

@Composable
fun VitalityMe(vm: MainViewModel, onOpen: (String) -> Unit, onGoTab: (Int) -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    val installed = remember { UpdateChecker.installedVersion(ctx) }
    val profile by com.x.myview.data.ProfileStore.profile.collectAsState()
    val todayDay by vm.today.collectAsState()
    val myWeight = rememberCurrentWeight(vm, profile)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = LocalBottomInset.current + 12.dp),
    ) {
        VTitle("Me")
        Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { ProfileHero(profile, myWeight, todayDay) { onOpen("profile") } }

        VCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
            Column {
                VRow(Icons.Rounded.Insights, VitalityOrange, "Weekly and monthly report", "Walk, run, water, weight and more as a JPG") { onOpen("report") }
                VDivider()
                VRow(Icons.Rounded.MonitorWeight, VitalityGreen, "Body check", "Healthy weight and height for your age") { onOpen("profile") }
                VDivider()
                VRow(Icons.Rounded.Groups, VitalityOrange, "Compete rooms", "Walk, run and ride against friends") { onOpen("compete") }
                VDivider()
                VRow(Icons.Rounded.AutoGraph, VitalityBlue, "Insights and smart goals", "What your data says about you") { onOpen("insights") }
                VDivider()
                VRow(Icons.Rounded.EmojiEvents, VitalityAmber, "Personal records", "Your best days, runs and streaks") { onOpen("records") }
                VDivider()
                VRow(Icons.Rounded.Timer, VitalityGreen, "Fasting timer", "Track a fasting window") { onOpen("fasting") }
            }
        }

        Text("Track", modifier = Modifier.padding(start = 22.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
        VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Column {
                VRow(Icons.Rounded.TaskAlt, VitalityOrange, "Habits", "Daily routines and streaks") { onGoTab(1) }
                VDivider()
                VRow(Icons.Rounded.FitnessCenter, VitalityRed, "Exercises", "Reps, timers and plans") { onGoTab(2) }
                VDivider()
                VRow(Icons.Rounded.WaterDrop, VitalityBlue, "Water", "Glasses and goal") { onGoTab(3) }
                VDivider()
                VRow(Icons.Rounded.DirectionsRun, VitalityGreen, "Steps", "Live count and history") { onOpen("steps") }
                VDivider()
                VRow(Icons.Rounded.Bedtime, VitalityViolet, "Sleep", "Last night and trends") { onOpen("sleep") }
                VDivider()
                VRow(Icons.Rounded.MonitorWeight, VitalityGreen, "Weight", "Log and goal") { onOpen("weight") }
                VDivider()
                VRow(Icons.Rounded.Mood, VitalityAmber, "Mood", "How you feel each day") { onOpen("mood") }
            }
        }

        Text("Mind and more", modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
        VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Column {
                VRow(Icons.Rounded.Timer, VitalityOrange, "Focus timer", "Stay on one thing") { onOpen("focus") }
                VDivider()
                VRow(Icons.Rounded.SelfImprovement, VitalityBlue, "Breathe", "Calm in a minute") { onOpen("breathe") }
                VDivider()
                VRow(Icons.Rounded.EmojiEvents, VitalityAmber, "Awards", "Badges you earned") { onOpen("awards") }
                VDivider()
                VRow(Icons.Rounded.MenuBook, VitalityGreen, "Exercise library", "Animated guides") { onOpen("library") }
                VDivider()
                VRow(Icons.Rounded.DirectionsRun, VitalityOrange, "Run, walk and ride", "GPS tracker and history") { onOpen("run") }
            }
        }

        Text("App", modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
        VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Column {
                VRow(Icons.Rounded.NewReleases, VitalityOrange, "Check for updates", if (checking) "Checking..." else "You have v$installed") {
                    if (!checking) {
                        checking = true
                        scope.launch {
                            val found = UpdateChecker.checkIfDue(ctx, force = true)
                            checking = false
                            if (found == null) Toast.makeText(ctx, "You are on the latest version", Toast.LENGTH_SHORT).show() else update = found
                        }
                    }
                }
                VDivider()
                VRow(Icons.Rounded.Backup, VitalityBlue, "Backup and restore", "Keep your data safe") { onOpen("backup") }
                VDivider()
                VRow(Icons.Rounded.Settings, scheme.onSurfaceVariant, "Settings", "Look, goals, reminders") { onOpen("settings") }
            }
        }
    }
    update?.let { UpdateDialog(it, installed) { update = null } }
}
