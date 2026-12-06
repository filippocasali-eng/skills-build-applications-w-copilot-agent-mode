package com.fitpilot.engine

import com.fitpilot.engine.TestData.library
import com.fitpilot.engine.TestData.profile
import com.fitpilot.engine.library.ExerciseParseException
import com.fitpilot.engine.library.ExerciseParser
import com.fitpilot.engine.library.TextNormalizer
import com.fitpilot.engine.model.*
import com.fitpilot.engine.safety.AreaRestriction
import com.fitpilot.engine.safety.PainReport
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.safety.SafetyEngine
import com.fitpilot.engine.safety.SystemicSymptoms
import com.fitpilot.engine.swap.SwapEngine
import com.fitpilot.engine.swap.SwapReason
import com.fitpilot.engine.training.GenerationRequest
import com.fitpilot.engine.training.TrainingEngine
import org.junit.Assert.*
import org.junit.Test

class ExerciseLibraryTest {
    @Test fun databaseHasAtLeast300DistinctValidExercises() {
        assertTrue("found ${library.size}", library.size >= 300)
        assertEquals(library.size, library.all.map { it.id }.toSet().size)
        assertEquals(library.size, library.all.map { it.nameIt.lowercase() }.toSet().size)
        library.all.forEach { e ->
            assertTrue(e.id, e.instructions.size >= 3)
            assertTrue(e.id, e.commonMistakes.isNotEmpty())
            assertTrue(e.id, e.safety.isNotBlank())
            assertTrue(e.id, e.primaryMuscles.isNotEmpty())
            assertTrue(e.id, e.defaultRepMin <= e.defaultRepMax)
        }
    }

    @Test fun coversAllMainMusclesAndEquipment() {
        listOf(Muscle.CHEST, Muscle.LATS, Muscle.QUADRICEPS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.SIDE_DELTS, Muscle.BICEPS,
            Muscle.TRICEPS, Muscle.CALVES, Muscle.ABS).forEach { assertTrue(it.name, library.byMuscle(it).size >= 3) }
        listOf(Equipment.BARBELL, Equipment.DUMBBELL, Equipment.CABLE, Equipment.MACHINE, Equipment.KETTLEBELL, Equipment.RESISTANCE_BAND).forEach {
            assertTrue(it.name, library.byEquipment(it).isNotEmpty())
        }
        assertTrue(library.byPattern(MovementPattern.CARDIO).isNotEmpty())
        assertTrue(library.byPattern(MovementPattern.MOBILITY).isNotEmpty())
    }

    @Test fun searchIsAccentAndCaseInsensitive() {
        assertTrue(library.search("panca").isNotEmpty())
        assertTrue(library.search("SQUAT").any { it.id.contains("squat") })
        assertEquals(library.search("").size, 50)
        assertTrue(library.search("xyzxyz").isEmpty())
        assertEquals("e piu facile", TextNormalizer.normalize("È più   facile!"))
    }

    @Test fun bestMatchFindsEnglishNames() {
        val bench = library.all.first { it.pattern == MovementPattern.HORIZONTAL_PUSH && it.loadType == LoadType.BARBELL }
        assertEquals(bench.id, library.bestMatch(bench.nameEn)?.id)
        assertNull(library.bestMatch(""))
        assertNull(library.bestMatch("zzzz qqqq"))
    }

    @Test fun parserRejectsInvalidData() {
        val bad = """[{"id":"x","nameIt":"X","nameEn":"X","primaryMuscles":["NOPE"],"pattern":"SQUAT","equipment":["NONE"],"difficulty":"BEGINNER","type":"COMPOUND","logging":"WEIGHT_REPS","loadType":"NONE"}]"""
        assertThrows(ExerciseParseException::class.java) { ExerciseParser.parseArray(bad) }
        val range = bad.replace("NOPE", "CHEST").replace("\"loadType\":\"NONE\"", "\"loadType\":\"NONE\",\"defaultRepRange\":[10,5]")
        assertThrows(ExerciseParseException::class.java) { ExerciseParser.parseArray(range) }
        val noMuscle = bad.replace("[\"NOPE\"]", "[]")
        assertThrows(ExerciseParseException::class.java) { ExerciseParser.parseArray(noMuscle) }
    }

