package com.fitpilot.engine

import com.fitpilot.engine.TestData.ex
import com.fitpilot.engine.TestData.perf
import com.fitpilot.engine.TestData.sets
import com.fitpilot.engine.model.LoadIncrements
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.SetRecord
import com.fitpilot.engine.progression.LoadMath
import com.fitpilot.engine.progression.Prescription
import com.fitpilot.engine.progression.ProgressionAction
import com.fitpilot.engine.progression.ProgressionEngine
import com.fitpilot.engine.progression.ProgressionInput
import com.fitpilot.engine.progression.Readiness
import org.junit.Assert.*
import org.junit.Test

class ProgressionEngineTest {
    private val inc = LoadIncrements()
    private val rx = Prescription(3, 8, 12, 2)
    private val today = 20_000L

    private fun rec(e: com.fitpilot.engine.model.Exercise = ex(), history: List<com.fitpilot.engine.model.ExercisePerformance>, p: Prescription = rx,
                    deload: Boolean = false, readiness: Readiness = Readiness.GOOD, freeze: Boolean = false) =
        ProgressionEngine.recommend(ProgressionInput(e, p, history, inc, today, deload, readiness, freeze))

    @Test fun noHistoryCalibratesWithEmptyBarForBarbell() {
        val r = rec(history = emptyList())
        assertEquals(ProgressionAction.CALIBRATE, r.action)
        assertEquals(20.0, r.weightKg!!, 0.0)
        assertTrue(r.calibration)
        assertTrue(r.reason.contains("non stimo pesi"))
    }

    @Test fun noHistoryForDumbbellDoesNotInventWeight() {
        val r = rec(ex(loadType = LoadType.DUMBBELL), emptyList())
        assertEquals(ProgressionAction.CALIBRATE, r.action)
        assertNull(r.weightKg)
    }

    @Test fun calibrationMessagesForOtherModes() {
        listOf(LoggingMode.ASSISTED_REPS, LoggingMode.DURATION, LoggingMode.DISTANCE_DURATION, LoggingMode.BODYWEIGHT_REPS).forEach {
            val r = rec(ex(logging = it, loadType = LoadType.BODYWEIGHT), emptyList())
            assertEquals(ProgressionAction.CALIBRATE, r.action)
            assertTrue(r.reason.isNotBlank())
        }
    }

