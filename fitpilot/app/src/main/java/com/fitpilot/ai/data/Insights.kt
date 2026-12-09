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

    /** Longest run of consecutive weeks with at least one workout, over the whole history. */
    fun bestWeekStreak(workoutDays: Collection<Long>): Int {
        val weeks = workoutDays.map { AnalyticsEngine.weekStart(it) }.toSortedSet()
        var best = 0; var run = 0; var prev: Long? = null
        for (w in weeks) { run = if (prev != null && w - prev == 7L) run + 1 else 1; best = maxOf(best, run); prev = w }
        return best
    }

    /** A goal to reach, with where the user is. */
    data class Milestone(val title: String, val current: Double, val target: Double) {
        val done: Boolean get() = current >= target
        val progress: Float get() = (current / target).toFloat().coerceIn(0f, 1f)
    }

    fun milestones(workouts: Int, bestStreakWeeks: Int, records: Int, volumeKg: Double): List<Milestone> = listOf(
        Milestone("Primo allenamento", workouts.toDouble(), 1.0),
        Milestone("10 allenamenti", workouts.toDouble(), 10.0),
        Milestone("25 allenamenti", workouts.toDouble(), 25.0),
        Milestone("50 allenamenti", workouts.toDouble(), 50.0),
        Milestone("100 allenamenti", workouts.toDouble(), 100.0),
        Milestone("4 settimane di fila", bestStreakWeeks.toDouble(), 4.0),
        Milestone("12 settimane di fila", bestStreakWeeks.toDouble(), 12.0),
        Milestone("Primo record", records.toDouble(), 1.0),
        Milestone("10 record", records.toDouble(), 10.0),
        Milestone("10.000 kg sollevati", volumeKg, 10_000.0),
    )

    /** One encouraging, honest line comparing this week with the previous one. */
    fun weekLine(thisWeek: Int, lastWeek: Int, recordsThisWeek: Int): String {
        val base = when {
            thisWeek == 0 && lastWeek == 0 -> "Nessun allenamento questa settimana né la scorsa: si riparte anche con 20 minuti."
            thisWeek == 0 -> "Ancora nessun allenamento questa settimana: la settimana scorsa erano $lastWeek."
            thisWeek > lastWeek -> "Più allenamenti della settimana scorsa ($thisWeek contro $lastWeek): ottimo ritmo."
            thisWeek == lastWeek -> "Stesso ritmo della settimana scorsa: la costanza è ciò che conta."
            else -> "$thisWeek allenamenti finora, la settimana scorsa $lastWeek: c'è ancora tempo."
        }
        return base + when (recordsThisWeek) { 0 -> ""; 1 -> " E un nuovo record!"; else -> " E $recordsThisWeek nuovi record!" }
    }

    /** Text the user can choose to share after a workout: no name, body data or health information. */
    fun shareText(sessionName: String, minutes: Long, sets: Int, volumeKg: Double, records: Int): String =
        buildString {
            append("Allenamento completato: ").append(sessionName)
            append(" · ").append(minutes).append(" min · ").append(sets).append(if (sets == 1) " serie" else " serie")
            if (volumeKg > 0) append(" · ").append(String.format(Locale.ITALY, "%,.0f", volumeKg)).append(" kg sollevati")
            if (records > 0) append(" · ").append(records).append(if (records == 1) " nuovo record" else " nuovi record")
            append(". (FitPilot AI)")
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

    /**
     * Readable comparison of today's best set with the best set of the same exercise last time, e.g.
     * "Stesso carico, 2 ripetizioni in più". Only when both sets are comparable (same exercise, both with load and reps,
     * or both bodyweight reps): otherwise null, never an invented comparison or a percentage.
     */
    fun compareBest(prevKg: Double?, prevReps: Int?, kgToday: Double?, repsToday: Int?): String? {
        if (prevReps == null || repsToday == null) return null
        val loaded = (prevKg ?: 0.0) > 0 && (kgToday ?: 0.0) > 0
        val bodyweight = (prevKg ?: 0.0) <= 0 && (kgToday ?: 0.0) <= 0
        if (!loaded && !bodyweight) return null
        val dr = repsToday - prevReps
        val reps = when { dr == 0 -> "stesse ripetizioni"; dr > 0 -> "$dr ${if (dr == 1) "ripetizione" else "ripetizioni"} in più"
            else -> "${-dr} ${if (dr == -1) "ripetizione" else "ripetizioni"} in meno" }
        if (bodyweight) return reps.replaceFirstChar { it.uppercase() }
        val dk = kgToday!! - prevKg!!
        val load = when { kotlin.math.abs(dk) < 0.01 -> "Stesso carico"; dk > 0 -> "+${kg(dk)} kg"; else -> "−${kg(-dk)} kg" }
        return "$load, $reps"
    }

    private fun kg(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.ITALY, "%.2f", v).trimEnd('0').trimEnd(',')
}
