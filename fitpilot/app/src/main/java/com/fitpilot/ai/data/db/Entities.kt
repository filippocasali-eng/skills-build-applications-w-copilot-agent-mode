package com.fitpilot.ai.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
@kotlinx.serialization.Serializable
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val sex: String,
    val experience: String,
    val daysPerWeek: Int,
    val preferredDays: String,          // CSV of ISO days 1..7
    val sessionMinutes: Int,
    val priorityMuscles: String,        // CSV of Muscle names
    val activityLevel: String,
    val targetWeightKg: Double?,
    val prefersMachines: Boolean,
    val includeCardio: Boolean,
    val includeMobility: Boolean,
    val activeGymId: Long?,
    val onboardingDone: Boolean,
    val createdAt: Long,
)

@Entity(
    tableName = "goals",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["profileId", "goal"], unique = true)],
)
@kotlinx.serialization.Serializable
data class GoalEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val profileId: Long, val goal: String, val priority: Int)

@Entity(
    tableName = "limitations",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId")],
)
@kotlinx.serialization.Serializable
data class LimitationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val area: String,
    val side: String,
    val severity: String,
    val note: String,
    val active: Boolean,
)

@Entity(
    tableName = "exercise_prefs",
    primaryKeys = ["profileId", "exerciseId"],
    foreignKeys = [
        ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ExerciseEntity::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("exerciseId")],
)
@kotlinx.serialization.Serializable
data class ExercisePrefEntity(val profileId: Long, val exerciseId: String, val favorite: Boolean, val excluded: Boolean)

@Entity(
    tableName = "gyms",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId")],
)
@kotlinx.serialization.Serializable
data class GymEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val equipment: String,              // CSV of Equipment names
    val incrementsJson: String,
)

/** Exercise catalogue. Built-in rows come from the bundled assets; custom rows are user-created. */
@Entity(tableName = "exercises", indices = [Index("pattern"), Index("primaryMuscle"), Index("nameIt")])
@kotlinx.serialization.Serializable
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val nameIt: String,
    val nameEn: String,
    val pattern: String,
    val primaryMuscle: String,
    val json: String,
    val custom: Boolean,
)

@Entity(
    tableName = "programs",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId"), Index("active")],
)
@kotlinx.serialization.Serializable
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val split: String,
    val weeks: Int,
    val daysPerWeek: Int,
    val startEpochDay: Long,
    val active: Boolean,
    val isTemplate: Boolean,            // user routine/template not bound to the calendar
    val rationaleJson: String,
    val weekPlansJson: String,
    val weeklySetsJson: String,
    val createdAt: Long,
)

@Entity(
    tableName = "workout_templates",
    foreignKeys = [ForeignKey(entity = ProgramEntity::class, parentColumns = ["id"], childColumns = ["programId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["programId", "dayIndex"], unique = true)],
)
@kotlinx.serialization.Serializable
data class WorkoutTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val dayIndex: Int,
    val name: String,
    val focus: String,
    val exercisesJson: String,          // List<PlannedExercise>
)

@Entity(
    tableName = "scheduled_sessions",
    foreignKeys = [ForeignKey(entity = ProgramEntity::class, parentColumns = ["id"], childColumns = ["programId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["programId", "epochDay"]), Index("epochDay")],
)
@kotlinx.serialization.Serializable
data class ScheduledSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val epochDay: Long,
    val templateIndex: Int,
    val week: Int,
    val status: String,
    val adaptedMinutes: Int?,
)

@Entity(
    tableName = "workout_sessions",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId"), Index("status"), Index("startedAt"), Index("scheduledId")],
)
@kotlinx.serialization.Serializable
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val programId: Long?,
    val scheduledId: Long?,
    val templateName: String,
    val gymId: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val status: String,                 // ACTIVE, COMPLETED, DISCARDED
    val planJson: String,               // current List<PlannedExercise> (reorder/add/swap/remove)
    val currentIndex: Int,
    val restEndsAt: Long?,              // persistent timestamp: survives process death and screen off
    val restTotalSec: Int,
    val pausedAt: Long?,
    val pausedAccumMs: Long,
    val sessionRpe: Int?,
    val notes: String,
    val isDeload: Boolean,
)

@Entity(
    tableName = "set_logs",
    foreignKeys = [ForeignKey(entity = WorkoutSessionEntity::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("exerciseId"), Index(value = ["sessionId", "exerciseId", "setIndex", "isWarmup", "side"], unique = true)],
)
@kotlinx.serialization.Serializable
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double?,
    val reps: Int?,
    val durationSec: Int?,
    val distanceM: Double?,
    val rir: Int?,
    val rpe: Double?,
    val isWarmup: Boolean,
    val isDropSet: Boolean,
    val pain: Boolean,
    val side: String,                   // "" bilateral, "L" or "R" for unilateral logging
    val note: String,
    val completedAt: Long,
)

@Entity(
    tableName = "checkins",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["profileId", "epochDay"], unique = true)],
)
@kotlinx.serialization.Serializable
data class CheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val epochDay: Long,
    val energy: Int?,
    val sleepQuality: Int?,
    val sleepHours: Double?,
    val stress: Int?,
    val motivation: Int?,
    val soreness: Int?,
    val availableMinutes: Int?,
    val painJson: String,               // List<PainReport>
    val systemicJson: String,           // SystemicSymptoms
    val createdAt: Long,
)

