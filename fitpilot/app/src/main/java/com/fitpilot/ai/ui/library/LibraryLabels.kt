package com.fitpilot.ai.ui.library

import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.model.LoggingMode

internal fun loggingLabel(m: LoggingMode): String = when (m) {
    LoggingMode.WEIGHT_REPS -> "Carico e ripetizioni"
    LoggingMode.BODYWEIGHT_REPS -> "Corpo libero (ripetizioni)"
    LoggingMode.ASSISTED_REPS -> "Assistito (ripetizioni)"
    LoggingMode.DURATION -> "Durata"
    LoggingMode.DISTANCE_DURATION -> "Distanza e durata"
}

internal fun loadTypeLabel(t: LoadType): String = when (t) {
    LoadType.BARBELL -> "Bilanciere"
    LoadType.DUMBBELL -> "Manubri"
    LoadType.MACHINE -> "Macchinario a pacco pesi"
    LoadType.CABLE -> "Cavo"
    LoadType.KETTLEBELL -> "Kettlebell"
    LoadType.SMITH -> "Multipower"
    LoadType.PLATE_LOADED -> "Macchinario a dischi"
    LoadType.BODYWEIGHT -> "Peso corporeo"
    LoadType.ASSISTED -> "Assistito"
    LoadType.BAND -> "Elastico"
    LoadType.NONE -> "Nessun carico"
}
