package com.fitpilot.ai

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

const val TAG = "FitPilotE2E"

typealias Rule = AndroidComposeTestRule<*, *>

internal fun Rule.hasTextNow(text: String, substring: Boolean) =
    onAllNodesWithText(text, substring = substring, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()

/** Waits for [text] to be in the semantics tree.
 *  On timeout it saves a screenshot and dumps the semantics tree to logcat before failing. */
fun Rule.waitText(text: String, timeout: Long = 15_000, substring: Boolean = true) {
    try {
        waitUntil(timeout) {
            hasTextNow(text, substring)
        }
    } catch (e: Throwable) {
        val safeName = "fail_" + text.filter { it.isLetterOrDigit() }.take(24)
        runCatching { screenshot(safeName) }
        runCatching { onRoot(useUnmergedTree = false).printToLog(TAG, maxDepth = 60) }
        Log.e(TAG, "waitText timeout for '$text'")
        throw e
    }
}

/** Waits until the first node with [text] (or an ancestor merged with it) is enabled. */
fun Rule.waitEnabled(text: String, substring: Boolean = false, timeout: Long = 10_000) {
    waitUntil(timeout) {
        onAllNodes(hasText(text, substring = substring, ignoreCase = true) and isEnabled()).fetchSemanticsNodes().isNotEmpty() ||
            onAllNodes(hasText(text, substring = substring, ignoreCase = true) and isNotEnabled()).fetchSemanticsNodes().isEmpty()
    }
}

fun Rule.clickText(text: String, substring: Boolean = false) {
    waitText(text, substring = substring)
    waitEnabled(text, substring)
    val n = onAllNodesWithText(text, substring = substring, ignoreCase = true)[0]
    runCatching { n.performScrollTo() }
    n.performClick()
    waitForIdle()
}

fun Rule.clickTextNoScroll(text: String, substring: Boolean = false) {
    waitText(text, substring = substring)
    waitEnabled(text, substring)
    onAllNodesWithText(text, substring = substring, ignoreCase = true)[0].performClick()
    waitForIdle()
}

/** Completes onboarding with synthetic data only. */
fun Rule.completeOnboarding() {
    // 4 screens: who you are (+ welcome), goals, when and where, limits + summary.
    waitText("FitPilot AI")
    onNodeWithText("Nome").performScrollTo()
    onNodeWithText("Nome").performTextReplacement("Utente Test")
    runCatching { InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 111").close() }
    clickTextNoScroll("Continua")
    clickText("Ricomposizione corporea")
    clickTextNoScroll("Continua")
    clickText("Intermedio", substring = true)
    clickTextNoScroll("Continua")
    // Close the keyboard left open by the name field before leaving onboarding.
    runCatching { InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 111").close() }
    clickTextNoScroll("Crea il mio programma")
    waitText("Inizia allenamento", 30_000)
}

fun screenshot(name: String) {
    val inst = InstrumentationRegistry.getInstrumentation()
    inst.waitForIdleSync()
    Thread.sleep(600)
    val bmp: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
    val dir = File(inst.targetContext.getExternalFilesDir(null), "screens").apply { mkdirs() }
    File(dir, "$name.png").also { it.parentFile?.mkdirs() }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    Log.i(TAG, "screenshot $name")
}

/** Diagnostic watchdog: every [periodMs] logs the main-thread stack and saves a screenshot, so a hang shows where it is. */
class Watchdog(private val label: String, private val periodMs: Long = 45_000) {
    @Volatile private var running = true
    private val thread = Thread {
        var n = 0
        while (running) {
            try { Thread.sleep(periodMs) } catch (_: InterruptedException) { return@Thread }
            if (!running) break
            n++
            val main = android.os.Looper.getMainLooper().thread
            Log.w(TAG, "watchdog $label #$n main state=${main.state}\n" + main.stackTrace.take(40).joinToString("\n") { "    at $it" })
            runCatching {
                val inst = InstrumentationRegistry.getInstrumentation()
                val bmp = inst.uiAutomation.takeScreenshot()
                if (bmp != null) {
                    val dir = File(inst.targetContext.getExternalFilesDir(null), "screens").apply { mkdirs() }
                    File(dir, "watchdog_${label}_$n.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 80, it) }
                }
            }
        }
    }.apply { isDaemon = true; name = "e2e-watchdog" }
    fun start() = apply { thread.start() }
    fun stop() { running = false; thread.interrupt() }
}
