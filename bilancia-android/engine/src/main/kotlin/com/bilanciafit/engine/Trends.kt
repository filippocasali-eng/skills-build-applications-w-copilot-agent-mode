package com.bilanciafit.engine

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToLong

data class Point(val timeMs: Long, val value: Double)

enum class TrendPeriod(val days: Int) { WEEK(7), MONTH(30), QUARTER(90), YEAR(365), ALL(0) }

object Trends {
    /** Points inside [period] ending at [nowMs]; a year or a long "all" view is averaged per month, a quarter per week. */
    fun series(points: List<Point>, period: TrendPeriod, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): List<Point> {
        val from = if (period.days == 0) Long.MIN_VALUE else nowMs - period.days * 86_400_000L
        val inRange = points.filter { it.timeMs in from..nowMs }.sortedBy { it.timeMs }
        val bucket: ((Long) -> Long)? = when {
            period == TrendPeriod.YEAR || (period == TrendPeriod.ALL && inRange.size > 60) -> { t ->
                val d = Instant.ofEpochMilli(t).atZone(zone).toLocalDate(); d.year * 12L + d.monthValue
            }
            period == TrendPeriod.QUARTER && inRange.size > 30 -> { t ->
                Instant.ofEpochMilli(t).atZone(zone).toLocalDate().toEpochDay() / 7
            }
            else -> null
        }
        if (bucket == null) return inRange
        return inRange.groupBy { bucket(it.timeMs) }.values.map { g ->
            Point(g.map { it.timeMs }.average().roundToLong(), g.map { it.value }.average())
        }
    }

    /** Exponentially smoothed trend line, which hides day-to-day water swings (alpha 0.1/day). */
    fun smoothed(points: List<Point>): List<Point> {
        if (points.isEmpty()) return points
        val out = ArrayList<Point>(points.size)
        var s = points.first().value
        var prevT = points.first().timeMs
        for (p in points) {
            val days = ((p.timeMs - prevT) / 86_400_000.0).coerceAtLeast(0.0)
            val a = 1 - Math.pow(0.9, days.coerceAtLeast(0.3))
            s += a * (p.value - s)
            out += Point(p.timeMs, s)
            prevT = p.timeMs
        }
        return out
    }

    /** Least-squares slope in kg per week over the last [days] days, or null with too little data. */
    fun weeklyRate(points: List<Point>, nowMs: Long, days: Int = 28): Double? {
        val pts = points.filter { it.timeMs >= nowMs - days * 86_400_000L }
        if (pts.size < 3) return null
        val spanDays = (pts.maxOf { it.timeMs } - pts.minOf { it.timeMs }) / 86_400_000.0
        if (spanDays < 5) return null
        val xs = pts.map { it.timeMs / 86_400_000.0 }
        val mx = xs.average(); val my = pts.map { it.value }.average()
        var num = 0.0; var den = 0.0
        for (i in pts.indices) { num += (xs[i] - mx) * (pts[i].value - my); den += (xs[i] - mx) * (xs[i] - mx) }
        return if (den == 0.0) null else num / den * 7
    }

    /** Date the goal is reached at the current rate, or null if moving away or too slow (> 2 years). */
    fun goalDate(currentKg: Double, goalKg: Double, ratePerWeek: Double?, today: LocalDate): LocalDate? {
        if (ratePerWeek == null || abs(ratePerWeek) < 0.02) return null
        val diff = goalKg - currentKg
        if (abs(diff) < 0.15) return today
        if (diff * ratePerWeek <= 0) return null
        val weeks = diff / ratePerWeek
        if (weeks > 104) return null
        return today.plus((weeks * 7).roundToLong(), ChronoUnit.DAYS)
    }

    /** Consecutive days, ending today or yesterday, with at least one weighing. */
    fun streak(times: List<Long>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Int {
        val days = times.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSortedSet()
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }
}

/** Picks which profile just stepped on: closest recent weight within 3 kg (or 8 % for children). */
object UserMatcher {
    fun match(weightKg: Double, lastWeights: Map<Long, Double>): Long? =
        lastWeights.entries
            .filter { abs(it.value - weightKg) <= maxOf(3.0, it.value * 0.08) }
            .minByOrNull { abs(it.value - weightKg) }?.key
}

enum class WeightUnit { KG, LB, ST }

object Units {
    private const val LB = 2.2046226218
    fun format(kg: Double, unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> "%.1f".format(java.util.Locale.ITALY, kg)
        WeightUnit.LB -> "%.1f".format(java.util.Locale.ITALY, kg * LB)
        WeightUnit.ST -> { val lb = kg * LB; "${(lb / 14).toInt()}:" + "%04.1f".format(java.util.Locale.ITALY, lb % 14) }
    }
    fun label(unit: WeightUnit) = when (unit) { WeightUnit.KG -> "kg"; WeightUnit.LB -> "lb"; WeightUnit.ST -> "st" }
    fun toUnit(kg: Double, unit: WeightUnit) = if (unit == WeightUnit.KG) kg else kg * LB
    fun fromUnit(v: Double, unit: WeightUnit) = if (unit == WeightUnit.KG) v else v / LB
}
