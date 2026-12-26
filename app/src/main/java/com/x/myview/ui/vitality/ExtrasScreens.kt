package com.x.myview.ui.vitality

import android.content.Context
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.data.ProfileStore
import com.x.myview.domain.bestStreak
import com.x.myview.domain.longestDayStreak
import com.x.myview.domain.waterByDay
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.MiniBar
import com.x.myview.ui.components.ProgressRing
import com.x.myview.ui.components.hourLabel
import com.x.myview.ui.components.peakHour
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.screens.ChoiceChip
import com.x.myview.ui.theme.VitalityAmber
import com.x.myview.ui.theme.VitalityBlue
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.ui.theme.VitalityRed
import com.x.myview.ui.theme.VitalityViolet
import com.x.myview.util.formatMl
import com.x.myview.util.formatSteps
import com.x.myview.util.niceDate
import com.x.myview.util.weekStart
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

private fun paceText(secPerKm: Float): String {
    val s = secPerKm.toInt()
    return String.format(Locale.US, "%d:%02d /km", s / 60, s % 60)
}

private fun kmText(m: Float): String = String.format(Locale.US, "%.2f km", m / 1000f)

// ---------------------------------------------------------------------------------------------
//  Personal records
// ---------------------------------------------------------------------------------------------

@Composable
fun RecordsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val today by vm.today.collectAsState()
    val steps by vm.steps.collectAsState()
    val water by vm.waterLogs.collectAsState()
    val exLogs by vm.exerciseLogs.collectAsState()
    val habits by vm.habits.collectAsState()
    val habitDone by vm.habitDone.collectAsState()
    val settings by vm.settings.collectAsState()
    val runs = rememberRuns()
    val scheme = MaterialTheme.colorScheme

    val bestSteps = steps.maxByOrNull { it.value }
    val waterDays = waterByDay(water)
    val bestWater = waterDays.maxByOrNull { it.value }
    val stepStreak = longestDayStreak(steps.filter { it.value >= settings.stepGoal }.keys)
    val longest = runs.maxByOrNull { it.distanceM }
    val fastest = runs.filter { !it.cycle && it.distanceM >= 1000f }.minByOrNull { it.durationSec / (it.distanceM / 1000f) }
    val longestTime = runs.maxByOrNull { it.durationSec }
    val weeks = runs.groupBy { weekStart(dayOf(it.startedAt)) }.mapValues { e -> e.value.sumOf { it.distanceM.toDouble() }.toFloat() }
    val bestWeek = weeks.maxByOrNull { it.value }
    val repsByDay = exLogs.groupBy { it.day }.mapValues { e -> e.value.sumOf { it.amount } }
    val bestReps = repsByDay.maxByOrNull { it.value }
    val habitBest = habits.maxOfOrNull { bestStreak(it.days, habitDone[it.id] ?: emptySet(), today) } ?: 0
    val totalM = runs.sumOf { it.distanceM.toDouble() }.toFloat()

    val prefs = remember { ctx.getSharedPreferences("myview_extras", Context.MODE_PRIVATE) }
    var goal by remember { mutableIntStateOf(prefs.getInt("weeklyKm", 20)) }
    val ws = weekStart(today)
    val weekM = runs.filter { dayOf(it.startedAt) in ws..(ws + 6) }.sumOf { it.distanceM.toDouble() }.toFloat()

    Column(Modifier.fillMaxSize()) {
        BackHeader("Personal records", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            VCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Weekly distance goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(String.format(Locale.US, "%.1f / %d km", weekM / 1000f, goal), fontWeight = FontWeight.Bold, color = VitalityOrange)
                    }
                    MiniBar(weekM / 1000f / goal.coerceAtLeast(1), VitalityOrange, Modifier.padding(top = 10.dp), height = 8.dp)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { goal = (goal - 5).coerceAtLeast(5); prefs.edit().putInt("weeklyKm", goal).apply() }) { Text("-5 km") }
                        OutlinedButton(onClick = { goal = (goal + 5).coerceAtMost(500); prefs.edit().putInt("weeklyKm", goal).apply() }) { Text("+5 km") }
                        Text("walk + run + ride", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
            Text("Best ever", modifier = Modifier.padding(start = 22.dp, top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Column {
                    VRow(Icons.Rounded.DirectionsRun, VitalityOrange, "Most steps in a day", bestSteps?.let { niceDate(it.key) } ?: "No data yet", bestSteps?.let { formatSteps(it.value) } ?: "--")
                    VDivider()
                    VRow(Icons.Rounded.LocalFireDepartment, VitalityRed, "Step goal streak", "Days in a row you hit your goal", "$stepStreak days")
                    VDivider()
                    VRow(Icons.Rounded.WaterDrop, VitalityBlue, "Most water in a day", bestWater?.let { niceDate(it.key) } ?: "No data yet", bestWater?.let { formatMl(it.value) } ?: "--")
                    VDivider()
                    VRow(Icons.Rounded.TaskAlt, VitalityGreen, "Longest habit streak", null, "$habitBest days")
                    VDivider()
                    VRow(Icons.Rounded.FitnessCenter, VitalityAmber, "Most reps in a day", bestReps?.let { niceDate(it.key) } ?: "No data yet", bestReps?.value?.toString() ?: "--")
                }
            }
            Text("Run, walk and ride", modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Column {
                    VRow(Icons.Rounded.EmojiEvents, VitalityOrange, "Longest distance", longest?.let { niceDate(dayOf(it.startedAt)) } ?: "No sessions yet", longest?.let { kmText(it.distanceM) } ?: "--")
                    VDivider()
                    VRow(Icons.Rounded.Speed, VitalityGreen, "Fastest pace (1 km or more)", fastest?.let { niceDate(dayOf(it.startedAt)) } ?: "Walk or run at least 1 km", fastest?.let { paceText(it.durationSec / (it.distanceM / 1000f)) } ?: "--")
                    VDivider()
                    VRow(Icons.Rounded.Timer, VitalityBlue, "Longest session", longestTime?.let { niceDate(dayOf(it.startedAt)) } ?: "No sessions yet", longestTime?.let { "${it.durationSec / 60} min" } ?: "--")
                    VDivider()
                    VRow(Icons.Rounded.TrendingUp, VitalityAmber, "Best week", bestWeek?.let { "Week of " + niceDate(it.key) } ?: "No sessions yet", bestWeek?.let { kmText(it.value) } ?: "--")
                    VDivider()
                    VRow(Icons.Rounded.AutoGraph, VitalityOrange, "All time", "${runs.size} sessions (last 100 are kept)", kmText(totalM))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Insights and smart goals
// ---------------------------------------------------------------------------------------------

private class Insight(val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color, val title: String, val text: String)

@Composable
fun InsightsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val today by vm.today.collectAsState()
    val steps by vm.steps.collectAsState()
    val water by vm.waterLogs.collectAsState()
    val weights by vm.weightLogs.collectAsState()
    val sleep by vm.sleepLogs.collectAsState()
    val moods by vm.moodLogs.collectAsState()
    val habits by vm.habits.collectAsState()
    val habitDone by vm.habitDone.collectAsState()
    val settings by vm.settings.collectAsState()
    val profile by ProfileStore.profile.collectAsState()
    val runs = rememberRuns()
    val scheme = MaterialTheme.colorScheme

    val list = remember(today, steps, water, weights, sleep, moods, habits, habitDone, runs, settings) {
        val out = ArrayList<Insight>()
        fun sumSteps(from: Long, to: Long) = (from..to).sumOf { steps[it] ?: 0 }
        val thisWeek = sumSteps(today - 6, today)
        val lastWeek = sumSteps(today - 13, today - 7)
        if (lastWeek > 0 && thisWeek > 0) {
            val pct = (thisWeek - lastWeek) * 100 / lastWeek
            out += Insight(Icons.Rounded.DirectionsRun, VitalityOrange, "Steps this week",
                if (pct >= 0) "You walked $pct% more than the week before (${formatSteps(thisWeek)} vs ${formatSteps(lastWeek)})."
                else "You walked ${-pct}% less than the week before (${formatSteps(thisWeek)} vs ${formatSteps(lastWeek)}). A short evening walk brings it back.")
        }
        // Best weekday for steps over the last 8 weeks.
        val byDow = (today - 55..today).filter { (steps[it] ?: 0) > 0 }.groupBy { LocalDate.ofEpochDay(it).dayOfWeek }
        if (byDow.size >= 4 && byDow.values.sumOf { it.size } >= 14) {
            val best = byDow.maxByOrNull { e -> e.value.sumOf { steps[it] ?: 0 } / e.value.size }
            if (best != null) out += Insight(Icons.Rounded.Schedule, VitalityGreen, "Your best day",
                "You walk the most on ${best.key.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())}s, about ${formatSteps(best.value.sumOf { steps[it] ?: 0 } / best.value.size)} steps on average.")
        }
        // Most active hour over the last 7 days.
        val hours = IntArray(24)
        for (d in today - 6..today) vm.stepsByHour(d).forEachIndexed { h, v -> hours[h] += v }
        val ph = peakHour(hours)
        if (ph >= 0) out += Insight(Icons.Rounded.Schedule, VitalityBlue, "Most active time", "Most of your steps this week came around ${hourLabel(ph)}.")
        // Water.
        val byDay = waterByDay(water)
        val wThis = (today - 6..today).sumOf { byDay[it] ?: 0 }
        val daysHit = (today - 6..today).count { (byDay[it] ?: 0) >= settings.waterGoalMl }
        if (wThis > 0) out += Insight(Icons.Rounded.WaterDrop, VitalityBlue, "Hydration",
            "You hit your water goal on $daysHit of the last 7 days and drank ${formatMl(wThis / 7)} a day on average.")
        // Weight trend over 30 days.
        val w30 = weights.filter { it.day >= today - 30 }.sortedBy { it.day }
        if (w30.size >= 2) {
            val d = w30.last().kg - w30.first().kg
            out += Insight(Icons.Rounded.MonitorWeight, VitalityGreen, "Weight trend",
                String.format(Locale.US, "Your weight changed by %+.1f kg over the last %d days.", d, (w30.last().day - w30.first().day).toInt().coerceAtLeast(1)))
        }
        // Sleep.
        val s7 = sleep.filter { it.day >= today - 6 }
        if (s7.size >= 3) {
            val avg = s7.sumOf { it.minutes } / s7.size
            val goalMin = settings.sleepGoalMin
            out += Insight(Icons.Rounded.Bedtime, VitalityViolet, "Sleep",
                "You slept ${avg / 60}h ${avg % 60}m on average this week. " + if (avg >= goalMin) "That meets your goal." else "That is ${(goalMin - avg)} minutes short of your goal each night.")
        }
        // Mood.
        val m7 = moods.filter { it.day >= today - 6 }
        if (m7.size >= 3) out += Insight(Icons.Rounded.Mood, VitalityAmber, "Mood",
            String.format(Locale.US, "Your mood averaged %.1f out of 5 this week.", m7.sumOf { it.mood }.toFloat() / m7.size))
        // Habits.
        val planned = (today - 6..today).sumOf { d -> habits.count { h -> !h.archived && com.x.myview.util.isScheduled(h.days, d) } }
        val done = habitDone.values.sumOf { set -> set.count { it in today - 6..today } }
        if (planned > 0) out += Insight(Icons.Rounded.TaskAlt, VitalityOrange, "Habit consistency",
            "You completed ${(done * 100 / planned).coerceAtMost(100)}% of your planned habits in the last 7 days.")
        // Rest day suggestion.
        val activeRecent = (today - 2..today).count { d -> runs.any { dayOf(it.startedAt) == d } }
        if (activeRecent == 3) out += Insight(Icons.Rounded.LocalFireDepartment, VitalityRed, "Rest day?", "You were active three days in a row. A lighter day helps your body recover.")
        out
    }

    // Suggested goals.
    val active = (today - 13..today).map { steps[it] ?: 0 }.filter { it > 500 }
    val suggestedSteps = if (active.size >= 4) ((active.average() * 1.1 / 500).toInt() * 500).coerceIn(3000, 20000) else 0
    val kg = profile.weightKg.takeIf { it > 0f } ?: weights.maxByOrNull { it.day }?.kg ?: 0f
    val suggestedWater = if (kg > 0f) ((kg * 35f / 50f).toInt() * 50).coerceIn(1500, 4500) else 0

    Column(Modifier.fillMaxSize()) {
        BackHeader("Insights", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            if (suggestedSteps > 0 || suggestedWater > 0) {
                Text("Smart goals", modifier = Modifier.padding(start = 22.dp, top = 8.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (suggestedSteps > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Step goal: ${formatSteps(suggestedSteps)}", fontWeight = FontWeight.Bold)
                                    Text("A little above your last two weeks. Now ${formatSteps(settings.stepGoal)}.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { vm.updateSettings { it.copy(stepGoal = suggestedSteps) } },
                                    enabled = settings.stepGoal != suggestedSteps,
                                    colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                                ) { Text("Use") }
                            }
                        }
                        if (suggestedWater > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Water goal: ${formatMl(suggestedWater)}", fontWeight = FontWeight.Bold)
                                    Text("About 35 ml for every kg of your weight. Now ${formatMl(settings.waterGoalMl)}.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { vm.updateSettings { it.copy(waterGoalMl = suggestedWater) } },
                                    enabled = settings.waterGoalMl != suggestedWater,
                                    colors = ButtonDefaults.buttonColors(containerColor = VitalityBlue, contentColor = Color.White),
                                ) { Text("Use") }
                            }
                        }
                    }
                }
            }
            Text("What your data says", modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
            if (list.isEmpty()) {
                Text(
                    "Keep logging for a few days. Insights about your steps, water, sleep, weight, mood and habits show up here.",
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    color = scheme.onSurfaceVariant,
                )
            }
            list.forEach { ins ->
                VCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        VBadge(ins.icon, ins.tint, 42)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(ins.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(ins.text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Text(
                "Insights are worked out on your phone from what you logged. They are simple trends, not medical advice.",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Fasting timer
// ---------------------------------------------------------------------------------------------

@Composable
fun FastingScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("myview_fast", Context.MODE_PRIVATE) }
    var start by remember { mutableLongStateOf(prefs.getLong("start", 0L)) }
    var goalH by remember { mutableIntStateOf(prefs.getInt("goalH", 16)) }
    var history by mutableStateOfHistory(prefs.getString("history", null))
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15_000L)
            value = System.currentTimeMillis()
        }
    }
    val scheme = MaterialTheme.colorScheme
    val fasting = start > 0L
    val elapsedMin = if (fasting) ((now - start) / 60_000L).toInt().coerceAtLeast(0) else 0
    val progress = elapsedMin / (goalH * 60f)
    val stage = when {
        !fasting -> "Choose a goal and start when your last meal ends."
        elapsedMin < 4 * 60 -> "Just ate: your body is still digesting."
        elapsedMin < 12 * 60 -> "Early fasting: blood sugar settles."
        elapsedMin < 16 * 60 -> "Getting into the fasting zone."
        else -> "Well into your fast. Drink water and break it gently."
    }

    Column(Modifier.fillMaxSize()) {
        BackHeader("Fasting timer", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            ProgressRing(progress.coerceIn(0f, 1f), size = 220.dp, stroke = 16.dp, color = VitalityOrange) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (fasting) "${elapsedMin / 60}h ${elapsedMin % 60}m" else "${goalH}h",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 38.sp, fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                    Text(if (fasting) "of ${goalH}h goal" else "goal", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            Text(stage, modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp), textAlign = TextAlign.Center, color = scheme.onSurfaceVariant)
            if (!fasting) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(12, 14, 16, 18, 20).forEach { h -> ChoiceChip("${h}h", goalH == h, { goalH = h; prefs.edit().putInt("goalH", h).apply() }) }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { start = System.currentTimeMillis(); prefs.edit().putLong("start", start).apply() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                ) { Text("Start fast") }
            } else {
                Button(
                    onClick = {
                        val end = System.currentTimeMillis()
                        history = (listOf(start to end) + history).take(8)
                        prefs.edit().putLong("start", 0L).putString("history", encodeHistory(history)).apply()
                        start = 0L
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                ) { Text("End fast") }
                TextButton(onClick = { start = 0L; prefs.edit().putLong("start", 0L).apply() }) { Text("Cancel without saving") }
            }
            if (history.isNotEmpty()) {
                Text("Recent fasts", modifier = Modifier.align(Alignment.Start).padding(start = 22.dp, top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    Column {
                        history.forEachIndexed { i, (s, e) ->
                            if (i > 0) VDivider()
                            val min = ((e - s) / 60_000L).toInt()
                            VRow(Icons.Rounded.Timer, VitalityOrange, "${min / 60}h ${min % 60}m", niceDate(com.x.myview.ui.vitality.dayOf(s)), if (min >= 16 * 60) "16h+" else null)
                        }
                    }
                }
            }
            Text(
                "Fasting is not right for everyone. Skip it if you are pregnant, under 18, diabetic, underweight or have an eating disorder, and talk to a doctor first if you take medicine. This timer is a simple clock, not medical advice.",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

private fun encodeHistory(list: List<Pair<Long, Long>>): String = JSONArray().also { a ->
    list.forEach { a.put(JSONObject().put("s", it.first).put("e", it.second)) }
}.toString()

@Composable
private fun mutableStateOfHistory(raw: String?): androidx.compose.runtime.MutableState<List<Pair<Long, Long>>> =
    androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            try {
                val a = JSONArray(raw ?: "[]")
                (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getLong("s") to o.getLong("e") } }
            } catch (_: Exception) {
                emptyList()
            },
        )
    }
