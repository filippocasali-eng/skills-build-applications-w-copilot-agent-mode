package com.fitpilot.engine.nutrition

import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.Point
import com.fitpilot.engine.model.ActivityLevel
import com.fitpilot.engine.model.Goal
import com.fitpilot.engine.model.Sex
import com.fitpilot.engine.model.UserProfile
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
data class Food(
    val id: String,
    val nameIt: String,
    val category: String = "ALTRO",
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val defaultPortionG: Double = 100.0,
    val portionLabel: String = "porzione",
    val source: String = "",
    val priceTierEur: String = "MEDIO",
    val barcode: String? = null,
    val custom: Boolean = false,
)

data class Macros(val kcal: Double, val protein: Double, val carbs: Double, val fat: Double) {
    operator fun plus(o: Macros) = Macros(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)
    companion object { val ZERO = Macros(0.0, 0.0, 0.0, 0.0) }
}

data class NutritionTargets(
    val bmr: Int,
    val tdee: Int,
    val kcal: Int,
    val proteinG: Int,
    val fatG: Int,
    val carbsG: Int,
    val waterMl: Int,
    val explanation: List<String>,
    val warnings: List<String>,
)

data class AdaptiveTdee(val estimate: Int, val formulaTdee: Int, val confidence: Double, val explanation: String)

/** Estimates only. See docs/ALGORITHMS.md §Nutrizione and docs/TRAINING_SCIENCE.md. */
object NutritionEngine {
    const val KCAL_PER_KG = 7700.0

    fun portion(food: Food, grams: Double): Macros {
        val f = grams / 100.0
        return Macros(food.kcal * f, food.protein * f, food.carbs * f, food.fat * f)
    }

