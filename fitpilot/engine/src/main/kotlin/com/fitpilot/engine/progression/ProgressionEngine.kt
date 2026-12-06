package com.fitpilot.engine.progression

import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.ExercisePerformance
import com.fitpilot.engine.model.LoadIncrements
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.SetRecord
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class ProgressionAction(val labelIt: String) {
    CALIBRATE("Calibrazione"),
    INCREASE_LOAD("Aumenta carico"),
    INCREASE_REPS("Aumenta ripetizioni"),
    MAINTAIN("Mantieni"),
    DECREASE_LOAD("Riduci carico"),
    DELOAD("Scarico"),
    RETURN_CONSERVATIVE("Ripresa prudente"),
    HOLD_PAIN("Prudenza: dolore"),
    REDUCE_ASSISTANCE("Riduci assistenza"),
    INCREASE_ASSISTANCE("Aumenta assistenza"),
    ADVANCE_VARIATION("Passa a una variante più difficile"),
}

@Serializable
data class Prescription(val sets: Int, val repMin: Int, val repMax: Int, val targetRir: Int)

enum class Readiness { GOOD, PARTIAL, HIGH_FATIGUE, INSUFFICIENT_DATA }

data class ProgressionInput(
    val exercise: Exercise,
    val prescription: Prescription,
    /** Previous exposures, most recent first. For machine-specific loads pass only the same gym. */
    val history: List<ExercisePerformance>,
    val increments: LoadIncrements,
    val todayEpochDay: Long,
    val isDeloadWeek: Boolean = false,
    val readiness: Readiness = Readiness.INSUFFICIENT_DATA,
    /** True when the safety engine restricts an area stressed by this exercise. */
    val safetyFreeze: Boolean = false,
)

@Serializable
data class Recommendation(
    val exerciseId: String,
    val action: ProgressionAction,
    val weightKg: Double?,
    val targetReps: Int,
    val repMin: Int,
    val repMax: Int,
    val targetRir: Int,
    val reason: String,
    val previousWeightKg: Double? = null,
    val previousReps: List<Int> = emptyList(),
    val plateau: Boolean = false,
    val calibration: Boolean = false,
)

/**
 * Deterministic double-progression engine with autoregulation (see docs/ALGORITHMS.md §Progressione).
 * Every output carries a human-readable reason in Italian.
 */
object ProgressionEngine {
    const val INACTIVITY_DAYS = 14
    const val DELOAD_LOAD_FACTOR = 0.9
    const val LARGE_JUMP_RATIO = 0.125
    const val RIR_TOLERANCE = 1
    const val PLATEAU_SESSIONS = 3

