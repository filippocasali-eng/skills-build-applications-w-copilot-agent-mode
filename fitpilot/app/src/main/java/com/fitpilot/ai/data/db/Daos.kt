package com.fitpilot.ai.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id") fun observeAll(): Flow<List<ProfileEntity>>
    @Query("SELECT * FROM profiles ORDER BY id") suspend fun all(): List<ProfileEntity>
    @Query("SELECT * FROM profiles WHERE id = :id") fun observe(id: Long): Flow<ProfileEntity?>
    @Query("SELECT * FROM profiles WHERE id = :id") suspend fun get(id: Long): ProfileEntity?
    @Insert suspend fun insert(p: ProfileEntity): Long
    @Update suspend fun update(p: ProfileEntity)
    @Query("DELETE FROM profiles WHERE id = :id") suspend fun delete(id: Long)

    @Query("SELECT * FROM goals WHERE profileId = :pid ORDER BY priority") suspend fun goals(pid: Long): List<GoalEntity>
    @Query("SELECT * FROM goals WHERE profileId = :pid ORDER BY priority") fun observeGoals(pid: Long): Flow<List<GoalEntity>>
    @Query("DELETE FROM goals WHERE profileId = :pid") suspend fun clearGoals(pid: Long)
    @Insert suspend fun insertGoals(g: List<GoalEntity>)

    @Query("SELECT * FROM limitations WHERE profileId = :pid") suspend fun limitations(pid: Long): List<LimitationEntity>
    @Query("SELECT * FROM limitations WHERE profileId = :pid") fun observeLimitations(pid: Long): Flow<List<LimitationEntity>>
    @Query("DELETE FROM limitations WHERE profileId = :pid") suspend fun clearLimitations(pid: Long)
    @Insert suspend fun insertLimitations(l: List<LimitationEntity>)

    @Query("SELECT * FROM exercise_prefs WHERE profileId = :pid") suspend fun prefs(pid: Long): List<ExercisePrefEntity>
    @Query("SELECT * FROM exercise_prefs WHERE profileId = :pid") fun observePrefs(pid: Long): Flow<List<ExercisePrefEntity>>
    @Upsert suspend fun upsertPref(p: ExercisePrefEntity)

    @Query("SELECT * FROM gyms WHERE profileId = :pid ORDER BY id") suspend fun gyms(pid: Long): List<GymEntity>
    @Query("SELECT * FROM gyms WHERE profileId = :pid ORDER BY id") fun observeGyms(pid: Long): Flow<List<GymEntity>>
    @Query("SELECT * FROM gyms WHERE id = :id") suspend fun gym(id: Long): GymEntity?
    @Insert suspend fun insertGym(g: GymEntity): Long
    @Update suspend fun updateGym(g: GymEntity)
    @Query("DELETE FROM gyms WHERE id = :id") suspend fun deleteGym(id: Long)
}

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises") suspend fun all(): List<ExerciseEntity>
    @Query("SELECT * FROM exercises") fun observeAll(): Flow<List<ExerciseEntity>>
    @Query("SELECT COUNT(*) FROM exercises WHERE custom = 0") suspend fun builtInCount(): Int
    @Upsert suspend fun upsertAll(list: List<ExerciseEntity>)
    @Upsert suspend fun upsert(e: ExerciseEntity)
    @Query("DELETE FROM exercises WHERE id = :id AND custom = 1") suspend fun deleteCustom(id: String)
}

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs WHERE profileId = :pid AND active = 1 AND isTemplate = 0 LIMIT 1") fun observeActive(pid: Long): Flow<ProgramEntity?>
    @Query("SELECT * FROM programs WHERE profileId = :pid AND active = 1 AND isTemplate = 0 LIMIT 1") suspend fun active(pid: Long): ProgramEntity?
    @Query("SELECT * FROM programs WHERE profileId = :pid ORDER BY createdAt DESC") fun observeAll(pid: Long): Flow<List<ProgramEntity>>
    @Query("SELECT * FROM programs WHERE id = :id") suspend fun get(id: Long): ProgramEntity?
    @Insert suspend fun insert(p: ProgramEntity): Long
    @Update suspend fun update(p: ProgramEntity)
    @Query("UPDATE programs SET active = 0 WHERE profileId = :pid AND isTemplate = 0") suspend fun deactivateAll(pid: Long)
    @Query("DELETE FROM programs WHERE id = :id") suspend fun delete(id: Long)

    @Query("SELECT * FROM workout_templates WHERE programId = :programId ORDER BY dayIndex") suspend fun templates(programId: Long): List<WorkoutTemplateEntity>
    @Query("SELECT * FROM workout_templates WHERE programId = :programId ORDER BY dayIndex") fun observeTemplates(programId: Long): Flow<List<WorkoutTemplateEntity>>
    @Query("SELECT * FROM workout_templates WHERE id = :id") suspend fun template(id: Long): WorkoutTemplateEntity?
    @Insert suspend fun insertTemplates(t: List<WorkoutTemplateEntity>)
    @Update suspend fun updateTemplate(t: WorkoutTemplateEntity)

    @Query("SELECT * FROM scheduled_sessions WHERE programId = :programId ORDER BY epochDay") suspend fun scheduled(programId: Long): List<ScheduledSessionEntity>
    @Query("SELECT * FROM scheduled_sessions WHERE programId = :programId ORDER BY epochDay") fun observeScheduled(programId: Long): Flow<List<ScheduledSessionEntity>>
    @Query("SELECT * FROM scheduled_sessions WHERE id = :id") suspend fun scheduledById(id: Long): ScheduledSessionEntity?
    @Insert suspend fun insertScheduled(s: List<ScheduledSessionEntity>)
    @Update suspend fun updateScheduled(s: List<ScheduledSessionEntity>)
    @Query("DELETE FROM scheduled_sessions WHERE programId = :programId AND status = 'PLANNED' AND epochDay >= :fromDay") suspend fun deleteFuturePlanned(programId: Long, fromDay: Long)

    @Transaction
    suspend fun replaceActive(pid: Long, program: ProgramEntity, templates: List<WorkoutTemplateEntity>, schedule: (Long) -> List<ScheduledSessionEntity>): Long {
        active(pid)?.let { old -> deleteFuturePlanned(old.id, program.startEpochDay) }
        deactivateAll(pid)
        val id = insert(program)
        insertTemplates(templates.map { it.copy(programId = id) })
        insertScheduled(schedule(id))
        return id
    }
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_sessions WHERE profileId = :pid AND status = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1") fun observeActive(pid: Long): Flow<WorkoutSessionEntity?>
    @Query("SELECT * FROM workout_sessions WHERE status = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1") suspend fun anyActive(): WorkoutSessionEntity?
    @Query("SELECT * FROM workout_sessions WHERE profileId = :pid AND status = 'ACTIVE' ORDER BY startedAt DESC LIMIT 1") suspend fun activeFor(pid: Long): WorkoutSessionEntity?
    @Query("SELECT * FROM workout_sessions WHERE id = :id") suspend fun get(id: Long): WorkoutSessionEntity?
    @Query("SELECT * FROM workout_sessions WHERE id = :id") fun observe(id: Long): Flow<WorkoutSessionEntity?>
    @Query("SELECT * FROM workout_sessions WHERE profileId = :pid AND status = 'COMPLETED' ORDER BY startedAt DESC") fun observeCompleted(pid: Long): Flow<List<WorkoutSessionEntity>>
    @Query("SELECT * FROM workout_sessions WHERE profileId = :pid AND status = 'COMPLETED' ORDER BY startedAt DESC") suspend fun completed(pid: Long): List<WorkoutSessionEntity>
    @Insert suspend fun insert(s: WorkoutSessionEntity): Long
    @Update suspend fun update(s: WorkoutSessionEntity)
    @Query("DELETE FROM workout_sessions WHERE id = :id") suspend fun delete(id: Long)

    @Query("SELECT * FROM set_logs WHERE sessionId = :sid ORDER BY completedAt") fun observeSets(sid: Long): Flow<List<SetLogEntity>>
    @Query("SELECT * FROM set_logs WHERE sessionId = :sid ORDER BY completedAt") suspend fun sets(sid: Long): List<SetLogEntity>
    @Query("SELECT s.* FROM set_logs s JOIN workout_sessions w ON w.id = s.sessionId WHERE w.profileId = :pid AND w.status = 'COMPLETED' ORDER BY s.completedAt")
    suspend fun allCompletedSets(pid: Long): List<SetLogEntity>
    @Query("SELECT s.* FROM set_logs s JOIN workout_sessions w ON w.id = s.sessionId WHERE w.profileId = :pid AND w.status = 'COMPLETED' ORDER BY s.completedAt")
    fun observeAllCompletedSets(pid: Long): Flow<List<SetLogEntity>>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertSet(s: SetLogEntity): Long
    @Update suspend fun updateSet(s: SetLogEntity)
    @Delete suspend fun deleteSet(s: SetLogEntity)
}

