package com.fitpilot.engine.recovery

import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.model.SessionSummary
import com.fitpilot.engine.progression.Readiness
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.roundToInt

/** Optional pre-workout check-in. All fields 1..5 (5 = best) except soreness/stress (5 = worst). */
@Serializable
data class CheckIn(
    val epochDay: Long,
    val energy: Int? = null,
    val sleepQuality: Int? = null,
    val sleepHours: Double? = null,
    val stress: Int? = null,
    val motivation: Int? = null,
    val soreness: Int? = null,
    val availableMinutes: Int? = null,
)

enum class MuscleRecovery(val labelIt: String) { READY("Recuperato"), RECOVERING("In recupero"), FATIGUED("Affaticato"), NO_DATA("Nessun dato") }

data class MuscleState(val muscle: Muscle, val state: MuscleRecovery, val residualLoad: Double, val hoursSinceTrained: Double?)

data class RecoveryResult(
    val readiness: Readiness,
    val score: Int?,
    val labelIt: String,
    val explanation: List<String>,
    val volumeMultiplier: Double,
    val rirOffset: Int,
    val blockLoadIncreases: Boolean,
    val muscles: Map<Muscle, MuscleState>,
)

/**
 * Heuristic recovery estimate (NOT a physiological measurement). See docs/ALGORITHMS.md §Recupero.
 */
object RecoveryEngine {
    /** Exponential decay time constant for per-muscle fatigue, in hours (~90% cleared after ~70 h). */
    const val TAU_HOURS = 30.0

    fun intensityFactor(rir: Int?): Double = when {
        rir == null -> 1.0
        rir <= 1 -> 1.2
        rir <= 3 -> 1.0
        else -> 0.7
    }

    fun muscleStates(sessions: List<SessionSummary>, library: ExerciseLibrary, nowEpochMs: Long): Map<Muscle, MuscleState> {
        val residual = mutableMapOf<Muscle, Double>()
        val lastTrained = mutableMapOf<Muscle, Long>()
        sessions.forEach { s ->
            val hours = (nowEpochMs - s.endEpochMs) / 3_600_000.0
            if (hours < 0 || hours > 24 * 10) return@forEach
            val decay = exp(-hours / TAU_HOURS)
            s.sets.filter { !it.isWarmup && it.completed }.forEach { set ->
                val e = library[set.exerciseId] ?: return@forEach
                if (!e.isResistance) return@forEach
                val load = intensityFactor(set.rir) * decay
                e.primaryMuscles.forEach { residual[it] = (residual[it] ?: 0.0) + load; lastTrained[it] = maxOf(lastTrained[it] ?: 0, s.endEpochMs) }
                e.secondaryMuscles.forEach { residual[it] = (residual[it] ?: 0.0) + load * 0.5 }
            }
        }
        return Muscle.entries.associateWith { m ->
            val r = residual[m]
            val h = lastTrained[m]?.let { (nowEpochMs - it) / 3_600_000.0 }
            val state = when {
                r == null -> MuscleRecovery.NO_DATA
                r < 2.0 -> MuscleRecovery.READY
                r < 5.0 -> MuscleRecovery.RECOVERING
                else -> MuscleRecovery.FATIGUED
            }
            MuscleState(m, state, ((r ?: 0.0) * 10).roundToInt() / 10.0, h)
        }
    }

    fun assess(
        checkIn: CheckIn?,
        sessions: List<SessionSummary>,
        library: ExerciseLibrary,
        nowEpochMs: Long,
    ): RecoveryResult {
        val muscles = muscleStates(sessions, library, nowEpochMs)
        val explanation = mutableListOf<String>()
        val subjective = checkIn?.let { c ->
            listOfNotNull(c.energy, c.sleepQuality, c.stress?.let { 6 - it }, c.motivation, c.soreness?.let { 6 - it })
        }.orEmpty()
        val recent = sessions.filter { nowEpochMs - it.endEpochMs in 0..(28L * 86_400_000) }
        if (subjective.isEmpty() && recent.size < 2) {
            return RecoveryResult(Readiness.INSUFFICIENT_DATA, null, "Dati insufficienti",
                listOf("Completa il check-in o qualche allenamento per ottenere una stima del recupero."), 1.0, 0, false, muscles)
        }
        var score = if (subjective.isNotEmpty()) (subjective.average() - 1) / 4.0 * 100 else 70.0
        if (subjective.isNotEmpty()) explanation += "Check-in soggettivo: ${score.roundToInt()}/100."

        // Training load: acute (7 d) vs chronic (28 d weekly average) hard sets.
        val day = 86_400_000L
        val acute = recent.filter { nowEpochMs - it.endEpochMs <= 7 * day }.sumOf { s -> s.sets.count { !it.isWarmup && it.completed } }
        val chronicWeekly = recent.sumOf { s -> s.sets.count { !it.isWarmup && it.completed } } / 4.0
        if (recent.size >= 4 && chronicWeekly > 0) {
            val ratio = acute / chronicWeekly
            if (ratio > 1.5) { score -= 15; explanation += "Carico degli ultimi 7 giorni molto superiore alla media (×${"%.1f".format(ratio)})." }
            else if (ratio < 0.5) { score += 5 }
        }
        val lastEnd = sessions.maxOfOrNull { it.endEpochMs }
        if (lastEnd != null) {
            val hours = (nowEpochMs - lastEnd) / 3_600_000.0
            if (hours < 20) { score -= 10; explanation += "Ultimo allenamento meno di 20 ore fa." }
        }
        val hardLastSession = sessions.maxByOrNull { it.endEpochMs }?.let { s ->
            val rirs = s.sets.filter { !it.isWarmup }.mapNotNull { it.rir }
            rirs.isNotEmpty() && rirs.average() < 1.0
        } ?: false
        if (hardLastSession) { score -= 5; explanation += "Ultima seduta molto vicina al cedimento." }
        checkIn?.sleepHours?.let { h -> if (h < 6) { score -= 10; explanation += "Sonno ridotto (${h} h)." } }
        val fatigued = muscles.values.count { it.state == MuscleRecovery.FATIGUED }
        if (fatigued >= 4) { score -= 10; explanation += "$fatigued gruppi muscolari stimati ancora affaticati." }

        var readiness = when {
            score >= 70 -> Readiness.GOOD
            score >= 50 -> Readiness.PARTIAL
            else -> Readiness.HIGH_FATIGUE
        }
        if ((checkIn?.sleepHours ?: 8.0) < 5 && readiness == Readiness.GOOD) readiness = Readiness.PARTIAL
        val s = score.roundToInt().coerceIn(0, 100)
        return when (readiness) {
            Readiness.GOOD -> RecoveryResult(readiness, s, "Recupero buono", explanation + "Puoi seguire il programma come previsto.", 1.0, 0, false, muscles)
            Readiness.PARTIAL -> RecoveryResult(readiness, s, "Recupero parziale", explanation + "Programma confermato, ma ascolta le sensazioni: se serve togli una serie.", 1.0, 0, false, muscles)
            else -> RecoveryResult(readiness, s, "Fatica elevata", explanation + "Oggi riduco il volume del 30% e rimando gli aumenti di carico.", 0.7, 1, true, muscles)
        }
    }
}
