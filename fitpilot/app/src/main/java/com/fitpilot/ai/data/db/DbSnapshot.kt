package com.fitpilot.ai.data.db

import kotlinx.serialization.Serializable

/** Complete, versioned content of the database (backup file payload). */
@Serializable
data class DbSnapshot(
    val profiles: List<ProfileEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val limitations: List<LimitationEntity> = emptyList(),
    val exercisePrefs: List<ExercisePrefEntity> = emptyList(),
    val gyms: List<GymEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val programs: List<ProgramEntity> = emptyList(),
    val workoutTemplates: List<WorkoutTemplateEntity> = emptyList(),
    val scheduledSessions: List<ScheduledSessionEntity> = emptyList(),
    val workoutSessions: List<WorkoutSessionEntity> = emptyList(),
    val setLogs: List<SetLogEntity> = emptyList(),
    val checkins: List<CheckInEntity> = emptyList(),
    val recommendations: List<RecommendationEntity> = emptyList(),
    val personalRecords: List<PersonalRecordEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val photos: List<PhotoEntity> = emptyList(),
    val foods: List<FoodEntity> = emptyList(),
    val foodLogs: List<FoodLogEntity> = emptyList(),
    val recipes: List<RecipeEntity> = emptyList(),
    val recipeItems: List<RecipeItemEntity> = emptyList(),
    val mealPlan: List<MealPlanEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val coachMessages: List<CoachMessageEntity> = emptyList(),
    val dailyHealth: List<DailyHealthEntity> = emptyList(),
)

suspend fun BackupDao.snapshot() = DbSnapshot(
    profiles = allProfiles(),
    goals = allGoals(),
    limitations = allLimitations(),
    exercisePrefs = allExercisePrefs(),
    gyms = allGyms(),
    exercises = allExercises(),
    programs = allPrograms(),
    workoutTemplates = allWorkoutTemplates(),
    scheduledSessions = allScheduledSessions(),
    workoutSessions = allWorkoutSessions(),
    setLogs = allSetLogs(),
    checkins = allCheckins(),
    recommendations = allRecommendations(),
    personalRecords = allPersonalRecords(),
    measurements = allMeasurements(),
    photos = allPhotos(),
    foods = allFoods(),
    foodLogs = allFoodLogs(),
    recipes = allRecipes(),
    recipeItems = allRecipeItems(),
    mealPlan = allMealPlan(),
    waterLogs = allWaterLogs(),
    coachMessages = allCoachMessages(),
    dailyHealth = allDailyHealth(),
)

/** Inserts in foreign-key order. Call inside a transaction on an empty database. */
suspend fun BackupDao.restore(s: DbSnapshot) {
    putProfiles(s.profiles)
    putGoals(s.goals)
    putLimitations(s.limitations)
    putExercisePrefs(s.exercisePrefs)
    putGyms(s.gyms)
    putExercises(s.exercises)
    putPrograms(s.programs)
    putWorkoutTemplates(s.workoutTemplates)
    putScheduledSessions(s.scheduledSessions)
    putWorkoutSessions(s.workoutSessions)
    putSetLogs(s.setLogs)
    putCheckins(s.checkins)
    putRecommendations(s.recommendations)
    putPersonalRecords(s.personalRecords)
    putMeasurements(s.measurements)
    putPhotos(s.photos)
    putFoods(s.foods)
    putFoodLogs(s.foodLogs)
    putRecipes(s.recipes)
    putRecipeItems(s.recipeItems)
    putMealPlan(s.mealPlan)
    putWaterLogs(s.waterLogs)
    putCoachMessages(s.coachMessages)
    putDailyHealth(s.dailyHealth)
}
