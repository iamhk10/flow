package com.x.myview.ui.vitality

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.domain.scheduledHabits
import com.x.myview.domain.waterTotal
import com.x.myview.run.RunRecord
import com.x.myview.run.RunStore
import com.x.myview.run.RunTracker
import com.x.myview.run.distLabel
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.components.staggerIn
import com.x.myview.ui.theme.LocalBottomInset
import com.x.myview.ui.theme.VitalityAmber
import com.x.myview.ui.theme.VitalityBlue
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.ui.theme.VitalityRed
import com.x.myview.ui.theme.VitalityViolet
import com.x.myview.util.formatMl
import com.x.myview.util.formatSleep
import com.x.myview.util.formatSteps
import com.x.myview.watch.WatchStore
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Epoch day of a timestamp in the phone's time zone. */
fun dayOf(millis: Long): Long = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** All saved runs, newest first; refreshes when a run finishes. */
@Composable
fun rememberRuns(): List<RunRecord> {
    val ctx = LocalContext.current
    val st by RunTracker.state.collectAsState()
    return remember(st.status, st.record) { RunStore.all(ctx).sortedByDescending { it.startedAt } }
}

/** The three numbers behind the rings, shared by the home card and the share card. */
class DayRings(val steps: Int, val stepGoal: Int, val kcal: Int, val kcalGoal: Int, val workoutMin: Int, val workoutGoal: Int)

fun dayRings(steps: Int, stepGoal: Int, runsToday: List<RunRecord>, watch: com.x.myview.watch.WatchData): DayRings {
    val runKcal = runsToday.sumOf { it.calories }
    val estimate = (steps * 0.04f).toInt() + runKcal
    val useWatch = watch.hcOn && watch.kcal > 0
    val runMin = runsToday.sumOf { it.durationSec } / 60
    return DayRings(
        steps = steps,
        stepGoal = stepGoal,
        kcal = if (useWatch) watch.kcal else estimate,
        kcalGoal = if (useWatch) 2500 else 400,
        workoutMin = maxOf(runMin, watch.exerciseMin),
        workoutGoal = 30,
    )
}

