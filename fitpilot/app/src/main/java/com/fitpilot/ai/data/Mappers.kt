package com.fitpilot.ai.data

import com.fitpilot.ai.data.db.*
import com.fitpilot.engine.library.ExerciseParser
import com.fitpilot.engine.model.*
import com.fitpilot.engine.nutrition.Food
import com.fitpilot.engine.safety.PainReport
import com.fitpilot.engine.safety.SystemicSymptoms
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

inline fun <reified T : Enum<T>> String.toEnumOr(default: T): T = runCatching { enumValueOf<T>(this) }.getOrDefault(default)

fun csvOf(items: Iterable<Any>): String = items.joinToString(",") { it.toString() }
inline fun <reified T : Enum<T>> enumSetOf(csv: String): Set<T> =
    csv.split(',').filter { it.isNotBlank() }.mapNotNull { s -> runCatching { enumValueOf<T>(s.trim()) }.getOrNull() }.toSet()

object Codec {
    val planned = ListSerializer(PlannedExercise.serializer())
    val weekPlans = ListSerializer(WeekPlan.serializer())
    val strings = ListSerializer(String.serializer())
    val pains = ListSerializer(PainReport.serializer())
    val weeklySets = MapSerializer(String.serializer(), Double.serializer())

    fun plannedList(json: String): List<PlannedExercise> = runCatching { AppJson.decodeFromString(planned, json) }.getOrDefault(emptyList())
    fun plannedJson(list: List<PlannedExercise>): String = AppJson.encodeToString(planned, list)
}

fun ExerciseEntity.toDomain(): Exercise? = runCatching { ExerciseParser.toDomain(AppJson.decodeFromString(com.fitpilot.engine.library.ExerciseJson.serializer(), json)) }
    .getOrNull()?.copy(custom = custom)

fun Exercise.toEntity(): ExerciseEntity = ExerciseEntity(
    id = id, nameIt = nameIt, nameEn = nameEn, pattern = pattern.name, primaryMuscle = primaryMuscles.first().name,
    json = AppJson.encodeToString(com.fitpilot.engine.library.ExerciseJson.serializer(), ExerciseParser.toJson(this)), custom = custom,
)

fun FoodEntity.toDomain() = Food(id, nameIt, category, kcal, protein, carbs, fat, fiber, defaultPortionG, portionLabel, source, priceTier, barcode, custom)
fun Food.toEntity() = FoodEntity(id, nameIt, category, kcal, protein, carbs, fat, fiber, defaultPortionG, portionLabel, source, priceTierEur, barcode, custom)

fun GymEntity.toDomain(): Gym = Gym(
    id = id, name = name, equipment = enumSetOf<Equipment>(equipment),
    increments = runCatching { AppJson.decodeFromString(LoadIncrements.serializer(), incrementsJson) }.getOrDefault(LoadIncrements()),
)

fun buildProfile(
    p: ProfileEntity, goals: List<GoalEntity>, limits: List<LimitationEntity>, prefs: List<ExercisePrefEntity>,
): UserProfile = UserProfile(
    name = p.name, age = p.age, heightCm = p.heightCm, weightKg = p.weightKg,
    sex = p.sex.toEnumOr(Sex.MALE), experience = p.experience.toEnumOr(Experience.BEGINNER),
    goals = goals.map { GoalPriority(it.goal.toEnumOr(Goal.GENERAL_FITNESS), it.priority) }.ifEmpty { listOf(GoalPriority(Goal.GENERAL_FITNESS)) },
    daysPerWeek = p.daysPerWeek, preferredDays = p.preferredDays.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet(),
    sessionMinutes = p.sessionMinutes, priorityMuscles = enumSetOf<Muscle>(p.priorityMuscles),
    favoriteExercises = prefs.filter { it.favorite }.map { it.exerciseId }.toSet(),
    excludedExercises = prefs.filter { it.excluded }.map { it.exerciseId }.toSet(),
    limitations = limits.map {
        Limitation(it.area.toEnumOr(BodyArea.SHOULDER), it.side.toEnumOr(Side.BOTH), it.severity.toEnumOr(LimitationSeverity.MILD), it.note, it.active)
    },
    activityLevel = p.activityLevel.toEnumOr(ActivityLevel.LIGHT), targetWeightKg = p.targetWeightKg,
    prefersMachines = p.prefersMachines, includeCardio = p.includeCardio, includeMobility = p.includeMobility,
)

fun CheckInEntity.pains(): List<PainReport> = runCatching { AppJson.decodeFromString(Codec.pains, painJson) }.getOrDefault(emptyList())
fun CheckInEntity.systemic(): SystemicSymptoms = runCatching { AppJson.decodeFromString(SystemicSymptoms.serializer(), systemicJson) }.getOrDefault(SystemicSymptoms())

fun SetLogEntity.toRecord() = SetRecord(exerciseId, weightKg, reps, durationSec, distanceM, rir, rpe, isWarmup, true, pain, isDropSet)

enum class MeasureType(val labelIt: String, val unit: String) {
    WEIGHT("Peso", "kg"), WAIST("Girovita", "cm"), CHEST("Torace", "cm"), HIPS("Fianchi", "cm"), ARM("Braccio", "cm"),
    THIGH("Coscia", "cm"), NECK("Collo", "cm"), BODY_FAT("Massa grassa", "%")
}

enum class Meal(val labelIt: String) { COLAZIONE("Colazione"), PRANZO("Pranzo"), CENA("Cena"), SPUNTINO("Spuntino") }
