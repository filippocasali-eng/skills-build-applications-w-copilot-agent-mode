package com.fitpilot.ai

import android.Manifest
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real UI flow on the emulator: onboarding → today → workout mode → log sets → finish → summary → tabs. Synthetic data. */
@RunWith(AndroidJUnit4::class)
class EndToEndTest {
    @get:Rule(order = 0) val perms: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private val watchdog = Watchdog("e2e")

    @org.junit.Before fun startWatchdog() { watchdog.start() }
    @org.junit.After fun stopWatchdog() { watchdog.stop() }

    @Before
    fun reset() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking {
            val c = ctx.container
            if (c.settings.current().activeProfileId != 0L) c.backup.deleteEverything()
        }
    }

    @Test
    fun onboardingWorkoutAndNavigation() = try { flow() } catch (t: Throwable) { Log.e(TAG, "E2E failure", t); throw t }

    private fun flow() {
        rule.completeOnboarding()
        Log.i(TAG, "onboarding ok")
        // Regression: tapping the label of an option must select it (the 1.0 radio only reacted on the circle).
        runBlocking {
            val c = InstrumentationRegistry.getInstrumentation().targetContext.container
            val p = c.db.profiles().get(c.settings.current().activeProfileId)
            check(p != null && p.experience.contains("INTERMEDI", ignoreCase = true)) { "experience not saved: ${p?.experience}" }
        }
        rule.clickTextNoScroll("INIZIA ALLENAMENTO")
        Log.i(TAG, "start clicked")
        rule.waitText("SERIE COMPLETATA", 30_000)
        Log.i(TAG, "gym mode open")
        rule.clickText("SERIE COMPLETATA")
        rule.waitText("Recupero", 10_000)
        rule.clickTextNoScroll("Salta")
        rule.clickText("SERIE COMPLETATA")
        Log.i(TAG, "sets logged")
        rule.clickTextNoScroll("Termina allenamento")
        rule.clickTextNoScroll("Termina")
        rule.waitText("Riepilogo", 20_000)
        rule.waitText("Serie")
        Log.i(TAG, "summary ok")
        rule.clickText("Fine")
        for (tab in listOf("Schede", "Progressi", "Coach", "Profilo", "Oggi")) {
            rule.onNodeWithContentDescription("Sezione $tab").performClick()
            rule.waitForIdle()
            Log.i(TAG, "tab $tab ok")
        }
        // Process-death style recovery: an ACTIVE session is restored from the database.
        rule.clickText("INIZIA ALLENAMENTO")
        rule.waitText("SERIE COMPLETATA", 20_000)
        rule.activityRule.scenario.recreate()
        rule.waitText("SERIE COMPLETATA", 20_000)
        Log.i(TAG, "session recovery ok")
    }
}
