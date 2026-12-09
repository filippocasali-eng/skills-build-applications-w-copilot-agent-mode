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
    fun bestStreakMilestonesAndWeekLine() {
        val days = listOf("2026-10-05", "2026-10-12", "2026-10-19", "2026-11-02", "2026-11-09").map(::day)
        assertEquals(3, Insights.bestWeekStreak(days))
        val m = Insights.milestones(workouts = 12, bestStreakWeeks = 3, records = 1, volumeKg = 4000.0)
        assertEquals(10, m.size)
        assertEquals(listOf("Primo allenamento", "10 allenamenti", "Primo record"), m.filter { it.done }.map { it.title })
        assertEquals(0.75f, m.first { it.title == "4 settimane di fila" }.progress, 0.001f)
        assertTrue(Insights.weekLine(3, 2, 0).startsWith("Più allenamenti"))
        assertTrue(Insights.weekLine(2, 2, 1).endsWith("E un nuovo record!"))
        assertTrue(Insights.weekLine(0, 0, 0).contains("20 minuti"))
    }

    @Test
    fun shareTextHasNoPersonalData() {
        val t = Insights.shareText("Full Body A", 52, 18, 4320.0, 2)
        assertEquals("Allenamento completato: Full Body A · 52 min · 18 serie · 4.320 kg sollevati · 2 nuovi record. (FitPilot AI)", t)
    }

    @Test
    fun autoBackupKeepsOnlyTheNewestAutomaticFiles() {
        val names = listOf("FitPilot-auto-20261201-1000.fpbackup", "FitPilot-auto-20261208-1000.fpbackup", "manuale.fpbackup",
            "FitPilot-auto-20261110-1000.fpbackup", "FitPilot-auto-20261117-1000.fpbackup", "FitPilot-auto-20261124-1000.fpbackup")
        assertEquals(listOf("FitPilot-auto-20261110-1000.fpbackup"), com.fitpilot.ai.features.backup.AutoBackup.toDelete(names))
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

    @Test fun bestSetComparisonOnlyWhenComparable() {
        assertEquals("Stesso carico, 2 ripetizioni in più", Insights.compareBest(40.0, 8, 40.0, 10))
        assertEquals("+2,5 kg, stesse ripetizioni", Insights.compareBest(40.0, 8, 42.5, 8))
        assertEquals("−5 kg, 1 ripetizione in meno", Insights.compareBest(45.0, 8, 40.0, 7))
        assertEquals("3 ripetizioni in più", Insights.compareBest(null, 10, null, 13))
        assertNull("load vs bodyweight is not comparable", Insights.compareBest(null, 10, 20.0, 10))
        assertNull("no reps, no comparison", Insights.compareBest(40.0, null, 40.0, 8))
    }
}
