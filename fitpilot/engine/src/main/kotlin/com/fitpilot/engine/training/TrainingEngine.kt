package com.fitpilot.engine.training

import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.model.Difficulty
import com.fitpilot.engine.model.Equipment
import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.ExerciseType
import com.fitpilot.engine.model.Experience
import com.fitpilot.engine.model.Goal
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.model.MovementPattern
import com.fitpilot.engine.model.MovementPattern.*
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.model.PlannedExercise
import com.fitpilot.engine.model.Program
import com.fitpilot.engine.model.SlotRole
import com.fitpilot.engine.model.SplitType
import com.fitpilot.engine.model.UserProfile
import com.fitpilot.engine.model.WeekPhase
import com.fitpilot.engine.model.WeekPlan
import com.fitpilot.engine.model.WorkoutTemplate
import com.fitpilot.engine.model.DurationEstimator
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.safety.SafetyEngine
import kotlin.math.roundToInt

/** One slot of a day template: which movement patterns may fill it and with what role. */
data class Slot(val patterns: List<MovementPattern>, val role: SlotRole, val preferMuscle: Muscle? = null, val tag: String = "")

data class GenerationRequest(
    val profile: UserProfile,
    val availableEquipment: Set<Equipment>,
    val weeks: Int = 8,
    val splitOverride: SplitType? = null,
    /** Exercise ids per slot key of the previous program: kept for continuity when still valid. */
    val previousSelections: Map<String, String> = emptyMap(),
    /** Exercise ids with logged history (preferred, so progress stays trackable). */
    val exercisesWithHistory: Set<String> = emptySet(),
    val safety: SafetyAssessment? = null,
    /** Exercise ids with a picture in the app: preferred when options are otherwise close, so most sessions are illustrated. */
    val illustrated: Set<String> = emptySet(),
)

/** Rep/RIR/rest scheme derived from the goals. */
data class Scheme(val repMin: Int, val repMax: Int, val rir: Int, val restSec: Int)

/**
 * Deterministic, explainable program generator (docs/ALGORITHMS.md §Generazione).
 * The same inputs always produce the same program; no randomness is used.
 */
object TrainingEngine {

    val SUPPORTED_WEEKS = listOf(4, 6, 8, 12)

    fun chooseSplit(profile: UserProfile, equipment: Set<Equipment>): SplitType {
        val g = profile.primaryGoal
        if (g == Goal.MOBILITY) return SplitType.MOBILITY
        val gymLike = Equipment.BARBELL in equipment || Equipment.MACHINE in equipment || Equipment.CABLE in equipment
        if (!gymLike) return if (equipment.size <= Equipment.TRAVEL.size && Equipment.DUMBBELL !in equipment) SplitType.TRAVEL else SplitType.HOME
        return when {
            g == Goal.RETURN_TO_TRAINING -> SplitType.FULL_BODY
            profile.daysPerWeek <= 3 -> SplitType.FULL_BODY
            profile.daysPerWeek == 4 -> if (g == Goal.STRENGTH && profile.experience != Experience.BEGINNER) SplitType.STRENGTH_FOCUS else SplitType.UPPER_LOWER
            profile.daysPerWeek == 5 -> if (profile.experience == Experience.BEGINNER) SplitType.UPPER_LOWER else SplitType.PPL_UPPER_LOWER
            else -> if (profile.experience == Experience.BEGINNER) SplitType.UPPER_LOWER else SplitType.PUSH_PULL_LEGS
        }
    }