    @Test fun jsonRoundTrip() {
        val e = library.all.first()
        assertEquals(e, ExerciseParser.toDomain(ExerciseParser.toJson(e)))
    }

    @Test fun availabilityIgnoresNoneAndMat() {
        val e = TestData.ex(equipment = setOf(Equipment.NONE, Equipment.MAT))
        assertTrue(e.isAvailableWith(emptySet()))
        assertFalse(TestData.ex().isAvailableWith(setOf(Equipment.DUMBBELL)))
    }
}

class SafetyEngineTest {
    private val shoulderPress = TestData.ex(stress = mapOf(BodyArea.SHOULDER to 2))
    private val mildShoulder = TestData.ex(id = "mild", stress = mapOf(BodyArea.SHOULDER to 1))
    private val legs = TestData.ex(id = "legs", stress = mapOf(BodyArea.KNEE to 1))

    @Test fun mildLimitationExcludesHighStressOnly() {
        val s = SafetyEngine.assess(listOf(Limitation(BodyArea.SHOULDER, Side.RIGHT, LimitationSeverity.MILD)))
        assertFalse(s.allows(shoulderPress))
        assertTrue(s.allows(mildShoulder))
        assertTrue(s.allows(legs))
        assertTrue(s.freezesProgression(mildShoulder))
        assertFalse(s.freezesProgression(legs))
    }

    @Test fun moderateLimitationExcludesAnyStress() {
        val s = SafetyEngine.assess(listOf(Limitation(BodyArea.SHOULDER, severity = LimitationSeverity.MODERATE)))
        assertFalse(s.allows(mildShoulder))
        assertEquals(AreaRestriction.AVOID_ANY_STRESS, s.restrictionFor(BodyArea.SHOULDER))
        val inactive = SafetyEngine.assess(listOf(Limitation(BodyArea.SHOULDER, severity = LimitationSeverity.SEVERE, active = false)))
        assertTrue(inactive.allows(shoulderPress))
    }

    @Test fun redFlagsBlockAreaAndAskForCare() {
        listOf(PainReport(BodyArea.SHOULDER, 8), PainReport(BodyArea.SHOULDER, 3, nightPain = true),
            PainReport(BodyArea.SHOULDER, 3, weaknessOrNumbness = true), PainReport(BodyArea.SHOULDER, 2, persistentDays = 20),
            PainReport(BodyArea.SHOULDER, 2, swellingOrTrauma = true)).forEach { p ->
            val s = SafetyEngine.assess(emptyList(), listOf(p))
            assertEquals(AreaRestriction.BLOCKED_SEEK_CARE, s.restrictionFor(BodyArea.SHOULDER))
            assertTrue(s.seekCare)
            assertFalse(s.allows(mildShoulder))
            assertTrue(s.allows(legs))
            assertTrue(s.messages.any { it.contains("professionista sanitario") })
        }
    }

    @Test fun moderateAndMildPain() {
        val m = SafetyEngine.assess(emptyList(), listOf(PainReport(BodyArea.KNEE, 5)))
        assertEquals(AreaRestriction.AVOID_ANY_STRESS, m.restrictionFor(BodyArea.KNEE))
        assertFalse(m.seekCare)
        val l = SafetyEngine.assess(emptyList(), listOf(PainReport(BodyArea.KNEE, 2)))
        assertEquals(AreaRestriction.AVOID_HIGH_STRESS, l.restrictionFor(BodyArea.KNEE))
        val zero = SafetyEngine.assess(emptyList(), listOf(PainReport(BodyArea.KNEE, 0)))
        assertEquals(AreaRestriction.NONE, zero.restrictionFor(BodyArea.KNEE))
    }