    fun recommend(input: ProgressionInput): Recommendation {
        val ex = input.exercise
        val p = input.prescription
        val history = input.history.sortedByDescending { it.dateEpochDay }
        val base = Recommendation(ex.id, ProgressionAction.MAINTAIN, null, p.repMin, p.repMin, p.repMax, p.targetRir, "")

        val last = history.firstOrNull { it.workingSets.isNotEmpty() }
            ?: return calibrate(input, base)

        val work = last.workingSets
        val lastWeight = work.mapNotNull { it.weightKg }.maxOrNull()
        val topSets = if (lastWeight == null) work else work.filter { (it.weightKg ?: 0.0) >= lastWeight - 1e-6 }
        val prev = base.copy(previousWeightKg = lastWeight, previousReps = work.mapNotNull { it.reps ?: it.durationSec })

        // 1. Pain reported on this exercise last time: never increase automatically.
        if (last.sets.any { it.pain }) {
            val w = lastWeight?.let { reduce(it, ex.loadType, input.increments, 0.9) }
            return prev.copy(
                action = ProgressionAction.HOLD_PAIN, weightKg = w, targetReps = p.repMin, targetRir = p.targetRir + 1,
                reason = "L'ultima volta hai segnalato dolore: niente aumenti automatici. " +
                    (if (w != null) "Riduco il carico a ${fmt(w)} kg. " else "") +
                    "Se il dolore si ripresenta, interrompi e valuta un'alternativa.",
            )
        }
        // 2. Safety freeze from the daily check-in / limitations.
        if (input.safetyFreeze) {
            return prev.copy(
                action = ProgressionAction.MAINTAIN, weightKg = lastWeight, targetReps = p.repMin, targetRir = p.targetRir + 1,
                reason = "Una zona sollecitata da questo esercizio è segnalata come dolente o limitata: carico mantenuto, nessun aumento.",
            )
        }
        // 3. Conservative return after inactivity.
        val daysSince = input.todayEpochDay - last.dateEpochDay
        if (daysSince > INACTIVITY_DAYS) {
            val factor = when {
                daysSince <= 28 -> 0.9
                daysSince <= 56 -> 0.8
                else -> 0.7
            }
            val w = lastWeight?.let { reduce(it, ex.loadType, input.increments, factor) }
            return prev.copy(
                action = ProgressionAction.RETURN_CONSERVATIVE, weightKg = w, targetReps = p.repMin, targetRir = p.targetRir + 1,
                reason = "Sono passati $daysSince giorni dall'ultima volta: riparto dal ${(factor * 100).roundToInt()}% del carico precedente" +
                    (if (w != null) " (${fmt(w)} kg)" else "") + " con più margine (RIR ${p.targetRir + 1}).",
            )
        }
        // 4. Deload week.
        if (input.isDeloadWeek) {
            val w = lastWeight?.let { LoadMath.roundDown(it * DELOAD_LOAD_FACTOR, ex.loadType, input.increments) }
            return prev.copy(
                action = ProgressionAction.DELOAD, weightKg = w, targetReps = p.repMin, targetRir = maxOf(p.targetRir, 3),
                reason = "Settimana di scarico: meno serie e carico al 90% per smaltire la fatica accumulata e consolidare i progressi.",
            )
        }

        val rec = when (ex.logging) {
            LoggingMode.WEIGHT_REPS -> weighted(input, prev, last, lastWeight, topSets, history)
            LoggingMode.BODYWEIGHT_REPS -> bodyweight(input, prev, last, lastWeight, work)
            LoggingMode.ASSISTED_REPS -> assisted(input, prev, last, lastWeight, work)
            LoggingMode.DURATION -> timed(input, prev, last, work)
            LoggingMode.DISTANCE_DURATION -> cardio(input, prev, work)
        }
        return applyReadiness(input, rec)
    }

    private fun calibrate(input: ProgressionInput, base: Recommendation): Recommendation {
        val ex = input.exercise
        val p = input.prescription
        val start = when (ex.logging) {
            LoggingMode.WEIGHT_REPS -> if (ex.loadType == LoadType.BARBELL || ex.loadType == LoadType.SMITH)
                LoadMath.minimumLoad(ex.loadType, input.increments) else null
            else -> null
        }
        val reason = when (ex.logging) {
            LoggingMode.WEIGHT_REPS ->
                "Primo utilizzo: calibrazione. Parti leggero" + (if (start != null) " (es. ${fmt(start)} kg)" else "") +
                    " e aumenta serie dopo serie finché riesci a fare ${p.repMin}-${p.repMax} ripetizioni lasciandone almeno 3 in riserva. " +
                    "Il carico che registri diventerà il riferimento: non stimo pesi da età, sesso o peso corporeo."
            LoggingMode.ASSISTED_REPS ->
                "Primo utilizzo: scegli un'assistenza che ti permetta ${p.repMin}-${p.repMax} ripetizioni pulite con 2-3 in riserva."
            LoggingMode.DURATION -> "Primo utilizzo: mantieni la posizione per ${p.repMin}-${p.repMax} secondi con tecnica corretta."
            LoggingMode.DISTANCE_DURATION -> "Primo utilizzo: intensità moderata, devi riuscire a parlare a frasi brevi."
            LoggingMode.BODYWEIGHT_REPS -> "Primo utilizzo: esegui ${p.repMin}-${p.repMax} ripetizioni controllate lasciandone 2-3 in riserva."
        }
        return base.copy(action = ProgressionAction.CALIBRATE, weightKg = start, calibration = true,
            targetRir = maxOf(p.targetRir, 3), reason = reason)
    }

    private fun rirOk(sets: List<SetRecord>, target: Int): Boolean =
        sets.mapNotNull { it.rir }.all { it >= target - RIR_TOLERANCE }

