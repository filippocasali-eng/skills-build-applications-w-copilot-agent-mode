package com.bilanciafit.engine

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BodyCompositionTest {
    private val day = LocalDate.of(2026, 12, 8)
    private val man = Person(180.0, LocalDate.of(1985, 4, 10), Sex.MALE)
    private val woman = Person(165.0, LocalDate.of(1990, 1, 1), Sex.FEMALE)

    @Test fun bmiIsWeightOverHeightSquared() {
        val b = BodyComposition.compute(81.0, man, day)
        assertEquals(25.0, b.bmi, 0.01)
    }

    @Test fun estimateWithoutImpedanceIsPlausible() {
        val b = BodyComposition.compute(78.0, man, day)
        assertEquals(CompositionSource.ESTIMATE, b.source)
        assertTrue(b.fatPct!! in 15.0..25.0, "fat ${b.fatPct}")
        assertEquals(78.0, b.fatKg!! + b.muscleKg!! + b.boneKg!!, 0.001)
    }

    @Test fun impedanceChangesTheResultInTheRightDirection() {
        val low = BodyComposition.compute(78.0, man, day, impedanceOhm = 400)
        val high = BodyComposition.compute(78.0, man, day, impedanceOhm = 650)
        assertEquals(CompositionSource.IMPEDANCE, low.source)
        assertTrue(high.fatPct!! > low.fatPct!!, "higher impedance means more fat")
    }

    @Test fun impedanceCanBeSwitchedOff() {
        val b = BodyComposition.compute(78.0, man, day, impedanceOhm = 500, useImpedance = false)
        assertEquals(CompositionSource.ESTIMATE, b.source)
    }

    @Test fun womenHaveHigherFatAtSameBmi() {
        val w = BodyComposition.compute(60.0, woman, day)
        val m = BodyComposition.compute(60.0 * (180.0 * 180) / (165.0 * 165), man.copy(birthDate = woman.birthDate), day)
        assertTrue(w.fatPct!! > m.fatPct!!)
    }

    @Test fun babyGetsOnlyWeightAndBmi() {
        val b = BodyComposition.compute(7.5, Person(68.0, LocalDate.of(2026, 5, 1), Sex.FEMALE, baby = true), day)
        assertNull(b.fatPct)
        assertEquals(CompositionSource.NONE, b.source)
    }

    @Test fun rangesAndScore() {
        assertEquals(Level.HIGH, Ranges.fat(Sex.MALE, 41).level(25.0))
        assertEquals(Level.NORMAL, Ranges.fat(Sex.FEMALE, 30).level(25.0))
        val b = BodyComposition.compute(74.0, man, day, impedanceOhm = 480)
        val s = BodyScore.of(b, man, day)
        assertTrue(s in 60..100, "score $s")
    }
}

class ScaleDecoderTest {
    private fun qn(kg: Double, z: Int, t: Long): Packet {
        val w = Math.round(kg * 100).toInt()
        return Packet("ffe1", byteArrayOf(0x10, 0x0b, 0x15, (w shr 8).toByte(), w.toByte(), if (z > 0) 1 else 0, (z shr 8).toByte(), z.toByte(), 0, 0, 0x3a), t)
    }

    @Test fun standardWeightScale() {
        // flags 0 (SI), weight 78.45 kg = 15690 * 0.005
        val raw = 15690
        val r = ScaleDecoder.decode(Packet("2a9d", byteArrayOf(0, raw.toByte(), (raw shr 8).toByte()), 0), null, null)
        assertEquals(78.45, r!!.weightKg, 0.001)
    }

    @Test fun calibrationFindsWeightAndImpedance() {
        val pkts = listOf(20.0, 55.0, 78.2, 78.45, 78.45).mapIndexed { i, w -> qn(w, 0, i * 500L) } +
            (0 until 4).map { qn(78.45, 520, 3000L + it * 400) }
        val m = ScaleDecoder.calibrate(pkts, 78.4)
        assertNotNull(m)
        assertEquals(3, m.offset); assertEquals(100, m.divisor); assertEquals(false, m.littleEndian)
        val z = ScaleDecoder.detectImpedance(pkts, m)
        assertNotNull(z)
        assertEquals(6, z.offset)
        val r = ScaleDecoder.decode(qn(70.1, 505, 0), m, z)!!
        assertEquals(70.1, r.weightKg, 0.001); assertEquals(505, r.impedanceOhm)
    }

    @Test fun calibrationFailsOnWrongNumber() {
        val pkts = (0 until 5).map { qn(78.45, 0, it * 500L) }
        assertNull(ScaleDecoder.calibrate(pkts, 91.0))
    }

    @Test fun stabilityEmitsOncePerWeighing() {
        val d = StabilityDetector()
        val events = listOf(20.0, 60.0, 78.4, 78.42, 78.41, 78.4, 78.4, 78.4).mapIndexed { i, w -> d.feed(w, i * 500L) }
        assertEquals(1, events.count { it is StabilityDetector.Event.Stable })
        assertTrue(d.feed(0.0, 9000) is StabilityDetector.Event.Reset)
    }
}

class TrendsTest {
    private val day = 86_400_000L

    @Test fun weeklyRateAndGoal() {
        val pts = (0 until 21).map { Point(it * day, 80.0 - it * 0.1) }
        val rate = Trends.weeklyRate(pts, 20 * day)!!
        assertEquals(-0.7, rate, 0.01)
        val today = LocalDate.of(2026, 12, 8)
        assertEquals(today.plusDays(70), Trends.goalDate(78.0, 71.0, rate, today))
        assertNull(Trends.goalDate(78.0, 85.0, rate, today))
    }

    @Test fun yearIsAveragedPerMonth() {
        val now = 400 * day
        val pts = (0 until 400).map { Point(it * day, 70.0) }
        val s = Trends.series(pts, TrendPeriod.YEAR, now, java.time.ZoneOffset.UTC)
        assertTrue(s.size in 12..13)
    }

    @Test fun streakAndMatcher() {
        val today = LocalDate.of(2026, 12, 8)
        val z = java.time.ZoneOffset.UTC
        val times = (0..4).map { today.minusDays(it.toLong()).atStartOfDay(z).toInstant().toEpochMilli() + 3600_000 }
        assertEquals(5, Trends.streak(times, today, z))
        assertEquals(2L, UserMatcher.match(64.0, mapOf(1L to 80.0, 2L to 63.0)))
        assertNull(UserMatcher.match(120.0, mapOf(1L to 80.0)))
    }

    @Test fun units() {
        assertEquals("78,5", Units.format(78.5, WeightUnit.KG))
        assertEquals("173,1", Units.format(78.5, WeightUnit.LB))
        assertEquals("12:05,1", Units.format(78.5, WeightUnit.ST))
    }
}
