package com.x.myview.ui.vitality

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.x.myview.data.ProfileStore
import com.x.myview.domain.bodyCheck
import com.x.myview.run.RunRecord
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.screens.ChoiceChip
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.util.formatDuration
import com.x.myview.util.formatSleep
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Everything the report picture shows, worked out for the last 7 or 30 days. */
class ReportData(
    val title: String,
    val range: String,
    val who: String,
    val labels: List<String>,
    val steps: List<Int>,
    val stepGoal: Int,
    val water: List<Int>,
    val waterGoal: Int,
    val stepsTotal: Int,
    val stepsAvg: Int,
    val bestSteps: Int,
    val bestLabel: String,
    val goalDays: Int,
    val walkKm: Float,
    val runKm: Float,
    val rideKm: Float,
    val sessions: Int,
    val avgKmh: Float,
    val bestPaceSec: Int,
    val waterTotal: Int,
    val waterAvg: Int,
    val weightFrom: Float,
    val weightTo: Float,
    val heightFrom: Float,
    val heightTo: Float,
    val bmi: Float,
    val bmiLabel: String,
    val sleepAvgMin: Int,
    val runs: List<RunRecord>,
)

private fun fmt1(v: Float) = String.format(Locale.US, "%.1f", v)

private fun compact(n: Int): String = if (n >= 1000) fmt1(n / 1000f) + "k" else n.toString()

