package com.fitpilot.ai.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Bulk access used only by backup/restore and full data deletion. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM profiles") suspend fun allProfiles(): List<ProfileEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProfiles(l: List<ProfileEntity>)
    @Query("SELECT * FROM goals") suspend fun allGoals(): List<GoalEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGoals(l: List<GoalEntity>)
    @Query("SELECT * FROM limitations") suspend fun allLimitations(): List<LimitationEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putLimitations(l: List<LimitationEntity>)
    @Query("SELECT * FROM exercise_prefs") suspend fun allExercisePrefs(): List<ExercisePrefEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putExercisePrefs(l: List<ExercisePrefEntity>)
    @Query("SELECT * FROM gyms") suspend fun allGyms(): List<GymEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGyms(l: List<GymEntity>)
    @Query("SELECT * FROM exercises") suspend fun allExercises(): List<ExerciseEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putExercises(l: List<ExerciseEntity>)
    @Query("SELECT * FROM programs") suspend fun allPrograms(): List<ProgramEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPrograms(l: List<ProgramEntity>)
    @Query("SELECT * FROM workout_templates") suspend fun allWorkoutTemplates(): List<WorkoutTemplateEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWorkoutTemplates(l: List<WorkoutTemplateEntity>)
    @Query("SELECT * FROM scheduled_sessions") suspend fun allScheduledSessions(): List<ScheduledSessionEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putScheduledSessions(l: List<ScheduledSessionEntity>)
    @Query("SELECT * FROM workout_sessions") suspend fun allWorkoutSessions(): List<WorkoutSessionEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWorkoutSessions(l: List<WorkoutSessionEntity>)
    @Query("SELECT * FROM set_logs") suspend fun allSetLogs(): List<SetLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSetLogs(l: List<SetLogEntity>)
    @Query("SELECT * FROM checkins") suspend fun allCheckins(): List<CheckInEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCheckins(l: List<CheckInEntity>)
    @Query("SELECT * FROM recommendations") suspend fun allRecommendations(): List<RecommendationEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRecommendations(l: List<RecommendationEntity>)
    @Query("SELECT * FROM personal_records") suspend fun allPersonalRecords(): List<PersonalRecordEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPersonalRecords(l: List<PersonalRecordEntity>)
    @Query("SELECT * FROM measurements") suspend fun allMeasurements(): List<MeasurementEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMeasurements(l: List<MeasurementEntity>)
    @Query("SELECT * FROM photos") suspend fun allPhotos(): List<PhotoEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPhotos(l: List<PhotoEntity>)
    @Query("SELECT * FROM foods") suspend fun allFoods(): List<FoodEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putFoods(l: List<FoodEntity>)
    @Query("SELECT * FROM food_logs") suspend fun allFoodLogs(): List<FoodLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putFoodLogs(l: List<FoodLogEntity>)
    @Query("SELECT * FROM recipes") suspend fun allRecipes(): List<RecipeEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRecipes(l: List<RecipeEntity>)
    @Query("SELECT * FROM recipe_items") suspend fun allRecipeItems(): List<RecipeItemEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRecipeItems(l: List<RecipeItemEntity>)
    @Query("SELECT * FROM meal_plan") suspend fun allMealPlan(): List<MealPlanEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMealPlan(l: List<MealPlanEntity>)
    @Query("SELECT * FROM water_logs") suspend fun allWaterLogs(): List<WaterLogEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWaterLogs(l: List<WaterLogEntity>)
    @Query("SELECT * FROM coach_messages") suspend fun allCoachMessages(): List<CoachMessageEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putCoachMessages(l: List<CoachMessageEntity>)
    @Query("SELECT * FROM daily_health") suspend fun allDailyHealth(): List<DailyHealthEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putDailyHealth(l: List<DailyHealthEntity>)
}
