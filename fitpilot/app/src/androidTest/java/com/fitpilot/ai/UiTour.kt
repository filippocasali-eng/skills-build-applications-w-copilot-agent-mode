package com.fitpilot.ai

import androidx.compose.ui.test.performScrollToNode
import android.Manifest
import android.util.Log
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.fitpilot.ai.data.ThemeMode
import com.fitpilot.ai.data.db.MeasurementEntity
import com.fitpilot.ai.ui.Routes
import com.fitpilot.engine.safety.SafetyAssessment
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Visual regression tour: synthetic profile + 8 weeks of synthetic history (no real personal data), then a screenshot
 * of every main screen in light and dark theme. Navigation goes through [MainActivity.requestedRoute], so the tour does
 * not depend on scrolling or on button texts. Screens are saved as tour2/<theme>_<nn>_<name>.png.
 */
@RunWith(AndroidJUnit4::class)
class UiTour {
    @get:Rule(order = 0) val perms: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private val watchdog = Watchdog("uitour")
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val c get() = ctx.container

    @Before fun setUp() {
        watchdog.start()
        runBlocking { if (c.settings.current().activeProfileId != 0L) c.backup.deleteEverything() }
    }
    @After fun tearDown() { watchdog.stop() }

    private fun go(route: String) {
        rule.activityRule.scenario.onActivity { it.requestedRoute.value = route }
        rule.waitForIdle()
        Thread.sleep(1500)
        rule.waitForIdle()
    }

    private fun shot(name: String) = runCatching { screenshot("tour2/$name") }.onFailure { Log.e(TAG, "shot $name failed", it) }

    private fun seedHistory() = runBlocking {
        val pid = c.settings.current().activeProfileId
        val plan = c.repo.todayPlan(pid) ?: return@runBlocking
        val day = 86_400_000L
        val now = c.repo.now()
        val weeks = 8
        for (k in weeks downTo 1) {
            val start = now - k * 7 * day - 2 * day
            val id = c.workouts.start(pid, plan.template.name, plan.exercises, null, plan.programId, 0L, false)
            c.db.workouts().get(id)?.let { c.db.workouts().update(it.copy(startedAt = start)) }
            plan.exercises.forEachIndexed { e, pe ->
                val base = plan.recommendations[pe.exerciseId]?.weightKg ?: 20.0
                val w = (base * (0.8 + 0.025 * (weeks - k))).let { Math.round(it / 2.5) * 2.5 }
                repeat(pe.sets) { i -> c.workouts.logSet(id, pe.exerciseId, i + 1, w, pe.repMax - (i % 2), rir = 2) }
                c.db.workouts().sets(id).filter { it.exerciseId == pe.exerciseId }.forEach { set ->
                    c.db.workouts().updateSet(set.copy(completedAt = start + (e * 8 + set.setIndex) * 60_000L))
                }
            }
            c.workouts.finish(id, 7, "", SafetyAssessment.CLEAR)
            c.db.workouts().get(id)?.let { c.db.workouts().update(it.copy(endedAt = start + 55 * 60_000L, pausedAccumMs = 0)) }
        }
        val today = c.repo.today()
        for (d in 0..56 step 4) {
            c.db.tracking().insertMeasurement(MeasurementEntity(profileId = pid, epochDay = today - d, type = "WEIGHT",
                value = 80.0 - (56 - d) * 0.03 + (d % 3) * 0.2, source = "MANUAL", externalId = null, createdAt = now))
        }
    }

    private val screens = listOf(
        "01_oggi" to Routes.TODAY,
        "02_checkin" to Routes.CHECKIN,
        "03_allenamenti" to Routes.WORKOUTS,
        "04_programma" to Routes.PROGRAM,
        "05_calendario" to Routes.CALENDAR,
        "06_storico" to Routes.HISTORY,
        "07_libreria" to Routes.library(),
        "08_progressi" to Routes.PROGRESS,
        "09_mappa_muscoli" to Routes.MUSCLE_MAP,
        "10_corpo" to Routes.BODY,
        "11_record" to Routes.RECORDS,
        "12_report" to Routes.REPORT,
        "13_coach" to Routes.COACH,
        "14_nutrizione" to Routes.NUTRITION,
        "15_profilo" to Routes.PROFILE,
        "16_impostazioni" to Routes.SETTINGS,
        "17_palestre" to Routes.GYMS,
    )