@Composable
fun ReportScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var monthly by rememberSaveable { mutableStateOf(false) }
    val today by vm.today.collectAsState()
    val steps by vm.steps.collectAsState()
    val settings by vm.settings.collectAsState()
    val water by vm.waterLogs.collectAsState()
    val weights by vm.weightLogs.collectAsState()
    val sleep by vm.sleepLogs.collectAsState()
    val profile by ProfileStore.profile.collectAsState()
    val runs = rememberRuns()

    val bmp = remember(monthly, today, steps, settings.stepGoal, settings.waterGoalMl, water, weights, sleep, profile, runs) {
        val days = if (monthly) 30 else 7
        val start = today - (days - 1)
        val labels = (start..today).map {
            val d = LocalDate.ofEpochDay(it)
            if (monthly) d.dayOfMonth.toString() else d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
        }
        val stepList = (start..today).map { steps[it] ?: 0 }
        val waterList = (start..today).map { d -> water.filter { it.day == d }.sumOf { it.ml } }
        val inRuns = runs.filter { dayOf(it.startedAt) in start..today }
        val walkM = inRuns.filter { it.walk }.sumOf { it.distanceM.toDouble() }.toFloat()
        val rideM = inRuns.filter { it.cycle }.sumOf { it.distanceM.toDouble() }.toFloat()
        val runM = inRuns.filter { !it.walk && !it.cycle }.sumOf { it.distanceM.toDouble() }.toFloat()
        val totalM = walkM + rideM + runM
        val totalSec = inRuns.sumOf { it.durationSec }
        val bestPace = inRuns.filter { !it.cycle && it.distanceM >= 1000f }.minOfOrNull { (it.durationSec / (it.distanceM / 1000f)).toInt() } ?: 0
        val bestIdx = stepList.indices.maxByOrNull { stepList[it] } ?: 0
        val inWeights = weights.filter { it.day in start..today }.sortedBy { it.day }
        val before = weights.filter { it.day < start }.maxByOrNull { it.day }
        val wFrom = (inWeights.firstOrNull() ?: before)?.kg ?: 0f
        val wTo = (inWeights.lastOrNull() ?: before)?.kg ?: 0f
        val hLog = ProfileStore.heightLog(ctx)
        val hFrom = (hLog.filter { it.first <= start }.lastOrNull() ?: hLog.firstOrNull())?.second ?: profile.heightCm
        val sleepList = sleep.filter { it.day in start..today && it.minutes > 0 }.map { it.minutes }
        val check = bodyCheck(profile, if (wTo > 0f) wTo else profile.weightKg, today)
        val fmtDay = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        val data = ReportData(
            title = if (monthly) "Monthly Report" else "Weekly Report",
            range = LocalDate.ofEpochDay(start).format(fmtDay) + " - " + LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())),
            who = profile.shownName.let { if (profile.isEmpty) "Flow" else it },
            labels = labels, steps = stepList, stepGoal = settings.stepGoal,
            water = waterList, waterGoal = settings.waterGoalMl,
            stepsTotal = stepList.sum(), stepsAvg = stepList.sum() / days,
            bestSteps = stepList.getOrElse(bestIdx) { 0 },
            bestLabel = LocalDate.ofEpochDay(start + bestIdx).format(fmtDay),
            goalDays = stepList.count { it >= settings.stepGoal },
            walkKm = walkM / 1000f, runKm = runM / 1000f, rideKm = rideM / 1000f,
            sessions = inRuns.size,
            avgKmh = if (totalSec > 0) totalM / totalSec * 3.6f else 0f,
            bestPaceSec = bestPace,
            waterTotal = waterList.sum(), waterAvg = waterList.sum() / days,
            weightFrom = wFrom, weightTo = wTo,
            heightFrom = hFrom, heightTo = profile.heightCm,
            bmi = check?.bmi ?: 0f, bmiLabel = check?.bmiLabel ?: "",
            sleepAvgMin = if (sleepList.isEmpty()) 0 else sleepList.sum() / sleepList.size,
            runs = inRuns.sortedByDescending { it.distanceM }.take(5),
        )
        renderReport(data)
    }

    Column(Modifier.fillMaxSize()) {
        BackHeader("Report", onBack)
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip("Weekly", !monthly, { monthly = false })
            ChoiceChip("Monthly", monthly, { monthly = true })
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Image(
                bmp.asImageBitmap(), "Report",
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(bmp.width.toFloat() / bmp.height)
                    .clip(RoundedCornerShape(22.dp)),
            )
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { saveJpg(ctx, bmp, if (monthly) "monthly" else "weekly") },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
            ) {
                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(6.dp))
                Text("Download JPG", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { shareJpg(ctx, bmp) },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(26.dp),
            ) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(6.dp))
                Text("Share", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Saves the picture in Pictures/Flow (Android 10+) or the app's own picture folder (older phones). */
private fun saveJpg(ctx: Context, bmp: Bitmap, kind: String) {
    val name = "Flow-$kind-report-${LocalDate.now()}.jpg"
    try {
        if (Build.VERSION.SDK_INT >= 29) {
            val cv = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Flow")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
            if (uri == null) throw IllegalStateException("no uri")
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            Toast.makeText(ctx, "Saved to Pictures/Flow", Toast.LENGTH_LONG).show()
        } else {
            val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: ctx.filesDir
            val f = File(dir, name)
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            Toast.makeText(ctx, "Saved: ${f.absolutePath}", Toast.LENGTH_LONG).show()
        }
    } catch (_: Exception) {
        Toast.makeText(ctx, "Could not save the picture", Toast.LENGTH_SHORT).show()
    }
}

private fun shareJpg(ctx: Context, bmp: Bitmap) {
    try {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "myview_report.jpg")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Share report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(ctx, "Could not share the picture", Toast.LENGTH_SHORT).show()
    }
}

// ---------------------------------------------------------------------------------------------
//  Picture
// ---------------------------------------------------------------------------------------------

private const val W = 1080

