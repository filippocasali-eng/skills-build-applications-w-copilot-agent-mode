package com.fitpilot.ai.data

import androidx.room.withTransaction
import com.fitpilot.ai.data.db.*
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.PersonalRecord
import com.fitpilot.engine.model.*
import com.fitpilot.engine.progression.Readiness
import com.fitpilot.engine.progression.Recommendation
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.schedule.SessionStatus
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FinishSummary(
    val sessionId: Long,
    val durationMin: Int,
    val exercisesDone: Int,
    val setsDone: Int,
    val volumeKg: Double,
    val records: List<PersonalRecord>,
    val musclesTrained: Map<Muscle, Double>,
    val previousVolumeKg: Double?,
    val nextRecommendations: List<Recommendation>,
    val programUpdates: List<String>,
)

/** Persistent workout session operations. Every change is written immediately (auto-save, crash safe). */
class WorkoutManager(private val repo: FitRepository) {
    private val db get() = repo.db
    private val dao get() = repo.db.workouts()

    suspend fun active(): WorkoutSessionEntity? = dao.anyActive()

    /** The active session of this profile only (another profile's session is never offered for resume). */
    suspend fun active(pid: Long): WorkoutSessionEntity? = dao.activeFor(pid)

    suspend fun start(pid: Long, name: String, exercises: List<PlannedExercise>, scheduledId: Long?, programId: Long?, gymId: Long, deload: Boolean): Long {
        // Check and insert under one lock and one transaction: a double tap cannot open two sessions.
        // Per profile: another profile's open session is never reused (it would mix two people's sets).
        return startLock.withLock { db.withTransaction { dao.activeFor(pid)?.id ?: dao.insert(
            WorkoutSessionEntity(profileId = pid, programId = programId, scheduledId = scheduledId, templateName = name, gymId = gymId,
                startedAt = repo.now(), endedAt = null, status = "ACTIVE", planJson = Codec.plannedJson(exercises.mapIndexed { i, e -> e.copy(order = i) }),
                currentIndex = 0, restEndsAt = null, restTotalSec = 0, pausedAt = null, pausedAccumMs = 0, sessionRpe = null, notes = "", isDeload = deload),
        ) } }
    }
    private val startLock = Mutex()

    fun plan(s: WorkoutSessionEntity): List<PlannedExercise> = Codec.plannedList(s.planJson)

    private suspend fun mutate(sessionId: Long, f: (WorkoutSessionEntity) -> WorkoutSessionEntity) {
        val s = dao.get(sessionId) ?: return
        dao.update(f(s))
    }

    suspend fun logSet(
        sessionId: Long, exerciseId: String, setIndex: Int, weightKg: Double?, reps: Int?, durationSec: Int? = null, distanceM: Double? = null,
        rir: Int? = null, rpe: Double? = null, warmup: Boolean = false, dropSet: Boolean = false, pain: Boolean = false, side: String = "",
        note: String = "", restSeconds: Int? = null,
    ): Long? {
        val w = weightKg?.takeIf { it in 0.0..1000.0 }
        val r = reps?.takeIf { it in 0..500 }
        val d = durationSec?.takeIf { it in 0..36_000 }
        val dist = distanceM?.takeIf { it in 0.0..100_000.0 }
        if (w == null && r == null && d == null && dist == null) return null
        return db.withTransaction {
            val existing = dao.sets(sessionId).firstOrNull { it.exerciseId == exerciseId && it.setIndex == setIndex && it.isWarmup == warmup && it.side == side }
            val entity = SetLogEntity(id = existing?.id ?: 0, sessionId = sessionId, exerciseId = exerciseId, setIndex = setIndex, weightKg = w, reps = r,
                durationSec = d, distanceM = dist, rir = rir?.coerceIn(0, 10), rpe = rpe?.coerceIn(1.0, 10.0), isWarmup = warmup, isDropSet = dropSet,
                pain = pain, side = side, note = note.take(200), completedAt = existing?.completedAt ?: repo.now())
            val id = if (existing != null) { dao.updateSet(entity); existing.id } else dao.insertSet(entity)
            if (restSeconds != null && restSeconds > 0 && !pain) {
                val s = dao.get(sessionId)
                if (s != null) dao.update(s.copy(restEndsAt = repo.now() + restSeconds * 1000L, restTotalSec = restSeconds))
            }
            id
        }
    }

