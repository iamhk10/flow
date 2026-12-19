package com.x.myview.domain

import com.x.myview.data.AppSettings
import com.x.myview.data.db.ExerciseEntity
import com.x.myview.data.db.ExerciseLogEntity
import com.x.myview.data.db.HabitEntity
import com.x.myview.data.db.KIND_REPS
import com.x.myview.data.db.WaterLogEntity
import com.x.myview.run.RunRecord
import kotlin.math.sqrt

/** One badge with how far along it is. */
class Badge(
    val title: String,
    val description: String,
    val icon: String,
    val current: Long,
    val target: Long,
    val category: String = "General",
    val unit: String = "",
) {
    val done: Boolean get() = current >= target
    val progress: Float get() = (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

class AwardsResult(
    val xp: Int,
    val level: Int,
    /** XP earned inside the current level. */
    val xpInLevel: Int,
    /** XP the current level is long. */
    val xpLevelSize: Int,
    val badges: List<Badge>,
) {
    val levelProgress: Float get() = (xpInLevel.toFloat() / xpLevelSize.coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** A title that goes with the level. */
fun rankTitle(level: Int): String = when {
    level >= 30 -> "Legend"
    level >= 22 -> "Champion"
    level >= 16 -> "Master"
    level >= 11 -> "Expert"
    level >= 7 -> "Athlete"
    level >= 4 -> "Regular"
    level >= 2 -> "Beginner"
    else -> "Rookie"
}

/** Longest run of days in a row that are in [days]. */
fun longestDayStreak(days: Set<Long>): Int {
    var best = 0
    for (d in days) {
        if ((d - 1) in days) continue
        var n = 1
        while ((d + n) in days) n++
        if (n > best) best = n
    }
    return best
}

/** Level n starts at 50 * (n-1)^2 XP, so each level takes a little more than the one before. */
fun levelFor(xp: Int): Int = sqrt(xp / 50.0).toInt() + 1

/** Everything the player has done turned into experience points and badges. Nothing is stored. */
fun computeAwards(
    habits: List<HabitEntity>,
    habitDone: Map<Long, Set<Long>>,
    exercises: List<ExerciseEntity>,
    exerciseLogs: List<ExerciseLogEntity>,
    waterLogs: List<WaterLogEntity>,
    steps: Map<Long, Int>,
    sleepNights: Int,
    moodEntries: Int,
    focusByDay: Map<Long, Int>,
    breathByDay: Map<Long, Int>,
    settings: AppSettings,
    today: Long,
    runs: List<RunRecord> = emptyList(),
    weightLogs: Int = 0,
    profileDone: Boolean = false,
    roomsJoined: Int = 0,
): AwardsResult {
    val habitChecks = habitDone.values.sumOf { it.size }
    val longestStreak = habits.maxOfOrNull { bestStreak(it.days, habitDone[it.id] ?: emptySet(), today) } ?: 0
    val waterDays = waterByDay(waterLogs).count { it.value >= settings.waterGoalMl }
    val stepDays = steps.count { it.value >= settings.stepGoal }
    val totalSteps = steps.values.sumOf { it.toLong() }
    val bestSteps = steps.values.maxOrNull() ?: 0
    val repIds = exercises.filter { it.kind == KIND_REPS }.map { it.id }.toSet()
    val totalReps = exerciseLogs.filter { it.exerciseId in repIds }.sumOf { it.amount.toLong() }
    val workoutDays = exerciseLogs.map { it.day }.distinct().size
    val focusTotal = focusByDay.values.sum()
    val breathTotal = breathByDay.values.sum()

    val runKm = runs.filter { !it.walk && !it.cycle }.sumOf { it.distanceM.toDouble() } / 1000.0
    val walkKm = runs.filter { it.walk && !it.cycle }.sumOf { it.distanceM.toDouble() } / 1000.0
    val rideKm = runs.filter { it.cycle }.sumOf { it.distanceM.toDouble() } / 1000.0
    val longestKm = (runs.maxOfOrNull { it.distanceM.toDouble() } ?: 0.0) / 1000.0
    val allKm = runKm + walkKm + rideKm
    val stepGoalDays = steps.filter { it.value >= settings.stepGoal }.keys
    val stepStreak = longestDayStreak(stepGoalDays)
    val waterGoalDays = waterByDay(waterLogs).filter { it.value >= settings.waterGoalMl }.keys
    val bothDays = stepGoalDays.intersect(waterGoalDays).size
    val waterLiters = waterLogs.sumOf { it.ml.toLong() } / 1000

    val xp = habitChecks * 10 + waterDays * 30 + stepDays * 30 + workoutDays * 20 +
        (totalReps / 10).toInt() + sleepNights * 5 + moodEntries * 5 + focusTotal / 5 + breathTotal * 10 +
        (allKm * 10).toInt() + weightLogs * 3
    val level = levelFor(xp)
    val start = 50 * (level - 1) * (level - 1)
    val end = 50 * level * level

    val habit = "Habits"
    val hydro = "Water"
    val walk = "Steps"
    val train = "Workout"
    val move = "Run and ride"
    val mind = "Body and mind"
    val game = "More"
    val badges = listOf(
        Badge("First tick", "Complete a habit once", "check", habitChecks.toLong(), 1, habit),
        Badge("On a roll", "7 day habit streak", "fire", longestStreak.toLong(), 7, habit),
        Badge("Unstoppable", "30 day habit streak", "bolt", longestStreak.toLong(), 30, habit),
        Badge("Centurion", "100 day habit streak", "fire", longestStreak.toLong(), 100, habit),
        Badge("Habit machine", "Tick 100 habits", "star", habitChecks.toLong(), 100, habit),
        Badge("Habit legend", "Tick 500 habits", "star", habitChecks.toLong(), 500, habit),
        Badge("Hydrated", "Reach your water goal on 7 days", "water", waterDays.toLong(), 7, hydro),
        Badge("Ocean", "Reach your water goal on 30 days", "water", waterDays.toLong(), 30, hydro),
        Badge("Deep sea", "Reach your water goal on 100 days", "water", waterDays.toLong(), 100, hydro),
        Badge("Bathtub", "Drink 100 litres in total", "water", waterLiters, 100, hydro, "L"),
        Badge("10K day", "Walk 10,000 steps in one day", "walk", bestSteps.toLong(), 10000, walk),
        Badge("15K day", "Walk 15,000 steps in one day", "walk", bestSteps.toLong(), 15000, walk),
        Badge("Goal getter", "Reach your step goal on 7 days", "walk", stepDays.toLong(), 7, walk),
        Badge("Step streak", "Reach your step goal 5 days in a row", "fire", stepStreak.toLong(), 5, walk),
        Badge("Wanderer", "Walk 100,000 steps in total", "run", totalSteps, 100000, walk),
        Badge("Globetrotter", "Walk 1,000,000 steps in total", "run", totalSteps, 1000000, walk),
        Badge("Iron", "Do 1,000 reps in total", "fitness", totalReps, 1000, train),
        Badge("Iron fist", "Do 10,000 reps in total", "fitness", totalReps, 10000, train),
        Badge("Gym rat", "Work out on 20 different days", "pushup", workoutDays.toLong(), 20, train),
        Badge("Regular", "Work out on 60 different days", "pushup", workoutDays.toLong(), 60, train),
        Badge("First run", "Finish your first run, walk or ride", "run", runs.size.toLong(), 1, move),
        Badge("5K club", "Cover 5 km in one go", "run", (longestKm * 1000).toLong(), 5000, move, "m"),
        Badge("10K club", "Cover 10 km in one go", "run", (longestKm * 1000).toLong(), 10000, move, "m"),
        Badge("Runner", "Run 50 km in total", "run", runKm.toLong(), 50, move, "km"),
        Badge("Pedal power", "Ride 50 km in total", "run", rideKm.toLong(), 50, move, "km"),
        Badge("Explorer", "Cover 200 km walking, running and riding", "run", allKm.toLong(), 200, move, "km"),
        Badge("Sleepyhead", "Log 7 nights of sleep", "sleep", sleepNights.toLong(), 7, mind),
        Badge("Dream team", "Log 30 nights of sleep", "sleep", sleepNights.toLong(), 30, mind),
        Badge("Self aware", "Fill the mood diary 7 times", "heart", moodEntries.toLong(), 7, mind),
        Badge("Weigh in", "Log your weight 10 times", "fitness", weightLogs.toLong(), 10, mind),
        Badge("Deep focus", "Focus for 300 minutes in total", "timer", focusTotal.toLong(), 300, mind),
        Badge("Zen", "Finish 10 breathing sessions", "spa", breathTotal.toLong(), 10, mind),
        Badge("Double goals", "Hit both step and water goals on 10 days", "star", bothDays.toLong(), 10, game),
        Badge("About me", "Fill in your profile", "heart", if (profileDone) 1 else 0, 1, game),
        Badge("Rival", "Join a compete room", "star", roomsJoined.toLong(), 1, game),
    )
    return AwardsResult(xp, level, xp - start, end - start, badges)
}
