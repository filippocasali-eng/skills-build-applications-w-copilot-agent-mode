package com.fitpilot.ai

import com.fitpilot.ai.data.Insights
import com.fitpilot.ai.data.db.SetLogEntity
import com.fitpilot.engine.model.LoadIncrements
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class InsightsTest {
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()

    private fun set(ex: String, kg: Double?, reps: Int?, date: String, warmup: Boolean = false) = SetLogEntity(
        sessionId = 1, exerciseId = ex, setIndex = 1, weightKg = kg, reps = reps, durationSec = null, distanceM = null, rir = null, rpe = null,
        isWarmup = warmup, isDropSet = false, pain = false, side = "", note = "",
        completedAt = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )

    @Test
    fun weekStreakCountsConsecutiveWeeksAndToleratesAnEmptyCurrentWeek() {
        // Wednesday 9 Dec 2026; workouts in the three previous weeks, none yet this week.
        val today = day("2026-12-09")
        val days = listOf(day("2026-12-01"), day("2026-11-25"), day("2026-11-16"), day("2026-11-18"))
        assertEquals(3, Insights.weekStreak(days, today))
        assertEquals(4, Insights.weekStreak(days + day("2026-12-07"), today))
        // A missing week breaks it.
        assertEquals(1, Insights.weekStreak(listOf(day("2026-12-01"), day("2026-11-16")), today))
        assertEquals(0, Insights.weekStreak(emptyList(), today))
    }

    @Test
    fun recordNeedsHistoryAndAMeaningfulImprovement() {
        assertFalse("first time is not a record", Insights.isRecord(100.0, null))
        assertFalse(Insights.isRecord(100.02, 100.0))
        assertTrue(Insights.isRecord(102.5, 100.0))
        assertFalse(Insights.isRecord(null, 100.0))
    }

    @Test
    fun e1rmIgnoresWarmupsAndHighReps() {
        assertNull(Insights.e1rm(set("squat", 60.0, 10, "2026-12-01", warmup = true)))
        assertNull(Insights.e1rm(set("squat", 40.0, 20, "2026-12-01")))
        assertNull(Insights.e1rm(set("push_up", null, 10, "2026-12-01")))
        assertEquals(100.0, Insights.e1rm(set("squat", 100.0, 1, "2026-12-01"))!!, 0.001)
        val best = Insights.bestE1rm(listOf(set("squat", 80.0, 5, "2026-12-01"), set("squat", 90.0, 3, "2026-12-02"), set("bench", 60.0, 5, "2026-12-02")))
        assertEquals(setOf("squat", "bench"), best.keys)
        assertEquals(99.0, best.getValue("squat"), 0.01)
    }

    @Test
    fun trendKeepsTheBestSetOfEachDayInOrder() {
        val sets = listOf(set("squat", 80.0, 5, "2026-12-03"), set("squat", 70.0, 5, "2026-12-03"), set("squat", 75.0, 5, "2026-12-01"), set("bench", 60.0, 5, "2026-12-02"))
        val t = Insights.trend(sets, "squat", ZoneOffset.UTC)
        assertEquals(listOf(day("2026-12-01"), day("2026-12-03")), t.map { it.first })
        assertTrue(t[1].second > t[0].second)
    }

    @Test
    fun trainingPlaceFromEquipment() {
        val place = com.fitpilot.ai.ui.workouts.Place
        assertEquals(com.fitpilot.ai.ui.workouts.Place.GYM, place.of(com.fitpilot.engine.model.Equipment.COMMERCIAL_GYM))
        assertEquals(com.fitpilot.ai.ui.workouts.Place.HOME, place.of(com.fitpilot.engine.model.Equipment.HOME_BASIC))
        assertEquals(com.fitpilot.ai.ui.workouts.Place.BODYWEIGHT, place.of(com.fitpilot.engine.model.Equipment.TRAVEL))
    }

    @Test
    fun platesPerSide() {
        val inc = LoadIncrements()
        assertEquals("Per lato: 20 + 2,5 (bilanciere 20 kg)", Insights.platesText(65.0, inc))
        assertEquals("Per lato: 1,25 (bilanciere 20 kg)", Insights.platesText(22.5, inc))
        assertEquals("Solo bilanciere (20 kg)", Insights.platesText(20.0, inc))
        assertNull(Insights.platesText(15.0, inc))
        assertTrue(Insights.platesText(21.0, inc)!!.startsWith("≈ "))
    }
}
