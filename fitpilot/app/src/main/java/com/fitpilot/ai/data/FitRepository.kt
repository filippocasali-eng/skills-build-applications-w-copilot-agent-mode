package com.fitpilot.ai.data

import android.content.Context
import androidx.room.withTransaction
import com.fitpilot.ai.data.db.*
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.library.ExerciseParser
import com.fitpilot.engine.model.*
import com.fitpilot.engine.progression.Prescription
import com.fitpilot.engine.progression.ProgressionEngine
import com.fitpilot.engine.progression.ProgressionInput
import com.fitpilot.engine.progression.Readiness
import com.fitpilot.engine.progression.Recommendation
import com.fitpilot.engine.recovery.CheckIn
import com.fitpilot.engine.recovery.RecoveryEngine
import com.fitpilot.engine.recovery.RecoveryResult
import com.fitpilot.engine.safety.PainReport
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.safety.SafetyEngine
import com.fitpilot.engine.safety.SystemicSymptoms
import com.fitpilot.engine.schedule.ScheduledSession
import com.fitpilot.engine.schedule.Scheduler
import com.fitpilot.engine.schedule.SessionStatus
import com.fitpilot.engine.training.GenerationRequest
import com.fitpilot.engine.training.TrainingEngine
import com.fitpilot.engine.nutrition.Food
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** Everything the onboarding collects. Defaults are generic; a private preset (never in git) may prefill it. */
@Serializable
data class ProfileDraft(
    val name: String = "",
    val age: Int = 30,
    val heightCm: Double = 175.0,
    val weightKg: Double = 75.0,
    val sex: Sex = Sex.MALE,
    val experience: Experience = Experience.BEGINNER,
    val goals: List<GoalPriority> = listOf(GoalPriority(Goal.GENERAL_FITNESS, 1)),
    val daysPerWeek: Int = 3,
    val preferredDays: Set<Int> = setOf(1, 3, 5),
    val sessionMinutes: Int = 60,
    val equipment: Set<Equipment> = Equipment.COMMERCIAL_GYM,
    val gymName: String = "La mia palestra",
    val priorityMuscles: Set<Muscle> = emptySet(),
    val favoriteExercises: Set<String> = emptySet(),
    val excludedExercises: Set<String> = emptySet(),
    val limitations: List<Limitation> = emptyList(),
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val targetWeightKg: Double? = null,
    val prefersMachines: Boolean = false,
    val includeCardio: Boolean = false,
    val includeMobility: Boolean = true,
    val programWeeks: Int = 8,
)

data class ProfileBundle(val id: Long, val entity: ProfileEntity, val profile: UserProfile, val gym: Gym)

data class TodayPlan(
    val programId: Long,
    val scheduled: ScheduledSessionEntity?,
    val template: WorkoutTemplate,
    val weekPlan: WeekPlan?,
    val exercises: List<PlannedExercise>,
    val recommendations: Map<String, Recommendation>,
    val recovery: RecoveryResult,
    val safety: SafetyAssessment,
    val isToday: Boolean,
    val messages: List<String>,
)