private fun renderReport(d: ReportData): Bitmap {
    val cardH = 200f
    val rows = 5
    val runRows = d.runs.size
    val height = (330 + 40 + rows * (cardH + 24) + 40 + 480 + 30 + 420 + 30 + (if (runRows > 0) 110 + runRows * 92 else 0) + 150).toInt()
    val bmp = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawColor(0xFFF4F5F7.toInt())

    // Header
    p.shader = LinearGradient(0f, 0f, W.toFloat(), 330f, intArrayOf(0xFFFF9A3D.toInt(), 0xFFFF5A1F.toInt(), 0xFFE63D6B.toInt()), null, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, W.toFloat(), 330f, p)
    p.shader = null
    p.color = 0xFFFFFFFF.toInt()
    p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    p.textSize = 36f
    p.alpha = 220
    c.drawText("Flow  •  ${d.who}", 56f, 90f, p)
    p.alpha = 255
    p.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    p.textSize = 84f
    c.drawText(d.title, 56f, 205f, p)
    p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    p.textSize = 38f
    p.alpha = 230
    c.drawText(d.range, 56f, 268f, p)
    p.alpha = 255

    // Cards
    val wFrom = d.weightFrom
    val wTo = d.weightTo
    val weightValue = if (wTo > 0f) (if (wFrom > 0f && wFrom != wTo) "${fmt1(wFrom)} → ${fmt1(wTo)} kg" else "${fmt1(wTo)} kg") else "--"
    val weightSub = if (wFrom > 0f && wTo > 0f) {
        val diff = wTo - wFrom
        if (kotlin.math.abs(diff) < 0.05f) "No change" else (if (diff > 0) "+" else "") + fmt1(diff) + " kg"
    } else "Log your weight"
    val heightValue = if (d.heightTo > 0f) "${d.heightTo.toInt()} cm" else "--"
    val heightSub = if (d.heightTo <= 0f) "Add in profile" else if (d.heightFrom > 0f && d.heightFrom != d.heightTo) {
        (if (d.heightTo > d.heightFrom) "+" else "") + fmt1(d.heightTo - d.heightFrom) + " cm"
    } else "No change"
    val totalKm = d.walkKm + d.runKm + d.rideKm
    val cards = listOf(
        Triple("STEPS", String.format(Locale.US, "%,d", d.stepsTotal), "avg ${String.format(Locale.US, "%,d", d.stepsAvg)} a day") to 0xFFFF7A1A.toInt(),
        Triple("BEST DAY", String.format(Locale.US, "%,d", d.bestSteps), d.bestLabel) to 0xFFFFB020.toInt(),
        Triple("DISTANCE", "${fmt1(totalKm)} km", "${d.sessions} sessions") to 0xFF2ECC71.toInt(),
        Triple("AVG SPEED", if (d.avgKmh > 0f) "${fmt1(d.avgKmh)} km/h" else "--", if (d.bestPaceSec > 0) "best pace ${d.bestPaceSec / 60}:${String.format(Locale.US, "%02d", d.bestPaceSec % 60)} /km" else "walk, run or ride") to 0xFF3B82F6.toInt(),
        Triple("WALK / RUN / RIDE", "${fmt1(d.walkKm)} / ${fmt1(d.runKm)} / ${fmt1(d.rideKm)}", "kilometres") to 0xFF14A653.toInt(),
        Triple("WATER", String.format(Locale.US, "%.1f L", d.waterTotal / 1000f), "avg ${d.waterAvg} ml a day") to 0xFF3B82F6.toInt(),
        Triple("WEIGHT", weightValue, weightSub) to 0xFF7C5CFF.toInt(),
        Triple("HEIGHT", heightValue, heightSub) to 0xFFE63D6B.toInt(),
        Triple("BMI", if (d.bmi > 0f) fmt1(d.bmi) else "--", d.bmiLabel.ifBlank { "Add height and weight" }) to 0xFFFF5A1F.toInt(),
        Triple("SLEEP", if (d.sleepAvgMin > 0) formatSleep(d.sleepAvgMin) else "--", if (d.sleepAvgMin > 0) "average a night" else "Log your sleep") to 0xFF7C5CFF.toInt(),
    )
    val cw = (W - 56f * 2 - 24f) / 2f
    var y = 370f
    cards.forEachIndexed { i, (t, color) ->
        val col = i % 2
        val x = 56f + col * (cw + 24f)
        val row = i / 2
        val top = y + row * (cardH + 24f)
        p.color = 0xFFFFFFFF.toInt()
        c.drawRoundRect(RectF(x, top, x + cw, top + cardH), 36f, 36f, p)
        p.color = color
        c.drawRoundRect(RectF(x + 26f, top + 28f, x + 34f, top + 64f), 4f, 4f, p)
        p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        p.textSize = 28f
        p.color = 0xFF666A75.toInt()
        c.drawText(t.first, x + 48f, top + 56f, p)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.color = 0xFF17171C.toInt()
        p.textSize = fitSize(p, t.second, cw - 52f, 50f)
        c.drawText(t.second, x + 26f, top + 124f, p)
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        p.textSize = 28f
        p.color = color
        c.drawText(t.third, x + 26f, top + 174f, p)
    }
    y += rows * (cardH + 24f) + 16f

    // Steps chart
    y = chartCard(c, p, y, "Steps each day", d.labels, d.steps, d.stepGoal, 0xFFFF7A1A.toInt(), 480f)
    y += 30f
    y = chartCard(c, p, y, "Water each day (ml)", d.labels, d.water, d.waterGoal, 0xFF3B82F6.toInt(), 420f)

    if (d.runs.isNotEmpty()) {
        y += 30f
        p.color = 0xFFFFFFFF.toInt()
        val boxH = 110f + d.runs.size * 92f
        c.drawRoundRect(RectF(56f, y, W - 56f, y + boxH), 36f, 36f, p)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = 36f
        p.color = 0xFF17171C.toInt()
        c.drawText("Longest sessions", 90f, y + 66f, p)
        d.runs.forEachIndexed { i, r ->
            val ry = y + 110f + i * 92f
            val kind = if (r.walk) "Walk" else if (r.cycle) "Ride" else "Run"
            p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            p.textSize = 32f
            p.color = 0xFF17171C.toInt()
            val dist = if (r.distanceM < 1000f) "${r.distanceM.toInt()} m" else fmt1(r.distanceM / 1000f) + " km"
            c.drawText("$kind  $dist", 90f, ry + 34f, p)
            p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            p.textSize = 28f
            p.color = 0xFF666A75.toInt()
            val date = java.time.Instant.ofEpochMilli(r.startedAt).atZone(java.time.ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.getDefault()))
            c.drawText(date, 90f, ry + 70f, p)
            p.textAlign = Paint.Align.RIGHT
            p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            p.textSize = 30f
            p.color = 0xFFFF5A1F.toInt()
            c.drawText(formatDuration(r.durationSec) + "  •  " + fmt1(r.avgSpeedMs * 3.6f) + " km/h", W - 90f, ry + 50f, p)
            p.textAlign = Paint.Align.LEFT
        }
        y += boxH
    }

    p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    p.textSize = 28f
    p.color = 0xFF9A9DA8.toInt()
    p.textAlign = Paint.Align.CENTER
    c.drawText("Made with Flow  •  your data stays on your phone", W / 2f, y + 90f, p)
    p.textAlign = Paint.Align.LEFT
    return bmp
}

