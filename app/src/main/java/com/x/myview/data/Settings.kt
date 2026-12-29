package com.x.myview.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

/** The app has two fonts only: the phone's default and a serif. */
enum class FontOption(val label: String) {
    DEFAULT("Default"),
    SERIF("Serif"),
}

/** Overall look. Health is the Google Health style (default); Midnight is silver and violet glass; Classic is the first design. */
enum class AppLook(val label: String) { MIDNIGHT("Midnight"), CLASSIC("Classic"), BENTO("Bento"), HEALTH("Health"), VITALITY("Vitality") }

/** The phone-maker style of the app: colours, corner size and bar style change with it. */
enum class DesignStyle(val label: String) {
    NOTHING("Nothing"),
    APPLE("Apple"),
    SAMSUNG("Samsung"),
    HUAWEI("Huawei"),
    OPPO("Oppo"),
}

/** Health and Vitality share the clean "white cards on a pale sheet" components. */
val AppLook.healthLike: Boolean get() = this == AppLook.HEALTH || this == AppLook.VITALITY

/** Font for big titles and numbers (the body text uses [FontOption]). */
enum class DisplayFont(val label: String) {
    BLACK("Default"),
    SERIF("Serif"),
}

enum class TextSize(val label: String, val scale: Float) {
    SMALL("Small", 0.9f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.12f),
    XL("Extra large", 1.25f),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentIndex: Int = 0,
    val dynamicColor: Boolean = false,
    val glass: Boolean = false,
    /** Daily water goal in ml. */
    val waterGoalMl: Int = 2500,
    /** Size of the "one glass" quick-add button in ml. */
    val glassMl: Int = 250,
    /** Daily step goal. */
    val stepGoal: Int = 8000,
    val waterReminder: Boolean = false,
    /** Hours between water reminders (they run 8:00 to 22:00). */
    val waterIntervalH: Int = 2,
    val workoutReminder: Boolean = false,
    /** Workout reminder time as minutes after midnight. */
    val workoutReminderMin: Int = 18 * 60,
    val fontOption: FontOption = FontOption.DEFAULT,
    val textSize: TextSize = TextSize.NORMAL,
    /** Sleep goal in minutes. */
    val sleepGoalMin: Int = 8 * 60,
    /** Show weight in pounds instead of kilograms (data is always stored in kg). */
    val useLb: Boolean = false,
    /** Weight goal in kg, 0 = no goal. */
    val weightGoalKg: Float = 0f,
    val haptics: Boolean = true,
    /** Confetti when a daily goal is completed. */
    val celebrate: Boolean = true,
    /** Keep counting steps in the background with a quiet notification, so widgets update at once. */
    val liveSteps: Boolean = true,
    val look: AppLook = AppLook.VITALITY,
    val design: DesignStyle = DesignStyle.NOTHING,
    val displayFont: DisplayFont = DisplayFont.BLACK,
    /** Look of the picture-style widgets: 0 = light, 1 = dark, 2 = accent colour. */
    val widgetStyle: Int = 0,
    /** Optional Google Gemini key for the AI coach after a run. Typed by the user, kept only on this phone. */
    val geminiKey: String = "",
    /** Speak the distance and pace out loud during a run. */
    val voiceCoach: Boolean = true,
)

