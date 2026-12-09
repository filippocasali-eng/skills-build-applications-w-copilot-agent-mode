package com.fitpilot.ai

import android.Manifest
import android.util.Log
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.today.startPlannedWorkout
import com.fitpilot.ai.workout.WorkoutService
import com.fitpilot.engine.safety.SafetyAssessment
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Measures the usability targets instead of asserting them by inspection (synthetic profile only):
 *  - taps from Today to start a workout, to log a prefilled set, to see the previous performance;
 *  - automatic rest timer after a logged set (0 taps);
 *  - taps from Today to each main feature (target <= 3), by really tapping the UI;
 *  - size of every clickable node on each visited screen (target >= 48 dp).
 * The report is written to screens/usability/report.txt and logged; the test fails if a target is missed.
 */
@RunWith(AndroidJUnit4::class)
class UsabilityMetricsTest {
    @get:Rule(order = 0) val perms: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private val watchdog = Watchdog("usability")
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val c get() = ctx.container
    private val report = StringBuilder()
    private val failures = mutableListOf<String>()
    private val smallTargets = linkedMapOf<String, String>()

    @Before fun setUp() {
        watchdog.start()
        runBlocking { if (c.settings.current().activeProfileId != 0L) c.backup.deleteEverything() }
    }

    @After fun tearDown() {
        watchdog.stop()
        runCatching {
            val dir = File(ctx.getExternalFilesDir(null), "screens/usability").apply { mkdirs() }
            File(dir, "report.txt").writeText(report.toString())
        }
        report.lines().forEach { Log.i(TAG, "USABILITY $it") }
    }

    private fun line(s: String) { report.appendLine(s); Log.i(TAG, "USABILITY $s") }

    private fun check(name: String, measured: Int, target: Int, unit: String = "tap") {
        val ok = measured <= target
        line("${if (ok) "PASS" else "FAIL"} | $name | misurato: $measured $unit | obiettivo: <= $target")
        if (!ok) failures += name
    }

    private fun go(route: String) {
        rule.activityRule.scenario.onActivity { it.requestedRoute.value = route }
        rule.waitForIdle(); Thread.sleep(800); rule.waitForIdle()
    }

    /** True if the node is on screen now (no scrolling needed). */
    private fun visibleNow(m: SemanticsMatcher): Boolean = runCatching { rule.onAllNodes(m)[0].assertIsDisplayed() }.isSuccess

    private fun label(n: SemanticsNode): String {
        val t = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
        val d = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
        return listOfNotNull(d, t).joinToString(" / ").ifBlank { "(senza etichetta)" }.take(60)
    }

