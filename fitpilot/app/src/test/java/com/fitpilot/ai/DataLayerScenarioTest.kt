package com.fitpilot.ai

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fitpilot.ai.data.*
import com.fitpilot.ai.data.db.AppDatabase
import com.fitpilot.ai.features.backup.BackupManager
import com.fitpilot.ai.features.nutrition.NutritionRepository
import com.fitpilot.ai.features.security.SecretStore
import com.fitpilot.engine.model.*
import com.fitpilot.engine.safety.SafetyAssessment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * End-to-end data-layer scenario on an in-memory Room database with SYNTHETIC data only.
 * Kept in one test method because DataStore allows a single active instance per file and process.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class DataLayerScenarioTest {

    @Test
    fun fullScenario() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val db = AppDatabase.build(ctx, inMemory = true)
        val settings = SettingsStore(ctx)
        val repo = FitRepository(ctx, db, settings)
        repo.seedIfNeeded()
        val lib = repo.library.value
        assertTrue("exercise library seeded (>=300)", lib.all.size >= 300)
        assertTrue("food db seeded", db.nutrition().foods().size >= 150)

        // Onboarding → profile + program + schedule
        val pid = repo.createProfile(ProfileDraft(name = "Test", age = 30, heightCm = 180.0, weightKg = 80.0, daysPerWeek = 3, preferredDays = setOf(1, 3, 5),
            goals = listOf(GoalPriority(Goal.RECOMPOSITION, 1), GoalPriority(Goal.STRENGTH, 2)),
            limitations = listOf(Limitation(BodyArea.SHOULDER, Side.RIGHT, LimitationSeverity.MILD))))
        assertEquals(pid, settings.current().activeProfileId)
        val program = db.programs().active(pid)
        assertNotNull(program)
        assertTrue(db.programs().templates(program!!.id).isNotEmpty())
        assertTrue(db.programs().scheduled(program.id).isNotEmpty())

        // Today plan respects the shoulder limitation (no high shoulder stress exercise)
        val plan = repo.todayPlan(pid)
        assertNotNull(plan)
        assertTrue(plan!!.exercises.isNotEmpty())
        plan.exercises.forEach { pe -> assertTrue((lib[pe.exerciseId]!!.jointStress[BodyArea.SHOULDER] ?: 0) < 2) }

        // Workout: start, log, rest timestamp persisted, undo, finish
        val workouts = WorkoutManager(repo)
        val sid = workouts.start(pid, plan.template.name, plan.exercises, plan.scheduled?.id, plan.programId, repo.loadBundle(pid)!!.gym.id, false)
        assertEquals("only one active session", sid, workouts.start(pid, "Altro", plan.exercises, null, null, 0, false))
        val first = plan.exercises.first()
        assertNull("invalid set rejected", workouts.logSet(sid, first.exerciseId, 1, null, null))
        workouts.logSet(sid, first.exerciseId, 1, 40.0, 10, rir = 2, restSeconds = 90)
        val active = db.workouts().get(sid)!!
        assertNotNull("rest end persisted as timestamp", active.restEndsAt)
        workouts.logSet(sid, first.exerciseId, 2, 40.0, 9, rir = 1)
        assertNotNull(workouts.undoLastSet(sid))
        assertEquals(1, db.workouts().sets(sid).size)
        workouts.logSet(sid, first.exerciseId, 2, 40.0, 10, rir = 1)
        workouts.pause(sid); workouts.resume(sid)
        val summary = workouts.finish(sid, 7, "ok", SafetyAssessment.CLEAR)
        assertNotNull(summary)
        assertEquals(2, summary!!.setsDone)
        assertEquals(800.0, summary.volumeKg, 0.01)
        assertNull(workouts.active())
        plan.scheduled?.let { assertEquals("COMPLETED", db.programs().scheduledById(it.id)!!.status) }

        // Regeneration keeps history and continuity
        val before = db.programs().templates(db.programs().active(pid)!!.id).flatMap { repo.templateOf(it).exercises.map { e -> e.exerciseId } }.toSet()
        repo.generateProgram(pid, 8)
        val after = db.programs().templates(db.programs().active(pid)!!.id).flatMap { repo.templateOf(it).exercises.map { e -> e.exerciseId } }.toSet()
        assertTrue("most exercises kept on regeneration", (before intersect after).size >= before.size / 2)
        assertEquals(1, db.workouts().completed(pid).size)

        // Nutrition diary
        val nutrition = NutritionRepository(ctx, repo, settings)
        val food = nutrition.foods().first()
        assertNotNull(nutrition.log(pid, repo.today(), Meal.PRANZO, food.id, 150.0))
        assertNull("absurd grams rejected", nutrition.log(pid, repo.today(), Meal.PRANZO, food.id, 99999.0))
        assertNotNull(nutrition.targets(pid))
        val (bad, err) = nutrition.saveCustomFood("X", 100.0, 80.0, 80.0, 10.0, 0.0, 100.0)
        assertNull(bad); assertNotNull(err)

        // CSV export → import into a second profile reproduces the session
        val backup = BackupManager(ctx, repo, settings, SecretStore(ctx))
        val csv = backup.exportWorkoutsCsv(pid)
        assertTrue(csv.lines().size >= 3)
        val pid2 = repo.createProfile(ProfileDraft(name = "Altro", age = 40, heightCm = 170.0, weightKg = 70.0))
        val imported = backup.importWorkoutsCsv(pid2, csv)
        assertEquals(1, imported.sessions)
        assertEquals(2, imported.sets)
        assertEquals("re-import is de-duplicated", 0, backup.importWorkoutsCsv(pid2, csv).sessions)

        // ICS export
        assertTrue(backup.exportIcs(pid)!!.contains("BEGIN:VCALENDAR"))

        // Backup round trip (plain and password-protected) with checksum verification
        val plain = backup.createBackup(includePhotos = false, password = null)
        val enc = backup.createBackup(includePhotos = false, password = "segreta".toCharArray())
        assertTrue(backup.isEncrypted(enc))
        assertFalse(backup.restore(enc, "sbagliata".toCharArray()).ok)
        val tampered = plain.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        assertFalse(backup.restore(tampered, null).ok)
        backup.deleteEverything()
        assertEquals(0, db.profiles().all().size)
        val res = backup.restore(enc, "segreta".toCharArray())
        assertTrue(res.message, res.ok)
        assertEquals(1, db.workouts().completed(pid).size)
        assertEquals(2, db.profiles().all().size)
        db.close()
    }
}
