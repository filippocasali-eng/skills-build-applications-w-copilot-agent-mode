package com.fitpilot.ai.data

import com.fitpilot.ai.data.db.SetLogEntity
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.model.LoadIncrements
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.progression.LoadMath
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * Small, pure computations behind the motivational and practical hints (week streak, live records, plates per side,
 * per-exercise trend). No I/O: everything is computed from data already on the device.
 */
object Insights {

    /**
     * Consecutive weeks (Monday to Sunday) with at least one completed workout, counted back from this week. A current
     * week with no workout yet does not break the streak: it is counted from last week until the week is over.
     */
    fun weekStreak(workoutDays: Collection<Long>, today: Long): Int {
        val weeks = workoutDays.map { AnalyticsEngine.weekStart(it) }.toSet()
        var w = AnalyticsEngine.weekStart(today)
        if (w !in weeks) w -= 7
        var n = 0
        while (w in weeks) { n++; w -= 7 }
        return n
    }

    /** Load types whose weights are comparable over time and across gyms (machines differ from gym to gym). */
    fun recordEligible(loadType: LoadType): Boolean =
        loadType == LoadType.BARBELL || loadType == LoadType.DUMBBELL || loadType == LoadType.KETTLEBELL

    /** Estimated one-repetition maximum of a work set, or null when it cannot be estimated reliably (no load, > 12 reps). */
    fun e1rm(set: SetLogEntity): Double? =
        if (set.isWarmup || set.isDropSet) null
        else set.weightKg?.takeIf { it > 0 }?.let { w -> set.reps?.let { r -> LoadMath.estimate1RM(w, r) } }

    /** Best estimated 1RM per exercise over [sets] (completed sessions only, as passed by the caller). */
    fun bestE1rm(sets: List<SetLogEntity>): Map<String, Double> =
        sets.mapNotNull { s -> e1rm(s)?.let { s.exerciseId to it } }.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.max() }

    /**
     * True when a new set beats the previous best by more than a rounding margin. Never true without history: the
     * first time an exercise is done there is nothing to beat, and calling it a record would mean nothing.
     */
    fun isRecord(newE1rm: Double?, previousBest: Double?): Boolean =
        newE1rm != null && previousBest != null && newE1rm > previousBest + 0.05

    /** Best estimated 1RM of each workout day for one exercise, oldest first, at most [limit] days. */
    fun trend(sets: List<SetLogEntity>, exerciseId: String, zone: ZoneId, limit: Int = 8): List<Pair<Long, Double>> =
        sets.asSequence().filter { it.exerciseId == exerciseId }
            .mapNotNull { s -> e1rm(s)?.let { Instant.ofEpochMilli(s.completedAt).atZone(zone).toLocalDate().toEpochDay() to it } }
            .groupBy({ it.first }, { it.second }).map { (d, v) -> d to v.max() }
            .sortedBy { it.first }.takeLast(limit)

    /**
     * Plates to put on each side of the bar for a barbell [total] (bar included), largest first, e.g.
     * "Per lato: 20 + 10 + 1,25". "Solo bilanciere" when nothing goes on; "≈" when the gym's plates cannot make the
     * exact load. Null when the load is below the bar's own weight.
     */
    fun platesText(total: Double, inc: LoadIncrements): String? {
        if (total < inc.barbellBarKg - 0.001) return null
        val p = LoadMath.plates(total, inc)
        val approx = if (p.exact) "" else "≈ "
        if (p.perSide.isEmpty()) return approx + "Solo bilanciere (${kg(inc.barbellBarKg)} kg)"
        return approx + "Per lato: " + p.perSide.joinToString(" + ") { kg(it) } + " (bilanciere ${kg(inc.barbellBarKg)} kg)"
    }

    private fun kg(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.ITALY, "%.2f", v).trimEnd('0').trimEnd(',')
}