    /**
     * Touch-target audit. Compose gives every pointer-input node a touch area of at least 48x48 dp
     * (ViewConfiguration.minimumTouchTargetSize) centred on it, as long as no other target takes those touches first.
     * So a target passes if it is >= 48 dp in both directions, or if its 48 dp touch square does not overlap any other
     * clickable node. Visual sizes are also reported, so the evidence shows both numbers.
     * Pairs made of one scrolling node and one fixed node (navigation bar, bottom action panel, snackbar) are not
     * counted: the fixed layer is drawn on top and takes the touch, and the scrolled node can be scrolled clear of it.
     */
    private fun auditTargets(screen: String) {
        rule.waitForIdle()
        val density = ctx.resources.displayMetrics.density
        val min = 48f * density
        val nodes = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.size.width > 0 && it.size.height > 0 }
        fun scrolled(n: androidx.compose.ui.semantics.SemanticsNode): Boolean {
            var p = n.parent
            while (p != null) { if (p.config.contains(androidx.compose.ui.semantics.SemanticsActions.ScrollBy)) return true; p = p.parent }
            return false
        }
        val inScroll = nodes.map { scrolled(it) }
        val rects = nodes.map { n ->
            val p = n.positionInRoot
            android.graphics.RectF(p.x, p.y, p.x + n.size.width, p.y + n.size.height)
        }
        var visualSmall = 0; var fail = 0
        nodes.forEachIndexed { i, n ->
            val r = rects[i]
            if (r.width() >= min - 1 && r.height() >= min - 1) return@forEachIndexed
            visualSmall++
            val cx = r.centerX(); val cy = r.centerY()
            val tw = maxOf(r.width(), min); val th = maxOf(r.height(), min)
            val touch = android.graphics.RectF(cx - tw / 2, cy - th / 2, cx + tw / 2, cy + th / 2)
            val clash = rects.indices.firstOrNull { j ->
                j != i && inScroll[i] == inScroll[j] && android.graphics.RectF(touch).intersect(rects[j]) && !rects[j].contains(r) && !r.contains(rects[j])
            }
            if (clash != null) {
                fail++
                smallTargets["$screen: ${label(n)}"] = "%.0fx%.0f dp, area di tocco 48 dp sovrapposta a '%s'".format(r.width() / density, r.height() / density, label(nodes[clash]))
            }
        }
        line("INFO | target $screen | cliccabili: ${nodes.size}, visivamente < 48 dp: $visualSmall (area di tocco estesa a 48 dp), in conflitto: $fail")
    }

    private fun matcherFor(step: String): SemanticsMatcher =
        if (step.startsWith("@")) hasContentDescription(step.drop(1)) else hasText(step, ignoreCase = true)

    /** Taps each step (scrolling is allowed, it is not a tap) and returns the number of taps. */
    private fun tapPath(steps: List<String>): Int {
        steps.forEach { step ->
            val m = matcherFor(step)
            rule.waitUntil(15_000) {
                rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() || run {
                    val lists = rule.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().size
                    (0 until lists).any { i -> runCatching { rule.onAllNodes(hasScrollToNodeAction())[i].performScrollToNode(m) }.isSuccess }
                }
            }
            val n = rule.onAllNodes(m)[0]
            runCatching { n.performScrollTo() }
            // Today keeps its main action in a bottom bar: a target scrolled under it must be brought above it,
            // as a person would do, before tapping (otherwise the tap lands on the bar).
            // Only Today has that bar (first step of every path); other screens are tapped as they are.
            val rootH = rule.onRoot().fetchSemanticsNode().boundsInRoot.height
            if (step == steps.first() && !step.startsWith("@") && rule.onAllNodes(hasText("Inizia allenamento")).fetchSemanticsNodes().isNotEmpty()) repeat(3) {
                if (n.fetchSemanticsNode().boundsInRoot.bottom > rootH * 0.72f) runCatching {
                    rule.onAllNodes(hasScrollToNodeAction())[0].performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.35f) }
                    rule.waitForIdle()
                }
            }
            n.performClick()
            rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        }
        return steps.size
    }

    private fun featurePath(name: String, steps: List<String>, title: String) {
        go(Routes.TODAY)
        val taps = runCatching { tapPath(steps) }.getOrElse { line("FAIL | $name | percorso non eseguibile: ${it.message?.take(80)}"); failures += name; return }
        // Arrived = the destination title is there and Today (its start button) is gone.
        val arrived = runCatching { rule.waitUntil(10_000) {
            rule.onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty() && rule.onAllNodes(hasText("Inizia allenamento")).fetchSemanticsNodes().isEmpty()
        } }.isSuccess
        if (!arrived) { line("FAIL | $name | destinazione '$title' non raggiunta"); failures += name; return }
        check("$name (${steps.joinToString(" > ") { it.removePrefix("@") }})", taps, 3)
        auditTargets(name)
    }

    @Test fun measureUsability() {
        line("FitPilot ${BuildConfig.VERSION_NAME} – metriche di usabilità misurate su emulatore (profilo sintetico)")
        rule.completeOnboarding()
        auditTargets("Oggi")

        // 1. Start from Today: the start button must be on screen without scrolling -> 1 tap.
        val start = hasText("Inizia allenamento")
        val pid = runBlocking { c.settings.current().activeProfileId }
        val plan = runBlocking { c.repo.todayPlan(pid)!! }
        val startVisible = visibleNow(start)
        check("Avvio allenamento da Oggi (visibile senza scorrere: $startVisible)", if (startVisible) 1 else 2, 1)
        rule.onAllNodes(start)[0].performClick()
        rule.waitText("Salva serie", 30_000)
        auditTargets("Modalità palestra")

        // 2. Log a set with prefilled values: 1 tap on a button that is already on screen.
        val sid = runBlocking { c.workouts.active()!!.id }
        val before = runBlocking { c.db.workouts().sets(sid).size }
        val t0 = System.currentTimeMillis()
        rule.waitEnabled("Salva serie")
        line("INFO | pulsante Salva serie attivo (prestazioni e consigli caricati) dopo ${System.currentTimeMillis() - t0} ms dall'apertura")
        val logVisible = visibleNow(hasText("Salva serie"))
        rule.onAllNodes(hasText("Salva serie"))[0].performClick()
        rule.waitUntil(10_000) { runBlocking { c.db.workouts().sets(sid).size } == before + 1 }
        val set = runBlocking { c.db.workouts().sets(sid).maxBy { it.completedAt } }
        val prefilled = set.reps != null || set.durationSec != null
        check("Registrazione serie con valori precompilati (pulsante visibile: $logVisible, carico ${set.weightKg} kg, rip. ${set.reps})",
            if (logVisible && prefilled) 1 else 2, 1)

        // 3. Rest timer starts by itself: 0 taps.
        val restStarted = runCatching { rule.waitUntil(5_000) { runBlocking { c.workouts.active()?.restEndsAt } != null } }.isSuccess
        check("Timer di recupero automatico dopo la serie", if (restStarted) 0 else 1, 0)
        auditTargets("Recupero")

        // 4. Swap an exercise in gym mode: a visible button -> 1 tap.
        check("Sostituisci in palestra (pulsante visibile)", if (visibleNow(hasText("Sostituisci"))) 1 else 2, 1)

        // Finish this session through the data layer (the summary is covered by EndToEndTest), then start a new one.
        runBlocking { c.workouts.finish(sid, 7, "", SafetyAssessment.CLEAR) }
        WorkoutService.stop(ctx)
        // Same exercises again (what a user repeating the routine sees), opened like "resume session".
        runBlocking { startPlannedWorkout(ctx, pid, plan) }
        go(Routes.ACTIVE_WORKOUT)
        rule.waitText("Salva serie", 30_000)

        // 5. Previous performance in gym mode: shown without any tap (<= 1 tap target).
        val prevShown = runCatching { rule.waitUntil(10_000) { rule.onAllNodes(hasText("Ultima volta (", substring = true)).fetchSemanticsNodes().isNotEmpty() } }.isSuccess
        val prevVisible = prevShown && visibleNow(hasText("Ultima volta (", substring = true))
        check("Prestazione precedente in modalità palestra (visibile senza tap: $prevVisible)", if (prevVisible) 0 else if (prevShown) 1 else 9, 1)
        runBlocking { c.workouts.active()?.let { c.workouts.discard(it.id) } }
        WorkoutService.stop(ctx)

        // 6. Main features from Today (target <= 3 taps). "@" = content description (navigation tabs).
        featurePath("Check-in", listOf("Fai il check-in (30 secondi)"), "Check-in di oggi")
        featurePath("Calendario", listOf("Calendario"), "Calendario")
        featurePath("Nutrizione", listOf("@Profilo e impostazioni", "Alimentazione"), "Nutrizione")
        featurePath("Programma", listOf("Perché questi esercizi?"), "Programma")
        featurePath("Coach", listOf("@Profilo e impostazioni", "Coach"), "Coach")
        featurePath("Storico", listOf("@Sezione Piano", "Storico"), "Storico allenamenti")
        featurePath("Libreria esercizi", listOf("@Sezione Piano", "Libreria esercizi"), "Libreria esercizi")
        featurePath("Progressi", listOf("@Sezione Progressi"), "Progressi")
        featurePath("Record personali", listOf("@Sezione Progressi", "Record personali"), "Record personali")
        featurePath("Corpo e misure", listOf("@Sezione Progressi", "Corpo e misure"), "Corpo e misure")
        featurePath("Mappa muscolare", listOf("@Sezione Progressi", "Mappa muscolare"), "Mappa muscolare")
        featurePath("Impostazioni", listOf("@Profilo e impostazioni", "Impostazioni"), "Impostazioni")
        featurePath("Backup", listOf("@Profilo e impostazioni", "Backup ed esportazione"), "Backup ed esportazione")
        featurePath("Palestre e attrezzatura", listOf("@Profilo e impostazioni", "Palestre e attrezzatura"), "Palestre")

        // 7. Touch targets.
        line("${if (smallTargets.isEmpty()) "PASS" else "FAIL"} | Area di tocco >= 48 dp senza conflitti sulle schermate visitate | conflitti: ${smallTargets.size}")
        smallTargets.forEach { (k, v) -> line("      - $k: $v") }
        if (smallTargets.isNotEmpty()) failures += "target tattili"

        line("RISULTATO: ${if (failures.isEmpty()) "tutti gli obiettivi rispettati" else "obiettivi mancati: ${failures.joinToString()}"}")
        assertTrue("Obiettivi di usabilità mancati: $failures", failures.isEmpty())
    }
}