@Dao
interface TrackingDao {
    @Upsert suspend fun upsertCheckIn(c: CheckInEntity): Long
    @Query("SELECT * FROM checkins WHERE profileId = :pid AND epochDay = :day") suspend fun checkIn(pid: Long, day: Long): CheckInEntity?
    @Query("SELECT * FROM checkins WHERE profileId = :pid AND epochDay = :day") fun observeCheckIn(pid: Long, day: Long): Flow<CheckInEntity?>
    @Query("SELECT * FROM checkins WHERE profileId = :pid ORDER BY epochDay DESC") suspend fun checkIns(pid: Long): List<CheckInEntity>

    @Insert suspend fun insertRecommendation(r: RecommendationEntity): Long
    @Query("SELECT * FROM recommendations WHERE profileId = :pid ORDER BY createdAt DESC LIMIT 200") suspend fun recommendations(pid: Long): List<RecommendationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertRecords(r: List<PersonalRecordEntity>)
    @Query("SELECT * FROM personal_records WHERE profileId = :pid ORDER BY epochDay DESC") fun observeRecords(pid: Long): Flow<List<PersonalRecordEntity>>
    @Query("SELECT * FROM personal_records WHERE profileId = :pid ORDER BY epochDay DESC") suspend fun records(pid: Long): List<PersonalRecordEntity>
    @Query("SELECT * FROM personal_records WHERE sessionId = :sid") suspend fun recordsForSession(sid: Long): List<PersonalRecordEntity>
    @Query("DELETE FROM personal_records WHERE sessionId = :sid") suspend fun deleteRecordsForSession(sid: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertMeasurement(m: MeasurementEntity): Long
    @Update suspend fun updateMeasurement(m: MeasurementEntity)
    @Query("DELETE FROM measurements WHERE id = :id") suspend fun deleteMeasurement(id: Long)
    @Query("SELECT * FROM measurements WHERE profileId = :pid ORDER BY epochDay") fun observeMeasurements(pid: Long): Flow<List<MeasurementEntity>>
    @Query("SELECT * FROM measurements WHERE profileId = :pid ORDER BY epochDay") suspend fun measurements(pid: Long): List<MeasurementEntity>

    @Insert suspend fun insertPhoto(p: PhotoEntity): Long
    @Query("DELETE FROM photos WHERE id = :id") suspend fun deletePhoto(id: Long)
    @Query("SELECT * FROM photos WHERE profileId = :pid ORDER BY epochDay DESC") fun observePhotos(pid: Long): Flow<List<PhotoEntity>>
    @Query("SELECT * FROM photos WHERE profileId = :pid ORDER BY epochDay DESC") suspend fun photos(pid: Long): List<PhotoEntity>

    @Upsert suspend fun upsertDailyHealth(d: DailyHealthEntity)
    @Query("SELECT * FROM daily_health WHERE profileId = :pid ORDER BY epochDay DESC LIMIT 60") fun observeDailyHealth(pid: Long): Flow<List<DailyHealthEntity>>
    @Query("SELECT * FROM daily_health WHERE profileId = :pid ORDER BY epochDay") suspend fun dailyHealth(pid: Long): List<DailyHealthEntity>
}

@Dao
interface NutritionDao {
    @Query("SELECT COUNT(*) FROM foods WHERE custom = 0") suspend fun builtInCount(): Int
    @Upsert suspend fun upsertFoods(f: List<FoodEntity>)
    @Upsert suspend fun upsertFood(f: FoodEntity)
    @Query("SELECT * FROM foods ORDER BY nameIt") fun observeFoods(): Flow<List<FoodEntity>>
    @Query("SELECT * FROM foods ORDER BY nameIt") suspend fun foods(): List<FoodEntity>
    @Query("SELECT * FROM foods WHERE id = :id") suspend fun food(id: String): FoodEntity?
    @Query("SELECT * FROM foods WHERE barcode = :code LIMIT 1") suspend fun byBarcode(code: String): FoodEntity?