    private val FB_A = listOf(Slot(listOf(SQUAT), SlotRole.MAIN, tag = "squat"), Slot(listOf(HORIZONTAL_PUSH), SlotRole.MAIN, tag = "hpush"),
        Slot(listOf(HORIZONTAL_PULL), SlotRole.SECONDARY, tag = "hpull"), Slot(listOf(HINGE, HIP_EXTENSION), SlotRole.SECONDARY, tag = "hinge"),
        Slot(listOf(SHOULDER_ABDUCTION), SlotRole.ACCESSORY, tag = "lateral"), Slot(listOf(ELBOW_FLEXION), SlotRole.ACCESSORY, tag = "curl"),
        Slot(listOf(CORE_ANTI_EXTENSION, CORE_FLEXION), SlotRole.CORE, tag = "core"))
    private val FB_B = listOf(Slot(listOf(HINGE), SlotRole.MAIN, tag = "hinge_main"), Slot(listOf(VERTICAL_PULL), SlotRole.MAIN, tag = "vpull"),
        Slot(listOf(VERTICAL_PUSH, HORIZONTAL_PUSH), SlotRole.SECONDARY, tag = "vpush"), Slot(listOf(LUNGE, SQUAT), SlotRole.SECONDARY, tag = "lunge"),
        Slot(listOf(SHOULDER_HORIZONTAL_ABDUCTION), SlotRole.ACCESSORY, tag = "rear"), Slot(listOf(ELBOW_EXTENSION), SlotRole.ACCESSORY, tag = "triceps"),
        Slot(listOf(CALF_RAISE), SlotRole.ACCESSORY, tag = "calf"))
    private val FB_C = listOf(Slot(listOf(SQUAT, LUNGE), SlotRole.MAIN, preferMuscle = Muscle.QUADRICEPS, tag = "squat2"),
        Slot(listOf(HORIZONTAL_PUSH), SlotRole.SECONDARY, tag = "hpush2"), Slot(listOf(HORIZONTAL_PULL, VERTICAL_PULL), SlotRole.SECONDARY, tag = "hpull2"),
        Slot(listOf(HIP_EXTENSION, HINGE), SlotRole.SECONDARY, preferMuscle = Muscle.GLUTES, tag = "glute"), Slot(listOf(KNEE_FLEXION), SlotRole.ACCESSORY, tag = "legcurl"),
        Slot(listOf(SHOULDER_ABDUCTION, CHEST_FLY), SlotRole.ACCESSORY, tag = "lateral2"), Slot(listOf(CORE_ROTATION, CORE_LATERAL, CARRY), SlotRole.CORE, tag = "core2"))

    private val UPPER_A = listOf(Slot(listOf(HORIZONTAL_PUSH), SlotRole.MAIN, tag = "hpush"), Slot(listOf(HORIZONTAL_PULL), SlotRole.MAIN, tag = "hpull"),
        Slot(listOf(VERTICAL_PUSH), SlotRole.SECONDARY, tag = "vpush"), Slot(listOf(VERTICAL_PULL), SlotRole.SECONDARY, tag = "vpull"),
        Slot(listOf(SHOULDER_ABDUCTION), SlotRole.ACCESSORY, tag = "lateral"), Slot(listOf(ELBOW_FLEXION), SlotRole.ACCESSORY, tag = "curl"),
        Slot(listOf(ELBOW_EXTENSION), SlotRole.ACCESSORY, tag = "triceps"))
    private val LOWER_A = listOf(Slot(listOf(SQUAT), SlotRole.MAIN, tag = "squat"), Slot(listOf(HINGE), SlotRole.SECONDARY, preferMuscle = Muscle.HAMSTRINGS, tag = "rdl"),
        Slot(listOf(LUNGE, SQUAT), SlotRole.SECONDARY, tag = "lunge"), Slot(listOf(KNEE_FLEXION), SlotRole.ACCESSORY, tag = "legcurl"),
        Slot(listOf(CALF_RAISE), SlotRole.ACCESSORY, tag = "calf"), Slot(listOf(CORE_ANTI_EXTENSION, CORE_FLEXION), SlotRole.CORE, tag = "core"))
    private val UPPER_B = listOf(Slot(listOf(VERTICAL_PULL), SlotRole.MAIN, tag = "vpull2"), Slot(listOf(HORIZONTAL_PUSH), SlotRole.MAIN, tag = "hpush2"),
        Slot(listOf(HORIZONTAL_PULL), SlotRole.SECONDARY, tag = "hpull2"), Slot(listOf(CHEST_FLY, HORIZONTAL_PUSH), SlotRole.ACCESSORY, tag = "fly"),
        Slot(listOf(SHOULDER_HORIZONTAL_ABDUCTION), SlotRole.ACCESSORY, tag = "rear"), Slot(listOf(ELBOW_EXTENSION), SlotRole.ACCESSORY, tag = "triceps2"),
        Slot(listOf(ELBOW_FLEXION), SlotRole.ACCESSORY, tag = "curl2"))
    private val LOWER_B = listOf(Slot(listOf(HINGE), SlotRole.MAIN, tag = "hinge_main"), Slot(listOf(SQUAT), SlotRole.SECONDARY, preferMuscle = Muscle.QUADRICEPS, tag = "squat2"),
        Slot(listOf(HIP_EXTENSION), SlotRole.SECONDARY, tag = "glute"), Slot(listOf(KNEE_EXTENSION), SlotRole.ACCESSORY, tag = "legext"),
        Slot(listOf(KNEE_FLEXION), SlotRole.ACCESSORY, tag = "legcurl2"), Slot(listOf(CALF_RAISE), SlotRole.ACCESSORY, tag = "calf2"),
        Slot(listOf(CORE_ROTATION, CORE_LATERAL, CARRY), SlotRole.CORE, tag = "core2"))

