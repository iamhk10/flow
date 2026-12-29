package com.x.myview.ui.vitality

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.run.RouteStore
import com.x.myview.run.RunPoint
import com.x.myview.run.RunRecord
import com.x.myview.run.RunStore
import com.x.myview.run.distParts
import com.x.myview.run.paceTextSec
import com.x.myview.run.speedKmh
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.theme.LocalIsDark
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.ui.theme.VitalityRed
import com.x.myview.util.formatDuration
import java.util.Locale
import kotlin.math.cos

@Composable
fun RunDetailsScreen(at: Long, onBack: () -> Unit, onShare: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val rec = remember(at) { RunStore.all(ctx).firstOrNull { it.startedAt == at } }
    val route = remember(at) { RouteStore.load(ctx, at) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val title = when {
        rec == null -> "Details"
        rec.walk -> "Walking Details"
        rec.cycle -> "Cycling Details"
        else -> "Running Details"
    }
    Column(Modifier.fillMaxSize()) {
        BackHeader(title, onBack) {
            Box(
                Modifier.size(42.dp).bounceClick(onShare).background(scheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Share, "Share", tint = scheme.onSurface, modifier = Modifier.size(20.dp)) }
        }
        if (rec == null) {
            Text("This run is no longer in the history.", modifier = Modifier.padding(24.dp), color = scheme.onSurfaceVariant)
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            listOf("Movement Path", "Chart").forEachIndexed { i, name ->
                Column(Modifier.bounceClick { tab = i }.padding(vertical = 6.dp)) {
                    Text(
                        name,
                        fontSize = 16.sp,
                        fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium,
                        color = if (tab == i) VitalityOrange else scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(30.dp).height(3.dp).background(if (tab == i) VitalityOrange else Color.Transparent, RoundedCornerShape(2.dp)))
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
            if (tab == 0) {
                if (route.size >= 2) RunMapView(route, Modifier.fillMaxSize(), bottomPad = 250.dp) else RouteMap(route, Modifier.fillMaxSize())
                if (route.size < 2) {
                    Text(
                        "The path was not saved for this run (it was recorded before this version).",
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                SplitsChart(rec, Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, bottom = 250.dp, top = 16.dp))
            }
            // The card rises in with a soft spring once the screen is open.
            val rise = remember(at) { Animatable(0f) }
            LaunchedEffect(at) {
                delay(250)
                rise.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))
            }
            StatsCard(
                rec,
                Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        translationY = (1f - rise.value) * 220.dp.toPx()
                        alpha = rise.value.coerceIn(0f, 1f)
                    }
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun StatsCard(rec: RunRecord, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shownM by animateFloatAsState(rec.distanceM, tween(1400, delayMillis = 400, easing = FastOutSlowInEasing), label = "distCount")
    val p = distParts(shownM)
    VCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(p.first, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text(p.second, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
            }
            Text(runDateText(rec.startedAt), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Mini(Icons.Rounded.Timer, formatDuration(rec.durationSec), "Duration")
                Mini(Icons.Rounded.LocalFireDepartment, "${rec.calories}", "kcal")
                Mini(Icons.Rounded.Speed, String.format(Locale.US, "%.1f", speedKmh(rec.avgSpeedMs)), "Avg km/h")
            }
        }
    }
}

@Composable
private fun Mini(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = VitalityOrange, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** An offline "map": soft street-like lines behind the real GPS path, with a start runner pin and an end flag. */
@Composable
fun RouteMap(points: List<RunPoint>, modifier: Modifier = Modifier, bottomPad: Int = 250) {
    val dark = LocalIsDark.current
    val bg = if (dark) Color(0xFF1E2227) else Color(0xFFEAEEE9)
    val street = if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.9f)
    val park = if (dark) Color(0xFF1F2E24) else Color(0xFFD7E8D2)
    Canvas(modifier) {
        drawRect(bg)
        // Pretend streets and a park so the path has something to sit on.
        val step = 70.dp.toPx()
        var x = -20.dp.toPx()
        var k = 0
        while (x < size.width + step) {
            drawLine(street, Offset(x, 0f), Offset(x + 40.dp.toPx() * (if (k % 2 == 0) 1 else -1), size.height), 9.dp.toPx())
            x += step * (1.1f + (k % 3) * 0.25f)
            k++
        }
        var y = 30.dp.toPx()
        k = 0
        while (y < size.height + step) {
            drawLine(street, Offset(0f, y), Offset(size.width, y + 26.dp.toPx() * (if (k % 2 == 0) 1 else -1)), 7.dp.toPx())
            y += step * (0.95f + (k % 3) * 0.3f)
            k++
        }
        drawRoundRect(park, Offset(size.width * 0.06f, size.height * 0.08f), androidx.compose.ui.geometry.Size(size.width * 0.28f, size.height * 0.16f), androidx.compose.ui.geometry.CornerRadius(26.dp.toPx()))

        if (points.size < 2) return@Canvas
        val midLat = points.map { it.lat }.average()
        val kx = cos(Math.toRadians(midLat)).toFloat()
        val xs = points.map { (it.lon * kx).toFloat() }
        val ys = points.map { (-it.lat).toFloat() }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val spanX = (maxX - minX).coerceAtLeast(1e-6f)
        val spanY = (maxY - minY).coerceAtLeast(1e-6f)
        val padH = 36.dp.toPx()
        val padTop = 36.dp.toPx()
        val padBottom = bottomPad.dp.toPx().coerceAtMost(size.height * 0.55f)
        val w = size.width - padH * 2
        val h = (size.height - padTop - padBottom).coerceAtLeast(60f)
        val scale = minOf(w / spanX, h / spanY)
        val offX = padH + (w - spanX * scale) / 2
        val offY = padTop + (h - spanY * scale) / 2
        fun px(i: Int) = Offset(offX + (xs[i] - minX) * scale, offY + (ys[i] - minY) * scale)

        val path = Path()
        for (i in points.indices) {
            val o = px(i)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        drawPath(path, Color.White, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, VitalityOrange, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val s = px(0)
        val e = px(points.lastIndex)
        drawCircle(Color.White, 14.dp.toPx(), s)
        drawCircle(VitalityGreen, 10.dp.toPx(), s)
        drawCircle(Color.White, 5.dp.toPx(), s)
        // End flag: a pole and a red pennant.
        drawLine(Color(0xFF444444), e, Offset(e.x, e.y - 30.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        val flag = Path().apply {
            moveTo(e.x, e.y - 30.dp.toPx()); lineTo(e.x + 20.dp.toPx(), e.y - 24.dp.toPx()); lineTo(e.x, e.y - 17.dp.toPx()); close()
        }
        drawPath(flag, VitalityRed)
        drawCircle(Color.White, 6.dp.toPx(), e)
        drawCircle(VitalityRed, 4.dp.toPx(), e)
    }
}

/** Time per kilometre as bars: a shorter bar is a faster kilometre. */
@Composable
private fun SplitsChart(rec: RunRecord, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Text("Pace per kilometre", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        if (rec.splits.isEmpty()) {
            Text("Go past 1 km to see a pace chart.", color = scheme.onSurfaceVariant)
            return
        }
        val max = rec.splits.max().toFloat()
        val best = rec.splits.min()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rec.splits.take(12).forEachIndexed { i, sec ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", modifier = Modifier.width(26.dp), color = scheme.onSurfaceVariant, fontSize = 13.sp)
                    Box(Modifier.weight(1f).height(16.dp).background(scheme.onSurface.copy(alpha = 0.06f), RoundedCornerShape(8.dp))) {
                        Box(
                            Modifier
                                .fillMaxWidth(sec / max)
                                .height(16.dp)
                                .background(if (sec == best) VitalityGreen else VitalityOrange, RoundedCornerShape(8.dp)),
                        )
                    }
                    Text(paceTextSec(sec), modifier = Modifier.padding(start = 10.dp).width(56.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
