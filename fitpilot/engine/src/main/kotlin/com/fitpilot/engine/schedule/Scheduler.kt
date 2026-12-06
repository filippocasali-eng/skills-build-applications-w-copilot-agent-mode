package com.fitpilot.engine.schedule

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Serializable
enum class SessionStatus(val labelIt: String) { PLANNED("Pianificato"), COMPLETED("Completato"), MISSED("Saltato"), SKIPPED("Annullato"), REST("Riposo") }

@Serializable
data class ScheduledSession(
    val id: Long = 0,
    val epochDay: Long,
    val templateIndex: Int,
    val week: Int,
    val status: SessionStatus = SessionStatus.PLANNED,
)

/**
 * Calendar planning with a template queue (docs/ALGORITHMS.md §Calendario). Training days are slots; templates
 * are consumed in rotation order. A missed session is not stacked on top of the next one: the queue shifts and
 * the weekly number of sessions never grows.
 */
object Scheduler {

    /** Spreads [count] training days over the week when the user did not choose enough days. */
    fun defaultDays(count: Int): Set<Int> = when (count.coerceIn(1, 7)) {
        1 -> setOf(3)
        2 -> setOf(1, 4)
        3 -> setOf(1, 3, 5)
        4 -> setOf(1, 2, 4, 5)
        5 -> setOf(1, 2, 3, 5, 6)
        6 -> setOf(1, 2, 3, 4, 5, 6)
        else -> (1..7).toSet()
    }

    fun trainingDays(preferred: Set<Int>, daysPerWeek: Int): List<Int> {
        val valid = preferred.filter { it in 1..7 }.toSortedSet()
        return if (valid.size >= daysPerWeek) valid.take(daysPerWeek) else (valid + defaultDays(daysPerWeek)).toSortedSet().take(daysPerWeek)
    }

    fun build(startEpochDay: Long, weeks: Int, preferredDays: Set<Int>, daysPerWeek: Int, templateCount: Int, firstTemplate: Int = 0): List<ScheduledSession> {
        require(templateCount > 0) { "no templates" }
        val days = trainingDays(preferredDays, daysPerWeek)
        val start = LocalDate.ofEpochDay(startEpochDay)
        val monday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val result = mutableListOf<ScheduledSession>()
        var rotation = firstTemplate
        var week = 1
        var weekStart = monday
        while (week <= weeks) {
            days.forEach { dow ->
                val date = weekStart.plusDays((dow - 1).toLong())
                if (!date.isBefore(start)) {
                    result += ScheduledSession(epochDay = date.toEpochDay(), templateIndex = rotation % templateCount, week = week)
                    rotation++
                }
            }
            // A partial first week still counts as week 1 only if it had at least one session.
            if (result.isNotEmpty()) week++
            weekStart = weekStart.plusWeeks(1)
        }
        return result
    }

    data class RescheduleResult(val sessions: List<ScheduledSession>, val messages: List<String>)

    /**
     * Marks past planned sessions as missed and shifts the template queue so that the oldest missed workout
     * of the last 7 days is done next. No session is added: the last template of the queue simply moves on.
     */
    fun reschedule(sessions: List<ScheduledSession>, todayEpochDay: Long, templateCount: Int): RescheduleResult {
        val sorted = sessions.sortedBy { it.epochDay }
        val messages = mutableListOf<String>()
        val updated = sorted.map {
            if (it.status == SessionStatus.PLANNED && it.epochDay < todayEpochDay) it.copy(status = SessionStatus.MISSED) else it
        }
        val newlyMissed = updated.zip(sorted).filter { (u, o) -> u.status == SessionStatus.MISSED && o.status == SessionStatus.PLANNED }.map { it.first }
        if (newlyMissed.isEmpty()) return RescheduleResult(updated, messages)
        val recentMissed = newlyMissed.filter { todayEpochDay - it.epochDay <= 7 }
        if (recentMissed.isEmpty()) {
            messages += "Sessioni non svolte da più di una settimana: il programma prosegue senza recuperarle."
            return RescheduleResult(updated, messages)
        }
        val pointer = recentMissed.first().templateIndex
        var rotation = pointer
        val result = updated.map {
            if (it.status == SessionStatus.PLANNED && it.epochDay >= todayEpochDay) {
                val s = it.copy(templateIndex = rotation % templateCount); rotation++; s
            } else it
        }
        messages += "Hai saltato ${recentMissed.size} ${if (recentMissed.size == 1) "allenamento" else "allenamenti"}: " +
            "la prossima sessione riprende da dove eri rimasto, senza sommare il volume perso."
        return RescheduleResult(result, messages)
    }

    /** Manual move: refuses dates that already contain a training session. */
    fun move(sessions: List<ScheduledSession>, sessionId: Long, toEpochDay: Long): List<ScheduledSession>? {
        if (sessions.any { it.id != sessionId && it.epochDay == toEpochDay && it.status == SessionStatus.PLANNED }) return null
        return sessions.map { if (it.id == sessionId) it.copy(epochDay = toEpochDay, status = SessionStatus.PLANNED) else it }
    }

    /** Weekly adherence = completed / planned (planned excludes future sessions). */
    fun adherence(sessions: List<ScheduledSession>, todayEpochDay: Long): Double? {
        val due = sessions.filter { it.epochDay <= todayEpochDay && it.status != SessionStatus.REST && it.status != SessionStatus.SKIPPED }
        if (due.isEmpty()) return null
        return due.count { it.status == SessionStatus.COMPLETED }.toDouble() / due.size
    }
}

/** RFC 5545 calendar export (no external library). */
object IcsExporter {
    data class Event(val uid: String, val epochDay: Long, val title: String, val description: String, val durationMinutes: Int)

    private fun escape(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

    private fun fold(line: String): String {
        if (line.length <= 74) return line
        val sb = StringBuilder()
        var i = 0
        while (i < line.length) {
            val end = minOf(line.length, i + if (i == 0) 74 else 73)
            if (i > 0) sb.append("\r\n ")
            sb.append(line, i, end)
            i = end
        }
        return sb.toString()
    }

    fun export(events: List<Event>, hour: Int = 18, minute: Int = 0, zone: ZoneId = ZoneId.of("Europe/Rome"), nowUtcStamp: String = "20260101T000000Z"): String {
        val local = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
        val lines = mutableListOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//FitPilot AI//Calendario allenamenti//IT", "CALSCALE:GREGORIAN", "METHOD:PUBLISH")
        events.forEach { e ->
            val start = LocalDate.ofEpochDay(e.epochDay).atTime(hour, minute)
            val end = start.plusMinutes(e.durationMinutes.toLong())
            lines += listOf(
                "BEGIN:VEVENT", "UID:${e.uid}@fitpilot.local", "DTSTAMP:$nowUtcStamp",
                "DTSTART;TZID=${zone.id}:${start.format(local)}", "DTEND;TZID=${zone.id}:${end.format(local)}",
                "SUMMARY:${escape(e.title)}", "DESCRIPTION:${escape(e.description)}", "END:VEVENT",
            )
        }
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n") { fold(it) } + "\r\n"
    }
}
