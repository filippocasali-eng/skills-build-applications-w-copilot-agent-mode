package com.fitpilot.engine.model

import kotlinx.serialization.Serializable

/** An exercise of the library (built-in or custom). Immutable domain object. */
@Serializable
data class Exercise(
    val id: String,
    val nameIt: String,
    val nameEn: String,
    val synonyms: List<String> = emptyList(),
    val description: String = "",
    val primaryMuscles: Set<Muscle>,
    val secondaryMuscles: Set<Muscle> = emptySet(),
    val pattern: MovementPattern,
    val equipment: Set<Equipment>,
    val difficulty: Difficulty = Difficulty.BEGINNER,
    val type: ExerciseType,
    val logging: LoggingMode = LoggingMode.WEIGHT_REPS,
    val loadType: LoadType = LoadType.NONE,
    val unilateral: Boolean = false,
    val homeFriendly: Boolean = false,
    val instructions: List<String> = emptyList(),
    val commonMistakes: List<String> = emptyList(),
    val safety: String = "",
    val jointStress: Map<BodyArea, Int> = emptyMap(),
    val defaultRepMin: Int = 8,
    val defaultRepMax: Int = 12,
    val source: String = "",
    val custom: Boolean = false,
) {
    val isTimed: Boolean get() = logging == LoggingMode.DURATION || logging == LoggingMode.DISTANCE_DURATION
    val isResistance: Boolean get() = type == ExerciseType.COMPOUND || type == ExerciseType.ISOLATION || type == ExerciseType.CORE
    fun stressOn(area: BodyArea): Int = jointStress[area] ?: 0
    fun allMuscles(): Set<Muscle> = primaryMuscles + secondaryMuscles

    /** True when every required implement is available. NONE and MAT never block an exercise. */
    fun isAvailableWith(available: Set<Equipment>): Boolean =
        equipment.all { it == Equipment.NONE || it == Equipment.MAT || it in available }
}

@Serializable
data class GoalPriority(val goal: Goal, val priority: Int = 1) // 1 = primary, 2 = secondary, 3 = tertiary

@Serializable
enum class LimitationSeverity(val labelIt: String) { MILD("Lieve"), MODERATE("Moderata"), SEVERE("Importante") }

@Serializable
data class Limitation(
    val area: BodyArea,
    val side: Side = Side.BOTH,
    val severity: LimitationSeverity = LimitationSeverity.MILD,
    val note: String = "",
    val active: Boolean = true,
)

@Serializable
data class UserProfile(
    val name: String = "",
    val age: Int = 30,
    val heightCm: Double = 175.0,
    val weightKg: Double = 75.0,
    val sex: Sex = Sex.MALE,
    val experience: Experience = Experience.BEGINNER,
    val goals: List<GoalPriority> = listOf(GoalPriority(Goal.GENERAL_FITNESS)),
    val daysPerWeek: Int = 3,
    val preferredDays: Set<Int> = setOf(1, 3, 5), // ISO day-of-week 1=Monday..7=Sunday
    val sessionMinutes: Int = 60,
    val priorityMuscles: Set<Muscle> = emptySet(),
    val favoriteExercises: Set<String> = emptySet(),
    val excludedExercises: Set<String> = emptySet(),
    val limitations: List<Limitation> = emptyList(),
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val targetWeightKg: Double? = null,
    val prefersMachines: Boolean = false,
    val includeCardio: Boolean = false,
    val includeMobility: Boolean = true,
) {
    val primaryGoal: Goal get() = goals.minByOrNull { it.priority }?.goal ?: Goal.GENERAL_FITNESS
    val activeLimitations: List<Limitation> get() = limitations.filter { it.active }
}

/**
 * Smallest load jumps available at a gym. Barbell/smith increments are expressed as TOTAL load
 * change (2.5 = two 1.25 kg plates). Dumbbell/kettlebell progressions use the explicit lists.
 */
@Serializable
data class LoadIncrements(
    val barbellKg: Double = 2.5,
    val barbellBarKg: Double = 20.0,
    val plates: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25),
    val dumbbells: List<Double> = defaultDumbbells(),
    val kettlebells: List<Double> = listOf(4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0, 20.0, 24.0, 28.0, 32.0),
    val machineKg: Double = 5.0,
    val cableKg: Double = 2.5,
    val smithKg: Double = 2.5,
    val plateLoadedKg: Double = 5.0,
    val assistedKg: Double = 5.0,
) {
    companion object {
        fun defaultDumbbells(): List<Double> =
            (1..10).map { it.toDouble() } + (12..50 step 2).map { it.toDouble() }
    }
}