@Entity(
    tableName = "recommendations",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId"), Index("exerciseId")],
)
@kotlinx.serialization.Serializable
data class RecommendationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val sessionId: Long?,
    val exerciseId: String,
    val action: String,
    val weightKg: Double?,
    val targetReps: Int,
    val reason: String,
    val createdAt: Long,
)

@Entity(
    tableName = "personal_records",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId"), Index(value = ["profileId", "exerciseId", "type", "sessionId"], unique = true)],
)
@kotlinx.serialization.Serializable
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val exerciseId: String,
    val type: String,
    val value: Double,
    val epochDay: Long,
    val sessionId: Long,
    val gymId: Long,
    val detail: String,
)

@Entity(
    tableName = "measurements",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["profileId", "type", "epochDay"]), Index(value = ["externalId"], unique = true)],
)
@kotlinx.serialization.Serializable
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val epochDay: Long,
    val type: String,                   // WEIGHT, WAIST, CHEST, HIPS, ARM, THIGH, NECK, BODY_FAT
    val value: Double,
    val source: String,                 // MANUAL or HC:<package>
    val externalId: String?,            // Health Connect record id (dedupe)
    val createdAt: Long,
)

@Entity(
    tableName = "photos",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["profileId", "epochDay"])],
)
@kotlinx.serialization.Serializable
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val epochDay: Long,
    val fileName: String,               // inside app-private files/photos
    val pose: String,
    val note: String,
)

@Entity(tableName = "foods", indices = [Index("nameIt"), Index(value = ["barcode"], unique = true)])
@kotlinx.serialization.Serializable
data class FoodEntity(
    @PrimaryKey val id: String,
    val nameIt: String,
    val category: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val defaultPortionG: Double,
    val portionLabel: String,
    val source: String,
    val priceTier: String,
    val barcode: String?,
    val custom: Boolean,
)

@Entity(
    tableName = "food_logs",
    foreignKeys = [
        ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FoodEntity::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["profileId", "epochDay"]), Index("foodId")],
)
@kotlinx.serialization.Serializable
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val epochDay: Long,
    val meal: String,
    val foodId: String,
    val grams: Double,
    val createdAt: Long,
)

@Entity(
    tableName = "recipes",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId")],
)
@kotlinx.serialization.Serializable
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val servings: Int,
    val isSavedMeal: Boolean,
)

@Entity(
    tableName = "recipe_items",
    foreignKeys = [
        ForeignKey(entity = RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FoodEntity::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("recipeId"), Index("foodId")],
)
@kotlinx.serialization.Serializable
data class RecipeItemEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val recipeId: Long, val foodId: String, val grams: Double)

@Entity(
    tableName = "meal_plan",
    foreignKeys = [
        ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["profileId", "epochDay"]), Index("recipeId")],
)
@kotlinx.serialization.Serializable
data class MealPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val epochDay: Long,
    val meal: String,
    val recipeId: Long,
    val servings: Double,
)

@Entity(
    tableName = "water_logs",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["profileId", "epochDay"])],
)
@kotlinx.serialization.Serializable
data class WaterLogEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val profileId: Long, val epochDay: Long, val ml: Int, val createdAt: Long)

@Entity(
    tableName = "coach_messages",
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId")],
)
@kotlinx.serialization.Serializable
data class CoachMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val fromUser: Boolean,
    val text: String,
    val actionsJson: String,
    val source: String,                 // LOCAL or provider name
    val createdAt: Long,
)

@Entity(
    tableName = "daily_health",
    primaryKeys = ["profileId", "epochDay"],
    foreignKeys = [ForeignKey(entity = ProfileEntity::class, parentColumns = ["id"], childColumns = ["profileId"], onDelete = ForeignKey.CASCADE)],
)
@kotlinx.serialization.Serializable
data class DailyHealthEntity(
    val profileId: Long,
    val epochDay: Long,
    val steps: Long?,
    val sleepMinutes: Int?,
    val avgHeartRate: Int?,
    val distanceM: Double?,
    val exerciseMinutes: Int?,
    val sources: String,
    val updatedAt: Long,
)