@Composable
fun VitalityHome(vm: MainViewModel, onOpen: (String) -> Unit, onGoTab: (Int) -> Unit) {
    val today by vm.today.collectAsState()
    val steps by vm.steps.collectAsState()
    val settings by vm.settings.collectAsState()
    val habits by vm.habits.collectAsState()
    val habitDone by vm.habitDone.collectAsState()
    val water by vm.waterLogs.collectAsState()
    val sleep by vm.sleepLogs.collectAsState()
    val weights by vm.weightLogs.collectAsState()
    val watch by WatchStore.data.collectAsState()
    val runs = rememberRuns()
    val run by RunTracker.state.collectAsState()
    val scheme = MaterialTheme.colorScheme
    // While the app is open, keep pulling fresh numbers from the watch every two minutes.
    LaunchedEffect(watch.hcOn) {
        if (watch.hcOn) {
            while (true) {
                delay(120_000L)
                vm.syncWatch()
            }
        }
    }

    val runsToday = runs.filter { dayOf(it.startedAt) == today }
    val rings = dayRings(steps[today] ?: 0, settings.stepGoal, runsToday, watch)
    val weekStart = today - 6
    val weekMeters = runs.filter { dayOf(it.startedAt) in weekStart..today }.sumOf { it.distanceM.toDouble() }.toFloat()
    val lastWeight = weights.maxByOrNull { it.day }
    val weightTrend = weights.sortedBy { it.day }.takeLast(10).map { it.kg }
    val sleepMin = if (watch.sleepMin > 0) watch.sleepMin else (sleep.firstOrNull { it.day == today } ?: sleep.maxByOrNull { it.day })?.minutes ?: 0
    val planned = scheduledHabits(habits, today)
    val doneCount = planned.count { today in (habitDone[it.id] ?: emptySet()) }
    val date = LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = LocalBottomInset.current + 12.dp),
    ) {
        VTitle("Health", date) {
            Box(
                Modifier.size(42.dp).bounceClick { onOpen("share") }.background(scheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Share, "Share", tint = scheme.onSurface, modifier = Modifier.size(20.dp)) }
        }

        if (run.status == com.x.myview.run.RunStatus.RUNNING || run.status == com.x.myview.run.RunStatus.PAUSED) {
            Box(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .bounceClick { onOpen("run") }
                    .background(VitalityOrange, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    (if (run.walk) "Walk" else if (run.cycle) "Ride" else "Run") + " in progress  •  " + distLabel(run.distanceM) + "  •  tap to open",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // ---- Nothing-style steps hero: dot-matrix number and a dotted progress line ----
        run {
            val goal = rings.stepGoal.coerceAtLeast(1)
            val frac = (rings.steps.toFloat() / goal).coerceIn(0f, 1f)
            androidx.compose.foundation.layout.Box(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .staggerIn(0)
                    .background(com.x.myview.ui.theme.nothingHeroBrush(), androidx.compose.foundation.shape.RoundedCornerShape(com.x.myview.ui.theme.LocalDesign.current.cardRadius)),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        "STEPS TODAY",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        formatSteps(rings.steps),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 56.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(16.dp))
                    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                        val n = 30
                        val step = size.width / n
                        for (i in 0 until n) {
                            val on = (i + 1) / n.toFloat() <= frac + 0.0001f
                            drawCircle(
                                if (on) com.x.myview.ui.theme.NothingRed else Color.White.copy(alpha = 0.18f),
                                3.dp.toPx(),
                                androidx.compose.ui.geometry.Offset(step * i + step / 2f, size.height / 2f),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "goal " + formatSteps(rings.stepGoal) + "  •  " + (frac * 100).toInt() + "%",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // ---- Rings card ----
        VCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().staggerIn(0), onClick = { onOpen("history:steps") }) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Daily Vitality Rings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VitalityRings(
                        listOf(
                            rings.steps / rings.stepGoal.coerceAtLeast(1).toFloat(),
                            rings.kcal / rings.kcalGoal.toFloat(),
                            rings.workoutMin / rings.workoutGoal.toFloat(),
                        ),
                        listOf(VitalityOrange, VitalityAmber, VitalityGreen),
                        Modifier.size(132.dp),
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        RingLine("Steps", VitalityOrange, "${formatSteps(rings.steps)}/${formatSteps(rings.stepGoal)}")
                        RingLine("Calories", VitalityAmber, "${formatSteps(rings.kcal)}/${formatSteps(rings.kcalGoal)} kcal")
                        RingLine("Workout Duration", VitalityGreen, "${rings.workoutMin}/${rings.workoutGoal} min")
                    }
                }
            }
        }

        // ---- Card grid ----
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                "Workouts List", Icons.Rounded.DirectionsRun, VitalityOrange,
                if (weekMeters > 0f) distLabel(weekMeters) else "0 km", "this week",
                Modifier.weight(1f).staggerIn(1),
            ) { onGoTab(6) }
            StatCard(
                "Weight", Icons.Rounded.MonitorWeight, VitalityGreen,
                if (lastWeight != null) String.format(Locale.US, "%.1f kg", lastWeight.kg) else "-- kg", null,
                Modifier.weight(1f).staggerIn(2),
                chart = if (weightTrend.size >= 2) weightTrend else null,
            ) { onOpen("weight") }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val hrChart = watch.samples.takeLast(40).map { it.bpm.toFloat() }
            StatCard(
                "Heart Rate", Icons.Rounded.Favorite, VitalityRed,
                if (watch.hrNow > 0) "${watch.hrNow} bpm" else "-- bpm",
                if (watch.hrNow > 0) null else "Connect a watch",
                Modifier.weight(1f).staggerIn(3),
                chart = if (hrChart.size >= 2) hrChart else null,
                zigzag = true,
            ) { onGoTab(7) }
            StatCard(
                "Sleep analysis", Icons.Rounded.Bedtime, VitalityViolet,
                if (sleepMin > 0) formatSleep(sleepMin) else "--", "last night",
                Modifier.weight(1f).staggerIn(4),
            ) { onOpen("sleep") }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                "Water", Icons.Rounded.WaterDrop, VitalityBlue,
                formatMl(waterTotal(water, today)), "of ${formatMl(settings.waterGoalMl)}",
                Modifier.weight(1f).staggerIn(5),
            ) { onGoTab(3) }
            StatCard(
                "Habits", Icons.Rounded.TaskAlt, VitalityOrange,
                if (planned.isEmpty()) "--" else "$doneCount/${planned.size}", "done today",
                Modifier.weight(1f).staggerIn(6),
            ) { onGoTab(1) }
        }
    }
}

@Composable
private fun RingLine(label: String, color: Color, value: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    value: String,
    sub: String?,
    modifier: Modifier = Modifier,
    chart: List<Float>? = null,
    zigzag: Boolean = false,
    onClick: () -> Unit,
) {
    VCard(modifier, onClick = onClick) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.height(10.dp))
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(34.dp)) {
                if (chart != null) Sparkline(chart, tint, Modifier.fillMaxSize(), zigzag)
            }
        }
    }
}