    @Test fun painDoesNotLoosenLimitation() {
        val s = SafetyEngine.assess(listOf(Limitation(BodyArea.KNEE, severity = LimitationSeverity.MODERATE)), listOf(PainReport(BodyArea.KNEE, 1)))
        assertEquals(AreaRestriction.AVOID_ANY_STRESS, s.restrictionFor(BodyArea.KNEE))
    }

    @Test fun systemicSymptomsBlockEverything() {
        val s = SafetyEngine.assess(emptyList(), systemic = SystemicSymptoms(chestPain = true))
        assertTrue(s.blockAllTraining)
        assertFalse(s.allows(legs))
        assertTrue(s.messages.first().contains("112"))
        assertTrue(s.freezesProgression(legs))
        val ill = SafetyEngine.assess(emptyList(), systemic = SystemicSymptoms(feverOrIllness = true))
        assertTrue(ill.blockAllTraining)
        assertFalse(ill.seekCare)
    }
}

class TrainingEngineTest {
    private val gym = Equipment.COMMERCIAL_GYM

    private fun gen(p: UserProfile, eq: Set<Equipment> = gym, weeks: Int = 8, prev: Map<String, String> = emptyMap(), split: SplitType? = null) =
        TrainingEngine.generate(GenerationRequest(p, eq, weeks, split, prev), library)

    @Test fun splitSelection() {
        assertEquals(SplitType.FULL_BODY, TrainingEngine.chooseSplit(profile(days = 3), gym))
        assertEquals(SplitType.UPPER_LOWER, TrainingEngine.chooseSplit(profile(days = 4), gym))
        assertEquals(SplitType.STRENGTH_FOCUS, TrainingEngine.chooseSplit(profile(days = 4, goal = Goal.STRENGTH), gym))
        assertEquals(SplitType.PPL_UPPER_LOWER, TrainingEngine.chooseSplit(profile(days = 5), gym))
        assertEquals(SplitType.UPPER_LOWER, TrainingEngine.chooseSplit(profile(days = 5, exp = Experience.BEGINNER), gym))
        assertEquals(SplitType.PUSH_PULL_LEGS, TrainingEngine.chooseSplit(profile(days = 6), gym))
        assertEquals(SplitType.UPPER_LOWER, TrainingEngine.chooseSplit(profile(days = 6, exp = Experience.BEGINNER), gym))
        assertEquals(SplitType.HOME, TrainingEngine.chooseSplit(profile(days = 3), Equipment.HOME_BASIC))
        assertEquals(SplitType.TRAVEL, TrainingEngine.chooseSplit(profile(days = 3), Equipment.TRAVEL))
        assertEquals(SplitType.MOBILITY, TrainingEngine.chooseSplit(profile(goal = Goal.MOBILITY), gym))
        assertEquals(SplitType.FULL_BODY, TrainingEngine.chooseSplit(profile(days = 5, goal = Goal.RETURN_TO_TRAINING), gym))
    }

    @Test fun generatesCompleteDeterministicProgram() {
        val p = profile(days = 4)
        val a = gen(p); val b = gen(p)
        assertEquals(a, b)
        assertEquals(4, a.templates.size)
        a.templates.forEach { t ->
            assertTrue(t.name, t.exercises.size >= 4)
            assertTrue("${t.name} ${t.estimatedMinutes()}", t.estimatedMinutes() <= 60)
            assertEquals(t.exercises.size, t.exercises.map { it.exerciseId }.toSet().size)
            t.exercises.forEach { pe ->
                assertNotNull(library[pe.exerciseId])
                assertTrue(pe.rationale.isNotBlank())
                assertTrue(pe.sets in 1..5)
                assertTrue(pe.repMin <= pe.repMax)
            }
        }
        assertTrue(a.rationale.isNotEmpty())
        assertTrue(a.templates.flatMap { it.exercises }.all { it.slotKey.contains("#") })
        assertEquals(8, a.weekPlans.size)
        assertTrue(a.weeklySetsPerMuscle[Muscle.CHEST]!! > 0)
    }