    private val PUSH = listOf(Slot(listOf(HORIZONTAL_PUSH), SlotRole.MAIN, tag = "hpush"), Slot(listOf(VERTICAL_PUSH), SlotRole.SECONDARY, tag = "vpush"),
        Slot(listOf(HORIZONTAL_PUSH), SlotRole.SECONDARY, tag = "hpush2"), Slot(listOf(CHEST_FLY), SlotRole.ACCESSORY, tag = "fly"),
        Slot(listOf(SHOULDER_ABDUCTION), SlotRole.ACCESSORY, tag = "lateral"), Slot(listOf(ELBOW_EXTENSION), SlotRole.ACCESSORY, tag = "triceps"))
    private val PULL = listOf(Slot(listOf(VERTICAL_PULL), SlotRole.MAIN, tag = "vpull"), Slot(listOf(HORIZONTAL_PULL), SlotRole.SECONDARY, tag = "hpull"),
        Slot(listOf(HORIZONTAL_PULL, VERTICAL_PULL), SlotRole.SECONDARY, tag = "hpull2"), Slot(listOf(SHOULDER_HORIZONTAL_ABDUCTION), SlotRole.ACCESSORY, tag = "rear"),
        Slot(listOf(ELBOW_FLEXION), SlotRole.ACCESSORY, tag = "curl"), Slot(listOf(SHRUG, ELBOW_FLEXION), SlotRole.ACCESSORY, tag = "shrug"))
    private val LEGS = listOf(Slot(listOf(SQUAT), SlotRole.MAIN, tag = "squat"), Slot(listOf(HINGE), SlotRole.SECONDARY, tag = "rdl"),
        Slot(listOf(LUNGE, SQUAT), SlotRole.SECONDARY, tag = "lunge"), Slot(listOf(KNEE_EXTENSION), SlotRole.ACCESSORY, tag = "legext"),
        Slot(listOf(KNEE_FLEXION), SlotRole.ACCESSORY, tag = "legcurl"), Slot(listOf(CALF_RAISE), SlotRole.ACCESSORY, tag = "calf"),
        Slot(listOf(CORE_ANTI_EXTENSION, CORE_FLEXION), SlotRole.CORE, tag = "core"))

    private val STRENGTH_A = listOf(Slot(listOf(SQUAT), SlotRole.MAIN, tag = "squat"), Slot(listOf(HORIZONTAL_PUSH), SlotRole.MAIN, tag = "hpush"),
        Slot(listOf(HORIZONTAL_PULL), SlotRole.SECONDARY, tag = "hpull"), Slot(listOf(ELBOW_EXTENSION), SlotRole.ACCESSORY, tag = "triceps"),
        Slot(listOf(CORE_ANTI_EXTENSION), SlotRole.CORE, tag = "core"))
    private val STRENGTH_B = listOf(Slot(listOf(HINGE), SlotRole.MAIN, tag = "hinge_main"), Slot(listOf(VERTICAL_PUSH), SlotRole.MAIN, tag = "vpush"),
        Slot(listOf(VERTICAL_PULL), SlotRole.SECONDARY, tag = "vpull"), Slot(listOf(LUNGE), SlotRole.ACCESSORY, tag = "lunge"),
        Slot(listOf(CARRY, CORE_LATERAL), SlotRole.CORE, tag = "core2"))

    private val CARDIO_DAY = listOf(Slot(listOf(CARDIO), SlotRole.CARDIO, tag = "cardio"), Slot(listOf(CORE_ANTI_EXTENSION), SlotRole.CORE, tag = "core"),
        Slot(listOf(MOBILITY), SlotRole.MOBILITY, tag = "mob1"))
    private val MOBILITY_DAY = listOf(Slot(listOf(MOBILITY), SlotRole.MOBILITY, tag = "mob1"), Slot(listOf(MOBILITY), SlotRole.MOBILITY, tag = "mob2"),
        Slot(listOf(MOBILITY), SlotRole.MOBILITY, tag = "mob3"), Slot(listOf(MOBILITY), SlotRole.MOBILITY, tag = "mob4"),
        Slot(listOf(CORE_ANTI_EXTENSION, CORE_ROTATION), SlotRole.CORE, tag = "core"), Slot(listOf(MOBILITY), SlotRole.MOBILITY, tag = "mob5"))

