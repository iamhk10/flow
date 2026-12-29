package com.x.myview.ui.vitality

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.R
import com.x.myview.ui.components.UpdateDialog
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.components.staggerIn
import com.x.myview.ui.screens.BackHeader
import com.x.myview.util.UpdateChecker
import com.x.myview.util.UpdateInfo
import kotlinx.coroutines.launch

private class MoreApp(val name: String, val desc: String, val repo: String, val hasRelease: Boolean, val color: Color)

private val MORE_APPS = listOf(
    MoreApp("Bit", "A private budget tracker. Every bit counts.", "Bit", true, Color(0xFF2BE0AE)),
    MoreApp("Spinn", "A clean, fast music player.", "spinn", true, Color(0xFF7C5CFF)),
    MoreApp("xPlayer", "Offline music player for your own library.", "xPlayer", true, Color(0xFFFF5470)),
    MoreApp("Rush-Gate", "Logic Gate Rush: a fast puzzle game for logic lovers.", "Rush-Gate", true, Color(0xFFFFB02E)),
    MoreApp("MyDairy", "Another project by ΣTΣЯПITY.", "MyDairy", false, Color(0xFF4DA3FF)),
    MoreApp("PayMate", "Another project by ΣTΣЯПITY.", "PayMate", false, Color(0xFF21C38B)),
    MoreApp("VoltKit", "Another project by ΣTΣЯПITY.", "VoltKit", false, Color(0xFFFFD93D)),
    MoreApp("BuildMyCV", "Another project by ΣTΣЯПITY.", "BuildMyCV", false, Color(0xFFE05CFF)),
    MoreApp("CallBreak", "Another project by ΣTΣЯПITY.", "CallBreak.com", false, Color(0xFFFF7A59)),
)

private fun openLink(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(ctx, "No app found to open the link", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun AboutPill(text: String, icon: ImageVector, filled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .bounceClick(onClick)
            .background(if (filled) scheme.primary else scheme.surfaceContainerHighest, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (filled) scheme.onPrimary else scheme.onSurface, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = if (filled) scheme.onPrimary else scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** About: the app, its developer, an update check and the other apps by the same developer. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    val installed = remember { UpdateChecker.installedVersion(ctx) }

    // The logo pops in with a little bounce.
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }

    Column(Modifier.fillMaxSize()) {
        BackHeader("About", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painterResource(R.drawable.logo_full),
                    contentDescription = "App logo",
                    modifier = Modifier.size(104.dp).scale(pop.value).clip(RoundedCornerShape(30.dp)),
                )
                Spacer(Modifier.height(14.dp))
                Text(ctx.getString(R.string.app_name), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("Move more. Track everything.", color = scheme.onSurfaceVariant, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Version $installed",
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(scheme.surfaceContainerHigh, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            VCard(Modifier.fillMaxWidth().staggerIn(0)) {
                Column(Modifier.padding(18.dp)) {
                    Text("About", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A private health companion. Track habits, workouts, water, steps, sleep, weight and mood, record runs, walks and rides with a satellite map, and see your progress in clear reports. Every feature is free.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    listOf(
                        "Works offline; the internet is used for updates, map pictures and the optional AI coach",
                        "No ads, no sign-up, no tracking",
                        "Your data stays on this phone",
                        "Back up and restore everything with one file",
                    ).forEach { Text("•  $it", fontSize = 14.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            }
            Spacer(Modifier.height(14.dp))

            VCard(Modifier.fillMaxWidth().staggerIn(1)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Developer", color = scheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("ΣTΣЯПITY", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = scheme.primary)
                    }
                    AboutPill("GitHub", Icons.Rounded.Code, false) { openLink(ctx, "https://github.com/iamhk10") }
                }
            }
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AboutPill(if (checking) "Checking..." else "Check for updates", Icons.Rounded.SystemUpdate, false) {
                    if (!checking) {
                        checking = true
                        scope.launch {
                            val info = UpdateChecker.checkIfDue(ctx, force = true)
                            checking = false
                            if (info != null) update = info
                            else Toast.makeText(ctx, "You are on the latest version (or you are offline)", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                AboutPill("Source", Icons.Rounded.Code, false) { openLink(ctx, "https://github.com/iamhk10/MyView") }
            }
            Spacer(Modifier.height(20.dp))

            Text("More apps by ΣTΣЯПITY", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
            MORE_APPS.forEachIndexed { i, a ->
                VCard(Modifier.fillMaxWidth().padding(vertical = 6.dp).staggerIn(2 + i)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(a.color), contentAlignment = Alignment.Center) {
                            Text(a.name.take(1).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(a.desc, color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        if (a.hasRelease) {
                            AboutPill("Download", Icons.Rounded.Download, true) { openLink(ctx, "https://github.com/iamhk10/${a.repo}/releases/latest") }
                        } else {
                            AboutPill("Open", Icons.Rounded.OpenInNew, false) { openLink(ctx, "https://github.com/iamhk10/${a.repo}") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Made with ♥ in India",
                color = scheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(40.dp))
        }
    }
    update?.let { UpdateDialog(it, installed) { update = null } }
}