private fun fitSize(p: Paint, text: String, maxW: Float, start: Float): Float {
    var s = start
    p.textSize = s
    while (p.measureText(text) > maxW && s > 22f) {
        s -= 2f
        p.textSize = s
    }
    return s
}

/** A white card with a bar chart, a dashed goal line and a small label under each bar. Returns the bottom edge. */
private fun chartCard(c: Canvas, p: Paint, top: Float, title: String, labels: List<String>, values: List<Int>, goal: Int, color: Int, h: Float): Float {
    p.color = 0xFFFFFFFF.toInt()
    c.drawRoundRect(RectF(56f, top, W - 56f, top + h), 36f, 36f, p)
    p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
    p.textSize = 36f
    p.color = 0xFF17171C.toInt()
    c.drawText(title, 90f, top + 66f, p)
    val left = 90f
    val right = W - 90f
    val chartTop = top + 130f
    val base = top + h - 70f
    val maxV = maxOf(values.maxOrNull() ?: 0, goal, 1).toFloat()
    val n = values.size
    val slot = (right - left) / n
    val barW = slot * if (n > 10) 0.62f else 0.5f
    val weekly = n <= 10
    // Goal line
    val gy = base - (goal / maxV) * (base - chartTop)
    val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        this.color = 0xFF9A9DA8.toInt()
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    c.drawLine(left, gy, right, gy, dash)
    for (i in 0 until n) {
        val v = values[i]
        val bh = (v / maxV) * (base - chartTop)
        val x = left + slot * i + (slot - barW) / 2
        p.color = if (v >= goal) color else (color and 0x00FFFFFF) or 0x88000000.toInt()
        if (v > 0) c.drawRoundRect(RectF(x, base - bh, x + barW, base), 10f, 10f, p)
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        p.color = 0xFF666A75.toInt()
        p.textAlign = Paint.Align.CENTER
        if (weekly || i % 5 == 4 || i == 0) {
            p.textSize = 26f
            c.drawText(labels[i], x + barW / 2, base + 40f, p)
        }
        if (weekly && v > 0) {
            p.textSize = 24f
            c.drawText(compact(v), x + barW / 2, base - bh - 12f, p)
        }
        p.textAlign = Paint.Align.LEFT
    }
    return top + h
}
