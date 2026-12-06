package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.data.db.SetLogEntity
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.components.fmtKg
import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.ExerciseType
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.PlannedExercise
import com.fitpilot.engine.model.SlotRole
import com.fitpilot.engine.schedule.SessionStatus
import com.fitpilot.engine.progression.ProgressionEngine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Wrapper used to distinguish "still loading" (null) from "loaded, but empty" (Loaded(null)). */
internal class Loaded<T>(val value: T)

internal fun statusOf(s: String): SessionStatus = s.toEnumOr(SessionStatus.PLANNED)

/** Italian status label; MISSED/SKIPPED are spelled out so the meaning never depends on colour. */
internal fun statusText(s: String): String = when (statusOf(s)) {
    SessionStatus.PLANNED -> "Pianificata"
    SessionStatus.COMPLETED -> "Completata"
    SessionStatus.MISSED -> "Saltata (non svolta)"
    SessionStatus.SKIPPED -> "Annullata da te"
    SessionStatus.REST -> "Riposo"
}

internal fun statusShort(s: String): String = when (statusOf(s)) {
    SessionStatus.PLANNED -> "Prev."
    SessionStatus.COMPLETED -> "Fatto"
    SessionStatus.MISSED -> "Salt."
    SessionStatus.SKIPPED -> "Ann."
    SessionStatus.REST -> "Rip."
}

internal fun exName(lib: ExerciseLibrary, id: String): String = lib[id]?.nameIt ?: id

internal fun mondayOf(epochDay: Long): Long =
    LocalDate.ofEpochDay(epochDay).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()

internal fun restText(sec: Int): String = if (sec >= 60 && sec % 60 == 0) "${sec / 60} min" else if (sec >= 60) "${sec / 60} min ${sec % 60} s" else "$sec s"

/** "3 × 8–12 rip. · RIR 2 · recupero 2 min" (timed exercises use seconds). */
internal fun prescriptionText(pe: PlannedExercise, ex: Exercise?): String {
    val timed = ex?.isTimed == true
    val reps = if (pe.repMin == pe.repMax) "${pe.repMin}" else "${pe.repMin}–${pe.repMax}"
    val unit = if (timed) "s" else "rip."
    val parts = mutableListOf("${pe.sets} × $reps $unit")
    if (!timed) parts += "RIR ${pe.targetRir}"
    parts += "recupero ${restText(pe.restSeconds)}"
    if (pe.warmupSets > 0) parts += "${pe.warmupSets} serie di riscaldamento"
    return parts.joinToString(" · ")
}

internal fun newPlanned(ex: Exercise, order: Int): PlannedExercise {
    val compound = ex.type == ExerciseType.COMPOUND
    return PlannedExercise(
        exerciseId = ex.id, order = order, role = if (compound) SlotRole.SECONDARY else SlotRole.ACCESSORY,
        sets = 3, repMin = ex.defaultRepMin, repMax = ex.defaultRepMax, targetRir = 2, restSeconds = if (compound) 120 else 75,
        rationale = "Aggiunto da te.",
    )
}

/** Human readable description of a logged set. */
internal fun setText(s: SetLogEntity, ex: Exercise?): String {
    val parts = mutableListOf<String>()
    when (ex?.logging) {
        LoggingMode.DURATION -> parts += "${s.durationSec ?: 0} s"
        LoggingMode.DISTANCE_DURATION -> {
            s.distanceM?.let { parts += "${ProgressionEngine.fmt(it)} m" }
            s.durationSec?.let { parts += "${it / 60}:${String.format("%02d", it % 60)} min" }
        }
        LoggingMode.BODYWEIGHT_REPS -> parts += (s.weightKg?.takeIf { it > 0 }?.let { "+${fmtKg(it)} × " } ?: "") + "${s.reps ?: 0} rip."
        LoggingMode.ASSISTED_REPS -> parts += (s.weightKg?.let { "assistenza ${fmtKg(it)} × " } ?: "") + "${s.reps ?: 0} rip."
        else -> {
            if (s.weightKg != null || s.reps != null) parts += "${fmtKg(s.weightKg)} × ${s.reps ?: 0} rip."
            else s.durationSec?.let { parts += "$it s" }
        }
    }
    s.rir?.let { parts += "RIR $it" }
    s.rpe?.let { parts += "RPE ${ProgressionEngine.fmt(it)}" }
    if (s.side == "L") parts += "lato sinistro"
    if (s.side == "R") parts += "lato destro"
    if (s.isDropSet) parts += "drop set"
    if (s.pain) parts += "dolore segnalato"
    return parts.joinToString(" · ")
}