    @Test
    fun tour() {
        rule.completeOnboarding()
        seedHistory()
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            runBlocking { c.settings.update { it.copy(themeMode = theme) } }
            val t = theme.name.lowercase()
            screens.forEach { (name, route) -> runCatching { go(route); shot("${t}_$name") }.onFailure { Log.e(TAG, "tour $name", it) } }
            runCatching {
                val firstEx = runBlocking { c.repo.todayPlan(c.settings.current().activeProfileId)?.exercises?.firstOrNull()?.exerciseId }
                if (firstEx != null) { go(Routes.exerciseDetail(firstEx)); shot("${t}_18_esercizio") }
            }
            runCatching {
                val last = runBlocking { c.db.workouts().completed(c.settings.current().activeProfileId).firstOrNull()?.id }
                if (last != null) { go(Routes.workoutSummary(last)); shot("${t}_19_riepilogo") }
            }
            go(Routes.TODAY)
        }
        // Rest day on Today (mobility suggested), and the new Progress sections (this week, milestones).
        runBlocking { c.settings.update { it.copy(themeMode = ThemeMode.LIGHT) } }
        runCatching {
            go(Routes.TODAY); rule.waitText("Inizia allenamento", 20_000)
            val rest = rule.hasTextNow("Oggi riposo", true)
            Log.i(TAG, (if (!rest || rule.hasTextNow("Mobilità", false)) "MOBILITY PASS" else "MOBILITY FAIL") +
                " | giorno di riposo=$rest, settimane di fila mostrate=${rule.hasTextNow("settimane di fila", true)}")
            shot("light_27_oggi")
            go(Routes.PROGRESS); rule.waitText("La tua settimana", 20_000)
            shot("light_28_progressi_settimana")
            runCatching { rule.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText("Traguardi", substring = true)) }
            rule.waitForIdle(); Thread.sleep(500)
            Log.i(TAG, (if (rule.hasTextNow("Traguardi", true)) "PROGRESS PASS" else "PROGRESS FAIL") + " | La tua settimana e Traguardi")
            shot("light_29_traguardi")
        }.onFailure { Log.e(TAG, "MOBILITY/PROGRESS FAIL", it) }
        // "Nuovo piano": goal -> time -> plan generated automatically and shown with pictures.
        runCatching {
            go(Routes.PLAN_WIZARD); rule.waitText("Qual è il tuo obiettivo?", 20_000); shot("light_22_piano_obiettivo")
            rule.clickTextNoScroll("Forza")
            rule.clickTextNoScroll("Avanti"); rule.waitText("Quanto tempo hai?", 10_000); shot("light_23_piano_tempo")
            Log.i(TAG, (if (rule.hasTextNow("Dove ti alleni", true) && rule.hasTextNow("Palestra", false)) "PLACE PASS" else "PLACE FAIL") + " | domanda Dove ti alleni nel passo 2")
            rule.clickTextNoScroll("Crea il mio piano"); rule.waitText("Il tuo piano", 30_000)
            rule.waitForIdle(); Thread.sleep(1000); shot("light_24_piano_creato")
            val goal = runBlocking { c.repo.loadBundle(c.settings.current().activeProfileId)?.profile?.goals?.minByOrNull { it.priority }?.goal }
            val prog = runBlocking { c.db.programs().active(c.settings.current().activeProfileId) }
            Log.i(TAG, (if (goal == com.fitpilot.engine.model.Goal.STRENGTH && prog != null) "WIZARD PASS" else "WIZARD FAIL") + " | obiettivo=$goal programma=${prog?.name}")
        }.onFailure { Log.e(TAG, "WIZARD FAIL", it) }
        go(Routes.TODAY)
        // Gym mode last (it starts an ACTIVE session): light, after one logged set (rest timer), dark.
        runBlocking { c.settings.update { it.copy(themeMode = ThemeMode.LIGHT) } }
        runCatching {
            runBlocking {
                val pid = c.settings.current().activeProfileId
                c.repo.todayPlan(pid)?.let { com.fitpilot.ai.ui.today.startPlannedWorkout(ctx, pid, it) }
            }
            go(Routes.ACTIVE_WORKOUT)
            // Barbell exercise first: the plates per side are shown next to today's load.
            val plates = runCatching { rule.waitUntil(15_000) { rule.hasTextNow("Per lato:", true) || rule.hasTextNow("Solo bilanciere", true) }; true }.getOrDefault(false)
            val firstName = runBlocking { c.workouts.active()?.let { s -> c.workouts.plan(s).firstOrNull()?.exerciseId } }
            Log.i(TAG, (if (plates) "PLATES PASS" else "PLATES INFO non mostrati") + " | primo esercizio=$firstName")
            shot("light_20_palestra")
            // Pain and the other secondary actions are in the ⋮ menu; "Termina" is in the top bar.
            runCatching {
                val termina = rule.hasTextNow("Termina", false)
                rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Altre azioni"))[0].performClick()
                rule.waitText("Avverto dolore", 5_000)
                shot("light_30_menu_azioni")
                Log.i(TAG, (if (termina && rule.hasTextNow("Ho meno tempo", false)) "MENU PASS" else "MENU FAIL") + " | Termina in alto, dolore e meno tempo nel menu")
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                rule.waitForIdle()
            }.onFailure { Log.e(TAG, "MENU FAIL", it) }
            runBlocking {
                val s = c.workouts.active() ?: return@runBlocking
                val pe = c.workouts.plan(s).first()
                val w = c.repo.todayPlan(c.settings.current().activeProfileId)?.recommendations?.get(pe.exerciseId)?.weightKg ?: 20.0
                c.workouts.logSet(s.id, pe.exerciseId, 1, w, pe.repMax, rir = 2, restSeconds = pe.restSeconds)
            }
            rule.waitForIdle(); Thread.sleep(1500); shot("light_21_recupero")
            // Moving between exercises: the arrow next to the name goes to the next exercise (swipe does the same).
            runCatching {
                val sid = runBlocking { c.workouts.active()!!.id }
                val before = runBlocking { c.db.workouts().get(sid)?.currentIndex ?: 0 }
                rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Esercizio successivo"))[0].performClick()
                rule.waitUntil(10_000) { runBlocking { c.db.workouts().get(sid)?.currentIndex } == before + 1 }
                rule.waitForIdle(); Thread.sleep(800); shot("light_25_esercizio_successivo")
                Log.i(TAG, "PAGER PASS | freccia: esercizio ${before + 1} -> ${before + 2}")
                rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Elenco esercizi"))[0].performClick()
                rule.waitText("Esercizi della seduta", 10_000); Thread.sleep(800); shot("light_26_elenco_esercizi")
                Log.i(TAG, "PAGER PASS | elenco esercizi aperto")
            }.onFailure { Log.e(TAG, "PAGER FAIL", it) }
            runBlocking { c.settings.update { it.copy(themeMode = ThemeMode.DARK) } }
            rule.waitForIdle(); Thread.sleep(1500); shot("dark_21_recupero")
        }.onFailure { Log.e(TAG, "gym tour", it) }
        Log.i(TAG, "uitour done")
    }
}
