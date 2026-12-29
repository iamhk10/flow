package com.x.myview.ui.vitality

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.data.DesignStyle
import com.x.myview.data.ThemeMode
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.components.staggerIn
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.theme.DesignSpec
import com.x.myview.ui.theme.LocalDesign
import com.x.myview.ui.theme.designSpec

/** A small red dot, a label and a dotted line to the edge: the section heading of this screen. */
@Composable
private fun DotHeading(text: String, note: String? = null) {
    val scheme = MaterialTheme.colorScheme
    val lineColor = scheme.onSurface.copy(alpha = 0.22f)
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(scheme.primary, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold)
        if (note != null) {
            Spacer(Modifier.width(8.dp))
            Text(note, fontSize = 10.sp, letterSpacing = 1.2.sp, color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Canvas(Modifier.weight(1f).height(4.dp)) {
            drawLine(
                lineColor,
                Offset(0f, size.height / 2),
                Offset(size.width, size.height / 2),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 7.dp.toPx()), 0f),
            )
        }
    }
}

/** One design tile: a tiny picture of the style (page, card, accent, bar) and its name. */
@Composable
private fun DesignTile(spec: DesignSpec, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (selected) spec.accentLight else scheme.outlineVariant, tween(250), label = "tilering")
    val grow by animateFloatAsState(if (selected) 1f else 0.97f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "tilegrow")
    val shape = RoundedCornerShape(spec.cardRadius.coerceAtMost(26.dp))
    Column(
        modifier
            .scale(grow)
            .bounceClick(onClick)
            .background(scheme.surfaceContainerHigh, shape)
            .border(if (selected) 2.dp else 1.dp, ring, shape)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(104.dp)) {
            val r = (spec.cardRadius.toPx() * 0.5f).coerceAtMost(26.dp.toPx())
            drawRoundRect(spec.lightBg, Offset.Zero, size, CornerRadius(14.dp.toPx()))
            // a card
            drawRoundRect(
                spec.lightCard,
                Offset(size.width * 0.08f, size.height * 0.14f),
                Size(size.width * 0.84f, size.height * 0.46f),
                CornerRadius(r),
            )
            if (spec.border) {
                drawRoundRect(
                    spec.lightLine,
                    Offset(size.width * 0.08f, size.height * 0.14f),
                    Size(size.width * 0.84f, size.height * 0.46f),
                    CornerRadius(r),
                    style = Stroke(1.dp.toPx()),
                )
            }
            // title lines and the accent chip inside the card
            drawRoundRect(spec.lightInk, Offset(size.width * 0.16f, size.height * 0.24f), Size(size.width * 0.34f, 5.dp.toPx()), CornerRadius(3.dp.toPx()))
            drawRoundRect(spec.lightMuted.copy(alpha = 0.5f), Offset(size.width * 0.16f, size.height * 0.36f), Size(size.width * 0.5f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
            drawCircle(spec.accentLight, 9.dp.toPx(), Offset(size.width * 0.78f, size.height * 0.37f))
            // the bottom bar
            drawRoundRect(
                spec.lightCard,
                Offset(size.width * 0.08f, size.height * 0.72f),
                Size(size.width * 0.84f, size.height * 0.2f),
                CornerRadius(spec.navRadius.toPx() * 0.5f),
            )
            for (i in 0 until 4) {
                val cxx = size.width * (0.2f + i * 0.2f)
                val cyy = size.height * 0.82f
                val on = i == 0
                if (on && spec.navMark == com.x.myview.ui.theme.NavMark.PILL) {
                    drawRoundRect(spec.accentLight.copy(alpha = 0.2f), Offset(cxx - 14.dp.toPx(), cyy - 6.dp.toPx()), Size(28.dp.toPx(), 12.dp.toPx()), CornerRadius(6.dp.toPx()))
                }
                drawCircle(if (on) spec.accentLight else spec.lightMuted.copy(alpha = 0.5f), 3.5f.dp.toPx(), Offset(cxx, cyy))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(spec.style.label.uppercase(), fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ModeTile(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val design = LocalDesign.current
    val ring by animateColorAsState(if (selected) scheme.primary else scheme.outlineVariant, tween(250), label = "moderring")
    val shape = RoundedCornerShape(design.cardRadius.coerceAtMost(26.dp))
    Column(
        modifier
            .bounceClick(onClick)
            .background(scheme.surfaceContainerHigh, shape)
            .border(if (selected) 2.dp else 1.dp, ring, shape)
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (selected) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(10.dp))
        Text(label.uppercase(), fontSize = 12.sp, letterSpacing = 1.2.sp, color = if (selected) scheme.onSurface else scheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
    }
}

/** Theme and colours: pick the phone-maker design and the light or dark mode. */
@Composable
fun ThemeScreen(vm: MainViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val current = designSpec(s.design)

    Column(Modifier.fillMaxSize()) {
        BackHeader("Theme & Colors", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
        ) {
            DotHeading("DESIGN")
            val styles = DesignStyle.values().toList()
            styles.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).staggerIn(row), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { st ->
                        DesignTile(designSpec(st), s.design == st, Modifier.weight(1f)) { vm.updateSettings { it.copy(design = st) } }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            DotHeading("THEME MODE")
            val modes = listOf(
                Triple(ThemeMode.SYSTEM, "Follow system", Icons.Rounded.BrightnessAuto),
                Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                Triple(ThemeMode.AMOLED, "AMOLED", Icons.Rounded.Contrast),
            )
            modes.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { (m, label, icon) ->
                        ModeTile(icon, label, s.themeMode == m, Modifier.weight(1f)) { vm.updateSettings { it.copy(themeMode = m) } }
                    }
                }
            }

            DotHeading("COLOR PALETTE", "LOCKED IN ${current.style.label.uppercase()}")
            VCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 6.dp).size(8.dp).background(scheme.primary, CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Text(current.blurb, color = scheme.onSurfaceVariant, fontSize = 15.sp, lineHeight = 22.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(scheme.primary, scheme.background, scheme.surfaceContainerHigh, scheme.onBackground, scheme.secondary, scheme.tertiary).forEach { c ->
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .background(c, CircleShape)
                                    .border(1.dp, scheme.outlineVariant, CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Accent, background, card, text and the two helper colours. Each design keeps its own palette, so there is no separate colour picker.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}
