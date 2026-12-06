package com.fitpilot.engine.progression

import com.fitpilot.engine.model.LoadIncrements
import com.fitpilot.engine.model.LoadType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Load rounding and calculators that respect the equipment really available in the gym. */
object LoadMath {
    private const val EPS = 1e-6

    fun stepFor(loadType: LoadType, inc: LoadIncrements): Double = when (loadType) {
        LoadType.BARBELL -> inc.barbellKg
        LoadType.SMITH -> inc.smithKg
        LoadType.MACHINE -> inc.machineKg
        LoadType.CABLE -> inc.cableKg
        LoadType.PLATE_LOADED -> inc.plateLoadedKg
        LoadType.ASSISTED -> inc.assistedKg
        LoadType.DUMBBELL, LoadType.KETTLEBELL -> 0.0 // discrete lists
        LoadType.BODYWEIGHT, LoadType.BAND, LoadType.NONE -> 2.5 // added load (belt / vest)
    }

    private fun discreteList(loadType: LoadType, inc: LoadIncrements): List<Double>? = when (loadType) {
        LoadType.DUMBBELL -> inc.dumbbells.sorted()
        LoadType.KETTLEBELL -> inc.kettlebells.sorted()
        else -> null
    }

    /** Lowest valid load (empty bar for barbells). */
    fun minimumLoad(loadType: LoadType, inc: LoadIncrements): Double = when (loadType) {
        LoadType.BARBELL -> inc.barbellBarKg
        else -> discreteList(loadType, inc)?.firstOrNull() ?: stepFor(loadType, inc)
    }

    fun roundDown(weight: Double, loadType: LoadType, inc: LoadIncrements): Double {
        discreteList(loadType, inc)?.let { list ->
            return list.lastOrNull { it <= weight + EPS } ?: list.first()
        }
        val step = stepFor(loadType, inc)
        val base = if (loadType == LoadType.BARBELL) inc.barbellBarKg else 0.0
        if (weight <= base) return base
        return clean(base + floor((weight - base) / step + EPS) * step)
    }

    fun roundNearest(weight: Double, loadType: LoadType, inc: LoadIncrements): Double {
        discreteList(loadType, inc)?.let { list -> return list.minBy { abs(it - weight) } }
        val step = stepFor(loadType, inc)
        val base = if (loadType == LoadType.BARBELL) inc.barbellBarKg else 0.0
        if (weight <= base) return base
        return clean(base + Math.round((weight - base) / step).toDouble() * step)
    }

    /** Smallest load strictly heavier than [weight] that the gym allows, or null if at the top of the rack. */
    fun nextUp(weight: Double, loadType: LoadType, inc: LoadIncrements): Double? {
        discreteList(loadType, inc)?.let { list -> return list.firstOrNull { it > weight + EPS } }
        val step = stepFor(loadType, inc)
        val base = if (loadType == LoadType.BARBELL) inc.barbellBarKg else 0.0
        val k = floor((weight - base) / step + EPS) + 1
        return clean(base + k * step)
    }

    fun nextDown(weight: Double, loadType: LoadType, inc: LoadIncrements): Double {
        discreteList(loadType, inc)?.let { list -> return list.lastOrNull { it < weight - EPS } ?: list.first() }
        val step = stepFor(loadType, inc)
        val base = if (loadType == LoadType.BARBELL) inc.barbellBarKg else 0.0
        val k = ceil((weight - base) / step - EPS) - 1
        return clean((base + k * step).coerceAtLeast(base))
    }

    fun clean(v: Double): Double = (v * 100).roundToInt() / 100.0

    /**
     * Estimated one-repetition maximum. Epley formula on "reps + RIR" (reps that could have been done),
     * only valid for 1..12 effective reps; null otherwise (estimate would be unreliable).
     */
    fun estimate1RM(weight: Double, reps: Int, rir: Int? = null): Double? {
        if (weight <= 0 || reps <= 0) return null
        val effective = reps + (rir ?: 0).coerceIn(0, 5)
        if (effective > 12) return null
        if (effective == 1) return weight
        return clean(weight * (1 + effective / 30.0))
    }

    /** Brzycki estimate, exposed in the 1RM calculator next to Epley for comparison. */
    fun brzycki1RM(weight: Double, reps: Int): Double? {
        if (weight <= 0 || reps <= 0 || reps > 12) return null
        return clean(weight * 36.0 / (37.0 - reps))
    }

    /** Load for a target number of reps from a 1RM (inverse Epley). */
    fun loadForReps(oneRm: Double, reps: Int, rir: Int = 0): Double {
        val effective = (reps + rir).coerceAtLeast(1)
        return if (effective == 1) oneRm else clean(oneRm / (1 + effective / 30.0))
    }

    data class PlateLoad(val perSide: List<Double>, val achievedTotal: Double, val exact: Boolean)

    /** Greedy plate calculator for a barbell (per side). */
    fun plates(total: Double, inc: LoadIncrements): PlateLoad {
        var remaining = (total - inc.barbellBarKg) / 2.0
        if (remaining < -EPS) return PlateLoad(emptyList(), inc.barbellBarKg, false)
        val perSide = mutableListOf<Double>()
        for (p in inc.plates.sortedDescending()) {
            while (remaining + EPS >= p) { perSide += p; remaining -= p }
        }
        val achieved = clean(inc.barbellBarKg + perSide.sum() * 2)
        return PlateLoad(perSide, achieved, abs(achieved - total) < 0.01)
    }

    data class WarmupSet(val weight: Double, val reps: Int, val label: String)

    /**
     * Warm-up ramp toward the first working load: about 40-50%, 60-70%, 80-85% depending on the load.
     * Light loads (< 40 kg or under 2 increments) get a single set.
     */
    fun warmup(workingWeight: Double, loadType: LoadType, inc: LoadIncrements, workingReps: Int = 8): List<WarmupSet> {
        if (workingWeight <= 0) return emptyList()
        val min = minimumLoad(loadType, inc)
        val schemes = when {
            workingWeight < 30 -> listOf(0.5 to 10)
            workingWeight < 60 -> listOf(0.5 to 8, 0.75 to 4)
            else -> listOf(0.45 to 8, 0.65 to 5, 0.85 to 2)
        }
        val result = mutableListOf<WarmupSet>()
        schemes.forEach { (pct, reps) ->
            val w = roundDown(workingWeight * pct, loadType, inc).coerceAtLeast(min)
            if (w < workingWeight - EPS && result.none { abs(it.weight - w) < EPS }) {
                result += WarmupSet(w, minOf(reps, workingReps + 2), "${(pct * 100).roundToInt()}%")
            }
        }
        return result
    }
}