    private fun isMiss(perf: ExercisePerformance, repMin: Int): Boolean {
        val w = perf.workingSets
        return w.size < perf.plannedSets || w.any { (it.reps ?: 0) < repMin }
    }

    private fun weighted(
        input: ProgressionInput, prev: Recommendation, last: ExercisePerformance, lastWeight: Double?,
        topSets: List<SetRecord>, history: List<ExercisePerformance>,
    ): Recommendation {
        val p = input.prescription
        val ex = input.exercise
        val inc = input.increments
        val work = last.workingSets
        val weight = lastWeight ?: return prev.copy(action = ProgressionAction.MAINTAIN,
            reason = "Nessun carico registrato l'ultima volta: inserisci il peso usato per ricevere una progressione.")
        val reps = topSets.mapNotNull { it.reps }
        val completedAll = work.size >= minOf(last.plannedSets, p.sets)
        val allTop = completedAll && reps.size == topSets.size && reps.all { it >= p.repMax }
        val allInRange = completedAll && work.all { (it.reps ?: 0) >= p.repMin }
        val plateau = isPlateau(history)

        if (allTop && rirOk(topSets, p.targetRir)) {
            val next = LoadMath.nextUp(weight, ex.loadType, inc)
            if (next == null) {
                return prev.copy(action = ProgressionAction.INCREASE_REPS, weightKg = weight, targetReps = p.repMax + 2,
                    reason = "Hai già il carico massimo disponibile: continua con ${p.repMax + 2} ripetizioni o passa a una variante più impegnativa.")
            }
            val jump = (next - weight) / weight
            return if (jump > LARGE_JUMP_RATIO) {
                prev.copy(action = ProgressionAction.INCREASE_LOAD, weightKg = next, targetReps = p.repMin,
                    reason = "Tutte le serie a ${p.repMax} ripetizioni con il RIR previsto. Il prossimo carico disponibile (${fmt(next)} kg) è un salto del " +
                        "${(jump * 100).roundToInt()}%: riparti da ${p.repMin} ripetizioni e risali nel range.")
            } else {
                prev.copy(action = ProgressionAction.INCREASE_LOAD, weightKg = next, targetReps = p.repMin,
                    reason = "Hai completato tutte le serie al limite superiore (${p.repMax} rip.) rispettando il RIR e senza dolore: " +
                        "passa a ${fmt(next)} kg (+${fmt(next - weight)} kg) e riparti da ${p.repMin} ripetizioni.")
            }
        }
        if (allTop) {
            return prev.copy(action = ProgressionAction.MAINTAIN, weightKg = weight, targetReps = p.repMax,
                reason = "Hai raggiunto ${p.repMax} ripetizioni ma con meno margine del previsto (RIR < ${p.targetRir - RIR_TOLERANCE}): " +
                    "mantieni ${fmt(weight)} kg finché le stesse ripetizioni risultano più controllate.")
        }
        if (allInRange) {
            val target = ((reps.minOrNull() ?: p.repMin) + 1).coerceAtMost(p.repMax)
            val base = prev.copy(action = ProgressionAction.INCREASE_REPS, weightKg = weight, targetReps = target,
                reason = "Serie completate nel range: mantieni ${fmt(weight)} kg e punta a $target ripetizioni per serie (doppia progressione).")
            return if (plateau) withPlateau(base) else base
        }
        // Below the range or incomplete sets.
        val consecutiveMisses = history.takeWhile { isMiss(it, p.repMin) }.size
        val best = work.mapNotNull { it.reps }.maxOrNull() ?: 0
        return if (consecutiveMisses >= 2 || best < p.repMin - 2 || (plateau && consecutiveMisses >= 1 && history.size > PLATEAU_SESSIONS)) {
            val w = reduce(weight, ex.loadType, inc, 0.9)
            prev.copy(action = ProgressionAction.DECREASE_LOAD, weightKg = w, targetReps = p.repMin, plateau = plateau,
                reason = (if (consecutiveMisses >= 2) "Per $consecutiveMisses sedute non hai raggiunto il minimo di ${p.repMin} ripetizioni"
                else "Ripetizioni ben sotto il range") + ": riduco a ${fmt(w)} kg per tornare a lavorare con buona tecnica e ricostruire la progressione.")
        } else {
            prev.copy(action = ProgressionAction.MAINTAIN, weightKg = weight, targetReps = p.repMin, plateau = plateau,
                reason = "Non tutte le serie hanno raggiunto ${p.repMin} ripetizioni: mantieni ${fmt(weight)} kg e riprova. " +
                    "Se succede di nuovo ridurrò il carico.")
        }
    }

