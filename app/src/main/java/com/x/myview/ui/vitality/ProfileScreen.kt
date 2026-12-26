package com.x.myview.ui.vitality

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x.myview.data.Profile
import com.x.myview.data.ProfileStore
import com.x.myview.domain.BodyCheck
import com.x.myview.domain.bodyCheck
import com.x.myview.domain.energyNeed
import com.x.myview.domain.ageYears
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.screens.ChoiceChip
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.theme.VitalityAmber
import com.x.myview.ui.theme.VitalityBlue
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.ui.theme.VitalityRed
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Latest weight: the newest weight log, otherwise the one typed in the profile. */
@Composable
fun rememberCurrentWeight(vm: MainViewModel, profile: Profile): Float {
    val weights by vm.weightLogs.collectAsState()
    val latest = weights.maxByOrNull { it.day }?.kg ?: 0f
    return if (latest > 0f) latest else profile.weightKg
}

/** The big gradient card with the person's nice name. */
@Composable
fun ProfileHero(profile: Profile, weightKg: Float, today: Long, onClick: () -> Unit) {
    val age = ageYears(profile.dobDay, today)
    val check = bodyCheck(profile, weightKg, today)
    Box(
        Modifier
            .fillMaxWidth()
            .bounceClick(onClick)
            .background(
                com.x.myview.ui.theme.nothingHeroBrush(),
                RoundedCornerShape(30.dp),
            ),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val pitch = 12.dp.toPx()
            var yy = pitch / 2
            while (yy < size.height) {
                var xx = size.width * 0.55f
                while (xx < size.width) {
                    drawCircle(Color.White.copy(alpha = 0.10f), 1.6.dp.toPx(), Offset(xx, yy))
                    xx += pitch
                }
                yy += pitch
            }
            drawCircle(com.x.myview.ui.theme.NothingRed, 5.dp.toPx(), Offset(size.width - 22.dp.toPx(), 22.dp.toPx()))
        }
        Column(Modifier.padding(22.dp)) {
            Text(
                if (profile.isEmpty) "Welcome" else "Hello,",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(profile.shownName, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            val line = listOfNotNull(
                profile.name.takeIf { it.isNotBlank() && it != profile.nickname },
                if (age >= 0) "$age years" else null,
            ).joinToString("  •  ")
            if (line.isNotBlank()) Text(line, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            if (profile.isEmpty) {
                Text("Tap to add your name, birthday, height and weight", color = Color.White, fontWeight = FontWeight.SemiBold)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (profile.heightCm > 0f) HeroChip("${profile.heightCm.toInt()} cm")
                    if (weightKg > 0f) HeroChip(String.format(Locale.US, "%.1f kg", weightKg))
                    if (check != null) HeroChip("BMI " + String.format(Locale.US, "%.1f", check.bmi))
                }
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        modifier = Modifier.background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
fun ProfileScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val saved by ProfileStore.profile.collectAsState()
    val today by vm.today.collectAsState()
    val currentWeight = rememberCurrentWeight(vm, saved)

    var name by remember { mutableStateOf(saved.name) }
    var nick by remember { mutableStateOf(saved.nickname) }
    var sex by remember { mutableIntStateOf(saved.sex) }
    var dob by remember { mutableLongStateOf(saved.dobDay) }
    var height by remember { mutableStateOf(if (saved.heightCm > 0f) trimNum(saved.heightCm) else "") }
    var weight by remember { mutableStateOf(if (currentWeight > 0f) trimNum(currentWeight) else "") }
    var savedMsg by remember { mutableStateOf(false) }

    val draft = Profile(name, nick, dob, height.toFloatOrNull() ?: 0f, weight.toFloatOrNull() ?: 0f, sex)
    val check = bodyCheck(draft, draft.weightKg, today)

    Column(Modifier.fillMaxSize()) {
        BackHeader("My profile", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProfileHero(draft, draft.weightKg, today) {}

            VCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field("Name", name, KeyboardType.Text) { name = it.take(40) }
                    Field("Nice name (shown on the card)", nick, KeyboardType.Text) { nick = it.take(24) }
                    Text("Gender (used only for the weight guide)", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip("Male", sex == 1, { sex = 1 })
                        ChoiceChip("Female", sex == 2, { sex = 2 })
                        ChoiceChip("Other", sex == 3, { sex = 3 })
                    }
                    OutlinedButton(
                        onClick = {
                            val base = if (dob != 0L) LocalDate.ofEpochDay(dob) else LocalDate.now().minusYears(20)
                            val dlg = DatePickerDialog(ctx, { _, y, m, d -> dob = LocalDate.of(y, m + 1, d).toEpochDay() }, base.year, base.monthValue - 1, base.dayOfMonth)
                            dlg.datePicker.maxDate = System.currentTimeMillis()
                            dlg.show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (dob == 0L) "Date of birth" else "Born " + LocalDate.ofEpochDay(dob).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) { Field("Height (cm)", height, KeyboardType.Decimal) { height = clean(it) } }
                        Box(Modifier.weight(1f)) { Field("Weight (kg)", weight, KeyboardType.Decimal) { weight = clean(it) } }
                    }
                    Button(
                        onClick = {
                            val h = height.toFloatOrNull() ?: 0f
                            val w = weight.toFloatOrNull() ?: 0f
                            ProfileStore.save(ctx, Profile(name, nick, dob, h.coerceIn(0f, 260f), w.coerceIn(0f, 400f), sex), today)
                            if (w in 20f..400f && w != currentWeight) vm.saveWeight(today, w)
                            savedMsg = true
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(25.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                    ) { Text(if (savedMsg) "Saved" else "Save", fontWeight = FontWeight.Bold) }
                }
            }

            if (check != null) BodyCheckCard(check, draft)
            else VCard(Modifier.fillMaxWidth()) {
                Text(
                    "Add your height and weight to see your body check: BMI, the weight that suits your height, and tips.",
                    modifier = Modifier.padding(18.dp),
                    color = scheme.onSurfaceVariant,
                )
            }

            val energy = energyNeed(draft, if (draft.weightKg > 0f) draft.weightKg else currentWeight, today)
            if (energy != null) {
                VCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daily energy (adults)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "At rest your body uses about ${energy.restingKcal} kcal a day. With light activity you need about ${energy.maintainKcal} kcal to stay at the same weight.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Text("A rough estimate from a standard formula, not medical advice.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }

            PrivacyCard()
        }
    }
}

private fun trimNum(v: Float): String = if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

private fun clean(s: String): String {
    val out = StringBuilder()
    var dot = false
    for (c in s) {
        if (c.isDigit()) out.append(c) else if ((c == '.' || c == ',') && !dot) { out.append('.'); dot = true }
    }
    return out.toString().take(6)
}

@Composable
private fun Field(label: String, value: String, type: KeyboardType, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    )
}

/** BMI, the healthy weight range for this height, what to gain or lose, height for age and tips. */
@Composable
fun BodyCheckCard(c: BodyCheck, p: Profile) {
    val scheme = MaterialTheme.colorScheme
    val tone = when (c.status) { 0 -> VitalityGreen; 1 -> VitalityAmber; else -> VitalityBlue }
    VCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Body check", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(String.format(Locale.US, "%.1f", c.bmi), fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Text("  BMI  •  ${c.bmiLabel}", color = tone, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
            }
            BmiBar(c.bmi)
            Text(
                "For your height of ${p.heightCm.toInt()} cm a healthy weight is ${String.format(Locale.US, "%.1f", c.minKg)} to ${String.format(Locale.US, "%.1f", c.maxKg)} kg. A good target is about ${String.format(Locale.US, "%.1f", c.idealKg)} kg.",
                style = MaterialTheme.typography.bodyMedium,
            )
            when (c.status) {
                -1 -> Verdict(tone, "You are about ${String.format(Locale.US, "%.1f", c.changeKg)} kg below the healthy range. Gain slowly to reach it.")
                1 -> Verdict(tone, "You are about ${String.format(Locale.US, "%.1f", -c.changeKg)} kg above the healthy range. Losing this slowly is a safe goal.")
                else -> Verdict(tone, "Your weight is in the healthy range. Nothing to fix, just keep going.")
            }
            Text("Height for your age", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(c.heightLine, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Text("What you can do", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            c.tips.forEach { t ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 7.dp).size(7.dp).background(VitalityOrange, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(t, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                "This is a general guide from standard BMI ranges, not medical advice. For a proper opinion, see a doctor.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Verdict(tone: Color, text: String) {
    Text(
        text,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().background(tone.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(12.dp),
    )
}

/** A colour band from 12 to 40 BMI with a marker where the person is. */
@Composable
private fun BmiBar(bmi: Float) {
    Canvas(Modifier.fillMaxWidth().height(26.dp)) {
        val lo = 12f
        val hi = 40f
        fun x(v: Float) = size.width * ((v.coerceIn(lo, hi) - lo) / (hi - lo))
        val bandY = 12.dp.toPx()
        val bandH = 8.dp.toPx()
        val bands = listOf(lo to 18.5f to VitalityBlue, 18.5f to 25f to VitalityGreen, 25f to 30f to VitalityAmber, 30f to hi to VitalityRed)
        bands.forEach { (range, color) ->
            drawRoundRect(color, Offset(x(range.first), bandY), androidx.compose.ui.geometry.Size(x(range.second) - x(range.first) - 2.dp.toPx(), bandH), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        }
        val mx = x(bmi)
        val tri = Path().apply {
            moveTo(mx - 7.dp.toPx(), 0f); lineTo(mx + 7.dp.toPx(), 0f); lineTo(mx, 10.dp.toPx()); close()
        }
        drawPath(tri, Color(0xFF444444))
    }
}

@Composable
private fun PrivacyCard() {
    VCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            VBadge(Icons.Rounded.Lock, VitalityGreen)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Your data is private", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Your name, birthday, height and weight stay on this phone. Flow never uploads or shares them. They go into a backup file only when you save one yourself, and that file stays with you. If you use the optional AI coach after a run, only that run's distance and time are sent, never your profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
