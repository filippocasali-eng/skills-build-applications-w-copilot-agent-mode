package com.fitpilot.engine.swap

import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.model.BodyArea
import com.fitpilot.engine.model.Equipment
import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.ExerciseType
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.safety.SafetyAssessment

enum class SwapReason(val labelIt: String) {
    MACHINE_BUSY("Macchinario occupato"),
    EQUIPMENT_MISSING("Attrezzatura assente"),
    DISLIKED("Non mi piace"),
    NO_TIME("Poco tempo"),
    FATIGUE("Sono stanco"),
    TOO_DIFFICULT("Troppo difficile"),
    PAIN("Dolore / fastidio"),
}

data class SwapCandidate(val exercise: Exercise, val score: Double, val why: String)

data class SwapResult(val candidates: List<SwapCandidate>, val message: String?)

/**
 * Smart Exercise Swap (docs/ALGORITHMS.md §Sostituzione). Deterministic ranking by pattern, muscles,
 * equipment, difficulty and history, with conservative rules when the reason is pain.
 */
object SwapEngine {
    /** Equipment that identifies a specific station: if busy/missing, alternatives must not need it. */
    private val STATION = setOf(
        Equipment.LEG_PRESS, Equipment.SMITH_MACHINE, Equipment.SQUAT_RACK, Equipment.CABLE, Equipment.DIP_STATION,
        Equipment.PULL_UP_BAR, Equipment.TRAP_BAR, Equipment.BARBELL, Equipment.EZ_BAR, Equipment.TREADMILL,
        Equipment.ROWER, Equipment.STATIONARY_BIKE, Equipment.ELLIPTICAL, Equipment.STAIR_CLIMBER, Equipment.BENCH,
    )

    fun alternatives(
        original: Exercise,
        reason: SwapReason,
        library: ExerciseLibrary,
        availableEquipment: Set<Equipment>,
        excluded: Set<String> = emptySet(),
        safety: SafetyAssessment = SafetyAssessment.CLEAR,
        withHistory: Set<String> = emptySet(),
        painArea: BodyArea? = null,
        alreadyInSession: Set<String> = emptySet(),
        limit: Int = 5,
    ): SwapResult {
        var equipment = availableEquipment
        val blockedStation = original.equipment.filter { it in STATION }.toSet()
        if (reason == SwapReason.EQUIPMENT_MISSING) equipment = equipment - blockedStation.ifEmpty { original.equipment }
        // Areas that must not be stressed when the swap is due to pain.
        val painAreas: Set<BodyArea> = when {
            reason != SwapReason.PAIN -> emptySet()
            painArea != null -> setOf(painArea)
            else -> original.jointStress.filterValues { it > 0 }.keys
        }
        val pool = library.all.filter { c ->
            c.id != original.id && c.id !in excluded && c.id !in alreadyInSession && c.isAvailableWith(equipment) && safety.allows(c) &&
                sameFamily(original, c) &&
                (painAreas.isEmpty() || painAreas.all { c.stressOn(it) == 0 }) &&
                when (reason) {
                    SwapReason.MACHINE_BUSY -> if (blockedStation.isNotEmpty()) c.equipment.none { it in blockedStation }
                    // A busy selectorized machine: avoid another station of the same kind for the same pattern.
                    else !(c.equipment == original.equipment && c.pattern == original.pattern && c.loadType == original.loadType)
                    SwapReason.TOO_DIFFICULT -> c.difficulty.level < original.difficulty.level ||
                        (c.difficulty.level == original.difficulty.level && c.loadType in setOf(LoadType.MACHINE, LoadType.CABLE, LoadType.ASSISTED))
                    else -> true
                }
        }
        val scored = pool.map { c ->
            var s = 0.0
            val why = mutableListOf<String>()
            if (c.pattern == original.pattern) { s += 40; why += "stesso schema motorio" }
            val inter = (c.primaryMuscles intersect original.primaryMuscles).size.toDouble()
            val union = (c.primaryMuscles union original.primaryMuscles).size.toDouble()
            s += 40 * inter / union
            if (inter > 0) why += "stessi muscoli principali"
            s += 10.0 * (c.secondaryMuscles intersect original.secondaryMuscles).size / maxOf(1, original.secondaryMuscles.size)
            if (c.type == original.type) s += 5
            s -= 5 * kotlin.math.abs(c.difficulty.level - original.difficulty.level)
            if (c.id in withHistory) { s += 10; why += "hai già uno storico" }
            if (c.unilateral != original.unilateral) s -= 3
            when (reason) {
                SwapReason.NO_TIME -> if (c.loadType in setOf(LoadType.MACHINE, LoadType.CABLE, LoadType.DUMBBELL)) { s += 8; why += "preparazione rapida" }
                SwapReason.FATIGUE -> {
                    if (c.loadType in setOf(LoadType.MACHINE, LoadType.CABLE)) { s += 10; why += "più stabile e meno impegnativo" }
                    s -= 4 * (c.stressOn(BodyArea.LOWER_BACK))
                    s -= c.jointStress.values.sum()
                }
                SwapReason.PAIN -> { s -= c.jointStress.values.sum() * 2; why += "non sollecita la zona dolente" }
                SwapReason.TOO_DIFFICULT -> why += "più semplice da eseguire"
                SwapReason.MACHINE_BUSY, SwapReason.EQUIPMENT_MISSING -> why += "usa attrezzatura diversa"
                SwapReason.DISLIKED -> {}
            }
            SwapCandidate(c, s, why.joinToString(", ").replaceFirstChar { it.uppercase() })
        }.sortedWith(compareByDescending<SwapCandidate> { it.score }.thenBy { it.exercise.id }).take(limit)
        val message = when {
            scored.isEmpty() && reason == SwapReason.PAIN ->
                "Nessuna alternativa sicura trovata per questa zona: salta l'esercizio oggi. Se il dolore persiste, rivolgiti a un professionista sanitario."
            scored.isEmpty() -> "Nessuna alternativa compatibile con l'attrezzatura disponibile."
            reason == SwapReason.PAIN -> "Ho escluso gli esercizi che sollecitano ${painAreas.joinToString { it.labelIt.lowercase() }}. Interrompi se il dolore aumenta."
            else -> null
        }
        return SwapResult(scored, message)
    }

    /** Alternatives must train the same thing: same pattern, or overlapping primary muscles of a compatible type. */
    private fun sameFamily(o: Exercise, c: Exercise): Boolean {
        if (o.type == ExerciseType.CARDIO) return c.type == ExerciseType.CARDIO
        if (o.type == ExerciseType.MOBILITY) return c.type == ExerciseType.MOBILITY
        if (c.type == ExerciseType.CARDIO || c.type == ExerciseType.MOBILITY || c.type == ExerciseType.PLYOMETRIC) return false
        return c.pattern == o.pattern || (c.primaryMuscles intersect o.primaryMuscles).isNotEmpty()
    }
}