    private fun withPlateau(r: Recommendation) = r.copy(plateau = true,
        reason = r.reason + " Nota: nessun progresso stimato nelle ultime $PLATEAU_SESSIONS sedute (possibile stallo): " +
            "valuta più recupero, una settimana di scarico o una variante dell'esercizio.")

    private fun bodyweight(input: ProgressionInput, prev: Recommendation, last: ExercisePerformance, added: Double?, work: List<SetRecord>): Recommendation {
        val p = input.prescription
        val reps = work.mapNotNull { it.reps }
        val completedAll = work.size >= minOf(last.plannedSets, p.sets)
        val minReps = reps.minOrNull() ?: 0
        if (completedAll && minReps >= p.repMax && rirOk(work, p.targetRir)) {
            if (added != null && added > 0) {
                val next = LoadMath.clean(added + 2.5)
                return prev.copy(action = ProgressionAction.INCREASE_LOAD, weightKg = next, targetReps = p.repMin,
                    reason = "Tutte le serie a ${p.repMax}+ ripetizioni: aumenta la zavorra a ${fmt(next)} kg.")
            }
            val target = minReps + 1
            return if (target > p.repMax + 4) {
                prev.copy(action = ProgressionAction.ADVANCE_VARIATION, targetReps = p.repMax,
                    reason = "Superi stabilmente ${p.repMax + 4} ripetizioni: è il momento di una variante più difficile o di aggiungere zavorra.")
            } else {
                prev.copy(action = ProgressionAction.INCREASE_REPS, weightKg = added, targetReps = target,
                    reason = "Esercizio a corpo libero: hai completato il range, punta a $target ripetizioni per serie.")
            }
        }
        if (completedAll && minReps >= p.repMin) {
            val target = (minReps + 1).coerceAtMost(p.repMax)
            return prev.copy(action = ProgressionAction.INCREASE_REPS, weightKg = added, targetReps = target,
                reason = "Nel range: punta a $target ripetizioni per serie.")
        }
        return prev.copy(action = ProgressionAction.MAINTAIN, weightKg = added, targetReps = p.repMin,
            reason = "Non hai raggiunto ${p.repMin} ripetizioni in tutte le serie: mantieni e, se serve, usa una variante più facile.")
    }

    private fun assisted(input: ProgressionInput, prev: Recommendation, last: ExercisePerformance, assistance: Double?, work: List<SetRecord>): Recommendation {
        val p = input.prescription
        val ex = input.exercise
        val a = assistance ?: return prev.copy(reason = "Registra l'assistenza usata per ricevere una progressione.")
        val reps = work.mapNotNull { it.reps }
        val completedAll = work.size >= minOf(last.plannedSets, p.sets)
        return when {
            completedAll && reps.all { it >= p.repMax } -> {
                val next = LoadMath.nextDown(a, ex.loadType, input.increments)
                prev.copy(action = ProgressionAction.REDUCE_ASSISTANCE, weightKg = next, targetReps = p.repMin,
                    reason = "Range completato: riduci l'assistenza a ${fmt(next)} kg (meno assistenza = più difficile).")
            }
            completedAll && reps.all { it >= p.repMin } -> prev.copy(action = ProgressionAction.INCREASE_REPS, weightKg = a,
                targetReps = ((reps.minOrNull() ?: p.repMin) + 1).coerceAtMost(p.repMax),
                reason = "Mantieni ${fmt(a)} kg di assistenza e aggiungi una ripetizione.")
            else -> {
                val next = LoadMath.nextUp(a, ex.loadType, input.increments) ?: a
                prev.copy(action = ProgressionAction.INCREASE_ASSISTANCE, weightKg = next, targetReps = p.repMin,
                    reason = "Ripetizioni sotto il minimo: aumenta l'assistenza a ${fmt(next)} kg.")
            }
        }
    }

