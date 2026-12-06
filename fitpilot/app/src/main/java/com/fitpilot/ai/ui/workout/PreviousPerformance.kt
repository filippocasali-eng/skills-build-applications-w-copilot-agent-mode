package com.fitpilot.ai.ui.workout

import com.fitpilot.ai.data.db.SetLogEntity
import java.time.Instant
import java.time.ZoneId

/** Sets of the most recent completed session that contained an exercise ("last time"), in the order they were done. */
class PrevPerf(val epochDay: Long, val sets: List<SetLogEntity>)

/**
 * For each exercise, the sets logged in the latest other session that contained it. [completedSets] are sets of
 * completed sessions; [currentSessionId] is excluded so the running workout never shows itself as "previous".
 */
fun previousPerformance(completedSets: List<SetLogEntity>, currentSessionId: Long, zone: ZoneId): Map<String, PrevPerf> =
    completedSets.filter { it.sessionId != currentSessionId }.groupBy { it.exerciseId }.mapValues { (_, list) ->
        val lastSession = list.maxBy { it.completedAt }.sessionId
        val sets = list.filter { it.sessionId == lastSession }.sortedBy { it.completedAt }
        PrevPerf(Instant.ofEpochMilli(sets.last().completedAt).atZone(zone).toLocalDate().toEpochDay(), sets)
    }