    /**
     * Logs the next work set of an exercise. The set number is computed inside the transaction from the stored rows, so a
     * fast second tap can never reuse the number of the set just written (which would overwrite it).
     * Returns the new row id and its set number, or null if the values are invalid.
     */
    suspend fun logNextSet(
        sessionId: Long, exerciseId: String, weightKg: Double?, reps: Int?, durationSec: Int?, rir: Int?, dropSet: Boolean, pain: Boolean,
        side: String, restSeconds: Int?, distanceM: Double? = null, note: String = "",
    ): Pair<Long, Int>? = db.withTransaction {
        val idx = (dao.sets(sessionId).filter { it.exerciseId == exerciseId && !it.isWarmup && it.side == side }.maxOfOrNull { it.setIndex } ?: 0) + 1
        logSet(sessionId, exerciseId, idx, weightKg, reps, durationSec, distanceM, rir = rir, warmup = false, dropSet = dropSet, pain = pain, side = side,
            note = note, restSeconds = restSeconds)?.let { it to idx }
    }

    /** Puts back a deleted set exactly as it was (same values and time, so it returns to its place in the table). */
    suspend fun restoreSet(set: SetLogEntity): Long = dao.insertSet(set.copy(id = 0))

    /**
     * Removes the most recent set and realigns the session in the same transaction: the rest it started is cleared and the
     * current exercise goes back to the one of the removed set, so counters, timer and the next prefill agree again.
     */
    suspend fun undoLastSet(sessionId: Long): SetLogEntity? = db.withTransaction {
        val last = dao.sets(sessionId).maxByOrNull { it.completedAt } ?: return@withTransaction null
        dao.deleteSet(last)
        dao.get(sessionId)?.let { s ->
            val idx = plan(s).indexOfFirst { it.exerciseId == last.exerciseId }
            dao.update(s.copy(restEndsAt = null, currentIndex = if (idx >= 0) idx else s.currentIndex))
        }
        last
    }

    /** Deletes one specific set (by id) and, if it was the latest one, clears the rest it started. */
    suspend fun undoSet(sessionId: Long, setId: Long, returnToIndex: Int?): Boolean = db.withTransaction {
        val all = dao.sets(sessionId)
        val set = all.firstOrNull { it.id == setId } ?: return@withTransaction false
        val wasLatest = all.maxByOrNull { it.completedAt }?.id == setId
        dao.deleteSet(set)
        dao.get(sessionId)?.let { s ->
            var n = s
            if (wasLatest) n = n.copy(restEndsAt = null)
            if (returnToIndex != null) n = n.copy(currentIndex = returnToIndex.coerceIn(0, (plan(s).size - 1).coerceAtLeast(0)))
            if (n != s) dao.update(n)
        }
        true
    }

    suspend fun deleteSet(set: SetLogEntity) = dao.deleteSet(set)
    suspend fun updateSet(set: SetLogEntity) = dao.updateSet(set)

    suspend fun startRest(sessionId: Long, seconds: Int) = mutate(sessionId) { it.copy(restEndsAt = repo.now() + seconds * 1000L, restTotalSec = seconds) }
    suspend fun adjustRest(sessionId: Long, deltaSec: Int) = mutate(sessionId) { s ->
        val end = s.restEndsAt ?: return@mutate s
        val newEnd = end + deltaSec * 1000L
        if (newEnd <= repo.now()) s.copy(restEndsAt = null) else s.copy(restEndsAt = newEnd, restTotalSec = (s.restTotalSec + deltaSec).coerceAtLeast(1))
    }
    suspend fun skipRest(sessionId: Long) = mutate(sessionId) { it.copy(restEndsAt = null) }

    suspend fun pause(sessionId: Long) = mutate(sessionId) { if (it.pausedAt == null) it.copy(pausedAt = repo.now(), restEndsAt = null) else it }
    suspend fun resume(sessionId: Long) = mutate(sessionId) { s ->
        val p = s.pausedAt ?: return@mutate s
        s.copy(pausedAt = null, pausedAccumMs = s.pausedAccumMs + (repo.now() - p))
    }

