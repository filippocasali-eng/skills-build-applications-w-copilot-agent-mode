package com.fitpilot.engine.analytics

import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.model.MuscleGroup
import com.fitpilot.engine.model.SessionSummary
import com.fitpilot.engine.model.SetRecord
import com.fitpilot.engine.progression.LoadMath
import com.fitpilot.engine.progression.ProgressionEngine.fmt
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

@Serializable
enum class RecordType(val labelIt: String) { MAX_WEIGHT("Carico massimo"), E1RM("1RM stimato"), MAX_REPS("Ripetizioni massime"), SET_VOLUME("Volume in una serie") }

@Serializable
data class PersonalRecord(val exerciseId: String, val type: RecordType, val value: Double, val epochDay: Long, val sessionId: Long, val gymId: Long = 0, val detail: String = "")

data class Point(val epochDay: Long, val value: Double)

data class WeekStats(
    val weekStartEpochDay: Long,
    val sessions: Int,
    val hardSets: Int,
    val volumeKg: Double,
    val minutes: Int,
    val setsPerMuscle: Map<Muscle, Double>,
)

/**
 * Statistics computed exclusively from logged data (docs/ALGORITHMS.md §Statistiche).
 * - Warm-up sets never count as working sets or volume.
 * - "Hard set" = working set with RIR <= 4 or RIR not recorded.
 * - Volume (tonnage) = sum(weight × reps) of working weighted sets, kg.
 * - Machine-specific loads are compared only within the same gym.
 */
object AnalyticsEngine {

    fun isHardSet(s: SetRecord) = !s.isWarmup && s.completed && (s.rir == null || s.rir <= 4)

    /**
     * Lifted load × reps. Assisted exercises store the assistance (more = easier) in weightKg: it is not a lifted load,
     * so it never counts as volume. Without the library the assisted check cannot be made: pass it wherever available.
     */
    fun setVolume(s: SetRecord, library: ExerciseLibrary? = null): Double {
        if (s.isWarmup || !s.completed || s.weightKg == null || s.reps == null) return 0.0
        if (library?.get(s.exerciseId)?.logging == LoggingMode.ASSISTED_REPS) return 0.0
        return s.weightKg * s.reps
    }

    fun weekStart(epochDay: Long): Long = LocalDate.ofEpochDay(epochDay).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()

    fun setsPerMuscle(sets: List<SetRecord>, library: ExerciseLibrary): Map<Muscle, Double> {
        val map = mutableMapOf<Muscle, Double>()
        sets.filter { isHardSet(it) }.forEach { s ->
            val e = library[s.exerciseId] ?: return@forEach
            if (!e.isResistance) return@forEach
            e.primaryMuscles.forEach { map[it] = (map[it] ?: 0.0) + 1.0 }
            e.secondaryMuscles.forEach { map[it] = (map[it] ?: 0.0) + 0.5 }
        }
        return map
    }

    fun weekly(sessions: List<SessionSummary>, library: ExerciseLibrary): List<WeekStats> =
        sessions.groupBy { weekStart(it.dateEpochDay) }.toSortedMap().map { (ws, list) ->
            val sets = list.flatMap { it.sets }
            WeekStats(ws, list.size, sets.count { isHardSet(it) }, sets.sumOf { setVolume(it, library) }, list.sumOf { it.durationMinutes }, setsPerMuscle(sets, library))
        }

    fun groupDistribution(sessions: List<SessionSummary>, library: ExerciseLibrary): Map<MuscleGroup, Double> {
        val perMuscle = setsPerMuscle(sessions.flatMap { it.sets }, library)
        val total = perMuscle.values.sum()
        if (total == 0.0) return emptyMap()
        return perMuscle.entries.groupBy { it.key.group }.mapValues { e -> e.value.sumOf { it.value } / total }
    }

    /** Best estimated 1RM per session for one exercise (optionally one gym only). */
    fun e1rmTrend(sessions: List<SessionSummary>, exerciseId: String, gymId: Long? = null): List<Point> =
        sessions.filter { gymId == null || it.gymId == gymId }.sortedBy { it.dateEpochDay }.mapNotNull { s ->
            s.sets.filter { it.exerciseId == exerciseId && !it.isWarmup && it.completed }
                .mapNotNull { st -> st.weightKg?.let { w -> st.reps?.let { r -> LoadMath.estimate1RM(w, r, st.rir) } } }
                .maxOrNull()?.let { Point(s.dateEpochDay, it) }
        }

