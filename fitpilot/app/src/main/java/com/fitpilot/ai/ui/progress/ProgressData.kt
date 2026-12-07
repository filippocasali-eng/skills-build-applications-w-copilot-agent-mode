package com.fitpilot.ai.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.db.MeasurementEntity
import com.fitpilot.ai.data.db.ProgramEntity
import com.fitpilot.ai.data.db.ScheduledSessionEntity
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.Point
import com.fitpilot.engine.model.SessionSummary
import com.fitpilot.engine.schedule.SessionStatus

/**
 * Completed sessions as engine summaries. Recomputed whenever completed sessions or their set logs change.
 * Returns null while loading.
 */
@Composable
internal fun rememberSessionSummaries(pid: Long): State<List<SessionSummary>?> {
    val c = rememberContainer()
    val sessionsFlow = remember(pid) { c.db.workouts().observeCompleted(pid) }
    val setsFlow = remember(pid) { c.db.workouts().observeAllCompletedSets(pid) }
    val sessions by sessionsFlow.collectAsState(initial = null)
    val sets by setsFlow.collectAsState(initial = null)
    return produceState<List<SessionSummary>?>(initialValue = null, pid, sessions, sets) {
        value = if (sessions == null || sets == null) null else c.repo.sessionSummaries(pid)
    }
}

@Composable
internal fun rememberMeasurements(pid: Long): State<List<MeasurementEntity>?> {
    val c = rememberContainer()
    val flow = remember(pid) { c.db.tracking().observeMeasurements(pid) }
    return flow.collectAsState(initial = null)
}

internal fun List<MeasurementEntity>.pointsOf(type: MeasureType): List<Point> =
    filter { it.type == type.name }.sortedBy { it.epochDay }.map { Point(it.epochDay, it.value) }

/** Average of the values per day (several entries on the same day collapse to their mean). */
internal fun List<Point>.dailyMeans(): List<Point> =
    groupBy { it.epochDay }.toSortedMap().map { (d, l) -> Point(d, l.map { it.value }.average()) }

internal fun List<SessionSummary>.inRange(fromDay: Long, toDay: Long): List<SessionSummary> = filter { it.dateEpochDay in fromDay..toDay }

internal fun hardSets(list: List<SessionSummary>): Int = list.sumOf { s -> s.sets.count { AnalyticsEngine.isHardSet(it) } }
internal fun volumeKg(list: List<SessionSummary>, library: com.fitpilot.engine.library.ExerciseLibrary? = null): Double = list.sumOf { s -> s.sets.sumOf { AnalyticsEngine.setVolume(it, library) } }

/** Scheduled (non-rest, non-cancelled) sessions of the active program in a day range. */
internal fun plannedIn(scheduled: List<ScheduledSessionEntity>, fromDay: Long, toDay: Long): List<ScheduledSessionEntity> =
    scheduled.filter { it.epochDay in fromDay..toDay && it.status != SessionStatus.REST.name && it.status != SessionStatus.SKIPPED.name }

/**
 * Adherence = completed scheduled sessions / scheduled sessions already due (up to [today]) in the range.
 * Null when there is nothing scheduled in the range.
 */
internal fun adherence(scheduled: List<ScheduledSessionEntity>, fromDay: Long, toDay: Long, today: Long): Pair<Int, Int>? {
    val due = plannedIn(scheduled, fromDay, minOf(toDay, today)).filter { it.epochDay < today || it.status == SessionStatus.COMPLETED.name }
    if (due.isEmpty()) return null
    return due.count { it.status == SessionStatus.COMPLETED.name } to due.size
}

internal data class ProgramSchedule(val program: ProgramEntity?, val sessions: List<ScheduledSessionEntity>)

@Composable
internal fun rememberSchedule(pid: Long): State<ProgramSchedule?> {
    val c = rememberContainer()
    val programFlow = remember(pid) { c.db.programs().observeActive(pid) }
    val program by programFlow.collectAsState(initial = null)
    return produceState<ProgramSchedule?>(initialValue = null, pid, program) {
        val p = program
        value = ProgramSchedule(p, if (p == null) emptyList() else c.db.programs().scheduled(p.id))
    }
}