    @Test fun allSplitsAndBlockLengths() {
        SplitType.entries.forEach { s ->
            val prog = gen(profile(days = 4), split = s)
            assertTrue(s.name, prog.templates.isNotEmpty())
            assertTrue(s.name, prog.templates.all { it.exercises.isNotEmpty() })
        }
        TrainingEngine.SUPPORTED_WEEKS.forEach { w -> assertEquals(w, gen(profile(), weeks = w).weekPlans.size) }
    }

    @Test fun shoulderLimitationExcludesHighShoulderStress() {
        val p = profile(days = 4, limitations = listOf(Limitation(BodyArea.SHOULDER, Side.RIGHT, LimitationSeverity.MILD)))
        val prog = gen(p)
        prog.templates.flatMap { it.exercises }.forEach { assertTrue(it.exerciseId, library.require(it.exerciseId).stressOn(BodyArea.SHOULDER) < 2) }
        assertTrue(prog.rationale.any { it.contains("Spalla") })
    }

    @Test fun homeAndTravelUseOnlyAvailableEquipment() {
        listOf(Equipment.HOME_BASIC, Equipment.TRAVEL).forEach { eq ->
            val prog = gen(profile(days = 3), eq)
            prog.templates.flatMap { it.exercises }.forEach { assertTrue(it.exerciseId, library.require(it.exerciseId).isAvailableWith(eq)) }
        }
    }

    @Test fun excludedAndFavoriteExercisesAreRespected() {
        val base = gen(profile(days = 4))
        val first = base.templates.first().exercises.first().exerciseId
        val excluded = gen(profile(days = 4).copy(excludedExercises = setOf(first)))
        assertTrue(excluded.templates.flatMap { it.exercises }.none { it.exerciseId == first })
        val alt = base.templates.first().exercises.first().alternatives.first()
        val fav = gen(profile(days = 4).copy(favoriteExercises = setOf(alt)))
        assertTrue(fav.templates.flatMap { it.exercises }.any { it.exerciseId == alt })
    }

    @Test fun continuityKeepsPreviousSelections() {
        val p = profile(days = 4)
        val base = gen(p)
        val alt = base.templates.first().exercises.first().alternatives.first()
        val prev = mapOf("Upper A#hpush" to alt)
        val regenerated = gen(p, prev = prev)
        assertEquals(alt, regenerated.templates.first().exercises.first().exerciseId)
        assertTrue(regenerated.templates.first().exercises.first().rationale.contains("mantenuto"))
    }

    @Test fun goalsChangeSchemes() {
        val strength = TrainingEngine.scheme(profile(goal = Goal.STRENGTH), SlotRole.MAIN)
        val hyper = TrainingEngine.scheme(profile(goal = Goal.HYPERTROPHY).copy(goals = listOf(GoalPriority(Goal.HYPERTROPHY))), SlotRole.MAIN)
        val endurance = TrainingEngine.scheme(profile(goal = Goal.MUSCULAR_ENDURANCE), SlotRole.ACCESSORY)
        assertTrue(strength.repMax < hyper.repMax)
        assertTrue(strength.restSec > endurance.restSec)
        assertTrue(endurance.repMin >= 12)
        val beginner = TrainingEngine.scheme(profile(goal = Goal.HYPERTROPHY, exp = Experience.BEGINNER), SlotRole.MAIN)
        assertTrue(beginner.rir >= 3)
        Goal.entries.forEach { g -> SlotRole.entries.forEach { r -> val s = TrainingEngine.scheme(profile(goal = g), r); assertTrue(s.repMin <= s.repMax) } }
        assertTrue(TrainingEngine.volumeFactor(profile(goal = Goal.HYPERTROPHY)) > TrainingEngine.volumeFactor(profile(goal = Goal.MAINTENANCE)))
        assertTrue(TrainingEngine.weeklySetTarget(profile(exp = Experience.ADVANCED)).last > TrainingEngine.weeklySetTarget(profile(exp = Experience.BEGINNER)).last)
    }