    @Insert suspend fun insertLog(l: FoodLogEntity): Long
    @Query("DELETE FROM food_logs WHERE id = :id") suspend fun deleteLog(id: Long)
    @Query("SELECT * FROM food_logs WHERE profileId = :pid AND epochDay = :day ORDER BY createdAt") fun observeDay(pid: Long, day: Long): Flow<List<FoodLogEntity>>
    @Query("SELECT * FROM food_logs WHERE profileId = :pid ORDER BY epochDay") suspend fun logs(pid: Long): List<FoodLogEntity>
    @Query("SELECT * FROM food_logs WHERE profileId = :pid ORDER BY epochDay") fun observeLogs(pid: Long): Flow<List<FoodLogEntity>>

    @Insert suspend fun insertRecipe(r: RecipeEntity): Long
    @Insert suspend fun insertRecipeItems(i: List<RecipeItemEntity>)
    @Query("DELETE FROM recipes WHERE id = :id") suspend fun deleteRecipe(id: Long)
    @Query("SELECT * FROM recipes WHERE profileId = :pid ORDER BY name") fun observeRecipes(pid: Long): Flow<List<RecipeEntity>>
    @Query("SELECT * FROM recipes WHERE profileId = :pid ORDER BY name") suspend fun recipes(pid: Long): List<RecipeEntity>
    @Query("SELECT * FROM recipe_items WHERE recipeId = :rid") suspend fun recipeItems(rid: Long): List<RecipeItemEntity>
    @Query("SELECT * FROM recipe_items") suspend fun allRecipeItems(): List<RecipeItemEntity>

