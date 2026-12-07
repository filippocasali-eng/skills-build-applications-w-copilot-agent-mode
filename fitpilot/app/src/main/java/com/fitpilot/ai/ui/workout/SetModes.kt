package com.fitpilot.ai.ui.workout

import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.MovementPattern

/**
 * How a set of a given exercise is recorded. Pure logic (no Compose), unit-tested in SetModesTest.
 *
 * Storage uses the existing set_logs columns, so no schema change is needed and older rows stay valid:
 * - carries: durationSec + optional weightKg + optional distanceM (older carry rows simply have no load);
 * - jump rope: durationSec + optional jump count in reps, never a distance;
 * - band-assisted: reps + band label in note, never converted to kg;
 * - machine-assisted: weightKg is the ASSISTANCE (more = easier), excluded from volume by the analytics engine.
 */
enum class SetMode { LOAD_REPS, BODYWEIGHT_REPS, ASSISTED_LOAD, ASSISTED_BAND, DURATION, CARRY, CARDIO, JUMP_ROPE }

object SetModes {
    const val JUMP_ROPE_ID = "jump_rope"
    val BANDS = listOf("Leggero", "Medio", "Forte", "Molto forte")
    private const val BAND_PREFIX = "Elastico: "

    fun mode(ex: Exercise): SetMode = when {
        ex.id == JUMP_ROPE_ID -> SetMode.JUMP_ROPE
        ex.pattern == MovementPattern.CARRY -> SetMode.CARRY
        ex.logging == LoggingMode.DISTANCE_DURATION -> SetMode.CARDIO
        ex.logging == LoggingMode.DURATION -> SetMode.DURATION
        ex.logging == LoggingMode.ASSISTED_REPS && ex.loadType == LoadType.BAND -> SetMode.ASSISTED_BAND
        ex.logging == LoggingMode.ASSISTED_REPS -> SetMode.ASSISTED_LOAD
        ex.logging == LoggingMode.BODYWEIGHT_REPS -> SetMode.BODYWEIGHT_REPS
        else -> SetMode.LOAD_REPS
    }

    /** True when the set has a load or assistance stepper. For carries the load is optional. */
    fun usesLoad(m: SetMode) = m == SetMode.LOAD_REPS || m == SetMode.ASSISTED_LOAD || m == SetMode.CARRY
    fun loadOptional(m: SetMode) = m == SetMode.CARRY
    fun usesReps(m: SetMode) = m == SetMode.LOAD_REPS || m == SetMode.BODYWEIGHT_REPS || m == SetMode.ASSISTED_LOAD || m == SetMode.ASSISTED_BAND
    fun usesDuration(m: SetMode) = m == SetMode.DURATION || m == SetMode.CARRY || m == SetMode.CARDIO || m == SetMode.JUMP_ROPE
    fun usesDistance(m: SetMode) = m == SetMode.CARDIO || m == SetMode.CARRY

    /** Label of the load stepper: says what the number means (per dumbbell, total with bar, or assistance). */
    fun loadLabel(ex: Exercise): String {
        val m = mode(ex)
        val base = when {
            m == SetMode.ASSISTED_LOAD -> "Assistenza"
            ex.loadType == LoadType.DUMBBELL -> "Carico per manubrio"
            ex.loadType == LoadType.KETTLEBELL -> "Carico per kettlebell"
            ex.loadType == LoadType.BARBELL -> "Carico totale (bilanciere incluso)"
            else -> "Carico"
        }
        return if (loadOptional(m)) "$base (facoltativo)" else base
    }

    fun repsLabel(ex: Exercise): String = if (ex.unilateral) "Ripetizioni per lato" else "Ripetizioni"

    fun bandNote(band: String): String = BAND_PREFIX + band
    fun bandOf(note: String): String? = note.takeIf { it.startsWith(BAND_PREFIX) }?.removePrefix(BAND_PREFIX)

    /** Parses an Italian distance in metres ("1.200", "1200", "850,5"); blank = not recorded. */
    fun parseDistance(text: String): Double? {
        val t = text.trim().replace(".", "").replace(',', '.')
        if (t.isEmpty()) return null
        return t.toDoubleOrNull()?.takeIf { it > 0 && it <= 100_000 }
    }

    data class Values(val weightKg: Double?, val reps: Int?, val durationSec: Int?, val distanceM: Double?, val note: String)

    /** The values to store for one set, according to the exercise's mode. Fields a mode does not use are always null. */
    fun values(ex: Exercise, weight: Double?, reps: Int, duration: Int, distanceText: String, jumps: Int?, band: String?): Values {
        val m = mode(ex)
        return Values(
            weightKg = if (usesLoad(m)) weight?.takeIf { !(loadOptional(m) && it <= 0.0) } else null,
            reps = when (m) {
                SetMode.JUMP_ROPE -> jumps?.takeIf { it > 0 }
                else -> if (usesReps(m)) reps else null
            },
            durationSec = if (usesDuration(m)) duration else null,
            distanceM = if (usesDistance(m)) parseDistance(distanceText) else null,
            note = if (m == SetMode.ASSISTED_BAND && band != null) bandNote(band) else "",
        )
    }
}
