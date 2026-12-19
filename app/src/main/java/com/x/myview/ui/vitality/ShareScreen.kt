package com.x.myview.ui.vitality

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.x.myview.run.RouteStore
import com.x.myview.run.RunPoint
import com.x.myview.run.RunStore
import com.x.myview.run.distParts
import com.x.myview.run.speedKmh
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.util.formatDuration
import com.x.myview.util.formatSteps
import com.x.myview.watch.WatchStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos

/** What the share picture shows. Either rings (a day) or a route (one run). */
class ShareData(
    val heading: String,
    val big: String,
    val bigUnit: String,
    val stats: List<Pair<String, String>>,
    val rings: List<Float>,
    val route: List<RunPoint>,
)

private val GRADIENTS = listOf(
    intArrayOf(0xFFFF9A3D.toInt(), 0xFFE63D6B.toInt()),
    intArrayOf(0xFF1D2B64.toInt(), 0xFFF8CDDA.toInt()),
    intArrayOf(0xFF0F2027.toInt(), 0xFF2C5364.toInt()),
    intArrayOf(0xFF11998E.toInt(), 0xFF38EF7D.toInt()),
    intArrayOf(0xFF4A00E0.toInt(), 0xFF8E2DE2.toInt()),
    intArrayOf(0xFF232526.toInt(), 0xFF414345.toInt()),
)

private fun loadPhoto(ctx: Context, uri: Uri): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
} catch (_: Exception) {
    null
}

/** Paints the 1080 x 1440 share picture with plain Android graphics. */
private fun renderCard(photo: Bitmap?, gradient: Int, d: ShareData, name: String, dateText: String): Bitmap {
    val w = 1080
    val h = 1440
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (photo != null) {
        val scale = maxOf(w / photo.width.toFloat(), h / photo.height.toFloat())
        val dw = photo.width * scale
        val dh = photo.height * scale
        c.drawBitmap(photo, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), p)
    } else {
        val g = GRADIENTS[gradient.coerceIn(0, GRADIENTS.lastIndex)]
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), g[0], g[1], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
    }
    // Soft dark fade at the top and bottom so the white text always reads.
    p.shader = LinearGradient(0f, 0f, 0f, 420f, 0x88000000.toInt(), 0x00000000, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), 420f, p)
    p.shader = LinearGradient(0f, h - 620f, 0f, h.toFloat(), 0x00000000, 0xCC000000.toInt(), Shader.TileMode.CLAMP)
    c.drawRect(0f, h - 620f, w.toFloat(), h.toFloat(), p)
    p.shader = null

    val white = 0xFFFFFFFF.toInt()
    p.color = white
    p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
    p.textSize = 54f
    c.drawText(name.ifBlank { "Flow" }, 64f, 112f, p)
    p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    p.textSize = 36f
    p.alpha = 210
    c.drawText(dateText, 64f, 166f, p)
    p.alpha = 255
    p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
    p.textSize = 44f
    p.textAlign = Paint.Align.RIGHT
    c.drawText(d.heading, w - 64f, 112f, p)
    p.textAlign = Paint.Align.LEFT

    if (d.rings.isNotEmpty()) {
        val colors = intArrayOf(0xFFFF7A1A.toInt(), 0xFFFFB020.toInt(), 0xFF2ECC71.toInt())
        val stroke = 58f
        val gap = 18f
        val cx = w / 2f
        val cy = 640f
        val r0 = 300f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        d.rings.forEachIndexed { i, v ->
            val r = r0 - i * (stroke + gap)
            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            ring.color = colors[i % colors.size]
            ring.alpha = 70
            c.drawArc(rect, -90f, 360f, false, ring)
            ring.alpha = 255
            val sweep = 360f * v.coerceIn(0f, 1f)
            if (sweep > 1f) c.drawArc(rect, -90f, sweep, false, ring)
        }
    } else if (d.route.size >= 2) {
        val midLat = d.route.map { it.lat }.average()
        val kx = cos(Math.toRadians(midLat))
        val xs = d.route.map { it.lon * kx }
        val ys = d.route.map { -it.lat }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val spanX = (maxX - minX).coerceAtLeast(1e-9)
        val spanY = (maxY - minY).coerceAtLeast(1e-9)
        val bw = 840f
        val bh = 640f
        val s = minOf(bw / spanX, bh / spanY)
        val ox = (w - spanX * s) / 2
        val oy = 330 + (bh - spanY * s) / 2
        val path = Path()
        for (i in d.route.indices) {
            val x = (ox + (xs[i] - minX) * s).toFloat()
            val y = (oy + (ys[i] - minY) * s).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        line.strokeWidth = 26f; line.color = 0x55000000
        c.drawPath(path, line)
        line.strokeWidth = 14f; line.color = white
        c.drawPath(path, line)
    }

    // Big number
    p.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    p.textSize = 120f
    p.color = white
    if (d.big.isNotBlank()) {
        c.drawText(d.big, 64f, 1090f, p)
        val bw2 = p.measureText(d.big)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = 48f
        c.drawText(d.bigUnit, 64f + bw2 + 16f, 1090f, p)
    }
    // Three stats
    val colW = (w - 128f) / 3f
    d.stats.take(3).forEachIndexed { i, (label, value) ->
        val x = 64f + colW * i
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = 60f
        p.color = white
        c.drawText(value, x, 1230f, p)
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        p.textSize = 34f
        p.alpha = 210
        c.drawText(label, x, 1280f, p)
        p.alpha = 255
    }
    // Brand badge
    val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
    c.drawRoundRect(RectF(64f, 1330f, 330f, 1394f), 32f, 32f, badge)
    p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
    p.textSize = 34f
    p.color = white
    c.drawText("Flow", 96f, 1374f, p)
    return bmp
}

