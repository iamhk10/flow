package com.x.myview.ui.vitality

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.ui.components.bounceClick

/** White (dark: slate) rounded card used everywhere in the Vitality look. */
@Composable
fun VCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: androidx.compose.ui.graphics.Shape? = null,
    content: @Composable () -> Unit,
) {
    val design = com.x.myview.ui.theme.LocalDesign.current
    val s = shape ?: RoundedCornerShape(design.cardRadius)
    Box(
        modifier
            .then(if (onClick != null) Modifier.bounceClick(onClick) else Modifier)
            .clip(s)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, s)
            .then(if (design.border) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, s) else Modifier),
    ) { content() }
}

/** Concentric progress rings (outer first). Each value is 0..1 (more than 1 is shown as full). */
@Composable
fun VitalityRings(progress: List<Float>, colors: List<Color>, modifier: Modifier = Modifier, stroke: Float = 15f, gap: Float = 6f) {
    val shown = progress.mapIndexed { i, p ->
        val a by animateFloatAsState(p.coerceIn(0f, 1f), tween(1000, easing = FastOutSlowInEasing), label = "ring$i")
        a
    }
    Canvas(modifier) {
        val sw = stroke.dp.toPx()
        val g = gap.dp.toPx()
        for (i in shown.indices) {
            val inset = sw / 2 + i * (sw + g)
            val tl = Offset(inset, inset)
            val sz = Size(size.width - inset * 2, size.height - inset * 2)
            val c = colors[i % colors.size]
            drawArc(c.copy(alpha = 0.16f), -90f, 360f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            if (shown[i] > 0.004f) {
                drawArc(c, -90f, 360f * shown[i], false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
    }
}

/** A thin line chart without axes. Values are drawn left to right, scaled to the box. */
@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier, zigzag: Boolean = false) {
    Canvas(modifier) {
        if (values.size < 2) {
            drawLine(color.copy(alpha = 0.35f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3.dp.toPx(), StrokeCap.Round)
            return@Canvas
        }
        val lo = values.min()
        val hi = values.max()
        val span = if (hi - lo < 0.001f) 1f else hi - lo
        val path = Path()
        val pad = 4.dp.toPx()
        var px = 0f
        var py = 0f
        values.forEachIndexed { i, v ->
            val x = pad + (size.width - pad * 2) * i / (values.size - 1)
            val y = pad + (size.height - pad * 2) * (1f - (v - lo) / span)
            if (i == 0) path.moveTo(x, y)
            else if (zigzag) path.lineTo(x, y)
            else path.cubicTo((px + x) / 2, py, (px + x) / 2, y, x, y)
            px = x
            py = y
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Round tinted icon badge. */
@Composable
fun VBadge(icon: ImageVector, tint: Color, size: Int = 40) {
    Box(
        Modifier.size(size.dp).background(tint.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size((size * 0.55f).dp)) }
}

/** Opens the left menu (1: theme, font, key, widgets, feel, about) or the right one (2: goals, reminders, shortcuts). */
val LocalVitalityMenus = androidx.compose.runtime.staticCompositionLocalOf<(Int) -> Unit> { {} }

/**
 * Page title row: three-line button on the left (appearance menu), the title, optional actions, and a
 * gradient sparkle button on the right (everything else).
 */
@Composable
fun VTitle(title: String, sub: String? = null, actions: @Composable () -> Unit = {}) {
    val menus = LocalVitalityMenus.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).bounceClick { menus(1) }.background(scheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(androidx.compose.material.icons.Icons.Rounded.Menu, "Menu", tint = scheme.onSurface, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (sub != null) Text(sub.uppercase(), fontSize = 11.sp, letterSpacing = 1.4.sp, color = scheme.onSurfaceVariant, maxLines = 1)
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = scheme.onBackground, maxLines = 1)
        }
        actions()
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(42.dp)
                .bounceClick { menus(2) }
                .background(com.x.myview.ui.theme.NothingRed, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(androidx.compose.material.icons.Icons.Rounded.AutoAwesome, "Controls", tint = Color.White, modifier = Modifier.size(22.dp)) }
    }
}

/** A list row inside a card: badge, title, optional value line, chevron. */
@Composable
fun VRow(icon: ImageVector, tint: Color, title: String, sub: String? = null, value: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.bounceClick(onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VBadge(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun VDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 70.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Space the bottom bar needs, so lists can scroll clear of it. */
val VITALITY_BAR_SPACE = 92.dp

/** Kept for symmetry with Arrangement imports in callers. */
val VGap = Arrangement.spacedBy(12.dp)