    /** Mifflin-St Jeor (1990). */
    fun bmr(weightKg: Double, heightCm: Double, age: Int, sex: Sex): Double =
        10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == Sex.MALE) 5 else -161

    fun tdee(bmr: Double, activity: ActivityLevel) = bmr * activity.factor

    /** BMI with its interpretation limits. */
    fun bmi(weightKg: Double, heightCm: Double): Double = weightKg / ((heightCm / 100) * (heightCm / 100))

    fun bmiCategory(bmi: Double): String = when {
        bmi < 18.5 -> "Sottopeso"
        bmi < 25 -> "Normopeso"
        bmi < 30 -> "Sovrappeso"
        else -> "Obesità"
    } + " (indice indicativo: non distingue massa magra e grassa)"

    fun targets(p: UserProfile, tdeeOverride: Double? = null): NutritionTargets {
        val bmr = bmr(p.weightKg, p.heightCm, p.age, p.sex)
        val tdee = tdeeOverride ?: tdee(bmr, p.activityLevel)
        val explanation = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        explanation += "Metabolismo basale stimato (Mifflin-St Jeor): ${bmr.roundToInt()} kcal."
        explanation += if (tdeeOverride != null) "Dispendio totale stimato dai tuoi dati reali: ${tdee.roundToInt()} kcal."
        else "Dispendio totale stimato (attività: ${p.activityLevel.labelIt.lowercase()}): ${tdee.roundToInt()} kcal."
        // Maximum sustainable deficit: 0.75% body weight per week.
        val maxDeficit = p.weightKg * 0.0075 * KCAL_PER_KG / 7
        val goal = p.primaryGoal
        var kcal = when (goal) {
            Goal.FAT_LOSS, Goal.DEFINITION -> { val d = minOf(tdee * 0.2, maxDeficit); explanation += "Deficit moderato di ${d.roundToInt()} kcal (max ~0,75% del peso a settimana)."; tdee - d }
            Goal.RECOMPOSITION -> { explanation += "Ricomposizione: leggero deficit (circa -10%) con proteine elevate."; tdee * 0.9 }
            Goal.HYPERTROPHY -> { explanation += "Lieve surplus (+7%) per favorire l'aumento di massa limitando il grasso."; tdee * 1.07 }
            Goal.STRENGTH, Goal.ATHLETIC -> tdee * 1.03
            else -> tdee
        }
        val floor = maxOf(bmr, if (p.sex == Sex.MALE) 1500.0 else 1200.0)
        if (kcal < floor) { kcal = floor; warnings += "Il target è stato alzato a un minimo prudente: evita restrizioni estreme." }
        val refWeight = referenceWeight(p)
        val proteinPerKg = when (goal) {
            Goal.FAT_LOSS, Goal.DEFINITION, Goal.RECOMPOSITION -> 2.0
            Goal.HYPERTROPHY, Goal.STRENGTH -> 1.8
            else -> 1.6
        }
        val protein = proteinPerKg * refWeight
        val fat = maxOf(0.8 * refWeight, kcal * 0.25 / 9)
        val carbs = ((kcal - protein * 4 - fat * 9) / 4).coerceAtLeast(0.0)
        explanation += "Proteine ${proteinPerKg} g/kg (${protein.roundToInt()} g), grassi almeno 0,8 g/kg, carboidrati per differenza."
        if (refWeight < p.weightKg) explanation += "Per il calcolo delle proteine uso un peso di riferimento di ${refWeight.roundToInt()} kg."
        p.targetWeightKg?.let { t ->
            if (abs(t - p.weightKg) > 0.5) explanation += "Obiettivo di peso: ${t} kg. Velocità consigliata: non oltre 0,5-1% del peso a settimana."
        }
        return NutritionTargets(bmr.roundToInt(), tdee.roundToInt(), kcal.roundToInt(), protein.roundToInt(), fat.roundToInt(),
            carbs.roundToInt(), (35 * p.weightKg).roundToInt(), explanation, warnings)
    }

    /** For high BMI, protein targets refer to the weight at BMI 27 to avoid inflated values. */
    fun referenceWeight(p: UserProfile): Double {
        val h = p.heightCm / 100
        val atBmi27 = 27 * h * h
        return if (bmi(p.weightKg, p.heightCm) > 30) atBmi27 else p.weightKg
    }

    /**
     * Adaptive TDEE from real data: average intake minus energy equivalent of the weight trend.
     * Requires >= 14 days span of weight entries and >= 10 logged intake days in the window.
     * Blended with the formula by data completeness, and limited to ±25% of the formula.
     */
    fun adaptiveTdee(weights: List<Point>, dailyIntake: Map<Long, Double>, formulaTdee: Double, windowDays: Int = 28): AdaptiveTdee? {
        if (weights.isEmpty()) return null
        val end = weights.maxOf { it.epochDay }
        val start = end - windowDays + 1
        val w = weights.filter { it.epochDay >= start }
        val intakeDays = dailyIntake.filterKeys { it in start..end }.filterValues { it > 0 }
        if (w.size < 4 || (w.maxOf { it.epochDay } - w.minOf { it.epochDay }) < 14 || intakeDays.size < 10) return null
        val slope = AnalyticsEngine.weeklySlope(w) ?: return null // kg/week
        val avgIntake = intakeDays.values.average()
        val raw = avgIntake - slope * KCAL_PER_KG / 7
        val bounded = raw.coerceIn(formulaTdee * 0.75, formulaTdee * 1.25)
        val confidence = (intakeDays.size / windowDays.toDouble()).coerceAtMost(1.0)
        val blended = bounded * confidence + formulaTdee * (1 - confidence)
        return AdaptiveTdee(blended.roundToInt(), formulaTdee.roundToInt(), confidence,
            "Stima adattiva da ${intakeDays.size} giorni di diario e andamento del peso (${String.format(java.util.Locale.ITALY, "%+.2f", slope)} kg/settimana). " +
                "È una stima: dipende dalla precisione delle registrazioni.")
    }

    data class ShoppingItem(val food: Food, val grams: Double, val estimatedCostEur: Double?)

    /** Indicative €/kg by price tier (very rough; shown as an estimate only). */
    fun tierPricePerKg(tier: String): Double? = when (tier) { "BASSO" -> 2.5; "MEDIO" -> 7.0; "ALTO" -> 15.0; else -> null }

    fun shoppingList(plannedPortions: List<Pair<Food, Double>>): List<ShoppingItem> =
        plannedPortions.groupBy { it.first.id }.map { (_, list) ->
            val food = list.first().first
            val grams = list.sumOf { it.second }
            ShoppingItem(food, grams, tierPricePerKg(food.priceTierEur)?.let { (it * grams / 1000 * 100).roundToInt() / 100.0 })
        }.sortedBy { it.food.category + it.food.nameIt }
}