    data class DayDef(val name: String, val focus: String, val slots: List<Slot>)

    fun dayDefinitions(split: SplitType, days: Int): List<DayDef> = when (split) {
        SplitType.FULL_BODY, SplitType.HOME, SplitType.TRAVEL, SplitType.CUSTOM -> {
            val all = listOf(DayDef("Full Body A", "Total body", FB_A), DayDef("Full Body B", "Total body", FB_B), DayDef("Full Body C", "Total body", FB_C))
            if (days <= 2) all.take(2) else all
        }
        SplitType.UPPER_LOWER -> listOf(DayDef("Upper A", "Parte superiore", UPPER_A), DayDef("Lower A", "Gambe e core", LOWER_A),
            DayDef("Upper B", "Parte superiore", UPPER_B), DayDef("Lower B", "Gambe e glutei", LOWER_B))
        SplitType.PUSH_PULL_LEGS -> listOf(DayDef("Push", "Petto, spalle, tricipiti", PUSH), DayDef("Pull", "Schiena, bicipiti", PULL), DayDef("Legs", "Gambe", LEGS))
        SplitType.PPL_UPPER_LOWER -> listOf(DayDef("Push", "Petto, spalle, tricipiti", PUSH), DayDef("Pull", "Schiena, bicipiti", PULL),
            DayDef("Legs", "Gambe", LEGS), DayDef("Upper", "Parte superiore", UPPER_B), DayDef("Lower", "Gambe e glutei", LOWER_B))
        SplitType.STRENGTH_FOCUS -> listOf(DayDef("Forza A", "Squat e panca", STRENGTH_A), DayDef("Forza B", "Stacco e lento", STRENGTH_B),
            DayDef("Ipertrofia Upper", "Parte superiore", UPPER_B), DayDef("Ipertrofia Lower", "Gambe", LOWER_B))
        SplitType.CARDIO -> listOf(DayDef("Cardio", "Condizionamento", CARDIO_DAY))
        SplitType.MOBILITY -> listOf(DayDef("Mobilità", "Mobilità generale", MOBILITY_DAY))
    }

    /** Weekly hard-set target per muscle (docs/TRAINING_SCIENCE.md). */
    fun weeklySetTarget(profile: UserProfile): IntRange {
        val base = when (profile.experience) {
            Experience.BEGINNER -> 8..12
            Experience.INTERMEDIATE -> 10..16
            Experience.ADVANCED -> 12..20
        }
        val f = volumeFactor(profile)
        return (base.first * f).roundToInt().coerceAtLeast(3)..(base.last * f).roundToInt().coerceAtLeast(4)
    }

    /** Goal-weighted volume factor (primary goal weight 3, secondary 2, tertiary 1). */
    fun volumeFactor(profile: UserProfile): Double {
        fun f(g: Goal) = when (g) {
            Goal.HYPERTROPHY -> 1.0
            Goal.RECOMPOSITION, Goal.DEFINITION -> 0.9
            Goal.STRENGTH, Goal.FAT_LOSS, Goal.MUSCULAR_ENDURANCE, Goal.ATHLETIC -> 0.8
            Goal.GENERAL_FITNESS -> 0.7
            Goal.LONGEVITY -> 0.6
            Goal.MAINTENANCE, Goal.RETURN_TO_TRAINING, Goal.MOBILITY -> 0.5
        }
        val weighted = profile.goals.map { f(it.goal) to (4 - it.priority.coerceIn(1, 3)) }
        if (weighted.isEmpty()) return 0.7
        return weighted.sumOf { it.first * it.second } / weighted.sumOf { it.second }
    }