@Composable
fun ShareScreen(vm: MainViewModel, runAt: Long?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val today by vm.today.collectAsState()
    val steps by vm.steps.collectAsState()
    val settings by vm.settings.collectAsState()
    val watch by WatchStore.data.collectAsState()
    val runs = rememberRuns()

    var grad by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(ctx.getSharedPreferences("myview_share", Context.MODE_PRIVATE).getString("name", "") ?: "") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) photo = loadPhoto(ctx, uri)
    }
    LaunchedEffect(name) {
        ctx.getSharedPreferences("myview_share", Context.MODE_PRIVATE).edit().putString("name", name).apply()
    }

    val rec = if (runAt != null) runs.firstOrNull { it.startedAt == runAt } else null
    val data = remember(rec, today, steps, runs, watch, settings.stepGoal) {
        if (rec != null) {
            val p = distParts(rec.distanceM)
            ShareData(
                heading = if (rec.walk) "Walking" else if (rec.cycle) "Cycling" else "Running",
                big = p.first, bigUnit = p.second,
                stats = listOf(
                    "Duration" to formatDuration(rec.durationSec),
                    "Calories" to "${rec.calories} kcal",
                    "Avg speed" to String.format(Locale.US, "%.1f km/h", speedKmh(rec.avgSpeedMs)),
                ),
                rings = emptyList(),
                route = RouteStore.load(ctx, rec.startedAt),
            )
        } else {
            val r = dayRings(steps[today] ?: 0, settings.stepGoal, runs.filter { dayOf(it.startedAt) == today }, watch)
            ShareData(
                heading = "Vitality",
                big = "", bigUnit = "",
                stats = listOf(
                    "Steps" to formatSteps(r.steps),
                    "Calories" to "${r.kcal} kcal",
                    "Workout" to "${r.workoutMin} min",
                ),
                rings = listOf(
                    r.steps / r.stepGoal.coerceAtLeast(1).toFloat(),
                    r.kcal / r.kcalGoal.toFloat(),
                    r.workoutMin / r.workoutGoal.toFloat(),
                ),
                route = emptyList(),
            )
        }
    }
    val dateText = remember(rec, today) {
        if (rec != null) runDateText(rec.startedAt)
        else LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }
    val card = remember(photo, grad, data, name, dateText) { renderCard(photo, grad, data, name, dateText) }

    Column(Modifier.fillMaxSize()) {
        BackHeader("Share", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                card.asImageBitmap(), "Share preview",
                Modifier
                    .fillMaxWidth(0.78f)
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(26.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Text("Background", style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerHigh)
                        .border(if (photo != null) 2.dp else 1.dp, if (photo != null) VitalityOrange else scheme.outlineVariant, RoundedCornerShape(16.dp))
                        .bounceClick { picker.launch("image/*") },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.PhotoLibrary, "Pick a photo", tint = scheme.onSurface) }
                GRADIENTS.forEachIndexed { i, g ->
                    val sel = photo == null && grad == i
                    Box(
                        Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(Color(g[0]), Color(g[1]))))
                            .border(if (sel) 3.dp else 0.dp, if (sel) VitalityOrange else Color.Transparent, RoundedCornerShape(16.dp))
                            .bounceClick {
                                photo = null
                                grad = i
                            },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                label = { Text("Name on the picture") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Button(
                onClick = {
                    try {
                        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
                        val f = File(dir, "myview_share.png")
                        FileOutputStream(f).use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                        android.widget.Toast.makeText(ctx, "Could not share the picture", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
            ) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Share", fontWeight = FontWeight.Bold)
            }
        }
    }
}
