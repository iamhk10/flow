package com.x.myview.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.MvCard
import com.x.myview.ui.components.HourBars
import com.x.myview.ui.components.ProgressRing
import com.x.myview.ui.components.hourLabel
import com.x.myview.ui.components.peakHour
import com.x.myview.ui.components.SectionTitle
import com.x.myview.ui.components.WeekBars
import com.x.myview.ui.theme.StepsTeal
import com.x.myview.steps.StepService
import com.x.myview.util.BatteryOpt
import com.x.myview.util.formatSteps
import java.util.Locale

@Composable
fun StepsScreen(vm: MainViewModel, onBack: () -> Unit, onHistory: () -> Unit = {}) {
    val today by vm.today.collectAsState()
    val settings by vm.settings.collectAsState()
    val steps by vm.steps.collectAsState()
    var granted by remember { mutableStateOf(vm.stepsPermissionGranted()) }
    val ask = rememberPermissionRequest(android.Manifest.permission.ACTIVITY_RECOGNITION) { ok ->
        granted = ok
        if (ok) vm.startSteps()
    }

    val ctx = LocalContext.current
    // Re-check the battery state and the service every time the screen comes back (after the system dialog).
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(ctx) {
        val lifecycle = (ctx as? LifecycleOwner)?.lifecycle
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumeTick++ }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    val goal = settings.stepGoal
    val todaySteps = steps[today] ?: 0
    val week = remember(today) { (today - 6..today).toList() }
    val weekValues = week.map { steps[it] ?: 0 }
    val km = todaySteps * 0.00076
    val kcal = (todaySteps * 0.04).toInt()

    Column(Modifier.fillMaxSize()) {
        BackHeader("Steps", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            if (!granted) {
                MvCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Allow step counting", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Android needs the Physical activity permission to read your phone's step sensor. Nothing leaves your phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = ask, modifier = Modifier.fillMaxWidth()) { Text("Allow") }
                    }
                }
            }
            if (granted && vm.stepsSupported) {
                val unrestricted = remember(resumeTick) { BatteryOpt.isIgnoring(ctx) }
                val running = remember(resumeTick, steps) { StepService.running }
                if (!unrestricted || !running) {
                    MvCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (running) "Keep counting with the app closed" else "Live counting is not running",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Your phone may stop Flow in the background to save battery. Then your steps only catch up when you open the app. Set battery to No restrictions and the number stays live in the app, the notification and the widgets.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!unrestricted) {
                                Button(
                                    onClick = {
                                        try {
                                            ctx.startActivity(BatteryOpt.requestIntent(ctx))
                                        } catch (_: Exception) {
                                            try {
                                                ctx.startActivity(BatteryOpt.listIntent())
                                            } catch (_: Exception) {
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Allow in background") }
                            }
                            if (!running) {
                                OutlinedButton(
                                    onClick = {
                                        vm.startSteps()
                                        resumeTick++
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Start live counting now") }
                            }
                            OutlinedButton(
                                onClick = {
                                    try {
                                        ctx.startActivity(BatteryOpt.appInfoIntent(ctx))
                                    } catch (_: Exception) {
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Open app settings") }
                            Text(
                                "Xiaomi, Vivo, Oppo, Realme: in app settings also switch on Autostart and set Battery to No restrictions.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            MvCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ProgressRing(todaySteps.toFloat() / goal.coerceAtLeast(1), size = 170.dp, stroke = 14.dp, color = StepsTeal) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(formatSteps(todaySteps), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "of ${formatSteps(goal)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (todaySteps >= goal) "Goal reached. Well done!" else "${formatSteps(goal - todaySteps)} steps to go",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatPill(String.format(Locale.US, "%.2f km", km), "Distance (approx.)", Modifier.weight(1f))
                StatPill("$kcal", "Calories (approx.)", Modifier.weight(1f))
                StatPill("${(todaySteps * 100 / goal.coerceAtLeast(1)).coerceAtMost(999)}%", "Of goal", Modifier.weight(1f))
            }
            SectionTitle("Time-wise: steps by hour")
            var hourDay by remember { mutableIntStateOf(0) }
            val hourly = remember(today, hourDay, steps) { vm.stepsByHour(today - hourDay) }
            val hourPeak = peakHour(hourly)
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceChip("Today", hourDay == 0, { hourDay = 0 })
                ChoiceChip("Yesterday", hourDay == 1, { hourDay = 1 })
            }
            MvCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(14.dp)) {
                    HourBars(hourly, StepsTeal)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (hourPeak < 0) "No hourly data for this day yet. Hours fill in as you walk."
                        else "Most active around ${hourLabel(hourPeak)} (${formatSteps(hourly[hourPeak])} steps in that hour). Counted so far: ${formatSteps(hourly.sum())}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SectionTitle("Last 7 days")
            MvCard(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(14.dp)) {
                    WeekBars(
                        days = week,
                        values = weekValues,
                        color = StepsTeal,
                        goal = goal,
                        valueLabel = { if (it >= 1000) String.format(Locale.US, "%.1fk", it / 1000f) else "$it" },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Total this week: ${formatSteps(weekValues.sum())}  |  Best day: ${formatSteps(weekValues.maxOrNull() ?: 0)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = onHistory,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) { Text("Full history, highest and lowest") }
            Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    "Steps are counted by your phone's own sensor, even when the app is closed. With Live step counting on (Settings) the count and widget update within seconds; otherwise Flow adds them up every ~15 minutes. Counting starts from the moment you first allow the permission. Distance and calories are rough estimates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
