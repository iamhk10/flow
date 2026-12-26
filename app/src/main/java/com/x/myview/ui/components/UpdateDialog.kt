package com.x.myview.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.x.myview.util.UpdateChecker
import com.x.myview.util.UpdateInfo

/** "New update available" pop-up: orange header with a pulsing rocket, the release notes, and three choices. */
@Composable
fun UpdateDialog(info: UpdateInfo, installed: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val pulse = rememberInfiniteTransition(label = "rocket")
    val s by pulse.animateFloat(
        1f, 1.14f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rocketScale",
    )
    val glow by pulse.animateFloat(
        0.25f, 0.6f,
        infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "rocketGlow",
    )
    val shape = RoundedCornerShape(30.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(scheme.surfaceContainerHigh),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(com.x.myview.ui.theme.nothingHeroBrush())
                    .padding(vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(92.dp)
                        .scale(s)
                        .background(Color.White.copy(alpha = glow), CircleShape),
                )
                Box(
                    Modifier
                        .size(68.dp)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.RocketLaunch, null, tint = com.x.myview.ui.theme.NothingRed, modifier = Modifier.size(36.dp))
                }
            }
            Column(Modifier.padding(horizontal = 22.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("New update available", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "v$installed",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Text("  →  ", color = scheme.onSurfaceVariant)
                    Text(
                        "v${info.version}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(com.x.myview.ui.theme.NothingRed).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (info.sizeMb > 0f) {
                    Spacer(Modifier.height(6.dp))
                    Text("%.1f MB".format(java.util.Locale.US, info.sizeMb), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
                if (info.notes.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(scheme.onSurface.copy(alpha = 0.05f))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                    ) {
                        Text("What’s new", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = com.x.myview.ui.theme.NothingRed)
                        Spacer(Modifier.height(6.dp))
                        Text(info.notes, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        val url = info.apkUrl.ifBlank { info.pageUrl }
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = com.x.myview.ui.theme.NothingRed, contentColor = Color.White),
                    shape = RoundedCornerShape(26.dp),
                ) { Text(if (info.apkUrl.isBlank()) "Open release page" else "Update now", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onDismiss) { Text("Later") }
                    TextButton(onClick = {
                        UpdateChecker.skip(ctx, info.version)
                        onDismiss()
                    }) { Text("Skip this version", color = scheme.onSurfaceVariant) }
                }
            }
        }
    }
}
