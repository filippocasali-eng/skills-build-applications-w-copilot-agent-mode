package com.fitpilot.ai.features.nutrition

import android.content.Context
import androidx.room.withTransaction
import com.fitpilot.ai.BuildConfig
import com.fitpilot.ai.data.FitRepository
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.data.SettingsStore
import com.fitpilot.ai.data.db.*
import com.fitpilot.ai.data.toDomain
import com.fitpilot.ai.data.toEntity
import com.fitpilot.engine.analytics.Point
import com.fitpilot.engine.nutrition.AdaptiveTdee
import com.fitpilot.engine.nutrition.Food
import com.fitpilot.engine.nutrition.Macros
import com.fitpilot.engine.nutrition.NutritionEngine
import com.fitpilot.engine.nutrition.NutritionTargets
import com.fitpilot.engine.nutrition.NutritionEngine.ShoppingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

data class LoggedFood(val log: FoodLogEntity, val food: Food, val macros: Macros)
data class DayNutrition(val epochDay: Long, val items: List<LoggedFood>, val total: Macros, val waterMl: Int, val targets: NutritionTargets?)
data class RecipeView(val recipe: RecipeEntity, val items: List<Pair<Food, Double>>, val perServing: Macros)

sealed interface BarcodeResult {
    data class Found(val food: Food, val fromCache: Boolean) : BarcodeResult
    data object NotFound : BarcodeResult
    data object NeedsConsent : BarcodeResult
    data class Error(val message: String) : BarcodeResult
}

/**
 * Local-first nutrition diary. The only network call is the optional Open Food Facts barcode lookup, made only after
 * explicit consent and sending only the barcode (no personal data). Results are cached locally as foods.
 */
class NutritionRepository(private val context: Context, private val repo: FitRepository, private val settings: SettingsStore) {
    private val db get() = repo.db
    private val dao get() = repo.db.nutrition()

    suspend fun foods(): List<Food> = dao.foods().map { it.toDomain() }
    suspend fun food(id: String): Food? = dao.food(id)?.toDomain()