class FitRepository(
    private val context: Context,
    val db: AppDatabase,
    val settings: SettingsStore,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private val _library = MutableStateFlow(ExerciseLibrary(emptyList()))
    val library: StateFlow<ExerciseLibrary> = _library

    fun zone(): ZoneId = clock.zone
    fun now(): Long = clock.millis()
    fun today(): Long = LocalDate.now(clock).toEpochDay()

    // ---------------------------------------------------------------- seeding
    suspend fun seedIfNeeded() {
        val s = settings.current()
        val exDao = db.exercises()
        if (s.seedVersion < SEED_VERSION || exDao.builtInCount() == 0) {
            val files = context.assets.list("exercises").orEmpty().filter { it.endsWith(".json") }.sorted()
            val builtIn = files.flatMap { f -> ExerciseParser.parseArray(context.assets.open("exercises/$f").bufferedReader().use { it.readText() }) }
            exDao.upsertAll(builtIn.map { it.toEntity() })
            val foods = AppJson.decodeFromString(ListSerializer(Food.serializer()), context.assets.open("foods/foods_it.json").bufferedReader().use { it.readText() })
            db.nutrition().upsertFoods(foods.map { it.toEntity() })
            settings.update { it.copy(seedVersion = SEED_VERSION) }
        }
        reloadLibrary()
    }

    suspend fun reloadLibrary() {
        _library.value = ExerciseLibrary(db.exercises().all().mapNotNull { it.toDomain() })
    }

    fun readPreset(): ProfileDraft? = runCatching {
        context.assets.open("profile_preset.json").bufferedReader().use { AppJson.decodeFromString(ProfileDraft.serializer(), it.readText()) }
    }.getOrNull()

    // ---------------------------------------------------------------- profiles
    suspend fun activeProfileId(): Long = settings.current().activeProfileId

    suspend fun createProfile(d: ProfileDraft): Long {
        val pid = db.withTransaction {
            val pid = db.profiles().insert(
                ProfileEntity(
                    name = d.name.trim().take(40), age = d.age.coerceIn(14, 99), heightCm = d.heightCm.coerceIn(120.0, 230.0),
                    weightKg = d.weightKg.coerceIn(35.0, 250.0), sex = d.sex.name, experience = d.experience.name,
                    daysPerWeek = d.daysPerWeek.coerceIn(1, 7), preferredDays = csvOf(d.preferredDays.sorted()),
                    sessionMinutes = d.sessionMinutes.coerceIn(15, 180), priorityMuscles = csvOf(d.priorityMuscles.map { it.name }),
                    activityLevel = d.activityLevel.name, targetWeightKg = d.targetWeightKg, prefersMachines = d.prefersMachines,
                    includeCardio = d.includeCardio, includeMobility = d.includeMobility, activeGymId = null, onboardingDone = true,
                    createdAt = now(),
                ),
            )
            saveGoalsAndLimits(pid, d.goals, d.limitations)
            d.favoriteExercises.forEach { db.profiles().upsertPref(ExercisePrefEntity(pid, it, favorite = true, excluded = false)) }
            d.excludedExercises.forEach { db.profiles().upsertPref(ExercisePrefEntity(pid, it, favorite = false, excluded = true)) }
            val gymId = db.profiles().insertGym(GymEntity(profileId = pid, name = d.gymName.ifBlank { "La mia palestra" }, equipment = csvOf(d.equipment.map { it.name }),
                incrementsJson = AppJson.encodeToString(LoadIncrements.serializer(), LoadIncrements())))
            db.profiles().update(db.profiles().get(pid)!!.copy(activeGymId = gymId))
            db.tracking().insertMeasurement(MeasurementEntity(profileId = pid, epochDay = today(), type = MeasureType.WEIGHT.name, value = d.weightKg,
                source = "MANUAL", externalId = null, createdAt = now()))
            pid
        }
        // Program first, then activation: activating the profile swaps the onboarding UI away, which would cancel a
        // caller's composition scope mid-generation. NonCancellable keeps the two steps together.
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
            generateProgram(pid, d.programWeeks)
            settings.update { it.copy(activeProfileId = pid) }
        }
        return pid
    }

    private suspend fun saveGoalsAndLimits(pid: Long, goals: List<GoalPriority>, limits: List<Limitation>) {
        db.profiles().clearGoals(pid)
        db.profiles().insertGoals(goals.distinctBy { it.goal }.map { GoalEntity(profileId = pid, goal = it.goal.name, priority = it.priority.coerceIn(1, 3)) })
        db.profiles().clearLimitations(pid)
        db.profiles().insertLimitations(limits.map { LimitationEntity(profileId = pid, area = it.area.name, side = it.side.name, severity = it.severity.name, note = it.note.take(200), active = it.active) })
    }

    suspend fun loadBundle(pid: Long): ProfileBundle? {
        val e = db.profiles().get(pid) ?: return null
        val profile = buildProfile(e, db.profiles().goals(pid), db.profiles().limitations(pid), db.profiles().prefs(pid))
        val gym = (e.activeGymId?.let { db.profiles().gym(it) } ?: db.profiles().gyms(pid).firstOrNull())?.toDomain()
            ?: Gym(0, "Palestra", Equipment.COMMERCIAL_GYM)
        val s = settings.current()
        val effectiveGym = if (s.homeMode) gym.copy(equipment = gym.equipment intersect Equipment.HOME_BASIC + Equipment.NONE) else gym
        return ProfileBundle(pid, e, profile, effectiveGym)
    }

    suspend fun updateProfile(pid: Long, d: ProfileDraft, regenerate: Boolean) {
        db.withTransaction {
            val e = db.profiles().get(pid) ?: return@withTransaction
            db.profiles().update(e.copy(name = d.name.trim().take(40), age = d.age.coerceIn(14, 99), heightCm = d.heightCm.coerceIn(120.0, 230.0),
                weightKg = d.weightKg.coerceIn(35.0, 250.0), sex = d.sex.name, experience = d.experience.name, daysPerWeek = d.daysPerWeek.coerceIn(1, 7),
                preferredDays = csvOf(d.preferredDays.sorted()), sessionMinutes = d.sessionMinutes.coerceIn(15, 180),
                priorityMuscles = csvOf(d.priorityMuscles.map { it.name }), activityLevel = d.activityLevel.name, targetWeightKg = d.targetWeightKg,
                prefersMachines = d.prefersMachines, includeCardio = d.includeCardio, includeMobility = d.includeMobility))
            saveGoalsAndLimits(pid, d.goals, d.limitations)
        }
        if (regenerate) generateProgram(pid, d.programWeeks)
    }

    suspend fun draftOf(pid: Long): ProfileDraft? {
        val b = loadBundle(pid) ?: return null
        val p = b.profile
        val gym = db.profiles().gym(b.entity.activeGymId ?: -1)?.toDomain()
        return ProfileDraft(p.name, p.age, p.heightCm, p.weightKg, p.sex, p.experience, p.goals, p.daysPerWeek, p.preferredDays, p.sessionMinutes,
            gym?.equipment ?: Equipment.COMMERCIAL_GYM, gym?.name ?: "", p.priorityMuscles, p.favoriteExercises, p.excludedExercises, p.limitations,
            p.activityLevel, p.targetWeightKg, p.prefersMachines, p.includeCardio, p.includeMobility,
            db.programs().active(pid)?.weeks ?: 8)
    }

    suspend fun setExercisePref(pid: Long, exerciseId: String, favorite: Boolean? = null, excluded: Boolean? = null) {
        val cur = db.profiles().prefs(pid).firstOrNull { it.exerciseId == exerciseId } ?: ExercisePrefEntity(pid, exerciseId, false, false)
        db.profiles().upsertPref(cur.copy(favorite = favorite ?: cur.favorite, excluded = excluded ?: cur.excluded))
    }

    // ---------------------------------------------------------------- gyms
    suspend fun saveGym(pid: Long, gym: Gym, makeActive: Boolean): Long {
        val entity = GymEntity(id = gym.id, profileId = pid, name = gym.name.ifBlank { "Palestra" }.take(40), equipment = csvOf(gym.equipment.map { it.name }),
            incrementsJson = AppJson.encodeToString(LoadIncrements.serializer(), gym.increments))
        val id = if (gym.id == 0L) db.profiles().insertGym(entity) else { db.profiles().updateGym(entity); gym.id }
        if (makeActive) db.profiles().get(pid)?.let { db.profiles().update(it.copy(activeGymId = id)) }
        return id
    }

    /**
     * A short rest-day mobility session: gentle movements available with the active gym's equipment and allowed by
     * today's safety assessment (zones to protect), 2 easy sets each. Empty when nothing suitable is available.
     */
    suspend fun mobilitySession(pid: Long): List<PlannedExercise> {
        val b = loadBundle(pid) ?: return emptyList()
        val safety = safetyToday(pid, b.profile)
        val lib = library.value
        return MOBILITY_IDS.mapNotNull { lib[it] }.filter { it.isAvailableWith(b.gym.equipment) && safety.allows(it) }.take(4)
            .mapIndexed { i, e ->
                PlannedExercise(e.id, i, SlotRole.MOBILITY, sets = 2, repMin = if (e.isTimed) 30 else 6, repMax = if (e.isTimed) 45 else 10,
                    targetRir = 4, restSeconds = 15, rationale = "Giorno di riposo: movimento leggero per articolazioni e recupero, senza fatica.")
            }
    }

    /**
     * Makes active the first existing gym whose equipment satisfies [matches]; when none does, creates one named [name]
     * with [equipment]. Existing gyms are never modified. Returns the active gym's id.
     */
    suspend fun activateGymWhere(pid: Long, matches: (Set<Equipment>) -> Boolean, name: String, equipment: Set<Equipment>): Long {
        val existing = db.profiles().gyms(pid).firstOrNull { matches(enumSetOf<Equipment>(it.equipment)) }
            ?: return saveGym(pid, Gym(name = name, equipment = equipment), makeActive = true)
        db.profiles().get(pid)?.let { if (it.activeGymId != existing.id) db.profiles().update(it.copy(activeGymId = existing.id)) }
        return existing.id
    }

    // ---------------------------------------------------------------- programs
    suspend fun generateProgram(pid: Long, weeks: Int, split: SplitType? = null, startDay: Long = today()): Long {
        val bundle = loadBundle(pid) ?: error("profile not found")
        val old = db.programs().active(pid)
        val previous = old?.let { db.programs().templates(it.id) }.orEmpty()
            .flatMap { Codec.plannedList(it.exercisesJson) }.filter { it.slotKey.isNotBlank() }.associate { it.slotKey to it.exerciseId }
        val history = db.workouts().allCompletedSets(pid).map { it.exerciseId }.toSet()
        val program = TrainingEngine.generate(
            GenerationRequest(bundle.profile, bundle.gym.equipment, weeks, split, previous, history, SafetyEngine.assess(bundle.profile.limitations),
                illustrated = com.fitpilot.ai.ui.media.ExerciseMediaRepo.ids(context)),
            library.value,
        )
        val entity = ProgramEntity(profileId = pid, name = program.name, split = program.split.name, weeks = program.weeks,
            daysPerWeek = program.daysPerWeek, startEpochDay = startDay, active = true, isTemplate = false,
            rationaleJson = AppJson.encodeToString(Codec.strings, program.rationale),
            weekPlansJson = AppJson.encodeToString(Codec.weekPlans, program.weekPlans),
            weeklySetsJson = AppJson.encodeToString(Codec.weeklySets, program.weeklySetsPerMuscle.mapKeys { it.key.name }), createdAt = now())
        val templates = program.templates.map { WorkoutTemplateEntity(programId = 0, dayIndex = it.index, name = it.name, focus = it.focus, exercisesJson = Codec.plannedJson(it.exercises)) }
        val sessions = Scheduler.build(startDay, program.weeks, bundle.profile.preferredDays, bundle.profile.daysPerWeek, program.templates.size)
        return db.programs().replaceActive(pid, entity, templates) { id ->
            sessions.map { ScheduledSessionEntity(programId = id, epochDay = it.epochDay, templateIndex = it.templateIndex, week = it.week, status = it.status.name, adaptedMinutes = null) }
        }
    }

    /** Saves a user routine (template program, not bound to the calendar). */
    suspend fun saveRoutine(pid: Long, name: String, exercises: List<PlannedExercise>): Long {
        val id = db.programs().insert(ProgramEntity(profileId = pid, name = name.ifBlank { "Routine" }.take(60), split = SplitType.CUSTOM.name, weeks = 0, daysPerWeek = 0,
            startEpochDay = today(), active = false, isTemplate = true, rationaleJson = "[]", weekPlansJson = "[]", weeklySetsJson = "{}", createdAt = now()))
        db.programs().insertTemplates(listOf(WorkoutTemplateEntity(programId = id, dayIndex = 0, name = name.ifBlank { "Routine" }.take(60), focus = "Personalizzata",
            exercisesJson = Codec.plannedJson(exercises.mapIndexed { i, e -> e.copy(order = i) }))))
        return id
    }

    suspend fun duplicateProgram(programId: Long): Long? {
        val p = db.programs().get(programId) ?: return null
        val templates = db.programs().templates(programId)
        val id = db.programs().insert(p.copy(id = 0, name = p.name + " (copia)", active = false, isTemplate = true, createdAt = now()))
        db.programs().insertTemplates(templates.map { it.copy(id = 0, programId = id) })
        return id
    }

    suspend fun updateTemplateExercises(templateId: Long, exercises: List<PlannedExercise>) {
        val entity = db.programs().template(templateId) ?: return
        db.programs().updateTemplate(entity.copy(exercisesJson = Codec.plannedJson(exercises.mapIndexed { i, e -> e.copy(order = i) })))
    }

    fun templateOf(e: WorkoutTemplateEntity) = WorkoutTemplate(e.dayIndex, e.name, e.focus, Codec.plannedList(e.exercisesJson))
    fun weekPlans(p: ProgramEntity): List<WeekPlan> = runCatching { AppJson.decodeFromString(Codec.weekPlans, p.weekPlansJson) }.getOrDefault(emptyList())
    fun rationale(p: ProgramEntity): List<String> = runCatching { AppJson.decodeFromString(Codec.strings, p.rationaleJson) }.getOrDefault(emptyList())

    /** Marks missed sessions and shifts the template queue. Returns messages for the user. */
    suspend fun refreshSchedule(pid: Long): List<String> {
        val program = db.programs().active(pid) ?: return emptyList()
        val templates = db.programs().templates(program.id)
        if (templates.isEmpty()) return emptyList()
        val entities = db.programs().scheduled(program.id)
        val vacation = settings.current().vacationUntilEpochDay
        val domain = entities.map { ScheduledSession(it.id, it.epochDay, it.templateIndex, it.week, it.status.toEnumOr(SessionStatus.PLANNED)) }
        val res = Scheduler.reschedule(domain, today(), templates.size)
        val changed = res.sessions.zip(domain).filter { (n, o) -> n != o }.map { it.first }
        if (changed.isNotEmpty()) {
            val byId = entities.associateBy { it.id }
            db.programs().updateScheduled(changed.mapNotNull { n ->
                byId[n.id]?.copy(templateIndex = n.templateIndex, status = if (n.status == SessionStatus.MISSED && n.epochDay <= vacation) SessionStatus.SKIPPED.name else n.status.name)
            })
        }
        return res.messages
    }

    suspend fun moveSession(sessionId: Long, toDay: Long): Boolean {
        val s = db.programs().scheduledById(sessionId) ?: return false
        val all = db.programs().scheduled(s.programId)
        val domain = all.map { ScheduledSession(it.id, it.epochDay, it.templateIndex, it.week, it.status.toEnumOr(SessionStatus.PLANNED)) }
        val moved = Scheduler.move(domain, sessionId, toDay) ?: return false
        val target = moved.first { it.id == sessionId }
        db.programs().updateScheduled(listOf(s.copy(epochDay = target.epochDay, status = SessionStatus.PLANNED.name)))
        return true
    }

    suspend fun setSessionStatus(sessionId: Long, status: SessionStatus) {
        db.programs().scheduledById(sessionId)?.let { db.programs().updateScheduled(listOf(it.copy(status = status.name))) }
    }

    suspend fun setAdaptedMinutes(sessionId: Long, minutes: Int?) {
        db.programs().scheduledById(sessionId)?.let { db.programs().updateScheduled(listOf(it.copy(adaptedMinutes = minutes))) }
    }

    // ---------------------------------------------------------------- daily state
    suspend fun safetyToday(pid: Long, profile: UserProfile): SafetyAssessment {
        val c = db.tracking().checkIn(pid, today())
        return SafetyEngine.assess(profile.limitations, c?.pains().orEmpty(), c?.systemic() ?: SystemicSymptoms())
    }

    suspend fun saveCheckIn(pid: Long, c: CheckIn, pains: List<PainReport>, systemic: SystemicSymptoms) {
        val existing = db.tracking().checkIn(pid, c.epochDay)
        db.tracking().upsertCheckIn(CheckInEntity(id = existing?.id ?: 0, profileId = pid, epochDay = c.epochDay, energy = c.energy, sleepQuality = c.sleepQuality,
            sleepHours = c.sleepHours, stress = c.stress, motivation = c.motivation, soreness = c.soreness, availableMinutes = c.availableMinutes,
            painJson = AppJson.encodeToString(Codec.pains, pains), systemicJson = AppJson.encodeToString(SystemicSymptoms.serializer(), systemic), createdAt = now()))
    }

    suspend fun sessionSummaries(pid: Long): List<SessionSummary> {
        val sessions = db.workouts().completed(pid)
        val sets = db.workouts().allCompletedSets(pid).groupBy { it.sessionId }
        return sessions.map { s ->
            SessionSummary(s.id, java.time.Instant.ofEpochMilli(s.startedAt).atZone(zone()).toLocalDate().toEpochDay(), s.startedAt, s.endedAt ?: s.startedAt,
                s.templateName, sets[s.id].orEmpty().map { it.toRecord() }, s.sessionRpe, s.gymId)
        }
    }

    suspend fun recovery(pid: Long): RecoveryResult {
        val c = db.tracking().checkIn(pid, today())
        val checkIn = c?.let { CheckIn(it.epochDay, it.energy, it.sleepQuality, it.sleepHours, it.stress, it.motivation, it.soreness, it.availableMinutes) }
        return RecoveryEngine.assess(checkIn, sessionSummaries(pid), library.value, now())
    }

    /** History of one exercise as performances, most recent first. Machine loads only from the same gym. */
    suspend fun performances(pid: Long, exerciseId: String, gymId: Long): List<ExercisePerformance> {
        val ex = library.value[exerciseId]
        val machine = ex?.loadType?.isMachineSpecific == true
        val sessions = db.workouts().completed(pid).filter { !machine || it.gymId == gymId }
        val sets = db.workouts().allCompletedSets(pid).filter { it.exerciseId == exerciseId }.groupBy { it.sessionId }
        return sessions.mapNotNull { s ->
            val list = sets[s.id] ?: return@mapNotNull null
            val pe = Codec.plannedList(s.planJson).firstOrNull { it.exerciseId == exerciseId }
            ExercisePerformance(exerciseId, java.time.Instant.ofEpochMilli(s.startedAt).atZone(zone()).toLocalDate().toEpochDay(), s.gymId,
                list.map { it.toRecord() }, pe?.sets ?: list.count { !it.isWarmup }, pe?.repMin ?: 8, pe?.repMax ?: 12, pe?.targetRir ?: 2)
        }.sortedByDescending { it.dateEpochDay }
    }

    suspend fun recommendationFor(pid: Long, pe: PlannedExercise, gym: Gym, deload: Boolean, readiness: Readiness, safety: SafetyAssessment): Recommendation? {
        val ex = library.value[pe.exerciseId] ?: return null
        return ProgressionEngine.recommend(ProgressionInput(ex, Prescription(pe.sets, pe.repMin, pe.repMax, pe.targetRir),
            performances(pid, pe.exerciseId, gym.id), gym.increments, today(), deload, readiness, safety.freezesProgression(ex)))
    }

    suspend fun todayPlan(pid: Long, minutesOverride: Int? = null, preferredMinutes: Int? = null): TodayPlan? {
        val bundle = loadBundle(pid) ?: return null
        val messages = refreshSchedule(pid).toMutableList()
        val program = db.programs().active(pid) ?: return null
        val templates = db.programs().templates(program.id)
        if (templates.isEmpty()) return null
        val next = db.programs().scheduled(program.id).firstOrNull { it.status == SessionStatus.PLANNED.name && it.epochDay >= today() }
        val tIndex = next?.templateIndex ?: 0
        val template = templateOf(templates.firstOrNull { it.dayIndex == tIndex } ?: templates.first())
        val weekPlan = next?.let { s -> weekPlans(program).firstOrNull { it.week == s.week } }
        val recovery = recovery(pid)
        val safety = safetyToday(pid, bundle.profile)
        if (safety.blockAllTraining) messages += safety.messages
        val checkInMinutes = db.tracking().checkIn(pid, today())?.availableMinutes
        val minutes = minutesOverride ?: next?.adaptedMinutes ?: checkInMinutes ?: preferredMinutes?.takeIf { it > 0 }
        var list = template.exercises.filter { pe -> library.value[pe.exerciseId]?.let { safety.allows(it) } ?: false }
        val removed = template.exercises.size - list.size
        if (removed > 0) messages += "$removed esercizi esclusi oggi per sicurezza (zona segnalata nel check-in)."
        // Deload week and high fatigue reduce volume; time adaptation keeps priorities.
        val setFactor = (weekPlan?.setMultiplier ?: 1.0) * recovery.volumeMultiplier
        if (setFactor < 1.0) list = list.map { it.copy(sets = (it.sets * setFactor).toInt().coerceAtLeast(1)) }
        val rirOffset = (weekPlan?.rirOffset ?: 0) + recovery.rirOffset
        if (rirOffset != 0) list = list.map { it.copy(targetRir = (it.targetRir + rirOffset).coerceIn(0, 5)) }
        if (minutes != null && minutes < template.estimatedMinutes()) {
            list = TrainingEngine.adaptToMinutes(list, minutes)
            messages += "Seduta adattata a $minutes minuti mantenendo gli esercizi principali."
        }
        val deload = weekPlan?.phase == WeekPhase.DELOAD
        val recs = list.mapNotNull { pe -> recommendationFor(pid, pe, bundle.gym, deload, recovery.readiness, safety)?.let { pe.exerciseId to it } }.toMap()
        return TodayPlan(program.id, next, template, weekPlan, list, recs, recovery, safety, next?.epochDay == today(), messages)
    }

    companion object {
        const val SEED_VERSION = 1
    }
}

/** Rest-day mobility, in order of preference (the first four available and safe are used). */
internal val MOBILITY_IDS = listOf(
    "cat_cow", "worlds_greatest_stretch", "hip_90_90", "quadruped_thoracic_rotation", "wall_slide",
    "ankle_dorsiflexion_knee_to_wall", "adductor_rock_back", "kneeling_hip_flexor_stretch", "hamstring_floss", "dead_bug", "bird_dog",
)
