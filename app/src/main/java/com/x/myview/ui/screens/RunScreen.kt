package com.x.myview.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.x.myview.run.GeminiClient
import com.x.myview.run.RunGoal
import com.x.myview.run.RunPoint
import com.x.myview.run.RunRecord
import com.x.myview.run.RunService
import com.x.myview.run.RunState
import com.x.myview.run.RunStatus
import com.x.myview.run.RunPreset
import com.x.myview.run.RunStore
import com.x.myview.run.RunTracker
import com.x.myview.run.buildCoachPrompt
import com.x.myview.run.distLabel
import com.x.myview.run.distParts
import com.x.myview.run.goalDistText
import com.x.myview.run.offlineInsight
import com.x.myview.run.paceText
import com.x.myview.run.paceTextSec
import com.x.myview.run.speedKmh
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.MvCard
import com.x.myview.ui.components.SectionTitle
import com.x.myview.util.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

@Composable
fun RunScreen(vm: MainViewModel, onBack: () -> Unit) {
    val st by RunTracker.state.collectAsState()
    val weights by vm.weightLogs.collectAsState()
    val settings by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val view = LocalView.current
    val kg = weights.maxByOrNull { it.day }?.kg ?: 65f
    val active = st.status == RunStatus.RUNNING || st.status == RunStatus.PAUSED
    var confirmStop by remember { mutableStateOf(false) }

    DisposableEffect(active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }

    Column(Modifier.fillMaxSize()) {
        BackHeader(
            when (st.status) {
                RunStatus.IDLE -> "Run, walk and ride"
                RunStatus.DONE -> "Run complete"
                else -> if (st.walk) "Walking" else if (st.cycle) "Cycling" else "Running"
            },
            onBack,
        )
        when (st.status) {
            RunStatus.IDLE -> RunSetup(vm, kg, settings.geminiKey)
            RunStatus.DONE -> {
                val rec = st.record
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp),
                ) {
                    if (rec != null) {
                        val before = remember(rec.startedAt) { RunStore.all(ctx).filter { it.startedAt != rec.startedAt } }
                        RunResultBody(rec, st.points, settings.geminiKey, before)
                    }
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Button(onClick = { RunTracker.reset() }, modifier = Modifier.fillMaxWidth()) { Text("New run") }
                    }
                }
            }
            else -> RunLive(
                st,
                onToggle = { if (st.status == RunStatus.RUNNING) RunTracker.pause() else RunTracker.resume() },
                onFinish = { confirmStop = true },
            )
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Finish this run?") },
            text = { Text("Your run is saved to the history.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmStop = false
                    RunTracker.finish(ctx)
                    RunService.stop(ctx)
                }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going") } },
        )
    }
}

// ---------------------------------------------------------------------------------------------
//  Setup
// ---------------------------------------------------------------------------------------------