    fun topWeightTrend(sessions: List<SessionSummary>, exerciseId: String, gymId: Long? = null): List<Point> =
        sessions.filter { gymId == null || it.gymId == gymId }.sortedBy { it.dateEpochDay }.mapNotNull { s ->
            s.sets.filter { it.exerciseId == exerciseId && !it.isWarmup && it.completed }.mapNotNull { it.weightKg }.maxOrNull()?.let { Point(s.dateEpochDay, it) }
        }

    fun repsTrend(sessions: List<SessionSummary>, exerciseId: String): List<Point> =
        sessions.sortedBy { it.dateEpochDay }.mapNotNull { s ->
            s.sets.filter { it.exerciseId == exerciseId && !it.isWarmup && it.completed }.mapNotNull { it.reps }.takeIf { it.isNotEmpty() }
                ?.let { Point(s.dateEpochDay, it.sum().toDouble()) }
        }

    fun exerciseVolumeTrend(sessions: List<SessionSummary>, exerciseId: String, library: ExerciseLibrary? = null): List<Point> =
        sessions.sortedBy { it.dateEpochDay }.mapNotNull { s ->
            val v = s.sets.filter { it.exerciseId == exerciseId }.sumOf { setVolume(it, library) }
            if (v > 0) Point(s.dateEpochDay, v) else null
        }

    /**
     * Detects new records in [session] against all previous sessions. Machine-specific exercises are compared
     * only with sessions in the same gym.
     */
    fun newRecords(session: SessionSummary, previous: List<SessionSummary>, library: ExerciseLibrary): List<PersonalRecord> {
        val result = mutableListOf<PersonalRecord>()
        session.sets.filter { !it.isWarmup && it.completed }.groupBy { it.exerciseId }.forEach { (exId, sets) ->
            val e = library[exId]
            val machine = e?.loadType?.isMachineSpecific == true
            val prior = previous.filter { it.id != session.id && (!machine || it.gymId == session.gymId) }
                .flatMap { it.sets }.filter { it.exerciseId == exId && !it.isWarmup && it.completed }
            if (prior.isEmpty()) return@forEach // first exposure is a baseline, not a record
            val weighted = e?.logging == LoggingMode.WEIGHT_REPS
            if (weighted) {
                val maxW = sets.mapNotNull { it.weightKg }.maxOrNull()
                val priorMaxW = prior.mapNotNull { it.weightKg }.maxOrNull() ?: 0.0
                if (maxW != null && maxW > priorMaxW) result += PersonalRecord(exId, RecordType.MAX_WEIGHT, maxW, session.dateEpochDay, session.id, session.gymId, "${fmt(maxW)} kg")
                fun best1rm(l: List<SetRecord>) = l.mapNotNull { s -> s.weightKg?.let { w -> s.reps?.let { r -> LoadMath.estimate1RM(w, r, s.rir) } } }.maxOrNull()
                val b = best1rm(sets); val pb = best1rm(prior) ?: 0.0
                if (b != null && b > pb * 1.005) result += PersonalRecord(exId, RecordType.E1RM, b, session.dateEpochDay, session.id, session.gymId, "${fmt(b)} kg stimati")
                val bv = sets.maxOfOrNull { setVolume(it) } ?: 0.0
                val pv = prior.maxOfOrNull { setVolume(it) } ?: 0.0
                if (bv > pv && bv > 0) result += PersonalRecord(exId, RecordType.SET_VOLUME, bv, session.dateEpochDay, session.id, session.gymId, "${fmt(bv)} kg×rip")
            } else {
                val maxR = sets.mapNotNull { it.reps ?: it.durationSec }.maxOrNull()
                val pr = prior.mapNotNull { it.reps ?: it.durationSec }.maxOrNull() ?: 0
                if (maxR != null && maxR > pr) result += PersonalRecord(exId, RecordType.MAX_REPS, maxR.toDouble(), session.dateEpochDay, session.id, session.gymId,
                    if (e?.logging == LoggingMode.DURATION) "$maxR s" else "$maxR ripetizioni")
            }
        }
        return result
    }

