package com.x.myview.ui.vitality

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.run.RunPreset
import com.x.myview.run.RunRecord
import com.x.myview.run.RunTracker
import com.x.myview.run.distParts
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.theme.LocalBottomInset
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.util.formatDuration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MODES = listOf("Running", "Cycling", "Walking", "Rope Skipping")

fun runDateText(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()))

private fun matchesMode(r: RunRecord, mode: Int): Boolean = when (mode) {
    0 -> !r.walk && !r.cycle
    1 -> r.cycle
    2 -> r.walk
    else -> false
}

@Composable
fun VitalityWorkouts(vm: MainViewModel, onOpen: (String) -> Unit, onGoTab: (Int) -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val runs = rememberRuns()
    val scheme = MaterialTheme.colorScheme
    val mine = runs.filter { matchesMode(it, mode) }
    val totalM = mine.sumOf { it.distanceM.toDouble() }.toFloat()
    val parts = distParts(totalM)

    fun go(auto: Boolean) {
        if (mode == 3) {
            onOpen("lib:skipping")
            return
        }
        RunPreset.mode = when (mode) { 0 -> 0; 1 -> 2; else -> 1 }
        RunPreset.autoStart = auto && !RunTracker.isActive()
        onOpen("run")
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = LocalBottomInset.current + 12.dp),
    ) {
        VTitle("Workouts")
        // Mode tabs with an orange underline on the chosen one.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            MODES.forEachIndexed { i, name ->
                Column(
                    Modifier.bounceClick { mode = i }.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        name,
                        fontSize = 15.sp,
                        fontWeight = if (i == mode) FontWeight.Bold else FontWeight.Medium,
                        color = if (i == mode) VitalityOrange else scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .width(26.dp)
                            .height(3.dp)
                            .background(if (i == mode) VitalityOrange else Color.Transparent, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }

        VCard(Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
            Box(Modifier.fillMaxWidth()) {
                IsoCity(VitalityOrange, Modifier.fillMaxWidth().height(250.dp))
                Column(Modifier.padding(20.dp)) {
                    if (mode == 3) {
                        Text("Rope skipping", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Count your jumps in the exercise guide", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    } else {
                        Text(
                            listOf("Total Running Distance", "Total Cycling Distance", "Total Walking Distance")[mode.coerceIn(0, 2)],
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(parts.first, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Text(parts.second, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        Text("${mine.size} sessions", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Big green play button.
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            PlayButton { go(true) }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .bounceClick { go(false) }
                    .border(BorderStroke(1.5.dp, VitalityOrange), RoundedCornerShape(26.dp)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Flag, null, tint = VitalityOrange, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Set Goals", color = VitalityOrange, fontWeight = FontWeight.Bold)
            }
            Row(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .bounceClick { onGoTab(2) }
                    .border(BorderStroke(1.5.dp, scheme.outlineVariant), RoundedCornerShape(26.dp)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.FitnessCenter, null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Exercises", fontWeight = FontWeight.Bold)
            }
        }

        if (mine.isNotEmpty()) {
            Text(
                "Recent",
                modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
            )
            VCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Column {
                    mine.take(6).forEachIndexed { i, r ->
                        if (i > 0) VDivider()
                        val p = distParts(r.distanceM)
                        VRow(
                            if (r.walk) Icons.Rounded.DirectionsWalk else if (r.cycle) Icons.Rounded.DirectionsBike else Icons.Rounded.DirectionsRun,
                            VitalityOrange,
                            "${p.first} ${p.second}",
                            runDateText(r.startedAt),
                            formatDuration(r.durationSec),
                        ) { onOpen("rundetails:${r.startedAt}") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayButton(onClick: () -> Unit) {
    val t = rememberInfiniteTransition(label = "play")
    val halo by t.animateFloat(1f, 1.25f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "halo")
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(128.dp).scale(halo).background(VitalityGreen.copy(alpha = 0.16f), CircleShape))
        Box(
            Modifier
                .size(106.dp)
                .bounceClick(onClick)
                .background(Brush.verticalGradient(listOf(VitalityGreen, VitalityGreen)), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.PlayArrow, "Start", tint = Color.White, modifier = Modifier.size(58.dp)) }
    }
}

/** A faint isometric block city, drawn behind the distance card like in a map app. */
@Composable
private fun IsoCity(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        fun block(cx: Float, cy: Float, w: Float, h: Float, a: Float) {
            val top = Path().apply {
                moveTo(cx, cy - w / 2 - h); lineTo(cx + w, cy - h); lineTo(cx, cy + w / 2 - h); lineTo(cx - w, cy - h); close()
            }
            val left = Path().apply {
                moveTo(cx - w, cy - h); lineTo(cx, cy + w / 2 - h); lineTo(cx, cy + w / 2); lineTo(cx - w, cy); close()
            }
            val right = Path().apply {
                moveTo(cx + w, cy - h); lineTo(cx, cy + w / 2 - h); lineTo(cx, cy + w / 2); lineTo(cx + w, cy); close()
            }
            drawPath(left, color.copy(alpha = a * 0.55f))
            drawPath(right, color.copy(alpha = a * 0.8f))
            drawPath(top, color.copy(alpha = a * 0.35f))
        }
        val u = size.width / 100f
        val base = size.height - 20.dp.toPx()
        block(14 * u, base - 30.dp.toPx(), 16 * u, 30.dp.toPx(), 0.10f)
        block(32 * u, base - 8.dp.toPx(), 14 * u, 60.dp.toPx(), 0.12f)
        block(52 * u, base - 36.dp.toPx(), 15 * u, 38.dp.toPx(), 0.09f)
        block(72 * u, base - 4.dp.toPx(), 16 * u, 80.dp.toPx(), 0.13f)
        block(90 * u, base - 40.dp.toPx(), 13 * u, 26.dp.toPx(), 0.09f)
        block(60 * u, base + 10.dp.toPx(), 12 * u, 20.dp.toPx(), 0.08f)
        // A winding path across the blocks.
        val path = Path().apply {
            moveTo(0f, base + 6.dp.toPx())
            cubicTo(size.width * 0.3f, base - 30.dp.toPx(), size.width * 0.55f, base + 30.dp.toPx(), size.width, base - 10.dp.toPx())
        }
        drawPath(path, color.copy(alpha = 0.18f), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawCircle(color.copy(alpha = 0.25f), 5.dp.toPx(), Offset(size.width * 0.9f, base - 14.dp.toPx()))
    }
}