    private fun timed(input: ProgressionInput, prev: Recommendation, last: ExercisePerformance, work: List<SetRecord>): Recommendation {
        val p = input.prescription
        val secs = work.mapNotNull { it.durationSec }
        val completedAll = work.size >= minOf(last.plannedSets, p.sets)
        return if (completedAll && secs.isNotEmpty() && secs.all { it >= p.repMax }) {
            val target = (secs.min() + 5)
            if (target > p.repMax + 30) prev.copy(action = ProgressionAction.ADVANCE_VARIATION, targetReps = p.repMax,
                reason = "Tenute lunghe e stabili: passa a una variante più difficile invece di allungare ancora.")
            else prev.copy(action = ProgressionAction.INCREASE_REPS, targetReps = target,
                reason = "Tutte le serie al tempo massimo: aggiungi 5 secondi ($target s).")
        } else prev.copy(action = ProgressionAction.MAINTAIN, targetReps = p.repMin,
            reason = "Mantieni ${p.repMin}-${p.repMax} secondi con tecnica corretta.")
    }

    private fun cardio(input: ProgressionInput, prev: Recommendation, work: List<SetRecord>): Recommendation {
        val p = input.prescription
        val minutes = work.mapNotNull { it.durationSec }.sum() / 60
        return if (minutes >= p.repMax) prev.copy(action = ProgressionAction.MAINTAIN, targetReps = p.repMax,
            reason = "Durata massima raggiunta: puoi aumentare leggermente l'intensità (non più del 10% a settimana).")
        else {
            val target = (if (minutes <= 0) p.repMin else (minutes * 1.1).roundToInt().coerceAtLeast(minutes + 1)).coerceIn(p.repMin, p.repMax)
            prev.copy(action = ProgressionAction.INCREASE_REPS, targetReps = target,
                reason = "Progressione cardio graduale: $target minuti a intensità moderata.")
        }
    }

    private fun applyReadiness(input: ProgressionInput, r: Recommendation): Recommendation {
        if (input.readiness != Readiness.HIGH_FATIGUE) return r
        val increase = r.action == ProgressionAction.INCREASE_LOAD || r.action == ProgressionAction.REDUCE_ASSISTANCE ||
            r.action == ProgressionAction.ADVANCE_VARIATION
        return if (increase) r.copy(action = ProgressionAction.MAINTAIN, weightKg = r.previousWeightKg, targetReps = r.repMin,
            targetRir = r.targetRir + 1,
            reason = "Oggi la fatica stimata è elevata: rimando l'aumento e mantengo il carico con un margine in più (RIR ${r.targetRir + 1}).")
        else r.copy(targetRir = r.targetRir + 1, reason = r.reason + " Fatica elevata oggi: tieni 1 ripetizione in più di margine.")
    }

    private fun reduce(weight: Double, loadType: LoadType, inc: LoadIncrements, factor: Double): Double {
        val target = LoadMath.roundNearest(weight * factor, loadType, inc)
        return if (target >= weight) LoadMath.nextDown(weight, loadType, inc) else target
    }

    /**
     * Plateau: the best estimated 1RM of the last [PLATEAU_SESSIONS] exposures is not higher than (1% above)
     * the best before them.
     */
    fun isPlateau(history: List<ExercisePerformance>): Boolean {
        val sorted = history.sortedByDescending { it.dateEpochDay }
        if (sorted.size < PLATEAU_SESSIONS + 1) return false
        fun best(perf: ExercisePerformance): Double? = perf.workingSets.mapNotNull { s ->
            s.weightKg?.let { w -> s.reps?.let { r -> LoadMath.estimate1RM(w, r, s.rir) } }
        }.maxOrNull()
        val recent = sorted.take(PLATEAU_SESSIONS).mapNotNull { best(it) }
        val before = sorted.drop(PLATEAU_SESSIONS).mapNotNull { best(it) }
        if (recent.size < PLATEAU_SESSIONS || before.isEmpty()) return false
        return recent.max() <= before.max() * 1.01
    }

    fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.ITALY, "%.2f", v).trimEnd('0').trimEnd(',')
}