    @Test fun weekPlansIncludeDeloads() {
        val w8 = TrainingEngine.weekPlans(8)
        assertEquals(listOf(4, 8), w8.filter { it.phase == WeekPhase.DELOAD }.map { it.week })
        val w6 = TrainingEngine.weekPlans(6)
        assertEquals(listOf(6), w6.filter { it.phase == WeekPhase.DELOAD }.map { it.week })
        val w12 = TrainingEngine.weekPlans(12)
        assertEquals(3, w12.count { it.phase == WeekPhase.DELOAD })
        assertTrue(TrainingEngine.weekPlans(2).none { it.phase == WeekPhase.DELOAD })
        assertTrue(TrainingEngine.weekPlans(10).any { it.phase == WeekPhase.DELOAD })
    }

    @Test fun durationAdaptation() {
        val t = gen(profile(days = 4, minutes = 90)).templates.first()
        listOf(20, 30, 45, 60).forEach { m ->
            val adapted = TrainingEngine.adaptToMinutes(t.exercises, m)
            assertTrue("$m -> ${com.fitpilot.engine.model.DurationEstimator.minutes(adapted)}", com.fitpilot.engine.model.DurationEstimator.minutes(adapted) <= m + 5)
            assertTrue(adapted.any { it.role == SlotRole.MAIN })
        }
        assertEquals(t.exercises, TrainingEngine.adaptToMinutes(t.exercises, 300))
        assertTrue(TrainingEngine.adaptToMinutes(t.exercises, 30).any { it.supersetGroup != null } || TrainingEngine.adaptToMinutes(t.exercises, 30).size <= 3)
    }

    @Test fun cardioAddedForFatLoss() {
        val p = profile(days = 3, goal = Goal.FAT_LOSS, minutes = 90)
        val prog = gen(p)
        assertTrue(prog.templates.any { t -> t.exercises.any { it.role == SlotRole.CARDIO } })
    }

    @Test fun beginnersGetNoAdvancedExercises() {
        val prog = gen(profile(days = 3, exp = Experience.BEGINNER))
        prog.templates.flatMap { it.exercises }.forEach { assertNotEquals(Difficulty.ADVANCED, library.require(it.exerciseId).difficulty) }
    }

    @Test fun blockedSafetyProducesNoBlockedExercises() {
        val safety = SafetyEngine.assess(emptyList(), listOf(PainReport(BodyArea.KNEE, 8)))
        val prog = TrainingEngine.generate(GenerationRequest(profile(days = 4), gym, safety = safety), library)
        prog.templates.flatMap { it.exercises }.forEach { assertEquals(it.exerciseId, 0, library.require(it.exerciseId).stressOn(BodyArea.KNEE)) }
    }
}

class SwapEngineTest {
    private val gym = Equipment.COMMERCIAL_GYM
    private val legPress = library.all.first { Equipment.LEG_PRESS in it.equipment }
    private val benchBarbell = library.all.first { it.pattern == MovementPattern.HORIZONTAL_PUSH && it.loadType == LoadType.BARBELL }

    @Test fun machineBusyAvoidsSameStation() {
        val r = SwapEngine.alternatives(legPress, SwapReason.MACHINE_BUSY, library, gym)
        assertTrue(r.candidates.isNotEmpty())
        r.candidates.forEach { assertFalse(Equipment.LEG_PRESS in it.exercise.equipment) }
        assertTrue(r.candidates.all { (it.exercise.primaryMuscles intersect legPress.primaryMuscles).isNotEmpty() || it.exercise.pattern == legPress.pattern })
    }

    @Test fun equipmentMissing() {
        val r = SwapEngine.alternatives(benchBarbell, SwapReason.EQUIPMENT_MISSING, library, gym)
        r.candidates.forEach { assertFalse(Equipment.BARBELL in it.exercise.equipment) }
        assertNull(r.message)
    }