    fun scheme(profile: UserProfile, role: SlotRole): Scheme {
        val g = profile.primaryGoal
        val strengthSecondary = profile.goals.any { it.goal == Goal.STRENGTH && it.priority <= 2 }
        var s = when (g) {
            Goal.STRENGTH -> when (role) { SlotRole.MAIN -> Scheme(3, 6, 2, 180); SlotRole.SECONDARY -> Scheme(6, 10, 2, 150); else -> Scheme(8, 12, 2, 90) }
            Goal.HYPERTROPHY, Goal.RECOMPOSITION, Goal.DEFINITION, Goal.FAT_LOSS ->
                when (role) {
                    SlotRole.MAIN -> if (strengthSecondary) Scheme(5, 8, 2, 150) else Scheme(6, 10, 2, 150)
                    SlotRole.SECONDARY -> Scheme(8, 12, 2, 120)
                    else -> Scheme(10, 15, 1, 75)
                }
            Goal.MUSCULAR_ENDURANCE -> Scheme(12, 20, 2, 60)
            Goal.ATHLETIC -> when (role) { SlotRole.MAIN -> Scheme(4, 8, 2, 150); else -> Scheme(8, 12, 2, 90) }
            Goal.RETURN_TO_TRAINING -> Scheme(10, 15, 3, 90)
            Goal.GENERAL_FITNESS, Goal.LONGEVITY, Goal.MAINTENANCE, Goal.MOBILITY ->
                when (role) { SlotRole.MAIN -> Scheme(8, 12, 2, 120); else -> Scheme(10, 15, 2, 75) }
        }
        if (profile.experience == Experience.BEGINNER) s = s.copy(rir = s.rir + 1, repMin = maxOf(s.repMin, 6))
        if (role == SlotRole.CORE) s = s.copy(repMin = 10, repMax = 15, restSec = 60)
        return s
    }

    private fun baseSets(role: SlotRole): Int = when (role) {
        SlotRole.MAIN -> 4; SlotRole.SECONDARY -> 3; SlotRole.ACCESSORY -> 3; SlotRole.CORE -> 2; SlotRole.CARDIO -> 1; SlotRole.MOBILITY -> 2
    }

    fun weekPlans(weeks: Int): List<WeekPlan> {
        val w = weeks.coerceIn(1, 16)
        val mesoLength = when { w <= 6 -> w; w % 4 == 0 -> 4; else -> 6 }
        return (1..w).map { week ->
            val pos = (week - 1) % mesoLength + 1
            val deload = mesoLength >= 4 && pos == mesoLength
            when {
                deload -> WeekPlan(week, WeekPhase.DELOAD, rirOffset = 2, setMultiplier = 0.5, loadMultiplier = 0.9)
                pos == 1 -> WeekPlan(week, WeekPhase.ACCUMULATION, rirOffset = 1, setMultiplier = 1.0, loadMultiplier = 1.0)
                pos >= mesoLength - 1 && mesoLength >= 4 -> WeekPlan(week, WeekPhase.INTENSIFICATION, rirOffset = -1, setMultiplier = 1.0, loadMultiplier = 1.0)
                else -> WeekPlan(week, WeekPhase.ACCUMULATION, rirOffset = 0, setMultiplier = 1.0, loadMultiplier = 1.0)
            }
        }
    }

    private val STAPLES = setOf(
        "barbell_bench_press", "dumbbell_bench_press", "incline_dumbbell_press", "barbell_overhead_press", "seated_dumbbell_shoulder_press",
        "pull_up", "chin_up", "lat_pulldown_wide_grip", "barbell_bent_over_row", "barbell_back_squat", "conventional_deadlift",
        "romanian_deadlift_barbell", "barbell_hip_thrust",
    )

    private fun difficultyAllowed(e: Exercise, exp: Experience): Boolean = e.difficulty.level <= exp.level + 1 &&
        !(exp == Experience.BEGINNER && e.difficulty == Difficulty.ADVANCED)

