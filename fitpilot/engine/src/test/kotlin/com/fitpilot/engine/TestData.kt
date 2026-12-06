package com.fitpilot.engine

import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.library.ExerciseParser
import com.fitpilot.engine.model.*
import java.io.File

/** Synthetic test fixtures. No real personal data is used in automated tests. */
object TestData {
    val library: ExerciseLibrary by lazy {
        val dir = listOf(File("../app/src/main/assets/exercises"), File("app/src/main/assets/exercises")).first { it.exists() }
        ExerciseLibrary(dir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }.flatMap { ExerciseParser.parseArray(it.readText()) })
    }

    fun ex(
        id: String = "test_press", loadType: LoadType = LoadType.BARBELL, logging: LoggingMode = LoggingMode.WEIGHT_REPS,
        pattern: MovementPattern = MovementPattern.HORIZONTAL_PUSH, primary: Set<Muscle> = setOf(Muscle.CHEST),
        stress: Map<BodyArea, Int> = mapOf(BodyArea.SHOULDER to 1), equipment: Set<Equipment> = setOf(Equipment.BARBELL, Equipment.BENCH),
        type: ExerciseType = ExerciseType.COMPOUND, difficulty: Difficulty = Difficulty.INTERMEDIATE,
    ) = Exercise(id = id, nameIt = "Esercizio $id", nameEn = "Exercise $id", primaryMuscles = primary, pattern = pattern, equipment = equipment,
        type = type, logging = logging, loadType = loadType, jointStress = stress, difficulty = difficulty)

    fun sets(exId: String, weight: Double?, vararg reps: Int, rir: Int? = null, pain: Boolean = false) =
        reps.map { SetRecord(exId, weight, it, rir = rir, pain = pain) }

    fun perf(exId: String, day: Long, sets: List<SetRecord>, planned: Int = 3, repMin: Int = 8, repMax: Int = 12, rir: Int = 2, gym: Long = 0) =
        ExercisePerformance(exId, day, gym, sets, planned, repMin, repMax, rir)

    fun profile(
        days: Int = 4, goal: Goal = Goal.RECOMPOSITION, exp: Experience = Experience.INTERMEDIATE, minutes: Int = 60,
        limitations: List<Limitation> = emptyList(),
    ) = UserProfile(name = "Utente Test", age = 30, heightCm = 180.0, weightKg = 80.0, sex = Sex.MALE, experience = exp,
        goals = listOf(GoalPriority(goal, 1), GoalPriority(Goal.STRENGTH, 2)), daysPerWeek = days,
        preferredDays = Scheduler_days(days), sessionMinutes = minutes, limitations = limitations)

    private fun Scheduler_days(d: Int) = com.fitpilot.engine.schedule.Scheduler.defaultDays(d)
}