    @Test fun painExcludesSameAreaStress() {
        val r = SwapEngine.alternatives(benchBarbell, SwapReason.PAIN, library, gym)
        val areas = benchBarbell.jointStress.filterValues { it > 0 }.keys
        r.candidates.forEach { c -> areas.forEach { a -> assertEquals(0, c.exercise.stressOn(a)) } }
        assertNotNull(r.message)
        val explicit = SwapEngine.alternatives(legPress, SwapReason.PAIN, library, gym, painArea = BodyArea.KNEE)
        explicit.candidates.forEach { assertEquals(0, it.exercise.stressOn(BodyArea.KNEE)) }
    }

    @Test fun painWithNoSafeOptionSaysSkip() {
        val r = SwapEngine.alternatives(benchBarbell, SwapReason.PAIN, library, setOf(Equipment.BARBELL, Equipment.BENCH), painArea = BodyArea.SHOULDER)
        if (r.candidates.isEmpty()) assertTrue(r.message!!.contains("salta"))
        val none = SwapEngine.alternatives(benchBarbell, SwapReason.DISLIKED, library, emptySet())
        none.candidates.forEach { assertTrue(it.exercise.isAvailableWith(emptySet())) }
    }

    @Test fun otherReasonsProduceRankedDeterministicLists() {
        SwapReason.entries.forEach { reason ->
            val a = SwapEngine.alternatives(benchBarbell, reason, library, gym)
            val b = SwapEngine.alternatives(benchBarbell, reason, library, gym)
            assertEquals(a.candidates.map { it.exercise.id }, b.candidates.map { it.exercise.id })
            assertEquals(a.candidates.sortedByDescending { it.score }.map { it.score }, a.candidates.map { it.score })
            assertTrue(a.candidates.none { it.exercise.id == benchBarbell.id })
        }
        val easier = SwapEngine.alternatives(benchBarbell, SwapReason.TOO_DIFFICULT, library, gym)
        easier.candidates.forEach { assertTrue(it.exercise.difficulty.level <= benchBarbell.difficulty.level) }
    }

    @Test fun respectsSafetyAndExclusionsAndHistory() {
        val safety = SafetyAssessment(false, mapOf(BodyArea.SHOULDER to AreaRestriction.AVOID_ANY_STRESS), emptyList(), false)
        val r = SwapEngine.alternatives(benchBarbell, SwapReason.DISLIKED, library, gym, safety = safety)
        r.candidates.forEach { assertEquals(0, it.exercise.stressOn(BodyArea.SHOULDER)) }
        val first = SwapEngine.alternatives(benchBarbell, SwapReason.DISLIKED, library, gym).candidates.first().exercise.id
        assertTrue(SwapEngine.alternatives(benchBarbell, SwapReason.DISLIKED, library, gym, excluded = setOf(first)).candidates.none { it.exercise.id == first })
        val last = SwapEngine.alternatives(benchBarbell, SwapReason.DISLIKED, library, gym, limit = 50).candidates.last().exercise.id
        val boosted = SwapEngine.alternatives(benchBarbell, SwapReason.DISLIKED, library, gym, withHistory = setOf(last), limit = 50)
        assertTrue(boosted.candidates.first { it.exercise.id == last }.why.contains("storico"))
    }

    @Test fun cardioSwapsToCardio() {
        val cardio = library.byPattern(MovementPattern.CARDIO).first()
        SwapEngine.alternatives(cardio, SwapReason.MACHINE_BUSY, library, gym).candidates.forEach { assertEquals(ExerciseType.CARDIO, it.exercise.type) }
        val mob = library.byPattern(MovementPattern.MOBILITY).first()
        SwapEngine.alternatives(mob, SwapReason.DISLIKED, library, gym).candidates.forEach { assertEquals(ExerciseType.MOBILITY, it.exercise.type) }
    }
}
