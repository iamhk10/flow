package com.x.myview.domain

import com.x.myview.data.Profile
import java.time.LocalDate
import java.time.Period
import java.util.Locale

/** What the person's age, height and weight say. This is a rough guide, not a medical opinion. */
class BodyCheck(
    val ageYears: Int,
    val bmi: Float,
    val bmiLabel: String,
    /** -1 below the healthy range, 0 inside it, 1 above it. */
    val status: Int,
    val minKg: Float,
    val maxKg: Float,
    val idealKg: Float,
    /** Kilograms to gain (positive) or lose (negative) to reach the nearest end of the healthy range. */
    val changeKg: Float,
    val heightLine: String,
    val tips: List<String>,
    val isYoung: Boolean,
)

fun ageYears(dobDay: Long, today: Long): Int =
    if (dobDay == 0L) -1 else Period.between(LocalDate.ofEpochDay(dobDay), LocalDate.ofEpochDay(today)).years

// Typical (median) height in cm for ages 5..19: boys, girls. Rounded values from the common growth charts.
private val BOYS = intArrayOf(110, 116, 122, 128, 133, 138, 143, 149, 156, 163, 169, 172, 174, 175, 176)
private val GIRLS = intArrayOf(109, 115, 121, 127, 133, 138, 144, 151, 156, 159, 161, 162, 162, 163, 163)

fun bodyCheck(p: Profile, weightKg: Float, today: Long): BodyCheck? {
    val h = p.heightCm
    val w = if (weightKg > 0f) weightKg else p.weightKg
    if (h < 80f || w < 10f) return null
    val age = ageYears(p.dobDay, today)
    val m = h / 100f
    val bmi = w / (m * m)
    val minKg = 18.5f * m * m
    val maxKg = 24.9f * m * m
    // Devine formula (kg), a common "ideal body weight" estimate.
    val inchesOver60 = (h / 2.54f - 60f).coerceAtLeast(0f)
    val devine = when (p.sex) {
        2 -> 45.5f + 2.3f * inchesOver60
        1 -> 50f + 2.3f * inchesOver60
        else -> 47.75f + 2.3f * inchesOver60
    }
    val ideal = devine.coerceIn(minKg, maxKg)
    val status = when {
        bmi < 18.5f -> -1
        bmi > 24.9f -> 1
        else -> 0
    }
    val label = when {
        bmi < 16f -> "Very low"
        bmi < 18.5f -> "Underweight"
        bmi < 25f -> "Healthy"
        bmi < 30f -> "Overweight"
        else -> "High"
    }
    val change = when (status) {
        -1 -> minKg - w
        1 -> maxKg - w
        else -> 0f
    }
    val young = age in 0..18
    val heightLine = when {
        age < 0 -> "Add your date of birth to see the typical height for your age."
        young && age >= 5 -> {
            val med = (if (p.sex == 2) GIRLS else BOYS)[(age - 5).coerceIn(0, 14)]
            val lo = (med * 0.92f).toInt()
            val hi = (med * 1.08f).toInt()
            val verdict = when {
                h < lo -> "You are a little below this range."
                h > hi -> "You are a little above this range."
                else -> "You are inside this range."
            }
            "At $age years the typical height is about $lo to $hi cm (middle value $med cm). $verdict"
        }
        young -> "Under 5 years doctors use growth charts, so please check with a paediatrician."
        else -> "Adults stop growing around 18 to 21 years, so at $age there is no \"right\" height to reach. Your $h cm is simply yours; good posture and sleep help you stand at your full height."
    }
    val tips = ArrayList<String>()
    when (status) {
        -1 -> {
            tips.add("Eat 4 to 5 smaller meals with energy-dense food: milk, curd, paneer, eggs, nuts, banana, ghee, rice with dal.")
            tips.add("Add strength exercises 3 days a week (push-ups, squats, pull-ups) so the weight you gain is muscle.")
            tips.add("Sleep 7 to 9 hours; muscles grow while you rest.")
            tips.add("Aim for about 0.25 to 0.5 kg gain per week, not faster.")
            tips.add("If you stay thin even when you eat well, or feel weak, ask a doctor to check thyroid and nutrition.")
        }
        1 -> {
            tips.add("Walk 8,000 to 10,000 steps a day. Flow counts them for you.")
            tips.add("Cut sugary drinks and fried snacks first; keep protein and fibre (dal, sprouts, vegetables) in every meal.")
            tips.add("Aim to lose about 0.25 to 0.5 kg a week. Crash diets bring the weight back.")
            tips.add("Drink water before meals and sleep 7 to 8 hours; poor sleep raises hunger.")
            tips.add("If the weight does not move for 2 months, talk to a doctor.")
        }
        else -> {
            tips.add("Your weight is in the healthy range for your height. Keep the routine going.")
            tips.add("Stay active most days and keep your water and sleep goals.")
            tips.add("Weigh yourself once a week at the same time to notice changes early.")
        }
    }
    if (young) tips.add("You are still growing, so these ranges are only a rough guide. A doctor can read your growth chart properly.")
    return BodyCheck(age, bmi, label, status, minKg, maxKg, ideal, change, heightLine, tips, young)
}

fun kgText(v: Float): String = String.format(Locale.US, "%.1f kg", v)

/** Daily energy estimate for adults (Mifflin-St Jeor): resting burn and a light-activity maintenance level, in kcal. */
class EnergyNeed(val restingKcal: Int, val maintainKcal: Int)

fun energyNeed(p: Profile, weightKg: Float, today: Long): EnergyNeed? {
    val age = ageYears(p.dobDay, today)
    if (age < 18 || p.heightCm < 100f || weightKg < 30f || p.sex == 0) return null
    val sexTerm = when (p.sex) {
        1 -> 5f
        2 -> -161f
        else -> -78f
    }
    val bmr = 10f * weightKg + 6.25f * p.heightCm - 5f * age + sexTerm
    return EnergyNeed(bmr.toInt(), (bmr * 1.375f).toInt())
}
