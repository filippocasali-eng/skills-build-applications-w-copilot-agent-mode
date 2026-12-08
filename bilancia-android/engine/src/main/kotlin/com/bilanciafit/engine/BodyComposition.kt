package com.bilanciafit.engine

import java.time.LocalDate
import java.time.Period
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class Sex { MALE, FEMALE }

/** Who stands on the scale. [birthDate] drives age-dependent formulas and ranges. */
data class Person(
    val heightCm: Double,
    val birthDate: LocalDate,
    val sex: Sex,
    val athlete: Boolean = false,
    val baby: Boolean = false,
) {
    fun ageAt(day: LocalDate): Int = max(1, Period.between(birthDate, day).years)
}

/** Where the body-fat figure came from, shown to the user so the number can be trusted for what it is. */
enum class CompositionSource { SCALE, IMPEDANCE, ESTIMATE, NONE }

data class BodyMetrics(
    val weightKg: Double,
    val bmi: Double,
    val fatPct: Double?,
    val fatKg: Double?,
    val musclePct: Double?,
    val muscleKg: Double?,
    val waterPct: Double?,
    val boneKg: Double?,
    val bmrKcal: Double?,
    val visceralFat: Double?,
    val leanKg: Double?,
    val metabolicAge: Int?,
    val source: CompositionSource,
)

/**
 * Body composition from weight, optional foot-to-foot impedance and the person's data.
 *
 * - With impedance: fat-free mass from Sun et al. (2003), NHANES III equations.
 * - Without: body fat from Deurenberg et al. (1991), BMI/age/sex.
 * - Water: 73.2 % hydration of fat-free mass (Wang 1999).
 * - BMR: Katch-McArdle on fat-free mass.
 * These are published estimates; the original scale app used undisclosed vendor formulas.
 */
object BodyComposition {

    fun compute(
        weightKg: Double,
        person: Person,
        day: LocalDate,
        impedanceOhm: Int? = null,
        scaleFatPct: Double? = null,
        useImpedance: Boolean = true,
    ): BodyMetrics {
        val h = person.heightCm
        val bmi = weightKg / (h / 100.0).pow(2)
        if (person.baby) {
            return BodyMetrics(weightKg, bmi, null, null, null, null, null, null, null, null, null, null, CompositionSource.NONE)
        }
        val age = person.ageAt(day)
        val male = person.sex == Sex.MALE
        val z = impedanceOhm?.takeIf { useImpedance && it in 200..1500 }
        val source: CompositionSource
        var ffm: Double = when {
            scaleFatPct != null && scaleFatPct in 2.0..75.0 -> {
                source = CompositionSource.SCALE; weightKg * (1 - scaleFatPct / 100.0)
            }
            z != null -> {
                source = CompositionSource.IMPEDANCE
                val ri = h * h / z
                if (male) -10.68 + 0.65 * ri + 0.26 * weightKg + 0.02 * z
                else -9.53 + 0.69 * ri + 0.17 * weightKg + 0.02 * z
            }
            else -> {
                source = CompositionSource.ESTIMATE
                val bf = 1.2 * bmi + 0.23 * age - 10.8 * (if (male) 1 else 0) - 5.4
                weightKg * (1 - bf.coerceIn(3.0, 60.0) / 100.0)
            }
        }
        if (person.athlete && source == CompositionSource.ESTIMATE) ffm = min(weightKg * 0.95, ffm * 1.06)
        ffm = ffm.coerceIn(weightKg * 0.40, weightKg * 0.97)

        val fatKg = weightKg - ffm
        val fatPct = fatKg / weightKg * 100
        val bone = ffm * 0.05
        val muscle = ffm - bone
        val water = 0.732 * ffm / weightKg * 100
        val bmr = 370 + 21.6 * ffm
        // Visceral fat rating (1–59 scale used by consumer scales), approximated from waist-free predictors.
        val visceral = (if (male) 0.1 * fatPct + 0.15 * age + 0.4 * (bmi - 22) - 4.0
        else 0.08 * fatPct + 0.12 * age + 0.3 * (bmi - 22) - 4.0).coerceIn(1.0, 59.0)
        // Metabolic age: the age whose average BMR (Mifflin-St Jeor at this weight/height) matches this BMR.
        val base = 10 * weightKg + 6.25 * h + if (male) 5 else -161
        val metaAge = ((base - bmr) / 5.0).toInt().coerceIn(12, 90)

        return BodyMetrics(
            weightKg = weightKg, bmi = bmi, fatPct = fatPct, fatKg = fatKg,
            musclePct = muscle / weightKg * 100, muscleKg = muscle, waterPct = water, boneKg = bone,
            bmrKcal = bmr, visceralFat = visceral, leanKg = ffm, metabolicAge = metaAge, source = source,
        )
    }
}