    fun search(foods: List<Food>, query: String): List<Food> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return foods
        return foods.filter { it.nameIt.lowercase().contains(q) || it.category.lowercase().contains(q) || it.barcode == q }
            .sortedBy { if (it.nameIt.lowercase().startsWith(q)) 0 else 1 }
    }

    suspend fun targets(pid: Long): NutritionTargets? {
        val b = repo.loadBundle(pid) ?: return null
        val latestWeight = db.tracking().measurements(pid).lastOrNull { it.type == MeasureType.WEIGHT.name }?.value
        val profile = latestWeight?.let { b.profile.copy(weightKg = it) } ?: b.profile
        val adaptive = adaptiveTdee(pid)
        return NutritionEngine.targets(profile, adaptive?.takeIf { it.confidence >= 0.5 }?.estimate?.toDouble())
    }

    suspend fun adaptiveTdee(pid: Long): AdaptiveTdee? {
        val b = repo.loadBundle(pid) ?: return null
        val weights = db.tracking().measurements(pid).filter { it.type == MeasureType.WEIGHT.name }.map { Point(it.epochDay, it.value) }
        val foods = dao.foods().associateBy { it.id }
        val intake = dao.logs(pid).groupBy { it.epochDay }.mapValues { (_, l) ->
            l.sumOf { log -> foods[log.foodId]?.let { NutritionEngine.portion(it.toDomain(), log.grams).kcal } ?: 0.0 }
        }
        val p = b.profile
        val formula = NutritionEngine.tdee(NutritionEngine.bmr(p.weightKg, p.heightCm, p.age, p.sex), p.activityLevel)
        return NutritionEngine.adaptiveTdee(weights, intake, formula)
    }

    suspend fun day(pid: Long, day: Long, logs: List<FoodLogEntity>, water: List<WaterLogEntity>): DayNutrition {
        val foods = dao.foods().associateBy { it.id }
        val items = logs.mapNotNull { l -> foods[l.foodId]?.toDomain()?.let { f -> LoggedFood(l, f, NutritionEngine.portion(f, l.grams)) } }
        return DayNutrition(day, items, items.fold(Macros.ZERO) { a, i -> a + i.macros }, water.sumOf { it.ml }, targets(pid))
    }

    suspend fun log(pid: Long, day: Long, meal: Meal, foodId: String, grams: Double): Long? {
        if (grams !in 1.0..3000.0) return null
        if (dao.food(foodId) == null) return null
        return dao.insertLog(FoodLogEntity(profileId = pid, epochDay = day, meal = meal.name, foodId = foodId, grams = grams, createdAt = repo.now()))
    }

    suspend fun logRecipe(pid: Long, day: Long, meal: Meal, recipeId: Long, servings: Double) {
        val r = dao.recipes(pid).firstOrNull { it.id == recipeId } ?: return
        val items = dao.recipeItems(recipeId)
        val factor = servings / r.servings.coerceAtLeast(1)
        db.withTransaction { items.forEach { log(pid, day, meal, it.foodId, (it.grams * factor).coerceIn(1.0, 3000.0)) } }
    }

    suspend fun deleteLog(id: Long) = dao.deleteLog(id)
    suspend fun addWater(pid: Long, day: Long, ml: Int) { if (ml in 50..3000) dao.insertWater(WaterLogEntity(profileId = pid, epochDay = day, ml = ml, createdAt = repo.now())) }
    suspend fun deleteWater(id: Long) = dao.deleteWater(id)

    /** Validated custom food (per 100 g). Returns null with a reason when values are not plausible. */
    suspend fun saveCustomFood(name: String, kcal: Double, protein: Double, carbs: Double, fat: Double, fiber: Double, portionG: Double, barcode: String? = null, source: String = "Personalizzato"): Pair<Food?, String?> {
        val n = name.trim().take(80)
        if (n.isEmpty()) return null to "Inserisci un nome."
        if (kcal !in 0.0..900.0 || protein !in 0.0..100.0 || carbs !in 0.0..100.0 || fat !in 0.0..100.0 || fiber !in 0.0..100.0) return null to "Valori per 100 g non plausibili."
        if (protein + carbs + fat + fiber > 101.0) return null to "La somma dei macronutrienti supera 100 g per 100 g."
        val energyCheck = protein * 4 + carbs * 4 + fat * 9
        if (kcal > 0 && energyCheck > 0 && (energyCheck / kcal !in 0.6..1.5)) return null to "Le calorie non sono coerenti con i macronutrienti (verifica l'etichetta)."
        val f = Food(id = "custom_" + (barcode ?: repo.now().toString()), nameIt = n, category = "PERSONALIZZATO", kcal = kcal, protein = protein, carbs = carbs, fat = fat,
            fiber = fiber, defaultPortionG = portionG.coerceIn(1.0, 1000.0), portionLabel = "porzione", source = source, priceTierEur = "MEDIO", barcode = barcode, custom = true)
        dao.upsertFood(f.toEntity())
        return f to null
    }

    suspend fun saveRecipe(pid: Long, name: String, servings: Int, items: List<Pair<String, Double>>, savedMeal: Boolean): Long? {
        val valid = items.filter { it.second in 1.0..5000.0 }
        if (name.isBlank() || valid.isEmpty()) return null
        return db.withTransaction {
            val id = dao.insertRecipe(RecipeEntity(profileId = pid, name = name.trim().take(60), servings = servings.coerceIn(1, 20), isSavedMeal = savedMeal))
            dao.insertRecipeItems(valid.map { RecipeItemEntity(recipeId = id, foodId = it.first, grams = it.second) })
            id
        }
    }

    suspend fun deleteRecipe(id: Long) = dao.deleteRecipe(id)

    suspend fun recipes(pid: Long): List<RecipeView> {
        val foods = dao.foods().associateBy { it.id }
        return dao.recipes(pid).map { r ->
            val items = dao.recipeItems(r.id).mapNotNull { i -> foods[i.foodId]?.toDomain()?.let { it to i.grams } }
            val total = items.fold(Macros.ZERO) { a, (f, g) -> a + NutritionEngine.portion(f, g) }
            val s = r.servings.coerceAtLeast(1).toDouble()
            RecipeView(r, items, Macros(total.kcal / s, total.protein / s, total.carbs / s, total.fat / s))
        }
    }

    suspend fun planRecipe(pid: Long, day: Long, meal: Meal, recipeId: Long, servings: Double) {
        dao.insertPlan(MealPlanEntity(profileId = pid, epochDay = day, meal = meal.name, recipeId = recipeId, servings = servings.coerceIn(0.25, 10.0)))
    }

    suspend fun deletePlan(id: Long) = dao.deletePlan(id)

    /** Aggregated shopping list from the meal plan between from and to (inclusive). Prices are indicative tiers, not live prices. */
    suspend fun shoppingList(pid: Long, from: Long, to: Long): List<ShoppingItem> {
        val recipes = recipes(pid).associateBy { it.recipe.id }
        val portions = dao.plan(pid).filter { it.epochDay in from..to }.flatMap { p ->
            val r = recipes[p.recipeId] ?: return@flatMap emptyList()
            val factor = p.servings / r.recipe.servings.coerceAtLeast(1)
            r.items.map { (f, g) -> f to g * factor }
        }
        return NutritionEngine.shoppingList(portions)
    }

    /** Barcode lookup: local cache first, then Open Food Facts (only with consent). */
    suspend fun lookupBarcode(code: String): BarcodeResult {
        val clean = code.filter { it.isDigit() }
        if (clean.length !in 8..14) return BarcodeResult.Error("Codice a barre non valido.")
        dao.byBarcode(clean)?.let { return BarcodeResult.Found(it.toDomain(), true) }
        if (!settings.current().offConsent) return BarcodeResult.NeedsConsent
        return withContext(Dispatchers.IO) {
            runCatching { fetchOff(clean) }.fold(
                onSuccess = { it?.let { f -> dao.upsertFood(f.toEntity()); BarcodeResult.Found(f, false) } ?: BarcodeResult.NotFound },
                onFailure = { BarcodeResult.Error("Ricerca online non riuscita. Puoi inserire l'alimento manualmente.") },
            )
        }
    }

    private fun fetchOff(code: String): Food? {
        val url = URL("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_it,brands,nutriments,serving_quantity")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 10_000
            setRequestProperty("User-Agent", "FitPilotAI/${BuildConfig.VERSION_NAME} (Android app)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode == 404) return null
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            return parseOff(code, body)
        } finally { conn.disconnect() }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses an Open Food Facts v2 product response. Returns null if essential nutrition values are missing. */
        fun parseOff(code: String, body: String): Food? {
            val root = json.parseToJsonElement(body).jsonObject
            if (root["status"]?.jsonPrimitive?.intOrNull != 1) return null
            val p = root["product"] as? JsonObject ?: return null
            val n = p["nutriments"] as? JsonObject ?: return null
            fun num(k: String) = n[k]?.jsonPrimitive?.let { it.doubleOrNull ?: it.contentOrNull?.replace(',', '.')?.toDoubleOrNull() }
            val kcal = num("energy-kcal_100g") ?: num("energy_100g")?.let { it / 4.184 } ?: return null
            val protein = num("proteins_100g") ?: return null
            val carbs = num("carbohydrates_100g") ?: return null
            val fat = num("fat_100g") ?: return null
            val name = listOf("product_name_it", "product_name").firstNotNullOfOrNull { k -> p[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } } ?: "Prodotto $code"
            val brand = p["brands"]?.jsonPrimitive?.contentOrNull?.split(',')?.firstOrNull()?.trim().orEmpty()
            val serving = p["serving_quantity"]?.jsonPrimitive?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }
            if (kcal !in 0.0..900.0 || protein !in 0.0..100.0 || carbs !in 0.0..100.0 || fat !in 0.0..100.0) return null
            return Food(id = "off_$code", nameIt = (if (brand.isNotEmpty()) "$name ($brand)" else name).take(80), category = "CONFEZIONATO",
                kcal = kcal, protein = protein, carbs = carbs, fat = fat, fiber = num("fiber_100g") ?: 0.0,
                defaultPortionG = serving?.takeIf { it in 1.0..1000.0 } ?: 100.0, portionLabel = "porzione",
                source = "Open Food Facts (ODbL) – © Open Food Facts contributors", priceTierEur = "MEDIO", barcode = code, custom = false)
        }
    }
}
