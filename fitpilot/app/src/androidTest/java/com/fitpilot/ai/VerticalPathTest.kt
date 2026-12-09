package com.fitpilot.ai

import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.swap.SwapEngine
import com.fitpilot.engine.swap.SwapReason
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The delivery path of the 1.6.0 brief, on the emulator with SYNTHETIC data:
 * Oggi → riprendi → 40 → 42,5 kg with the keyboard open → salva → doppio tocco → annulla → correggi una serie →
 * sostituisci (macchina occupata) → schermo bloccato durante il recupero → termina → riepilogo.
 * Every check logs "PATH <name> PASS|FAIL" and the taps it needed; screenshots are saved under screens/path.
 */
@RunWith(AndroidJUnit4::class)
class VerticalPathTest {
    // The system notification prompt (first workout) is answered up front, as on a phone where it was already allowed.
    @get:Rule(order = 0) val notifications: GrantPermissionRule =
        if (android.os.Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS) else GrantPermissionRule.grant()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private val c get() = InstrumentationRegistry.getInstrumentation().targetContext.container
    private fun shell(cmd: String) = runCatching { InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd).close() }
    private fun result(name: String, ok: Boolean, detail: String) = Log.i(TAG, "PATH $name ${if (ok) "PASS" else "FAIL"} | $detail")
    private fun workSets(): Int = runBlocking { c.workouts.active()?.let { s -> c.db.workouts().sets(s.id).count { !it.isWarmup } } ?: -1 }

    @Test fun deliveryPath() {
        rule.completeOnboarding()
        // Start, then go back to Today: the session stays open and Today offers to resume it.
        rule.clickTextNoScroll("Inizia allenamento")
        rule.waitText("Salva serie", 30_000)
        shell("input keyevent 4")
        rule.waitText("Riprendi ·", 20_000)
        screenshot("path/path_01_oggi_riprendi")
        rule.clickTextNoScroll("Riprendi ·", substring = true)
        rule.waitText("Salva serie", 20_000)
        result("RESUME", true, "tocchi da Oggi alla serie: 1")

        // Exact load with the number keyboard: 40 → 42,5 kg, "Salva serie" must stay visible above the keyboard.
        val exact = SemanticsMatcher("tap to type an exact value") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Inserisci valore esatto" }
        rule.waitUntil(20_000) { rule.onAllNodes(exact).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(exact)[0].performClick()
        val field = rule.onAllNodes(hasSetTextAction() and hasText("esatto (kg)", substring = true))[0]
        field.performClick()
        field.performTextReplacement("40")
        field.performTextReplacement("42,5")
        // Screenshot only once the field shows the new value (the capture is the proof for the brief).
        rule.waitUntil(5_000) { rule.onAllNodes(hasSetTextAction() and hasText("42,5", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(800)
        screenshot("path/path_02_serie_tastiera")
        val saveVisible = runCatching { rule.onAllNodes(hasText("Salva serie"))[0].assertIsDisplayed() }.isSuccess
        result("KEYBOARD", saveVisible, "campo 42,5 kg con tastiera aperta, Salva serie visibile=$saveVisible")
        field.performImeAction()
        rule.waitForIdle()

        // One tap saves; the rest starts.
        rule.onAllNodes(hasText("Salva serie"))[0].performClick()
        rule.waitText("Recupero", 10_000)
        screenshot("path/path_03_recupero")
        val first = runBlocking { c.workouts.active()!!.let { s -> c.db.workouts().sets(s.id).filter { !it.isWarmup } } }
        result("SAVE", first.size == 1 && first[0].weightKg == 42.5, "serie=${first.size}, carico=${first.firstOrNull()?.weightKg} kg, tocchi per salvare: 1")
        result("REST", rule.hasTextNow("+15 s", false) && rule.hasTextNow("Salta", false), "recupero con +15 s e Salta")

        // Undo: the set and its rest go back to a coherent state.
        rule.clickTextNoScroll("Annulla")
        rule.waitUntil(10_000) { workSets() == 0 }
        val restCleared = runBlocking { c.workouts.active()?.restEndsAt == null }
        result("UNDO", workSets() == 0 && restCleared, "serie dopo annulla=${workSets()}, recupero azzerato=$restCleared")

        // Fast double tap on "Salva serie": exactly one set.
        rule.onAllNodes(hasText("Salva serie"))[0].performTouchInput { click(); advanceEventTime(60); click() }
        rule.waitText("Recupero", 10_000)
        Thread.sleep(1500)
        result("DOUBLE_TAP", workSets() == 1, "serie dopo doppio tocco=${workSets()}")
        rule.clickTextNoScroll("Salta")

        // Correct the saved set in line: tap its chip, change the reps, save.
        rule.onAllNodes(hasContentDescription("Serie 1:", substring = true) and hasClickAction())[0].performClick()
        rule.waitText("Modifica serie", 10_000)
        rule.onAllNodes(hasSetTextAction() and hasText("Ripetizioni", substring = true))[0].performTextReplacement("7")
        rule.clickTextNoScroll("Salva")
        rule.waitUntil(10_000) { runBlocking { c.workouts.active()!!.let { s -> c.db.workouts().sets(s.id).firstOrNull { !it.isWarmup }?.reps == 7 } } }
        result("EDIT", workSets() == 1, "serie corretta a 7 ripetizioni, serie totali=${workSets()}")

        // Machine busy: replace the exercise; the set already saved stays.
        val session = runBlocking { c.workouts.active()!! }
        val plan = runBlocking { c.workouts.plan(session) }
        val original = plan[session.currentIndex].exerciseId
        val lib = c.repo.library.value
        val candidates = runBlocking {
            val b = c.repo.loadBundle(session.profileId)!!
            SwapEngine.alternatives(lib[original]!!, SwapReason.MACHINE_BUSY, lib, b.gym.equipment, b.profile.excludedExercises,
                SafetyAssessment.CLEAR, emptySet(), null, plan.map { it.exerciseId }.toSet()).candidates.map { it.exercise.nameIt }
        }
        // The pager keeps the neighbouring exercises composed: tap the "Sostituisci" that is on screen.
        val swapNodes = rule.onAllNodes(hasText("Sostituisci") and hasClickAction(), useUnmergedTree = false)
        val onScreen = (0 until swapNodes.fetchSemanticsNodes().size).first { i -> runCatching { swapNodes[i].assertIsDisplayed() }.isSuccess }
        swapNodes[onScreen].performClick()
        rule.waitText("Sostituisci ", 10_000)
        screenshot("path/path_05_sostituisci")
        val pick = candidates.firstOrNull { rule.hasTextNow(it, false) }
        if (pick != null) rule.clickText(pick)
        rule.waitUntil(10_000) { runBlocking { c.workouts.active()?.let { s -> c.workouts.plan(s)[s.currentIndex].exerciseId != original } ?: false } }
        val after = runBlocking { c.workouts.active()!!.let { s -> c.workouts.plan(s)[s.currentIndex].exerciseId } }
        result("SWAP", pick != null && after != original && workSets() == 1, "da $original a $after, serie conservate=${workSets()}")

        // Screen locked during the rest, then back: same set count, the rest or the next step is shown.
        rule.onAllNodes(hasText("Salva serie"))[0].performClick()
        rule.waitText("Recupero", 10_000)
        val before = workSets()
        shell("input keyevent KEYCODE_SLEEP"); Thread.sleep(4000)
        shell("input keyevent KEYCODE_WAKEUP"); shell("wm dismiss-keyguard"); Thread.sleep(2500)
        rule.waitForIdle()
        val back = rule.hasTextNow("Recupero", false) || rule.hasTextNow("Salva serie", false)
        result("LOCK", back && workSets() == before, "serie prima=$before dopo=${workSets()}, schermata ripresa=$back")

        // Finish and read the result.
        rule.clickTextNoScroll("Termina")
        rule.clickTextNoScroll("Termina e salva")
        rule.waitText("Riepilogo", 20_000)
        rule.waitText("Prima seduta registrata", 10_000)
        screenshot("path/path_04_riepilogo")
        result("SUMMARY", true, "riepilogo: Prima seduta registrata")
        Log.i(TAG, "PATH done")
    }
}
