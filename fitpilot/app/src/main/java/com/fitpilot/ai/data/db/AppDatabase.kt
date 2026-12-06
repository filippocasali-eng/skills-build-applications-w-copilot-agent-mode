package com.fitpilot.ai.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        ProfileEntity::class, GoalEntity::class, LimitationEntity::class, ExercisePrefEntity::class, GymEntity::class,
        ExerciseEntity::class, ProgramEntity::class, WorkoutTemplateEntity::class, ScheduledSessionEntity::class,
        WorkoutSessionEntity::class, SetLogEntity::class, CheckInEntity::class, RecommendationEntity::class,
        PersonalRecordEntity::class, MeasurementEntity::class, PhotoEntity::class, FoodEntity::class, FoodLogEntity::class,
        RecipeEntity::class, RecipeItemEntity::class, MealPlanEntity::class, WaterLogEntity::class, CoachMessageEntity::class,
        DailyHealthEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profiles(): ProfileDao
    abstract fun exercises(): ExerciseDao
    abstract fun programs(): ProgramDao
    abstract fun workouts(): WorkoutDao
    abstract fun tracking(): TrackingDao
    abstract fun nutrition(): NutritionDao
    abstract fun coach(): CoachDao
    abstract fun backup(): BackupDao

    companion object {
        const val VERSION = 1
        const val NAME = "fitpilot.db"

        /** Explicit migrations only: destructive migration is never enabled, so updates cannot silently wipe data. */
        val MIGRATIONS: Array<Migration> = arrayOf()

        fun build(context: Context, inMemory: Boolean = false): AppDatabase {
            val builder = if (inMemory) Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            else Room.databaseBuilder(context, AppDatabase::class.java, NAME)
            return builder.addMigrations(*MIGRATIONS).build()
        }
    }
}
