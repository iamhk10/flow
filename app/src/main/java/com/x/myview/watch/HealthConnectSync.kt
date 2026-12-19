package com.x.myview.watch

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.x.myview.steps.StepTracker
import com.x.myview.util.todayEpochDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reads what a smart watch has written to Health Connect (Android's shared health store).
 *
 * Almost every watch brand (Samsung, Google Pixel / Fitbit, Garmin, Xiaomi / Zepp, Huawei, Oppo, OnePlus,
 * Noise, boAt, Wear OS ...) can push its data there from its own app. Flow then only reads it. This is
 * read-only: nothing is ever written back and nothing leaves the phone.
 */
object HealthConnectSync {
    const val PROVIDER = "com.google.android.apps.healthdata"

    val PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
    )

    /** 0 = ready, 1 = Health Connect missing or needs an update, 2 = not supported on this phone. */
    fun availability(ctx: Context): Int = when (HealthConnectClient.getSdkStatus(ctx)) {
        HealthConnectClient.SDK_AVAILABLE -> 0
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> 1
        else -> 2
    }

    suspend fun grantedPermissions(ctx: Context): Set<String> = try {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions()
    } catch (_: Exception) {
        emptySet()
    }

    /**
     * Reads today (and the last week of steps) and stores the numbers. Returns null when it worked, otherwise a
     * short message for the screen.
     */
    suspend fun sync(ctx: Context, tracker: StepTracker): String? = withContext(Dispatchers.IO) {
        try {
            if (availability(ctx) != 0) return@withContext "Health Connect is not ready on this phone."
            val client = HealthConnectClient.getOrCreate(ctx)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.contains(HealthPermission.getReadPermission(StepsRecord::class))) {
                return@withContext "Allow Health Connect first."
            }
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val start = today.atStartOfDay(zone).toInstant()
            val now = Instant.now()
            val todayRange = TimeRangeFilter.between(start, now)

            suspend fun total(from: Instant, to: Instant): Long {
                val r = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(from, to)))
                return r[StepsRecord.COUNT_TOTAL] ?: 0L
            }

            // Steps for the last 7 days, so the history charts fill in too.
            for (back in 0L..6L) {
                val d = today.minusDays(back)
                val from = d.atStartOfDay(zone).toInstant()
                val to = if (back == 0L) now else d.plusDays(1).atStartOfDay(zone).toInstant()
                val n = try { total(from, to).toInt() } catch (_: Exception) { 0 }
                if (n > 0) tracker.setExternal(todayEpochDay() - back, n)
            }

            val steps = total(start, now).toInt()
            var kcal = 0
            var dist = 0
            var exMin = 0
            if (granted.contains(HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class))) {
                kcal = try {
                    val r = client.aggregate(AggregateRequest(setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL), todayRange))
                    r[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories?.toInt() ?: 0
                } catch (_: Exception) { 0 }
            }
            if (granted.contains(HealthPermission.getReadPermission(DistanceRecord::class))) {
                dist = try {
                    val r = client.aggregate(AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), todayRange))
                    r[DistanceRecord.DISTANCE_TOTAL]?.inMeters?.toInt() ?: 0
                } catch (_: Exception) { 0 }
            }
            if (granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))) {
                exMin = try {
                    val r = client.aggregate(AggregateRequest(setOf(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL), todayRange))
                    (r[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]?.toMinutes() ?: 0L).toInt()
                } catch (_: Exception) { 0 }
            }
            // Last night: from 6 pm yesterday to now, so a sleep that ended this morning counts for today.
            var sleep = 0
            if (granted.contains(HealthPermission.getReadPermission(SleepSessionRecord::class))) {
                sleep = try {
                    val from = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
                    val r = client.aggregate(AggregateRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL), TimeRangeFilter.between(from, now)))
                    (r[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes() ?: 0L).toInt()
                } catch (_: Exception) { 0 }
            }
            var weight = 0f
            if (granted.contains(HealthPermission.getReadPermission(WeightRecord::class))) {
                weight = try {
                    val from = today.minusDays(30).atStartOfDay(zone).toInstant()
                    val res = client.readRecords(ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.between(from, now)))
                    res.records.maxByOrNull { it.time }?.weight?.inKilograms?.toFloat() ?: 0f
                } catch (_: Exception) { 0f }
            }
            val hr = ArrayList<HrSample>()
            if (granted.contains(HealthPermission.getReadPermission(HeartRateRecord::class))) {
                try {
                    val res = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, todayRange, pageSize = 1000))
                    for (rec in res.records) for (s in rec.samples) {
                        hr.add(HrSample(s.time.toEpochMilli(), s.beatsPerMinute.toInt()))
                    }
                    hr.sortBy { it.at }
                } catch (_: Exception) {
                }
            }
            WatchStore.applyHealthConnect(ctx, steps, kcal, dist, sleep, exMin, weight, hr)
            null
        } catch (e: SecurityException) {
            "Permission missing: open Health Connect and allow Flow."
        } catch (e: Exception) {
            "Could not read Health Connect (${e.javaClass.simpleName})."
        }
    }
}