    @Insert suspend fun insertPlan(p: MealPlanEntity): Long
    @Query("DELETE FROM meal_plan WHERE id = :id") suspend fun deletePlan(id: Long)
    @Query("SELECT * FROM meal_plan WHERE profileId = :pid AND epochDay BETWEEN :from AND :to ORDER BY epochDay") fun observePlan(pid: Long, from: Long, to: Long): Flow<List<MealPlanEntity>>
    @Query("SELECT * FROM meal_plan WHERE profileId = :pid ORDER BY epochDay") suspend fun plan(pid: Long): List<MealPlanEntity>

    @Insert suspend fun insertWater(w: WaterLogEntity): Long
    @Query("SELECT * FROM water_logs WHERE profileId = :pid AND epochDay = :day") fun observeWater(pid: Long, day: Long): Flow<List<WaterLogEntity>>
    @Query("SELECT * FROM water_logs WHERE profileId = :pid") suspend fun water(pid: Long): List<WaterLogEntity>
    @Query("DELETE FROM water_logs WHERE id = :id") suspend fun deleteWater(id: Long)
}

@Dao
interface CoachDao {
    @Query("SELECT * FROM coach_messages WHERE profileId = :pid ORDER BY createdAt") fun observe(pid: Long): Flow<List<CoachMessageEntity>>
    @Query("SELECT * FROM coach_messages WHERE profileId = :pid ORDER BY createdAt") suspend fun all(pid: Long): List<CoachMessageEntity>
    @Insert suspend fun insert(m: CoachMessageEntity): Long
    @Query("DELETE FROM coach_messages WHERE profileId = :pid") suspend fun clear(pid: Long)
}