    /** Trailing moving average over [windowDays] calendar days (only days with data contribute). */
    fun movingAverage(points: List<Point>, windowDays: Int = 7): List<Point> {
        val sorted = points.sortedBy { it.epochDay }
        return sorted.map { p ->
            val window = sorted.filter { it.epochDay in (p.epochDay - windowDays + 1)..p.epochDay }
            Point(p.epochDay, (window.map { it.value }.average() * 100).roundToInt() / 100.0)
        }
    }

    /** Average change per week of a series using least squares (kg/week). Null with < 2 points or < 7 days. */
    fun weeklySlope(points: List<Point>): Double? {
        if (points.size < 2) return null
        val span = points.maxOf { it.epochDay } - points.minOf { it.epochDay }
        if (span < 7) return null
        val xs = points.map { it.epochDay.toDouble() }; val ys = points.map { it.value }
        val mx = xs.average(); val my = ys.average()
        val den = xs.sumOf { (it - mx) * (it - mx) }
        if (den == 0.0) return null
        return xs.zip(ys).sumOf { (x, y) -> (x - mx) * (y - my) } / den * 7
    }

    /** Muscles with zero or very low hard sets in the window, among the tracked ones. */
    fun neglectedMuscles(sessions: List<SessionSummary>, library: ExerciseLibrary, minWeeklySets: Double = 4.0, weeks: Int = 2): List<Pair<Muscle, Double>> {
        if (sessions.isEmpty()) return emptyList()
        val map = setsPerMuscle(sessions.flatMap { it.sets }, library)
        return Muscle.TRACKED.map { it to ((map[it] ?: 0.0) / weeks) }.filter { it.second < minWeeklySets }.sortedBy { it.second }
    }

    data class Report(val title: String, val observations: List<String>, val hasData: Boolean)

    fun periodReport(
        title: String,
        current: List<SessionSummary>,
        previous: List<SessionSummary>,
        plannedSessions: Int?,
        library: ExerciseLibrary,
        records: List<PersonalRecord>,
        weightCurrentAvg: Double?,
        weightPreviousAvg: Double?,
    ): Report {
        if (current.isEmpty() && weightCurrentAvg == null) return Report(title, listOf("Nessun dato registrato in questo periodo."), false)
        val obs = mutableListOf<String>()
        obs += if (plannedSessions != null && plannedSessions > 0) "Allenamenti completati: ${current.size} su $plannedSessions pianificati."
        else "Allenamenti completati: ${current.size}."
        val hard = current.sumOf { s -> s.sets.count { isHardSet(it) } }
        val prevHard = previous.sumOf { s -> s.sets.count { isHardSet(it) } }
        if (current.isNotEmpty()) {
            obs += "Serie allenanti: $hard" + if (prevHard > 0) " (${pct(hard.toDouble(), prevHard.toDouble())} rispetto al periodo precedente)." else "."
            val vol = current.sumOf { s -> s.sets.sumOf { setVolume(it, library) } }
            val pvol = previous.sumOf { s -> s.sets.sumOf { setVolume(it, library) } }
            obs += "Volume totale: ${fmt((vol).roundToInt().toDouble())} kg" + if (pvol > 0) " (${pct(vol, pvol)})." else "."
            obs += "Durata media: ${current.map { it.durationMinutes }.average().roundToInt()} minuti."
        }
        if (records.isNotEmpty()) obs += "Nuovi record: ${records.size} (" + records.take(3).joinToString { (library[it.exerciseId]?.nameIt ?: it.exerciseId) + " " + it.detail } + ")."
        val neglected = neglectedMuscles(current, library, weeks = 1).filter { it.second == 0.0 }.map { it.first.labelIt.lowercase() }
        if (current.size >= 2 && neglected.isNotEmpty()) obs += "Muscoli non allenati: ${neglected.joinToString()}."
        if (weightCurrentAvg != null && weightPreviousAvg != null) {
            val d = weightCurrentAvg - weightPreviousAvg
            obs += "Peso medio: ${fmt((weightCurrentAvg * 10).roundToInt() / 10.0)} kg (${if (d >= 0) "+" else ""}${String.format(java.util.Locale.ITALY, "%.1f", d)} kg)."
        }
        return Report(title, obs, true)
    }

    private fun pct(cur: Double, prev: Double): String {
        val p = ((cur - prev) / prev * 100).roundToInt()
        return (if (p >= 0) "+" else "") + "$p%"
    }
}
