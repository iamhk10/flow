package com.x.myview.ui.vitality

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.theme.LocalDesign
import com.x.myview.ui.theme.NavMark
import com.x.myview.ui.theme.VitalityOrange

private class VTab(val label: String, val icon: ImageVector)

private val VTABS = listOf(
    VTab("Health", Icons.Rounded.Favorite),
    VTab("Workouts", Icons.Rounded.DirectionsRun),
    VTab("Devices", Icons.Rounded.Watch),
    VTab("Me", Icons.Rounded.Person),
)

/** Tab number (in the root's tab list) behind each of the four bar items. */
val VITALITY_TO_TAB = intArrayOf(0, 6, 7, 8)

fun vitalityPos(tab: Int): Int = when (tab) {
    6, 2 -> 1
    7 -> 2
    8, 4 -> 3
    else -> 0
}

/** Flat almond bar with four tabs; the chosen one turns orange. */
@Composable
fun VitalityNavBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val design = LocalDesign.current
    val shape = RoundedCornerShape(topStart = design.navRadius, topEnd = design.navRadius)
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(if (design.border) 1.dp else 0.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VTABS.forEachIndexed { i, t ->
                val on = i == selected
                val tint by animateColorAsState(
                    if (on) VitalityOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                    tween(220),
                    label = "vtab$i",
                )
                Column(
                    Modifier.weight(1f).bounceClick { onSelect(i) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (design.navMark == NavMark.PILL) {
                        // Samsung style: the chosen icon sits in a soft pill of the accent colour.
                        val pill by animateColorAsState(if (on) VitalityOrange.copy(alpha = 0.16f) else Color.Transparent, tween(240), label = "vpill$i")
                        Box(
                            Modifier.background(pill, RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) { Icon(t.icon, t.label, tint = tint, modifier = Modifier.size(26.dp)) }
                    } else {
                        Icon(t.icon, t.label, tint = tint, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(t.label, color = tint, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                    if (design.navMark == NavMark.DOT) {
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.size(4.dp).background(if (on) VitalityOrange else Color.Transparent, CircleShape))
                    }
                }
            }
        }
    }
}

/** Height of the bar (without the system navigation area). */
val VITALITY_BAR_HEIGHT = 68.dp