@Composable
private fun RunSetup(vm: MainViewModel, kg: Float, geminiKey: String) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsState()
    var walk by rememberSaveable { mutableStateOf(RunPreset.mode == 1) }
    var cycle by rememberSaveable { mutableStateOf(RunPreset.mode == 2) }
    var goalIdx by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(20) }
    var distM by rememberSaveable { mutableIntStateOf(5000) }
    var refresh by remember { mutableIntStateOf(0) }
    var viewing by remember { mutableStateOf<RunRecord?>(null) }
    val goal = RunGoal.values()[goalIdx]
    val history = remember(refresh) { RunStore.all(ctx) }

    val begin: () -> Unit = {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val gpsOn = try {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (_: Exception) {
            false
        }
        if (!gpsOn) {
            Toast.makeText(ctx, "Turn on Location (GPS) first", Toast.LENGTH_LONG).show()
            try {
                ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        } else {
            val value = when (goal) {
                RunGoal.TIME -> minutes * 60
                RunGoal.DISTANCE -> distM
                RunGoal.FREE -> 0
            }
            RunTracker.configure(goal, value, walk, kg, settings.voiceCoach, cycle)
            RunTracker.begin()
            RunService.start(ctx)
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            begin()
        } else {
            Toast.makeText(ctx, "Precise location permission is needed to track a run", Toast.LENGTH_LONG).show()
        }
    }

    val startClick: () -> Unit = {
        val fine = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine) {
            begin()
        } else {
            val perms = ArrayList<String>()
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
            perms.add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            launcher.launch(perms.toTypedArray())
        }
    }
    // The big play button on the Workouts tab opens this screen and starts straight away.
    LaunchedEffect(Unit) {
        if (RunPreset.autoStart) {
            RunPreset.autoStart = false
            RunPreset.mode = -1
            startClick()
        } else {
            RunPreset.mode = -1
        }
    }

    val shown = viewing
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
    ) {
        if (shown != null) {
            RunResultBody(shown, emptyList(), geminiKey, history.filter { it.startedAt != shown.startedAt })
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        RunStore.delete(ctx, shown.startedAt)
                        refresh++
                        viewing = null
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Delete") }
                Button(onClick = { viewing = null }, modifier = Modifier.weight(1f)) { Text("Back") }
            }
            return@Column
        }

        SectionTitle("Activity")
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            ChipFlow {
                ChoiceChip("Run", !walk && !cycle, { walk = false; cycle = false })
                ChoiceChip("Walk", walk, { walk = true; cycle = false })
                ChoiceChip("Ride", cycle, { cycle = true; walk = false })
            }
        }

        SectionTitle("Target")
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            ChipFlow {
                ChoiceChip("Free run", goal == RunGoal.FREE, { goalIdx = RunGoal.FREE.ordinal })
                ChoiceChip("Timer", goal == RunGoal.TIME, { goalIdx = RunGoal.TIME.ordinal })
                ChoiceChip("Distance", goal == RunGoal.DISTANCE, { goalIdx = RunGoal.DISTANCE.ordinal })
            }
        }
        when (goal) {
            RunGoal.TIME -> {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    ChipFlow {
                        listOf(1, 2, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180).forEach { m -> ChoiceChip("$m min", minutes == m, { minutes = m }) }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    // 1 minute steps while short (sprints, intervals), 5 minute steps after 10.
                    Stepper(
                        "$minutes min",
                        { minutes = (if (minutes <= 10) minutes - 1 else if (minutes <= 120) minutes - 5 else minutes - 15).coerceAtLeast(1) },
                        { minutes = (if (minutes < 10) minutes + 1 else if (minutes < 120) minutes + 5 else minutes + 15).coerceAtMost(MAX_GOAL_MIN) },
                    )
                }
                MinutesEntry(minutes) { minutes = it }
            }
            RunGoal.DISTANCE -> {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    ChipFlow {
                        listOf(50, 100, 200, 400, 1000, 2000, 3000, 5000, 10000, 21097, 42195, 50000, 100000).forEach { m ->
                            ChoiceChip(distChipLabel(m), distM == m, { distM = m })
                        }
                    }
                }
                DistanceEntry(distM) { distM = it }
                FavouriteDistances(distM) { distM = it }
                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    // 50 m steps up to 1 km (sprints), 500 m up to 10 km, 1 km up to 100 km, then 5 km.
                    Stepper(
                        goalDistText(distM),
                        { distM = (distM - distStep(distM, up = false)).coerceAtLeast(MIN_GOAL_M) },
                        { distM = (distM + distStep(distM, up = true)).coerceAtMost(MAX_GOAL_M) },
                    )
                }
            }
            RunGoal.FREE -> Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                Text(
                    "No target. Run as long as you like and press Finish.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionTitle("Voice coach")
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            ChipFlow {
                ChoiceChip("On", settings.voiceCoach, { vm.updateSettings { it.copy(voiceCoach = true) } })
                ChoiceChip("Off", !settings.voiceCoach, { vm.updateSettings { it.copy(voiceCoach = false) } })
            }
        }
        Box(Modifier.padding(horizontal = 20.dp)) {
            Text(
                "Speaks when you start, after every kilometre and when the goal is reached.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Button(
                onClick = startClick,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (walk) "Start walk" else if (cycle) "Start ride" else "Start run") }
        }
        Box(Modifier.padding(horizontal = 20.dp)) {
            Text(
                "Uses GPS, so start outdoors. Tracking keeps going with the screen off.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (history.isNotEmpty()) {
            SectionTitle("Your week")
            RunWeekCard(history)
            RunBestsCard(history)
            SectionTitle("Recent")
            history.take(8).forEach { r ->
                MvCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), onClick = { viewing = r }) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                String.format(Locale.US, "%s  •  %s", distLabel(r.distanceM), formatDuration(r.durationSec)),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(r.startedAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            String.format(Locale.US, "%.1f km/h", speedKmh(r.avgSpeedMs)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Live
// ---------------------------------------------------------------------------------------------

@Composable
private fun RunTile(label: String, value: String, unit: String, modifier: Modifier = Modifier, big: Boolean = false) {
    MvCard(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = if (big) 44.sp else 24.sp, fontWeight = FontWeight.Bold)
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RunLive(st: RunState, onToggle: () -> Unit, onFinish: () -> Unit) {
    val avgMs = if (st.elapsedSec > 0) st.distanceM / st.elapsedSec else 0f
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val gpsText = when {
            st.status == RunStatus.PAUSED -> "Paused"
            !st.gpsFix -> "Searching for GPS... go outside"
            else -> "GPS good (about ${st.accuracyM.toInt()} m)"
        }
        Text(
            gpsText,
            style = MaterialTheme.typography.labelLarge,
            color = if (st.gpsFix || st.status == RunStatus.PAUSED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        // A slow breathing glow behind the clock while the run is going.
        val pulseT = rememberInfiniteTransition(label = "runPulse")
        val pulse by pulseT.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
            label = "pulse",
        )
        val glow = MaterialTheme.colorScheme.primary
        val running = st.status == RunStatus.RUNNING
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .drawBehind {
                    if (running) {
                        val r = size.width * (0.34f + 0.10f * pulse)
                        drawCircle(
                            Brush.radialGradient(listOf(glow.copy(alpha = 0.30f - 0.14f * pulse), Color.Transparent), center = center, radius = r),
                            radius = r,
                            center = center,
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                formatDuration(st.elapsedSec),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 64.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }

        if (st.goal != RunGoal.FREE && st.goalValue > 0) {
            val p = if (st.goal == RunGoal.TIME) st.elapsedSec.toFloat() / st.goalValue else st.distanceM / st.goalValue
            DotProgress(p.coerceIn(0f, 1f), Modifier.fillMaxWidth().height(10.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                if (st.goal == RunGoal.TIME) "Target ${formatDuration(st.goalValue)}  •  ${formatDuration((st.goalValue - st.elapsedSec).coerceAtLeast(0))} to go"
                else "Target " + goalDistText(st.goalValue) + "  •  " +
                    (if (st.distanceM >= st.goalValue) "reached" else goalDistText((st.goalValue - st.distanceM).toInt().coerceAtLeast(0)) + " to go"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val dd = distParts(st.distanceM)
            RunTile("DISTANCE", dd.first, dd.second, Modifier.weight(1f), big = true)
            RunTile("SPEED", String.format(Locale.US, "%.1f", speedKmh(st.speedMs)), "km/h", Modifier.weight(1f), big = true)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RunTile("PACE", paceText(st.speedMs), "min/km", Modifier.weight(1f))
            RunTile("AVG", String.format(Locale.US, "%.1f", speedKmh(avgMs)), "km/h", Modifier.weight(1f))
            RunTile("MAX", String.format(Locale.US, "%.1f", speedKmh(st.maxSpeedMs)), "km/h", Modifier.weight(1f))
        }
        if (st.points.size >= 2) {
            Spacer(Modifier.height(10.dp))
            MvCard(Modifier.fillMaxWidth()) {
                RunRoute(st.points, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth().height(170.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onToggle, modifier = Modifier.weight(1f)) {
                Text(if (st.status == RunStatus.RUNNING) "Pause" else "Resume")
            }
            OutlinedButton(onClick = onFinish, modifier = Modifier.weight(1f)) { Text("Finish") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Result (after a run, or when opening one from the history)
// ---------------------------------------------------------------------------------------------

@Composable
private fun RunResultBody(rec: RunRecord, points: List<RunPoint>, key: String, before: List<RunRecord>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var aiText by remember(rec.startedAt) { mutableStateOf<String?>(null) }
    var aiErr by remember(rec.startedAt) { mutableStateOf<String?>(null) }
    var loading by remember(rec.startedAt) { mutableStateOf(false) }
    val review = remember(rec.startedAt) { offlineInsight(rec, before) }

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            SimpleDateFormat("EEE, d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(rec.startedAt)) +
                (if (rec.walk) "  •  Walk" else if (rec.cycle) "  •  Ride" else "  •  Run"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val dd = distParts(rec.distanceM)
            RunTile("DISTANCE", dd.first, dd.second, Modifier.weight(1f), big = true)
            RunTile("TIME", formatDuration(rec.durationSec), "", Modifier.weight(1f), big = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RunTile("AVG SPEED", String.format(Locale.US, "%.1f", speedKmh(rec.avgSpeedMs)), "km/h", Modifier.weight(1f))
            RunTile("PACE", paceText(rec.avgSpeedMs), "min/km", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RunTile("MAX SPEED", String.format(Locale.US, "%.1f", speedKmh(rec.maxSpeedMs)), "km/h", Modifier.weight(1f))
            RunTile("CALORIES", rec.calories.toString(), "kcal", Modifier.weight(1f))
        }
        if (points.size >= 2) {
            MvCard(Modifier.fillMaxWidth()) {
                RunRoute(points, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth().height(190.dp))
            }
        }
        if (rec.splits.isNotEmpty()) {
            MvCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Kilometre splits", fontWeight = FontWeight.SemiBold)
                    val best = rec.splits.minOrNull() ?: 0
                    rec.splits.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth()) {
                            Text("Km ${i + 1}", Modifier.weight(1f))
                            Text(
                                paceTextSec(s) + " /km",
                                fontWeight = if (s == best) FontWeight.Bold else FontWeight.Normal,
                                color = if (s == best) MaterialTheme.colorScheme.primary else Color.Unspecified,
                            )
                        }
                    }
                }
            }
        }
        Button(
            onClick = {
                val text = String.format(
                    Locale.US,
                    "I %s %s in %s (avg %.1f km/h, pace %s /km) with Flow.",
                    if (rec.walk) "walked" else if (rec.cycle) "rode" else "ran", distLabel(rec.distanceM), formatDuration(rec.durationSec),
                    speedKmh(rec.avgSpeedMs), paceText(rec.avgSpeedMs),
                )
                try {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    ctx.startActivity(Intent.createChooser(send, "Share run").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    Toast.makeText(ctx, "Nothing to share with", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Share summary") }
        MvCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick review", fontWeight = FontWeight.SemiBold)
                Text(review, style = MaterialTheme.typography.bodyMedium)
            }
        }
        MvCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI coach (online)", fontWeight = FontWeight.SemiBold)
                val text = aiText
                if (text != null) {
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                } else if (key.isBlank()) {
                    Text(
                        "Add your Gemini key in Settings > AI coach to get a personal review in Hinglish.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Button(
                        onClick = {
                            loading = true
                            aiErr = null
                            scope.launch {
                                val r = GeminiClient.ask(key, buildCoachPrompt(rec, before))
                                loading = false
                                r.onSuccess { aiText = it }
                                r.onFailure { aiErr = it.message ?: "Something went wrong." }
                            }
                        },
                        enabled = !loading,
                    ) { Text(if (loading) "Asking the coach..." else "Ask AI coach") }
                    aiErr?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedButton(
                    onClick = {
                        try {
                            val q = if (rec.walk) "how to improve walking pace and stamina" else "how to improve running pace and stamina for beginners"
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))
                        } catch (_: Exception) {
                            Toast.makeText(ctx, "No browser found", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Search tips on Google") }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Route drawing
// ---------------------------------------------------------------------------------------------

@Composable
private fun RunRoute(points: List<RunPoint>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val lat0 = points.sumOf { it.lat } / points.size
        val k = cos(Math.toRadians(lat0))
        val xs = points.map { it.lon * k }
        val ys = points.map { it.lat }
        val minX = xs.minOrNull() ?: 0.0
        val maxX = xs.maxOrNull() ?: 0.0
        val minY = ys.minOrNull() ?: 0.0
        val maxY = ys.maxOrNull() ?: 0.0
        val spanX = max(maxX - minX, 1e-6)
        val spanY = max(maxY - minY, 1e-6)
        val pad = 18.dp.toPx()
        val sc = min((size.width - 2 * pad) / spanX, (size.height - 2 * pad) / spanY).toFloat()
        val ox = (size.width - (spanX * sc).toFloat()) / 2f
        val oy = (size.height - (spanY * sc).toFloat()) / 2f
        fun pt(i: Int) = Offset(ox + ((xs[i] - minX) * sc).toFloat(), size.height - oy - ((ys[i] - minY) * sc).toFloat())
        val path = Path()
        path.moveTo(pt(0).x, pt(0).y)
        for (i in 1 until points.size) path.lineTo(pt(i).x, pt(i).y)
        drawPath(path, color, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color.copy(alpha = 0.45f), radius = 8.dp.toPx(), center = pt(0))
        drawCircle(color, radius = 6.dp.toPx(), center = pt(points.size - 1))
    }
}

const val MIN_GOAL_M = 10
const val MAX_GOAL_M = 1_000_000

private fun distChipLabel(m: Int): String = when (m) {
    21097 -> "Half marathon"
    42195 -> "Marathon"
    else -> goalDistText(m)
}

private fun distStep(m: Int, up: Boolean): Int {
    val edge = if (up) m else m - 1
    return when {
        edge < 1000 -> 50
        edge < 10000 -> 500
        edge < 100000 -> 1000
        else -> 5000
    }
}

private fun parseDistance(text: String, meters: Boolean): Int? {
    val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (v <= 0.0 || v.isNaN() || v.isInfinite()) return null
    return (if (meters) v else v * 1000.0).coerceAtMost(2_000_000.0).toInt()
}

/** Type the exact distance you want to cover, in km or metres, up to 1000 km. */
@Composable
private fun DistanceEntry(distM: Int, onChange: (Int) -> Unit) {
    var meters by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    // Keep the box in step with the chips and the +/- buttons.
    LaunchedEffect(distM, meters) {
        if (parseDistance(text, meters) != distM) {
            text = if (meters) distM.toString() else String.format(Locale.US, "%.2f", distM / 1000f).trimEnd('0').trimEnd('.')
        }
    }
    val parsed = parseDistance(text, meters)
    val tooFar = parsed != null && parsed > MAX_GOAL_M
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { t ->
                    val clean = t.filter { it.isDigit() || it == '.' || it == ',' }.take(9)
                    text = clean
                    parseDistance(clean, meters)?.let { onChange(it.coerceIn(MIN_GOAL_M, MAX_GOAL_M)) }
                },
                label = { Text("Type the distance to cover") },
                singleLine = true,
                isError = tooFar,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            ChoiceChip("km", !meters, { meters = false })
            ChoiceChip("m", meters, { meters = true })
        }
        Text(
            if (tooFar) "The longest target is 1000 km, so that is what will be used."
            else "Any distance from 10 m to 1000 km, for example 7.5 km for a long walk or 120 km for a ride.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}


/** Longest timer target: 12 hours, for ultra runs and long rides. */
private const val MAX_GOAL_MIN = 720

/** A row of dots that fill up in red as the target gets closer (the Nothing way of showing progress). */
@Composable
private fun DotProgress(progress: Float, modifier: Modifier = Modifier) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    androidx.compose.foundation.Canvas(modifier) {
        val n = 32
        val step = size.width / n
        for (i in 0 until n) {
            drawCircle(
                if ((i + 1) / n.toFloat() <= progress + 0.0001f) on else off,
                step * 0.28f,
                androidx.compose.ui.geometry.Offset(step * i + step / 2f, size.height / 2f),
            )
        }
    }
}

/** Type the timer target in minutes, up to 12 hours. */
@Composable
private fun MinutesEntry(minutes: Int, onChange: (Int) -> Unit) {
    var text by remember { mutableStateOf(minutes.toString()) }
    LaunchedEffect(minutes) {
        if (text.toIntOrNull() != minutes) text = minutes.toString()
    }
    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        androidx.compose.material3.OutlinedTextField(
            value = text,
            onValueChange = { v ->
                val clean = v.filter { it.isDigit() }.take(4)
                text = clean
                val n = clean.toIntOrNull()
                if (n != null && n in 1..MAX_GOAL_MIN) onChange(n)
            },
            label = { Text("Or type minutes (1 to $MAX_GOAL_MIN)") },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val FAV_PREFS = "myview_run_prefs"
private const val FAV_KEY = "fav_distances"

private fun loadFavs(ctx: Context): List<Int> =
    ctx.getSharedPreferences(FAV_PREFS, Context.MODE_PRIVATE).getString(FAV_KEY, "").orEmpty()
        .split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in MIN_GOAL_M..MAX_GOAL_M }

private fun saveFavs(ctx: Context, list: List<Int>) {
    ctx.getSharedPreferences(FAV_PREFS, Context.MODE_PRIVATE).edit().putString(FAV_KEY, list.joinToString(",")).apply()
}

/** Save the distances you use often ("my usual 7.5 km loop") and pick them again with one tap. */
@Composable
private fun FavouriteDistances(distM: Int, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    var favs by remember { mutableStateOf(loadFavs(ctx)) }
    Box(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
        ChipFlow {
            favs.forEach { m -> ChoiceChip("\u2605 " + goalDistText(m), distM == m, { onPick(m) }) }
            if (distM !in favs && favs.size < 8) {
                ChoiceChip("Save " + goalDistText(distM), false, {
                    favs = (favs + distM).sorted()
                    saveFavs(ctx, favs)
                })
            }
            if (distM in favs) {
                ChoiceChip("Remove " + goalDistText(distM), false, {
                    favs = favs - distM
                    saveFavs(ctx, favs)
                })
            }
        }
    }
}
