package com.x.myview.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.x.myview.FlowApp
import com.x.myview.data.AppSettings
import com.x.myview.data.Backup
import com.x.myview.data.BackupData
import com.x.myview.data.db.MoodLogEntity
import com.x.myview.data.db.SleepLogEntity
import com.x.myview.data.db.WeightLogEntity
import com.x.myview.domain.exerciseTotal
import com.x.myview.domain.scheduledHabits
import com.x.myview.domain.waterTotal
import com.x.myview.data.db.ExerciseEntity
import com.x.myview.data.db.ExerciseLogEntity
import com.x.myview.data.db.HabitEntity
import com.x.myview.data.db.WaterLogEntity
import com.x.myview.reminders.Reminders
import com.x.myview.util.todayEpochDay
import com.x.myview.steps.StepService
import com.x.myview.run.RunStore
import com.x.myview.watch.BleHeartRate
import com.x.myview.watch.HealthConnectSync
import com.x.myview.watch.WatchStore
import com.x.myview.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val container = (app as FlowApp).container
    private val repo = container.repository
    private val settingsStore = container.settings
    private val stepTracker = container.stepTracker
    private val extras = container.extras

    val settings: StateFlow<AppSettings> = settingsStore.settings

    private val _today = MutableStateFlow(todayEpochDay())
    /** Today as an epoch day. Updates itself at midnight and when the app comes back to the front. */
    val today: StateFlow<Long> = _today.asStateFlow()

    val habits: StateFlow<List<HabitEntity>> =
        repo.habits.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val habitDone: StateFlow<Map<Long, Set<Long>>> =
        repo.habitDone.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val exercises: StateFlow<List<ExerciseEntity>> =
        repo.exercises.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val exerciseLogs: StateFlow<List<ExerciseLogEntity>> =
        repo.exerciseLogs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val waterLogs: StateFlow<List<WaterLogEntity>> =
        repo.waterLogs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Steps per day. Stays empty on phones without a step sensor. */
    val steps: StateFlow<Map<Long, Int>> = stepTracker.steps
    val stepsSupported: Boolean = stepTracker.isSupported

    val sleepLogs: StateFlow<List<SleepLogEntity>> =
        repo.sleep.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val weightLogs: StateFlow<List<WeightLogEntity>> =
        repo.weights.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val moodLogs: StateFlow<List<MoodLogEntity>> =
        repo.moods.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _celebrate = MutableStateFlow(0)
    /** Goes up by one every time a daily goal is completed; the root screen shows confetti on each change. */
    val celebrate: StateFlow<Int> = _celebrate.asStateFlow()

    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    /** Focused minutes and finished breathing sessions per day. */
    val focusMinutes: StateFlow<Map<Long, Int>> = extras.focusMinutes
    val breathSessions: StateFlow<Map<Long, Int>> = extras.breathSessions
    val focusEnd: StateFlow<Long> = extras.focusEnd
    val focusPlanned: StateFlow<Int> = extras.focusPlanned

    private fun celebrateNow() {
        if (settingsStore.settings.value.celebrate) _celebrate.value = _celebrate.value + 1
    }

    init {
        viewModelScope.launch { repo.ensureSeed() }
        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay()
                delay(Duration.between(now, midnight).toMillis() + 500)
                refreshDay()
            }
        }
    }

    /** Call when the app returns to the front: the timer above does not run while the phone sleeps. */
    fun refreshDay() {
        _today.value = todayEpochDay()
    }

    fun updateSettings(change: (AppSettings) -> AppSettings) {
        settingsStore.update(change)
        Reminders.scheduleAllAsync(app)
        WidgetUpdater.updateAllAsync(app)
        if (settingsStore.settings.value.liveSteps) StepService.startIfEnabled(app) else StepService.stop(app)
    }

    // ---- Steps ----
    fun startSteps() {
        stepTracker.startLive()
        StepService.startIfEnabled(app)
        // A connected watch: reconnect the Bluetooth band and pull the latest from Health Connect.
        WatchStore.init(app)
        BleHeartRate.reconnectSaved(app)
        val now = System.currentTimeMillis()
        if (WatchStore.data.value.hcOn && now - lastWatchSync > 60_000L) syncWatch()
    }

    private var lastWatchSync = 0L

    /** Steps per hour of the day, for the time-wise chart. */
    fun stepsByHour(day: Long): IntArray = stepTracker.hourly(day)

    /** Reads the watch numbers from Health Connect. [onDone] gets null on success or a short message. */
    fun syncWatch(onDone: (String?) -> Unit = {}) {
        lastWatchSync = System.currentTimeMillis()
        viewModelScope.launch {
            val msg = HealthConnectSync.sync(app, stepTracker)
            if (msg == null) WidgetUpdater.updateAllAsync(app)
            onDone(msg)
        }
    }

    fun stopSteps() = stepTracker.stopLive()
    fun stepsPermissionGranted(): Boolean = stepTracker.hasPermission()

    // ---- Habits ----
    fun toggleHabit(habitId: Long, day: Long, done: Boolean) {
        if (done && day == todayEpochDay()) {
            val planned = scheduledHabits(habits.value, day)
            val doneMap = habitDone.value
            fun isDone(id: Long) = day in (doneMap[id] ?: emptySet())
            val wasAll = planned.isNotEmpty() && planned.all { isDone(it.id) }
            val nowAll = planned.isNotEmpty() && planned.all { it.id == habitId || isDone(it.id) }
            if (nowAll && !wasAll) celebrateNow()
        }
        viewModelScope.launch {
            repo.setHabitDone(habitId, day, done)
            WidgetUpdater.updateAll(app)
        }
    }

    fun saveHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repo.saveHabit(habit)
            Reminders.scheduleAll(app)
            WidgetUpdater.updateAll(app)
        }
    }

    fun deleteHabit(id: Long) {
        viewModelScope.launch {
            repo.deleteHabit(id)
            Reminders.cancelHabit(app, id)
            WidgetUpdater.updateAll(app)
        }
    }

    // ---- Exercises ----
    fun saveExercise(e: ExerciseEntity) {
        viewModelScope.launch { repo.saveExercise(e) }
    }

    fun deleteExercise(id: Long) {
        viewModelScope.launch {
            repo.deleteExercise(id)
            WidgetUpdater.updateAll(app)
        }
    }

    fun addExerciseLog(exerciseId: Long, amount: Int) {
        val day = todayEpochDay()
        val goal = exercises.value.firstOrNull { it.id == exerciseId }?.dailyGoal ?: 0
        val before = exerciseTotal(exerciseLogs.value, exerciseId, day)
        if (goal > 0 && before < goal && before + amount >= goal) celebrateNow()
        viewModelScope.launch {
            repo.addExerciseLog(exerciseId, day, amount)
            WidgetUpdater.updateAll(app)
        }
    }

    fun deleteExerciseLog(id: Long) {
        viewModelScope.launch {
            repo.deleteExerciseLog(id)
            WidgetUpdater.updateAll(app)
        }
    }

    // ---- Water ----
    fun addWater(ml: Int) {
        val day = todayEpochDay()
        val goal = settingsStore.settings.value.waterGoalMl
        val before = waterTotal(waterLogs.value, day)
        if (before < goal && before + ml >= goal) celebrateNow()
        viewModelScope.launch {
            repo.addWater(day, ml)
            WidgetUpdater.updateAll(app)
        }
    }

    fun deleteWater(id: Long) {
        viewModelScope.launch {
            repo.deleteWater(id)
            WidgetUpdater.updateAll(app)
        }
    }

    // ---- Sleep, weight, mood ----
    fun saveSleep(day: Long, minutes: Int, quality: Int) {
        viewModelScope.launch { repo.saveSleep(day, minutes, quality) }
    }

    fun deleteSleep(day: Long) {
        viewModelScope.launch { repo.deleteSleep(day) }
    }

    fun saveWeight(day: Long, kg: Float) {
        viewModelScope.launch { repo.saveWeight(day, kg) }
    }

    fun deleteWeight(day: Long) {
        viewModelScope.launch { repo.deleteWeight(day) }
    }

    fun saveMood(day: Long, mood: Int, note: String) {
        viewModelScope.launch { repo.saveMood(day, mood, note) }
    }

    fun deleteMood(day: Long) {
        viewModelScope.launch { repo.deleteMood(day) }
    }

    // ---- Focus and breathing ----
    fun startFocus(minutes: Int) = extras.startFocus(minutes.coerceIn(1, 180))

    fun cancelFocus() = extras.clearFocus()

    /** If the running focus timer has run out, credit it and celebrate. Returns true when it did. */
    fun finishFocusIfDue(): Boolean {
        val end = extras.focusEnd.value
        if (end <= 0L || System.currentTimeMillis() < end) return false
        val day = java.time.Instant.ofEpochMilli(end).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
        extras.addFocus(day, extras.focusPlanned.value)
        extras.clearFocus()
        celebrateNow()
        return true
    }

    fun addBreathSession() = extras.addBreath(todayEpochDay())

    // ---- Backup ----
    fun clearBackupMessage() {
        _backupMessage.value = null
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _backupMessage.value = try {
                val snapshot = BackupData(
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
                    steps = stepTracker.steps.value,
                    focus = extras.focusMinutes.value,
                    breath = extras.breathSessions.value,
                    settings = settingsStore.settings.value,
                    hasExtras = true,
                    runs = RunStore.all(app),
                    hasRuns = true,
                )
                val text = org.json.JSONObject(Backup.toJson(repo.exportData(snapshot))).also {
                    com.x.myview.data.PersonalBackup.addTo(app, it)
                }.toString(2)
                withContext(Dispatchers.IO) {
                    val out = app.contentResolver.openOutputStream(uri) ?: error("Could not open the file")
                    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
                "Backup saved."
            } catch (e: Exception) {
                "Backup failed: ${e.message ?: "unknown error"}"
            }
        }
    }

    /** Saves every daily number and all runs as a CSV file for a spreadsheet. */
    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            _backupMessage.value = try {
                val text = com.x.myview.data.CsvExport.build(
                    stepTracker.steps.value, waterLogs.value, weightLogs.value, sleepLogs.value, moodLogs.value,
                    extras.focusMinutes.value, extras.breathSessions.value, RunStore.all(app),
                )
                withContext(Dispatchers.IO) {
                    val out = app.contentResolver.openOutputStream(uri) ?: error("Could not open the file")
                    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
                "Spreadsheet saved."
            } catch (e: Exception) {
                "Export failed: ${e.message ?: "unknown error"}"
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            _backupMessage.value = try {
                val text = withContext(Dispatchers.IO) {
                    val input = app.contentResolver.openInputStream(uri) ?: error("Could not open the file")
                    input.use { String(it.readBytes(), Charsets.UTF_8) }
                }
                val data = Backup.fromJson(text)
                repo.importData(data)
                if (data.hasExtras) {
                    stepTracker.replaceDays(data.steps)
                    extras.replaceCounters(data.focus, data.breath)
                    data.settings?.let { restored -> settingsStore.update { restored } }
                    if (settingsStore.settings.value.liveSteps) StepService.startIfEnabled(app) else StepService.stop(app)
                }
                if (data.hasRuns) RunStore.replaceAll(app, data.runs)
                val personal = com.x.myview.data.PersonalBackup.restoreFrom(app, org.json.JSONObject(text), todayEpochDay())
                Reminders.scheduleAll(app)
                WidgetUpdater.updateAll(app)
                "Restored ${data.habits.size} habits, ${data.exercises.size} exercises and ${data.habitLogs.size + data.exerciseLogs.size + data.water.size + data.sleep.size + data.weight.size + data.mood.size} log entries" + (if (data.hasExtras) ", plus steps, focus, breathing and settings" else "") + (if (data.hasRuns) " and ${data.runs.size} runs and walks" else "") + personal + "."
            } catch (e: Exception) {
                "Restore failed: ${e.message ?: "this is not a Flow backup"}. Your data was not changed."
            }
        }
    }
}