    @Test fun allSetsAtTopWithRirIncreasesBarbellBy2_5() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12, 12, rir = 2))))
        assertEquals(ProgressionAction.INCREASE_LOAD, r.action)
        assertEquals(82.5, r.weightKg!!, 1e-9)
        assertEquals(8, r.targetReps)
        assertEquals(80.0, r.previousWeightKg!!, 0.0)
        assertTrue(r.reason.contains("82,5"))
    }

    @Test fun topOfRangeWithoutRirLoggedStillIncreases() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12, 12))))
        assertEquals(ProgressionAction.INCREASE_LOAD, r.action)
    }

    @Test fun topOfRangeButTooCloseToFailureMaintains() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12, 12, rir = 0))))
        assertEquals(ProgressionAction.MAINTAIN, r.action)
        assertEquals(80.0, r.weightKg!!, 0.0)
    }

    @Test fun dumbbellIncreaseUsesNextAvailableDumbbell() {
        val e = ex(loadType = LoadType.DUMBBELL)
        val r = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 20.0, 12, 12, 12))))
        assertEquals(22.0, r.weightKg!!, 0.0)
    }

    @Test fun largeRelativeJumpResetsToMinReps() {
        val e = ex(loadType = LoadType.DUMBBELL)
        val r = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 10.0, 12, 12, 12))))
        assertEquals(12.0, r.weightKg!!, 0.0)
        assertTrue(r.reason.contains("salto"))
    }

    @Test fun maxDumbbellAvailableSuggestsMoreReps() {
        val e = ex(loadType = LoadType.DUMBBELL)
        val r = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 50.0, 12, 12, 12))))
        assertEquals(ProgressionAction.INCREASE_REPS, r.action)
        assertEquals(14, r.targetReps)
    }

    @Test fun machineAndCableIncrements() {
        val m = ex(loadType = LoadType.MACHINE)
        assertEquals(65.0, rec(m, listOf(perf(m.id, today - 2, sets(m.id, 60.0, 12, 12, 12)))).weightKg!!, 0.0)
        val c = ex(loadType = LoadType.CABLE)
        assertEquals(22.5, rec(c, listOf(perf(c.id, today - 2, sets(c.id, 20.0, 12, 12, 12)))).weightKg!!, 0.0)
        val k = ex(loadType = LoadType.KETTLEBELL)
        assertEquals(20.0, rec(k, listOf(perf(k.id, today - 2, sets(k.id, 16.0, 12, 12, 12)))).weightKg!!, 0.0)
    }

    @Test fun inRangeIncreasesRepsKeepingLoad() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 10, 9, 9))))
        assertEquals(ProgressionAction.INCREASE_REPS, r.action)
        assertEquals(80.0, r.weightKg!!, 0.0)
        assertEquals(10, r.targetReps)
    }

    @Test fun singleMissMaintains() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 8, 7, 7))))
        assertEquals(ProgressionAction.MAINTAIN, r.action)
        assertEquals(80.0, r.weightKg!!, 0.0)
    }

    @Test fun twoConsecutiveMissesDecreaseLoad() {
        val h = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 8, 7, 7)), perf("test_press", today - 7, sets("test_press", 80.0, 8, 7, 6)))
        val r = rec(history = h)
        assertEquals(ProgressionAction.DECREASE_LOAD, r.action)
        assertEquals(72.5, r.weightKg!!, 1e-9)
    }

    @Test fun farBelowRangeDecreasesImmediately() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 5, 4, 4))))
        assertEquals(ProgressionAction.DECREASE_LOAD, r.action)
        assertTrue(r.weightKg!! < 80.0)
    }

    @Test fun incompleteSetsCountAsMiss() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12))))
        assertNotEquals(ProgressionAction.INCREASE_LOAD, r.action)
    }

    @Test fun painNeverIncreasesAndReducesLoad() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12, 12, pain = true))))
        assertEquals(ProgressionAction.HOLD_PAIN, r.action)
        assertTrue(r.weightKg!! < 80.0)
    }

    @Test fun safetyFreezeBlocksIncrease() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12, 12))), freeze = true)
        assertEquals(ProgressionAction.MAINTAIN, r.action)
        assertEquals(80.0, r.weightKg!!, 0.0)
    }

    @Test fun inactivityReturnsConservatively() {
        val r20 = rec(history = listOf(perf("test_press", today - 20, sets("test_press", 100.0, 10, 10, 10))))
        assertEquals(ProgressionAction.RETURN_CONSERVATIVE, r20.action)
        assertEquals(90.0, r20.weightKg!!, 0.0)
        val r40 = rec(history = listOf(perf("test_press", today - 40, sets("test_press", 100.0, 10, 10, 10))))
        assertEquals(80.0, r40.weightKg!!, 0.0)
        val r90 = rec(history = listOf(perf("test_press", today - 90, sets("test_press", 100.0, 10, 10, 10))))
        assertEquals(70.0, r90.weightKg!!, 0.0)
    }

    @Test fun deloadWeekReducesLoad() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 100.0, 12, 12, 12))), deload = true)
        assertEquals(ProgressionAction.DELOAD, r.action)
        assertEquals(90.0, r.weightKg!!, 0.0)
        assertTrue(r.targetRir >= 3)
    }

    @Test fun highFatigueDefersIncrease() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 12, 12, 12))), readiness = Readiness.HIGH_FATIGUE)
        assertEquals(ProgressionAction.MAINTAIN, r.action)
        assertEquals(80.0, r.weightKg!!, 0.0)
        assertEquals(3, r.targetRir)
        val r2 = rec(history = listOf(perf("test_press", today - 3, sets("test_press", 80.0, 10, 9, 9))), readiness = Readiness.HIGH_FATIGUE)
        assertEquals(ProgressionAction.INCREASE_REPS, r2.action)
        assertEquals(3, r2.targetRir)
    }

    @Test fun warmupSetsAreIgnored() {
        val s = listOf(SetRecord("test_press", 40.0, 10, isWarmup = true)) + sets("test_press", 80.0, 12, 12, 12)
        val r = rec(history = listOf(perf("test_press", today - 3, s)))
        assertEquals(82.5, r.weightKg!!, 1e-9)
    }

    @Test fun plateauDetection() {
        val h = listOf(
            perf("test_press", today - 2, sets("test_press", 80.0, 9, 9, 8)),
            perf("test_press", today - 5, sets("test_press", 80.0, 9, 9, 8)),
            perf("test_press", today - 9, sets("test_press", 80.0, 9, 8, 8)),
            perf("test_press", today - 12, sets("test_press", 80.0, 10, 9, 9)),
        )
        assertTrue(ProgressionEngine.isPlateau(h))
        val r = rec(history = h)
        assertTrue(r.plateau)
        assertTrue(r.reason.contains("stallo"))
        assertFalse(ProgressionEngine.isPlateau(h.take(2)))
    }

    @Test fun noPlateauWhenImproving() {
        val h = listOf(
            perf("test_press", today - 2, sets("test_press", 85.0, 10, 10, 10)),
            perf("test_press", today - 5, sets("test_press", 82.5, 10, 10, 10)),
            perf("test_press", today - 9, sets("test_press", 80.0, 10, 10, 10)),
            perf("test_press", today - 12, sets("test_press", 77.5, 10, 10, 10)),
        )
        assertFalse(ProgressionEngine.isPlateau(h))
    }

    @Test fun bodyweightProgression() {
        val e = ex(id = "pushup", loadType = LoadType.BODYWEIGHT, logging = LoggingMode.BODYWEIGHT_REPS)
        val r = rec(e, listOf(perf(e.id, today - 2, sets(e.id, null, 12, 12, 12))))
        assertEquals(ProgressionAction.INCREASE_REPS, r.action)
        assertEquals(13, r.targetReps)
        val adv = rec(e, listOf(perf(e.id, today - 2, sets(e.id, null, 17, 17, 17))))
        assertEquals(ProgressionAction.ADVANCE_VARIATION, adv.action)
        val weighted = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 10.0, 12, 12, 12))))
        assertEquals(ProgressionAction.INCREASE_LOAD, weighted.action)
        assertEquals(12.5, weighted.weightKg!!, 0.0)
        val inRange = rec(e, listOf(perf(e.id, today - 2, sets(e.id, null, 9, 9, 8))))
        assertEquals(9, inRange.targetReps)
        val miss = rec(e, listOf(perf(e.id, today - 2, sets(e.id, null, 6, 5, 5))))
        assertEquals(ProgressionAction.MAINTAIN, miss.action)
    }

    @Test fun assistedProgressionReducesAssistance() {
        val e = ex(id = "assisted", loadType = LoadType.ASSISTED, logging = LoggingMode.ASSISTED_REPS)
        val r = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 30.0, 12, 12, 12))))
        assertEquals(ProgressionAction.REDUCE_ASSISTANCE, r.action)
        assertEquals(25.0, r.weightKg!!, 0.0)
        val miss = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 30.0, 6, 5, 5))))
        assertEquals(ProgressionAction.INCREASE_ASSISTANCE, miss.action)
        assertEquals(35.0, miss.weightKg!!, 0.0)
        val mid = rec(e, listOf(perf(e.id, today - 2, sets(e.id, 30.0, 9, 9, 9))))
        assertEquals(ProgressionAction.INCREASE_REPS, mid.action)
        val none = rec(e, listOf(perf(e.id, today - 2, sets(e.id, null, 9, 9, 9))))
        assertEquals(ProgressionAction.MAINTAIN, none.action)
    }

    @Test fun timedProgression() {
        val e = ex(id = "plank", loadType = LoadType.BODYWEIGHT, logging = LoggingMode.DURATION)
        val p = Prescription(3, 30, 45, 2)
        val s = listOf(45, 45, 50).map { SetRecord(e.id, null, null, durationSec = it) }
        val r = rec(e, listOf(perf(e.id, today - 2, s, repMin = 30, repMax = 45)), p)
        assertEquals(ProgressionAction.INCREASE_REPS, r.action)
        assertEquals(50, r.targetReps)
        val long = listOf(80, 80, 80).map { SetRecord(e.id, null, null, durationSec = it) }
        assertEquals(ProgressionAction.ADVANCE_VARIATION, rec(e, listOf(perf(e.id, today - 2, long)), p).action)
        val short = listOf(20, 20, 20).map { SetRecord(e.id, null, null, durationSec = it) }
        assertEquals(ProgressionAction.MAINTAIN, rec(e, listOf(perf(e.id, today - 2, short)), p).action)
    }

    @Test fun cardioProgression() {
        val e = ex(id = "bike", loadType = LoadType.NONE, logging = LoggingMode.DISTANCE_DURATION)
        val p = Prescription(1, 10, 30, 3)
        val r = rec(e, listOf(perf(e.id, today - 2, listOf(SetRecord(e.id, null, null, durationSec = 15 * 60)), planned = 1)), p)
        assertEquals(ProgressionAction.INCREASE_REPS, r.action)
        assertEquals(17, r.targetReps)
        val max = rec(e, listOf(perf(e.id, today - 2, listOf(SetRecord(e.id, null, null, durationSec = 30 * 60)), planned = 1)), p)
        assertEquals(ProgressionAction.MAINTAIN, max.action)
    }

    @Test fun missingWeightAsksForData() {
        val r = rec(history = listOf(perf("test_press", today - 3, sets("test_press", null, 12, 12, 12))))
        assertEquals(ProgressionAction.MAINTAIN, r.action)
    }

    @Test fun formatting() {
        assertEquals("82,5", ProgressionEngine.fmt(82.5))
        assertEquals("80", ProgressionEngine.fmt(80.0))
        assertEquals("1,25", ProgressionEngine.fmt(1.25))
    }
}