    /** Deterministic score of an exercise for a slot (higher is better). */
    fun score(e: Exercise, slot: Slot, req: GenerationRequest, slotKey: String, usedMuscleCounts: Map<Muscle, Int>): Double {
        val p = req.profile
        var s = 0.0
        if (req.previousSelections[slotKey] == e.id) s += 100.0 // continuity across regenerations
        if (e.id in p.favoriteExercises) s += 50.0
        if (e.id in req.exercisesWithHistory) s += 20.0
        if (e.id in req.illustrated) s += 12.0
        s += (slot.patterns.size - slot.patterns.indexOf(e.pattern)) * 5.0
        when (slot.role) {
            SlotRole.MAIN -> {
                if (e.type == ExerciseType.COMPOUND) s += 30.0
                if (e.unilateral) s -= 10.0
                if (p.experience == Experience.BEGINNER) {
                    if (e.loadType in setOf(LoadType.MACHINE, LoadType.DUMBBELL, LoadType.PLATE_LOADED, LoadType.SMITH)) s += 10.0
                } else if (e.loadType == LoadType.BARBELL) s += 15.0
            }
            SlotRole.SECONDARY -> if (e.type == ExerciseType.COMPOUND) s += 15.0
            SlotRole.ACCESSORY -> { if (e.type == ExerciseType.ISOLATION) s += 10.0; if (e.loadType == LoadType.CABLE || e.loadType == LoadType.MACHINE) s += 5.0 }
            else -> {}
        }
        if (p.prefersMachines && e.loadType in setOf(LoadType.MACHINE, LoadType.CABLE, LoadType.PLATE_LOADED)) s += 12.0
        slot.preferMuscle?.let { if (it in e.primaryMuscles) s += 15.0 }
        s += e.primaryMuscles.count { it in p.priorityMuscles } * 8.0
        s -= e.primaryMuscles.sumOf { usedMuscleCounts[it] ?: 0 } * 2.0
        s -= (e.difficulty.level - p.experience.level).coerceAtLeast(0) * 8.0
        // Prefer joint-friendly options for areas with mild limitations.
        p.activeLimitations.forEach { l -> s -= e.stressOn(l.area) * 15.0 }
        s -= e.jointStress.values.sum() * 0.3
        // With a loaded-gym setup, bands and unloaded variants are fallbacks: they cannot be progressed in small steps.
        val equippedGym = req.availableEquipment.any { it == Equipment.BARBELL || it == Equipment.CABLE || it == Equipment.MACHINE || it == Equipment.DUMBBELL }
        if (equippedGym && slot.role != SlotRole.CORE) {
            if (e.loadType == LoadType.BAND) s -= 25.0
            if (e.loadType == LoadType.BODYWEIGHT && slot.role != SlotRole.MAIN && e.type != ExerciseType.COMPOUND) s -= 5.0
            if (e.loadType == LoadType.BODYWEIGHT && e.pattern !in setOf(MovementPattern.VERTICAL_PULL, MovementPattern.HORIZONTAL_PUSH)) s -= 8.0
        }
        // Well-established reference lifts win ties in the main roles (best evidence base, easiest to progress and compare).
        if ((slot.role == SlotRole.MAIN || slot.role == SlotRole.SECONDARY) && e.id in STAPLES &&
            p.activeLimitations.none { e.stressOn(it.area) >= 2 }) s += 8.0
        // Variants far below the user's level (e.g. wall push-ups for an intermediate) are not a real training stimulus.
        if (slot.role != SlotRole.CORE) s -= (p.experience.level - e.difficulty.level).coerceAtLeast(0) *
            (if (e.loadType == LoadType.BODYWEIGHT || e.loadType == LoadType.BAND) 6.0 else 1.0)
        if (e.custom) s -= 5.0
        return s
    }

    fun candidates(slot: Slot, req: GenerationRequest, library: ExerciseLibrary, safety: SafetyAssessment): List<Exercise> =
        library.all.filter { e ->
            e.pattern in slot.patterns && e.isAvailableWith(req.availableEquipment) && e.id !in req.profile.excludedExercises &&
                safety.allows(e) && difficultyAllowed(e, req.profile.experience) &&
                when (slot.role) {
                    SlotRole.CARDIO -> e.type == ExerciseType.CARDIO
                    SlotRole.MOBILITY -> e.type == ExerciseType.MOBILITY
                    else -> e.type != ExerciseType.CARDIO && e.type != ExerciseType.MOBILITY && e.type != ExerciseType.PLYOMETRIC
                }
        }