    fun elapsedMs(s: WorkoutSessionEntity, now: Long): Long {
        val end = s.endedAt ?: now
        val pausedNow = s.pausedAt?.let { end - it } ?: 0L
        return (end - s.startedAt - s.pausedAccumMs - pausedNow).coerceAtLeast(0)
    }

    suspend fun setCurrent(sessionId: Long, index: Int) = mutate(sessionId) { s -> s.copy(currentIndex = index.coerceIn(0, (plan(s).size - 1).coerceAtLeast(0))) }

    suspend fun updatePlan(sessionId: Long, transform: (MutableList<PlannedExercise>) -> Unit) = mutate(sessionId) { s ->
        val list = plan(s).toMutableList()
        transform(list)
        s.copy(planJson = Codec.plannedJson(list.mapIndexed { i, e -> e.copy(order = i) }), currentIndex = s.currentIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
    }

    /**
     * "Ho meno tempo": exercises already started stay as they are; the ones not started yet are shortened with the same
     * engine rule used on Today (fewer accessory sets first, then optional exercises, main lifts kept). Returns how many
     * sets were removed.
     */
    suspend fun adaptRemaining(sessionId: Long, minutesLeft: Int): Int {
        val s = dao.get(sessionId) ?: return 0
        val started = dao.sets(sessionId).filter { !it.isWarmup }.map { it.exerciseId }.toSet()
        val before = plan(s)
        val (doneOrStarted, todo) = before.partition { it.exerciseId in started }
        if (todo.isEmpty()) return 0
        val budget = (minutesLeft - com.fitpilot.engine.model.DurationEstimator.minutes(doneOrStarted) / 2).coerceAtLeast(5)
        val adapted = com.fitpilot.engine.training.TrainingEngine.adaptToMinutes(todo, budget)
        val removed = todo.sumOf { it.sets } - adapted.sumOf { it.sets }
        // Keep the original order; drop the exercises the adaptation removed.
        val result = before.mapNotNull { pe -> if (pe.exerciseId in started) pe else adapted.firstOrNull { it.exerciseId == pe.exerciseId } }
        val currentId = before.getOrNull(s.currentIndex)?.exerciseId
        updatePlan(sessionId) { l -> l.clear(); l += result }
        val newIndex = result.indexOfFirst { it.exerciseId == currentId }
        if (newIndex >= 0) setCurrent(sessionId, newIndex)
        return removed
    }

    suspend fun move(sessionId: Long, from: Int, to: Int) = updatePlan(sessionId) { l ->
        if (from in l.indices && to in l.indices) l.add(to, l.removeAt(from))
    }

    suspend fun addExercise(sessionId: Long, exercise: Exercise) = updatePlan(sessionId) { l ->
        if (l.none { it.exerciseId == exercise.id }) l += PlannedExercise(exercise.id, l.size, if (exercise.type == ExerciseType.COMPOUND) SlotRole.SECONDARY else SlotRole.ACCESSORY,
            3, exercise.defaultRepMin, exercise.defaultRepMax, 2, if (exercise.type == ExerciseType.COMPOUND) 120 else 75, rationale = "Aggiunto da te durante la seduta.")
    }

    suspend fun removeExercise(sessionId: Long, exerciseId: String) = updatePlan(sessionId) { l -> l.removeAll { it.exerciseId == exerciseId } }

    suspend fun swapExercise(sessionId: Long, oldId: String, replacement: Exercise, reason: String) = updatePlan(sessionId) { l ->
        val i = l.indexOfFirst { it.exerciseId == oldId }
        if (i >= 0 && l.none { it.exerciseId == replacement.id }) {
            val old = l[i]
            l[i] = old.copy(exerciseId = replacement.id, warmupSets = if (replacement.logging == LoggingMode.WEIGHT_REPS) old.warmupSets else 0,
                rationale = "Sostituisce l'esercizio previsto ($reason).", alternatives = emptyList())
        }
    }

    suspend fun addSet(sessionId: Long, exerciseId: String) = updatePlan(sessionId) { l ->
        val i = l.indexOfFirst { it.exerciseId == exerciseId }
        if (i >= 0) l[i] = l[i].copy(sets = (l[i].sets + 1).coerceAtMost(10))
    }

    suspend fun setNotes(sessionId: Long, notes: String) = mutate(sessionId) { it.copy(notes = notes.take(1000)) }

    suspend fun discard(sessionId: Long) {
        db.withTransaction { dao.get(sessionId)?.let { dao.update(it.copy(status = "DISCARDED", endedAt = repo.now(), restEndsAt = null)) } }
    }

    suspend fun finish(sessionId: Long, sessionRpe: Int?, notes: String, safety: SafetyAssessment): FinishSummary? {
        val s = dao.get(sessionId) ?: return null
        // Idempotent: a second call (double tap, notification action) must not store records and recommendations twice.
        if (s.status != "ACTIVE") return null
        val sets = dao.sets(sessionId)
        val now = repo.now()
        val pausedExtra = s.pausedAt?.let { now - it } ?: 0
        val ended = s.copy(status = "COMPLETED", endedAt = now, restEndsAt = null, pausedAt = null, pausedAccumMs = s.pausedAccumMs + pausedExtra,
            sessionRpe = sessionRpe?.coerceIn(1, 10), notes = notes.take(1000))
        val lib = repo.library.value
        val day = Instant.ofEpochMilli(s.startedAt).atZone(repo.zone()).toLocalDate().toEpochDay()
        val previous = repo.sessionSummaries(s.profileId)
        val summary = SessionSummary(s.id, day, s.startedAt, now, s.templateName, sets.map { it.toRecord() }, sessionRpe, s.gymId)
        val records = AnalyticsEngine.newRecords(summary, previous, lib)
        db.withTransaction {
            dao.update(ended)
            s.scheduledId?.let { id -> db.programs().scheduledById(id)?.let { db.programs().updateScheduled(listOf(it.copy(status = SessionStatus.COMPLETED.name))) } }
            db.tracking().insertRecords(records.map {
                PersonalRecordEntity(profileId = s.profileId, exerciseId = it.exerciseId, type = it.type.name, value = it.value, epochDay = it.epochDay,
                    sessionId = s.id, gymId = it.gymId, detail = it.detail)
            })
        }
        // Next-session recommendations from the updated history (stored for transparency).
        val bundle = repo.loadBundle(s.profileId)
        val nextRecs = mutableListOf<Recommendation>()
        if (bundle != null) {
            plan(s).filter { pe -> sets.any { it.exerciseId == pe.exerciseId } }.forEach { pe ->
                repo.recommendationFor(s.profileId, pe, bundle.gym, false, Readiness.GOOD, safety)?.let { r ->
                    nextRecs += r
                    db.tracking().insertRecommendation(RecommendationEntity(profileId = s.profileId, sessionId = s.id, exerciseId = r.exerciseId,
                        action = r.action.name, weightKg = r.weightKg, targetReps = r.targetReps, reason = r.reason, createdAt = now))
                }
            }
        }
        val prevSame = previous.filter { it.templateName == s.templateName && it.id != s.id }.maxByOrNull { it.startEpochMs }
        val work = sets.filter { !it.isWarmup }
        val updates = nextRecs.filter { it.action.name.startsWith("INCREASE") || it.action.name.startsWith("DECREASE") || it.action.name == "HOLD_PAIN" }
            .map { (lib[it.exerciseId]?.nameIt ?: it.exerciseId) + ": " + it.action.labelIt.lowercase() + (it.weightKg?.let { w -> " → ${com.fitpilot.engine.progression.ProgressionEngine.fmt(w)} kg" } ?: "") }
        return FinishSummary(
            sessionId = s.id, durationMin = (repo.db.workouts().get(s.id)?.let { elapsedMs(it, now) } ?: 0L).div(60_000).toInt(),
            exercisesDone = work.map { it.exerciseId }.distinct().size, setsDone = work.size,
            volumeKg = summary.sets.sumOf { AnalyticsEngine.setVolume(it, lib) }, records = records,
            musclesTrained = AnalyticsEngine.setsPerMuscle(summary.sets, lib),
            previousVolumeKg = prevSame?.sets?.sumOf { AnalyticsEngine.setVolume(it, lib) },
            nextRecommendations = nextRecs, programUpdates = updates,
        )
    }
}