class LoadMathTest {
    private val inc = LoadIncrements()

    @Test fun rounding() {
        assertEquals(82.5, LoadMath.roundDown(83.9, LoadType.BARBELL, inc), 0.0)
        assertEquals(20.0, LoadMath.roundDown(10.0, LoadType.BARBELL, inc), 0.0)
        assertEquals(85.0, LoadMath.roundNearest(83.9, LoadType.BARBELL, inc), 0.0)
        assertEquals(20.0, LoadMath.roundNearest(5.0, LoadType.BARBELL, inc), 0.0)
        assertEquals(14.0, LoadMath.roundDown(15.0, LoadType.DUMBBELL, inc), 0.0)
        assertEquals(16.0, LoadMath.roundNearest(15.1, LoadType.DUMBBELL, inc), 0.0)
        assertEquals(1.0, LoadMath.roundDown(0.5, LoadType.DUMBBELL, inc), 0.0)
        assertEquals(55.0, LoadMath.roundNearest(56.0, LoadType.MACHINE, inc), 0.0)
        assertEquals(0.0, LoadMath.roundNearest(-1.0, LoadType.MACHINE, inc), 0.0)
        assertEquals(0.0, LoadMath.roundDown(-1.0, LoadType.CABLE, inc), 0.0)
    }