    fun generate(req: GenerationRequest, library: ExerciseLibrary): Program {
        val p = req.profile
        val safety = req.safety ?: SafetyEngine.assess(p.limitations)
        val split = req.splitOverride ?: chooseSplit(p, req.availableEquipment)
        val defs = dayDefinitions(split, p.daysPerWeek)
        val rationale = mutableListOf<String>()
        rationale += "Struttura ${split.labelIt}: scelta per ${p.daysPerWeek} giorni a settimana, obiettivo \"${p.primaryGoal.labelIt}\" e livello ${p.experience.labelIt.lowercase()}."
        val target = weeklySetTarget(p)
        rationale += "Volume indicativo: ${target.first}-${target.last} serie allenanti a settimana per gruppo muscolare principale."
        if (p.activeLimitations.isNotEmpty()) rationale += "Limitazioni considerate: " +
            p.activeLimitations.joinToString { "${it.area.labelIt} (${it.side.labelIt}, ${it.severity.labelIt.lowercase()})" } +
            ". Gli esercizi che sollecitano molto queste zone sono esclusi o penalizzati."
        val factor = volumeFactor(p)
        val used = mutableMapOf<Muscle, Int>()
        val usedIds = mutableSetOf<String>()
        val templates = defs.mapIndexed { dayIdx, def ->
            val dayUsed = mutableSetOf<String>()
            val planned = mutableListOf<PlannedExercise>()
            def.slots.forEachIndexed { slotIdx, slot ->
                val key = "${def.name}#${slot.tag.ifEmpty { slotIdx.toString() }}"
                val cands = candidates(slot, req, library, safety).filter { it.id !in dayUsed }
                if (cands.isEmpty()) return@forEachIndexed
                val chosen = cands.sortedWith(
                    compareByDescending<Exercise> { score(it, slot, req, key, used) - (if (it.id in usedIds) 6.0 else 0.0) }.thenBy { it.id },
                ).first()
                dayUsed += chosen.id
                usedIds += chosen.id
                chosen.primaryMuscles.forEach { used[it] = (used[it] ?: 0) + 1 }
                val sch = if (chosen.isTimed) Scheme(chosen.defaultRepMin, chosen.defaultRepMax, 2, if (slot.role == SlotRole.MOBILITY) 20 else 60)
                else scheme(p, slot.role)
                val sets = when (slot.role) {
                    SlotRole.CARDIO -> 1
                    SlotRole.MOBILITY -> 2
                    else -> {
                        var n = (baseSets(slot.role) * (0.6 + 0.4 * factor / 1.0)).roundToInt().coerceIn(2, 5)
                        if (chosen.primaryMuscles.any { it in p.priorityMuscles }) n = (n + 1).coerceAtMost(5)
                        n
                    }
                }
                val alternatives = cands.filter { it.id != chosen.id }
                    .sortedWith(compareByDescending<Exercise> { score(it, slot, req, key, used) }.thenBy { it.id }).take(3).map { it.id }
                planned += PlannedExercise(
                    exerciseId = chosen.id, order = planned.size, role = slot.role, sets = sets,
                    repMin = sch.repMin, repMax = sch.repMax, targetRir = sch.rir, restSeconds = sch.restSec,
                    warmupSets = if (slot.role == SlotRole.MAIN && chosen.logging == com.fitpilot.engine.model.LoggingMode.WEIGHT_REPS) 2 else 0,
                    rationale = explain(chosen, slot, p, req, key), alternatives = alternatives, slotKey = key,
                )
            }
            WorkoutTemplate(dayIdx, def.name, def.focus, fitToDuration(planned, p.sessionMinutes))
        }.let { addCardioIfRequested(it, p, req, library, safety) }

        val weekly = weeklySetsPerMuscle(templates, library, p.daysPerWeek)
        Muscle.TRACKED.forEach { m ->
            val v = weekly[m] ?: 0.0
            if (v < target.first * 0.5 && (m in p.priorityMuscles)) rationale += "${m.labelIt}: volume sotto il minimo indicativo (${v.roundToInt()} serie); valuta più tempo o un giorno in più."
        }
        val weeks = req.weeks.coerceIn(1, 16)
        return Program(
            name = "${split.labelIt} · ${p.primaryGoal.labelIt}",
            split = split, weeks = weeks, daysPerWeek = p.daysPerWeek, templates = templates,
            weekPlans = weekPlans(weeks), rationale = rationale, weeklySetsPerMuscle = weekly,
        )
    }

    private fun addCardioIfRequested(templates: List<WorkoutTemplate>, p: UserProfile, req: GenerationRequest, lib: ExerciseLibrary, safety: SafetyAssessment): List<WorkoutTemplate> {
        val wantsCardio = p.includeCardio || p.goals.any { (it.goal == Goal.FAT_LOSS || it.goal == Goal.LONGEVITY) && it.priority <= 2 }
        if (!wantsCardio) return templates
        val slot = Slot(listOf(CARDIO), SlotRole.CARDIO)
        val cardio = candidates(slot, req, lib, safety).sortedWith(compareBy<Exercise> { it.jointStress.values.sum() }.thenBy { it.id }).firstOrNull()
            ?: return templates
        return templates.map { t ->
            if (t.estimatedMinutes() + 12 > p.sessionMinutes) t
            else t.copy(exercises = t.exercises + PlannedExercise(cardio.id, t.exercises.size, SlotRole.CARDIO, 1, 10, 15, 3, 0,
                rationale = "Cardio a bassa intensità a fine seduta per salute cardiovascolare e dispendio energetico, senza interferire con la forza."))
        }
    }