enum class Level { LOW, NORMAL, HIGH }

data class Range(val low: Double, val high: Double) {
    fun level(v: Double): Level = when {
        v < low -> Level.LOW
        v > high -> Level.HIGH
        else -> Level.NORMAL
    }
    /** Position of [v] on a bar that shows one range-width either side of the normal band, 0..1. */
    fun position(v: Double): Double {
        val span = high - low
        return ((v - (low - span)) / (3 * span)).coerceIn(0.0, 1.0)
    }
}

enum class Metric { WEIGHT, BMI, FAT, MUSCLE, WATER, BONE, VISCERAL, BMR, METABOLIC_AGE }

object Ranges {
    /** Body fat ranges from Gallagher et al. (2000), by sex and age. */
    fun fat(sex: Sex, age: Int): Range = if (sex == Sex.MALE) when {
        age < 40 -> Range(8.0, 20.0); age < 60 -> Range(11.0, 22.0); else -> Range(13.0, 25.0)
    } else when {
        age < 40 -> Range(21.0, 33.0); age < 60 -> Range(23.0, 34.0); else -> Range(24.0, 36.0)
    }

    fun forMetric(m: Metric, person: Person, day: LocalDate, weightKg: Double): Range? {
        val age = person.ageAt(day)
        val male = person.sex == Sex.MALE
        val h = person.heightCm / 100.0
        return when (m) {
            Metric.WEIGHT -> Range(18.5 * h * h, 25.0 * h * h)
            Metric.BMI -> Range(18.5, 25.0)
            Metric.FAT -> fat(person.sex, age)
            Metric.MUSCLE -> fat(person.sex, age).let { Range(100 - it.high - 5, 100 - it.low - 5) }
            Metric.WATER -> if (male) Range(50.0, 65.0) else Range(45.0, 60.0)
            Metric.BONE -> if (male) when {
                weightKg < 65 -> Range(2.4, 2.8); weightKg < 95 -> Range(2.8, 3.4); else -> Range(3.1, 3.9)
            } else when {
                weightKg < 50 -> Range(1.7, 2.1); weightKg < 75 -> Range(2.0, 2.6); else -> Range(2.3, 2.9)
            }
            Metric.VISCERAL -> Range(1.0, 9.0)
            Metric.METABOLIC_AGE -> Range(12.0, age.toDouble())
            Metric.BMR -> null
        }
    }

    /** Value of [m] as compared against its range (muscle is compared as % of body weight). */
    fun comparable(m: Metric, b: BodyMetrics): Double? = when (m) {
        Metric.WEIGHT -> b.weightKg
        Metric.BMI -> b.bmi
        Metric.FAT -> b.fatPct
        Metric.MUSCLE -> b.musclePct
        Metric.WATER -> b.waterPct
        Metric.BONE -> b.boneKg
        Metric.VISCERAL -> b.visceralFat
        Metric.BMR -> b.bmrKcal
        Metric.METABOLIC_AGE -> b.metabolicAge?.toDouble()
    }
}

/** One-number summary 0–100: how many metrics sit in their healthy band, weighted toward fat and BMI. */
object BodyScore {
    fun of(b: BodyMetrics, person: Person, day: LocalDate): Int {
        if (b.fatPct == null) {
            val r = Ranges.forMetric(Metric.BMI, person, day, b.weightKg)!!
            return score(b.bmi, r, 100.0).toInt()
        }
        val parts = listOf(
            Metric.BMI to 25.0, Metric.FAT to 35.0, Metric.MUSCLE to 15.0,
            Metric.WATER to 10.0, Metric.VISCERAL to 15.0,
        )
        return parts.sumOf { (m, w) ->
            val v = Ranges.comparable(m, b) ?: return@sumOf w
            score(v, Ranges.forMetric(m, person, day, b.weightKg)!!, w)
        }.toInt().coerceIn(0, 100)
    }

    private fun score(v: Double, r: Range, weight: Double): Double {
        if (v in r.low..r.high) return weight
        val span = r.high - r.low
        val dist = if (v < r.low) r.low - v else v - r.high
        return weight * max(0.0, 1 - dist / span)
    }
}