    @Test fun nextUpAndDown() {
        assertEquals(62.5, LoadMath.nextUp(60.0, LoadType.BARBELL, inc)!!, 0.0)
        assertEquals(57.5, LoadMath.nextDown(60.0, LoadType.BARBELL, inc), 0.0)
        assertEquals(20.0, LoadMath.nextDown(20.0, LoadType.BARBELL, inc), 0.0)
        assertNull(LoadMath.nextUp(32.0, LoadType.KETTLEBELL, inc))
        assertEquals(4.0, LoadMath.nextDown(4.0, LoadType.KETTLEBELL, inc), 0.0)
        assertEquals(12.5, LoadMath.nextUp(10.0, LoadType.BODYWEIGHT, inc)!!, 0.0)
        assertEquals(5.0, LoadMath.nextUp(0.0, LoadType.PLATE_LOADED, inc)!!, 0.0)
        assertEquals(2.5, LoadMath.nextUp(0.0, LoadType.SMITH, inc)!!, 0.0)
    }

    @Test fun minimumLoads() {
        assertEquals(20.0, LoadMath.minimumLoad(LoadType.BARBELL, inc), 0.0)
        assertEquals(1.0, LoadMath.minimumLoad(LoadType.DUMBBELL, inc), 0.0)
        assertEquals(5.0, LoadMath.minimumLoad(LoadType.MACHINE, inc), 0.0)
    }

    @Test fun oneRepMax() {
        assertEquals(100.0, LoadMath.estimate1RM(100.0, 1)!!, 0.0)
        assertEquals(133.33, LoadMath.estimate1RM(100.0, 10)!!, 0.01)
        assertEquals(LoadMath.estimate1RM(100.0, 10), LoadMath.estimate1RM(100.0, 8, rir = 2))
        assertNull(LoadMath.estimate1RM(100.0, 15))
        assertNull(LoadMath.estimate1RM(0.0, 5))
        assertEquals(112.5, LoadMath.brzycki1RM(100.0, 5)!!, 0.01)
        assertNull(LoadMath.brzycki1RM(100.0, 20))
        assertEquals(100.0, LoadMath.loadForReps(100.0, 1), 0.0)
        assertEquals(75.0, LoadMath.loadForReps(100.0, 10), 0.1)
    }

    @Test fun plateCalculator() {
        val p = LoadMath.plates(100.0, inc)
        assertEquals(listOf(25.0, 15.0), p.perSide)
        assertTrue(p.exact)
        val odd = LoadMath.plates(101.0, inc)
        assertFalse(odd.exact)
        assertEquals(100.0, odd.achievedTotal, 0.0)
        assertFalse(LoadMath.plates(10.0, inc).exact)
        assertEquals(22.5, LoadMath.plates(22.5, inc).achievedTotal, 0.0)
    }

    @Test fun warmupRamp() {
        val w = LoadMath.warmup(100.0, LoadType.BARBELL, inc)
        assertEquals(3, w.size)
        assertTrue(w.all { it.weight < 100.0 })
        assertEquals(w.sortedBy { it.weight }, w)
        assertEquals(1, LoadMath.warmup(25.0, LoadType.DUMBBELL, inc).size)
        assertEquals(2, LoadMath.warmup(50.0, LoadType.BARBELL, inc).size)
        assertTrue(LoadMath.warmup(0.0, LoadType.BARBELL, inc).isEmpty())
    }
}