    fun explain(e: Exercise, slot: Slot, p: UserProfile, req: GenerationRequest, key: String): String {
        val parts = mutableListOf<String>()
        parts += when (slot.role) {
            SlotRole.MAIN -> "Esercizio principale della seduta (${e.pattern.labelIt.lowercase()})"
            SlotRole.SECONDARY -> "Esercizio complementare (${e.pattern.labelIt.lowercase()})"
            SlotRole.ACCESSORY -> "Esercizio di rifinitura per ${e.primaryMuscles.joinToString { it.labelIt.lowercase() }}"
            SlotRole.CORE -> "Lavoro sul core"
            SlotRole.CARDIO -> "Condizionamento cardiovascolare"
            SlotRole.MOBILITY -> "Mobilità generale"
        }
        if (req.previousSelections[key] == e.id) parts += "mantenuto dal programma precedente per seguire i progressi"
        if (e.id in p.favoriteExercises) parts += "tra i tuoi preferiti"
        if (e.id in req.exercisesWithHistory) parts += "hai già uno storico"
        if (e.primaryMuscles.any { it in p.priorityMuscles }) parts += "allena un muscolo prioritario"
        if (p.activeLimitations.isNotEmpty() && p.activeLimitations.all { e.stressOn(it.area) == 0 }) parts += "non sollecita le zone che hai segnalato"
        return parts.joinToString(", ") + "."
    }

    /** Trims accessories, then sets, until the session fits the available minutes. Main lifts are kept. */
    fun fitToDuration(list: List<PlannedExercise>, minutes: Int): List<PlannedExercise> {
        var cur = list.toMutableList()
        fun total() = DurationEstimator.minutes(cur)
        val removable = listOf(SlotRole.CARDIO, SlotRole.MOBILITY, SlotRole.CORE, SlotRole.ACCESSORY, SlotRole.SECONDARY)
        // 1. shorten rests of accessories
        while (total() > minutes) {
            // reduce sets of the largest-set accessory first
            val idx = cur.indices.filter { cur[it].role != SlotRole.MAIN && cur[it].sets > 2 }.maxByOrNull { cur[it].sets }
            if (idx != null) { cur[idx] = cur[idx].copy(sets = cur[idx].sets - 1); continue }
            val drop = removable.firstNotNullOfOrNull { role -> cur.lastOrNull { it.role == role } }
            if (drop != null && cur.size > 2) { cur.remove(drop); continue }
            val main = cur.indices.filter { cur[it].sets > 2 }.maxByOrNull { cur[it].sets }
            if (main != null) { cur[main] = cur[main].copy(sets = cur[main].sets - 1); continue }
            break
        }
        cur = cur.mapIndexed { i, e -> e.copy(order = i) }.toMutableList()
        return cur
    }

    /**
     * Adapts a single session to "today I only have N minutes", keeping the priorities:
     * main lifts first, supersets for accessories when time is short, rests shortened within safe limits.
     */
    fun adaptToMinutes(list: List<PlannedExercise>, minutes: Int): List<PlannedExercise> {
        if (DurationEstimator.minutes(list) <= minutes) return list
        var adapted = list.map { e ->
            if (minutes <= 45) e.copy(restSeconds = (e.restSeconds * 0.75).roundToInt().coerceAtLeast(if (e.role == SlotRole.MAIN) 120 else 60)) else e
        }
        if (minutes <= 30) {
            // pair accessories antagonistically in supersets
            var group = 1
            val acc = adapted.filter { it.role == SlotRole.ACCESSORY || it.role == SlotRole.CORE }.map { it.exerciseId }.chunked(2).filter { it.size == 2 }
            adapted = adapted.map { e ->
                val pair = acc.indexOfFirst { e.exerciseId in it }
                if (pair >= 0) e.copy(supersetGroup = pair + group) else e
            }
            group += acc.size
        }
        return fitToDuration(adapted, minutes)
    }

    fun weeklySetsPerMuscle(templates: List<WorkoutTemplate>, library: ExerciseLibrary, daysPerWeek: Int): Map<Muscle, Double> {
        if (templates.isEmpty()) return emptyMap()
        val perRotation = mutableMapOf<Muscle, Double>()
        templates.forEach { t ->
            t.exercises.forEach { pe ->
                val e = library[pe.exerciseId] ?: return@forEach
                if (!e.isResistance) return@forEach
                e.primaryMuscles.forEach { perRotation[it] = (perRotation[it] ?: 0.0) + pe.sets }
                e.secondaryMuscles.forEach { perRotation[it] = (perRotation[it] ?: 0.0) + pe.sets * 0.5 }
            }
        }
        val scale = daysPerWeek.toDouble() / templates.size
        return perRotation.mapValues { (it.value * scale * 10).roundToInt() / 10.0 }
    }
}
