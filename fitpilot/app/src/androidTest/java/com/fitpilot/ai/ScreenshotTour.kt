package com.fitpilot.ai

import android.Manifest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Captures screenshots of the main screens for UI review (dist/screenshots). Synthetic profile. */
@RunWith(AndroidJUnit4::class)
class ScreenshotTour {
    @get:Rule(order = 0) val perms: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private val watchdog = Watchdog("tour")

    @org.junit.Before fun startWatchdog() { watchdog.start() }
    @org.junit.After fun stopWatchdog() { watchdog.stop() }

    private fun safe(name: String, block: () -> Unit) = runCatching { block(); screenshot(name) }.onFailure { android.util.Log.e(TAG, "tour $name failed", it) }

    @Test
    fun tour() {
        safe("01_onboarding") { rule.waitText("FitPilot AI") }
        rule.completeOnboarding()
        safe("02_oggi") { rule.waitText("INIZIA ALLENAMENTO") }
        safe("03_checkin") { rule.clickText("check-in", substring = true); rule.waitText("Energia") }
        runCatching { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() } }
        safe("04_allenamento") { rule.clickText("INIZIA ALLENAMENTO"); rule.waitText("SERIE COMPLETATA", 20_000) }
        safe("05_recupero") { rule.clickText("SERIE COMPLETATA"); rule.waitText("Recupero") }
        val tabs = listOf("Allenamenti" to "06_allenamenti", "Progressi" to "07_progressi", "Coach" to "08_coach", "Profilo" to "09_profilo")
        runCatching { rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() } }
        tabs.forEach { (tab, name) -> safe(name) { rule.onNodeWithContentDescription("Sezione $tab").performClick(); rule.waitForIdle() } }
    }
}