@Serializable
data class Gym(
    val id: Long = 0,
    val name: String,
    val equipment: Set<Equipment>,
    val increments: LoadIncrements = LoadIncrements(),
)

/** One exercise prescription inside a workout template. */
@Serializable
data class PlannedExercise(
    val exerciseId: String,
    val order: Int,
    val role: SlotRole,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val targetRir: Int,
    val restSeconds: Int,
    val warmupSets: Int = 0,
    val supersetGroup: Int? = null,
    val rationale: String = "",
    val alternatives: List<String> = emptyList(),
    /** Stable slot identifier ("Upper A#hpush"): used to keep the same exercise when the program is regenerated. */
    val slotKey: String = "",
)

@Serializable
data class WorkoutTemplate(
    val index: Int,
    val name: String,
    val focus: String,
    val exercises: List<PlannedExercise>,
) {
    fun estimatedMinutes(): Int = DurationEstimator.minutes(exercises)
}

@Serializable
enum class WeekPhase(val labelIt: String) { ACCUMULATION("Accumulo"), INTENSIFICATION("Intensificazione"), DELOAD("Scarico") }

@Serializable
data class WeekPlan(val week: Int, val phase: WeekPhase, val rirOffset: Int, val setMultiplier: Double, val loadMultiplier: Double)

@Serializable
data class Program(
    val name: String,
    val split: SplitType,
    val weeks: Int,
    val daysPerWeek: Int,
    val templates: List<WorkoutTemplate>,
    val weekPlans: List<WeekPlan>,
    val rationale: List<String>,
    val weeklySetsPerMuscle: Map<Muscle, Double>,
)

/** A logged set. Warm-up sets never count as working volume. */
@Serializable
data class SetRecord(
    val exerciseId: String,
    val weightKg: Double?,
    val reps: Int?,
    val durationSec: Int? = null,
    val distanceM: Double? = null,
    val rir: Int? = null,
    val rpe: Double? = null,
    val isWarmup: Boolean = false,
    val completed: Boolean = true,
    val pain: Boolean = false,
    val dropSet: Boolean = false,
)

/** One exposure of an exercise in a completed session. */
@Serializable
data class ExercisePerformance(
    val exerciseId: String,
    val dateEpochDay: Long,
    val gymId: Long = 0,
    val sets: List<SetRecord>,
    val plannedSets: Int,
    val repMin: Int,
    val repMax: Int,
    val targetRir: Int,
) {
    val workingSets: List<SetRecord> get() = sets.filter { !it.isWarmup && it.completed }
}

@Serializable
data class SessionSummary(
    val id: Long,
    val dateEpochDay: Long,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val templateName: String,
    val sets: List<SetRecord>,
    val perceivedExertion: Int? = null, // session RPE 1-10
    val gymId: Long = 0,
) {
    val durationMinutes: Int get() = ((endEpochMs - startEpochMs) / 60000L).toInt().coerceAtLeast(0)
}

object DurationEstimator {
    /** Average seconds under tension per working set (incl. setup between sets). */
    const val WORK_SECONDS_PER_SET = 45
    const val TRANSITION_SECONDS = 90
    const val WARMUP_SET_SECONDS = 75

    fun seconds(p: PlannedExercise): Int =
        p.sets * WORK_SECONDS_PER_SET + (p.sets - 1).coerceAtLeast(0) * p.restSeconds +
            p.warmupSets * WARMUP_SET_SECONDS + TRANSITION_SECONDS

    fun minutes(list: List<PlannedExercise>): Int {
        // Supersets share rest: count the rest only once per pair.
        var total = 0
        val grouped = list.groupBy { it.supersetGroup }
        grouped.forEach { (group, items) ->
            if (group == null) items.forEach { total += seconds(it) }
            else {
                val maxRest = items.maxOf { it.restSeconds }
                val sets = items.maxOf { it.sets }
                total += items.sumOf { it.sets * WORK_SECONDS_PER_SET + it.warmupSets * WARMUP_SET_SECONDS + TRANSITION_SECONDS } +
                    (sets - 1).coerceAtLeast(0) * maxRest
            }
        }
        return (total + 59) / 60
    }
}