/** Small settings store on top of SharedPreferences. Exposes the settings as a StateFlow. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("myview_settings", Context.MODE_PRIVATE)

    init {
        // v1.9: everyone gets the new Vitality look once; it can still be switched back in Settings.
        if (!prefs.getBoolean("vitalityApplied", false)) {
            prefs.edit().putInt("look3", AppLook.VITALITY.ordinal).putBoolean("vitalityApplied", true).apply()
        }
    }

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun read(): AppSettings {
        val mode = ThemeMode.values().getOrElse(prefs.getInt("themeMode", 0)) { ThemeMode.SYSTEM }
        return AppSettings(
            themeMode = mode,
            accentIndex = prefs.getInt("accentIndex", 0),
            dynamicColor = false,
            glass = prefs.getBoolean("glass", false),
            waterGoalMl = prefs.getInt("waterGoalMl", 2500).coerceIn(500, 8000),
            glassMl = prefs.getInt("glassMl", 250).coerceIn(50, 1500),
            stepGoal = prefs.getInt("stepGoal", 8000).coerceIn(1000, 50000),
            waterReminder = prefs.getBoolean("waterReminder", false),
            waterIntervalH = prefs.getInt("waterIntervalH", 2).coerceIn(1, 6),
            workoutReminder = prefs.getBoolean("workoutReminder", false),
            workoutReminderMin = prefs.getInt("workoutReminderMin", 18 * 60).coerceIn(0, 1439),
            // Older versions had six fonts; only "Serif" (old number 4) survives.
            fontOption = if (prefs.getInt("fontChoice", if (prefs.getInt("fontOption", 0) == 4) 1 else 0) == 1) FontOption.SERIF else FontOption.DEFAULT,
            textSize = TextSize.values().getOrElse(prefs.getInt("textSize", 1)) { TextSize.NORMAL },
            sleepGoalMin = prefs.getInt("sleepGoalMin", 480).coerceIn(240, 720),
            useLb = prefs.getBoolean("useLb", false),
            weightGoalKg = prefs.getFloat("weightGoalKg", 0f).coerceIn(0f, 500f),
            haptics = prefs.getBoolean("haptics", true),
            celebrate = prefs.getBoolean("celebrate", true),
            liveSteps = prefs.getBoolean("liveSteps", true),
            // One look only: the combined Vitality design.
            look = AppLook.VITALITY,
            design = DesignStyle.values().getOrElse(prefs.getInt("design", 0)) { DesignStyle.NOTHING },
            displayFont = if (prefs.getInt("fontChoice", if (prefs.getInt("fontOption", 0) == 4) 1 else 0) == 1) DisplayFont.SERIF else DisplayFont.BLACK,
            widgetStyle = prefs.getInt("widgetStyle", 0).coerceIn(0, 2),
            geminiKey = prefs.getString("geminiKey", "") ?: "",
            voiceCoach = prefs.getBoolean("voiceCoach", true),
        )
    }

    fun update(change: (AppSettings) -> AppSettings) {
        val next = change(_settings.value)
        _settings.value = next
        prefs.edit()
            .putInt("themeMode", next.themeMode.ordinal)
            .putInt("accentIndex", next.accentIndex)
            .putBoolean("dynamicColor", next.dynamicColor)
            .putBoolean("glass", next.glass)
            .putInt("waterGoalMl", next.waterGoalMl)
            .putInt("glassMl", next.glassMl)
            .putInt("stepGoal", next.stepGoal)
            .putBoolean("waterReminder", next.waterReminder)
            .putInt("waterIntervalH", next.waterIntervalH)
            .putBoolean("workoutReminder", next.workoutReminder)
            .putInt("workoutReminderMin", next.workoutReminderMin)
            .putInt("fontChoice", if (next.fontOption == FontOption.SERIF) 1 else 0)
            .putInt("textSize", next.textSize.ordinal)
            .putInt("sleepGoalMin", next.sleepGoalMin)
            .putBoolean("useLb", next.useLb)
            .putFloat("weightGoalKg", next.weightGoalKg)
            .putBoolean("haptics", next.haptics)
            .putBoolean("celebrate", next.celebrate)
            .putBoolean("liveSteps", next.liveSteps)
            .putInt("look3", AppLook.VITALITY.ordinal)
            .putInt("design", next.design.ordinal)
            .putInt("widgetStyle", next.widgetStyle)
            .putString("geminiKey", next.geminiKey)
            .putBoolean("voiceCoach", next.voiceCoach)
            .apply()
    }
}
