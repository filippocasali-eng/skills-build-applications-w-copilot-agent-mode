package com.fitpilot.ai.features.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import com.fitpilot.ai.data.FitRepository
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.SettingsStore
import com.fitpilot.ai.data.db.DailyHealthEntity
import com.fitpilot.ai.data.db.MeasurementEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId

enum class HcAvailability { AVAILABLE, NEEDS_UPDATE, NOT_SUPPORTED }

data class SyncReport(val weights: Int, val bodyFat: Int, val days: Int, val errors: List<String>) {
    val summary: String get() = buildString {
        append("Importati: $weights pesate, $bodyFat misure di massa grassa, dati giornalieri per $days giorni.")
        if (errors.isNotEmpty()) append(" Non disponibili: ${errors.joinToString()}.")
    }
}

/**
 * Optional Health Connect integration. The app works fully without it. Each data type is read only if the user granted
 * the corresponding permission; records keep their source package and are de-duplicated by Health Connect record id.
 * Device-level behaviour (Samsung Health as data source) must be verified on a real device: see dist/KNOWN_ISSUES.md.
 */
class HealthConnectManager(private val context: Context, private val repo: FitRepository, private val settings: SettingsStore) {

    val readPermissions = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
    )
    val writePermissions = setOf(
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
    )
    val allPermissions = readPermissions + writePermissions

    fun availability(): HcAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HcAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HcAvailability.NEEDS_UPDATE
        else -> HcAvailability.NOT_SUPPORTED
    }

    fun permissionContract() = PermissionController.createRequestPermissionResultContract()

    private fun client() = HealthConnectClient.getOrCreate(context)

    suspend fun granted(): Set<String> = if (availability() == HcAvailability.AVAILABLE) runCatching { client().permissionController.getGrantedPermissions() }.getOrDefault(emptySet()) else emptySet()

    /** Revokes every permission granted to this app and disables the integration. Imported data stays unless deleted. */
    suspend fun disconnect() {
        runCatching { client().permissionController.revokeAllPermissions() }
        settings.update { it.copy(healthConnectEnabled = false, healthConnectLastSync = 0) }
    }

    /** Incremental import since the last sync (first sync: 30 days). */
    suspend fun sync(pid: Long): SyncReport {
        val g = granted()
        val s = settings.current()
        val zone = repo.zone()
        val now = Instant.ofEpochMilli(repo.now())
        val since = if (s.healthConnectLastSync > 0) Instant.ofEpochMilli(s.healthConnectLastSync).minusSeconds(2 * 86_400) else now.minusSeconds(30L * 86_400)
        val errors = mutableListOf<String>()
        var weights = 0; var fat = 0
        val c = client()
        val tracking = repo.db.tracking()

        if (HealthPermission.getReadPermission(WeightRecord::class) in g) runCatching {
            c.readRecords(ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.between(since, now))).records.forEach { r ->
                if (r.metadata.dataOrigin.packageName == context.packageName) return@forEach // our own writes
                val kg = r.weight.inKilograms
                if (kg in 25.0..350.0) {
                    val id = tracking.insertMeasurement(MeasurementEntity(profileId = pid, epochDay = LocalDate.ofInstant(r.time, zone).toEpochDay(), type = MeasureType.WEIGHT.name,
                        value = kg, source = "HC:" + r.metadata.dataOrigin.packageName, externalId = r.metadata.id, createdAt = repo.now()))
                    if (id > 0) weights++
                }
            }
        }.onFailure { errors += "peso" } else errors += "peso (permesso non concesso)"

        if (HealthPermission.getReadPermission(BodyFatRecord::class) in g) runCatching {
            c.readRecords(ReadRecordsRequest(BodyFatRecord::class, TimeRangeFilter.between(since, now))).records.forEach { r ->
                if (r.metadata.dataOrigin.packageName == context.packageName) return@forEach
                val pct = r.percentage.value
                if (pct in 2.0..70.0) {
                    val id = tracking.insertMeasurement(MeasurementEntity(profileId = pid, epochDay = LocalDate.ofInstant(r.time, zone).toEpochDay(), type = MeasureType.BODY_FAT.name,
                        value = pct, source = "HC:" + r.metadata.dataOrigin.packageName, externalId = r.metadata.id, createdAt = repo.now()))
                    if (id > 0) fat++
                }
            }
        }.onFailure { errors += "massa grassa" }

        // Daily aggregates (Health Connect de-duplicates overlapping sources in aggregations).
        val startDay = LocalDate.ofInstant(since, zone)
        val range = TimeRangeFilter.between(startDay.atStartOfDay(), LocalDateTime.ofInstant(now, zone))
        val daily = mutableMapOf<Long, DailyHealthEntity>()
        fun day(d: Long) = daily.getOrPut(d) { DailyHealthEntity(pid, d, null, null, null, null, null, "", repo.now()) }
        val metrics = buildSet {
            if (HealthPermission.getReadPermission(StepsRecord::class) in g) add(StepsRecord.COUNT_TOTAL)
            if (HealthPermission.getReadPermission(DistanceRecord::class) in g) add(DistanceRecord.DISTANCE_TOTAL)
            if (HealthPermission.getReadPermission(HeartRateRecord::class) in g) add(HeartRateRecord.BPM_AVG)
            if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in g) add(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL)
            if (HealthPermission.getReadPermission(SleepSessionRecord::class) in g) add(SleepSessionRecord.SLEEP_DURATION_TOTAL)
        }
        if (metrics.isNotEmpty()) runCatching {
            c.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(metrics, range, Period.ofDays(1))).forEach { b ->
                val d = b.startTime.toLocalDate().toEpochDay()
                val r = b.result
                val sources = r.dataOrigins.joinToString(",") { it.packageName }
                daily[d] = day(d).copy(
                    steps = r[StepsRecord.COUNT_TOTAL],
                    distanceM = r[DistanceRecord.DISTANCE_TOTAL]?.inMeters,
                    avgHeartRate = r[HeartRateRecord.BPM_AVG]?.toInt(),
                    exerciseMinutes = r[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]?.toMinutes()?.toInt(),
                    sleepMinutes = r[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()?.toInt(),
                    sources = sources,
                )
            }
        }.onFailure { errors += "dati giornalieri" }
        daily.values.filter { it.steps != null || it.sleepMinutes != null || it.avgHeartRate != null || it.distanceM != null || it.exerciseMinutes != null }
            .forEach { tracking.upsertDailyHealth(it) }

        settings.update { it.copy(healthConnectEnabled = true, healthConnectLastSync = repo.now()) }
        return SyncReport(weights, fat, daily.size, errors)
    }

    /** Exports a body weight entered in FitPilot (only if write permission was granted). */
    suspend fun writeWeight(measurementId: Long, epochDay: Long, kg: Double): Boolean {
        if (HealthPermission.getWritePermission(WeightRecord::class) !in granted()) return false
        val zone = repo.zone()
        val time = LocalDate.ofEpochDay(epochDay).atTime(8, 0).atZone(zone).toInstant()
        return runCatching {
            client().insertRecords(listOf(WeightRecord(time = time, zoneOffset = zone.rules.getOffset(time), weight = Mass.kilograms(kg),
                metadata = Metadata(clientRecordId = "fitpilot-weight-$measurementId"))))
        }.isSuccess
    }

    /** Exports a completed workout as a strength-training exercise session. */
    suspend fun writeWorkout(sessionId: Long, title: String, startMs: Long, endMs: Long): Boolean {
        if (HealthPermission.getWritePermission(ExerciseSessionRecord::class) !in granted() || endMs <= startMs) return false
        val zone: ZoneId = repo.zone()
        val start = Instant.ofEpochMilli(startMs); val end = Instant.ofEpochMilli(endMs)
        return runCatching {
            client().insertRecords(listOf(ExerciseSessionRecord(startTime = start, startZoneOffset = zone.rules.getOffset(start), endTime = end,
                endZoneOffset = zone.rules.getOffset(end), exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, title = title.take(60),
                metadata = Metadata(clientRecordId = "fitpilot-workout-$sessionId"))))
        }.isSuccess
    }
}
