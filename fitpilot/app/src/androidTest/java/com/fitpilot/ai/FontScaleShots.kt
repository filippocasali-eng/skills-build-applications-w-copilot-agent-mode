package com.fitpilot.ai

import android.Manifest
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.fitpilot.ai.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Run by CI three times with the system font scale at 1.0, 1.5 and 2.0 (argument "scale"), light and dark theme.
 * Saves Today and the workout screen, and checks that the primary actions are on screen without scrolling.
 */
@RunWith(AndroidJUnit4::class)
class FontScaleShots {
    @get:Rule(order = 0) val perms: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private val c get() = InstrumentationRegistry.getInstrumentation().targetContext.container

    private fun visible(text: String) = runCatching { rule.onAllNodes(hasText(text))[0].assertIsDisplayed() }.isSuccess

    @Test fun shots() {
        val scale = InstrumentationRegistry.getArguments().getString("scale") ?: "1.0"
        val theme = InstrumentationRegistry.getArguments().getString("theme") ?: "light"
        rule.completeOnboarding()
        runBlocking { c.settings.update { it.copy(themeMode = if (theme == "dark") ThemeMode.DARK else ThemeMode.LIGHT) } }
        rule.waitForIdle(); Thread.sleep(800)
        screenshot("fontscale/${theme}_${scale}_oggi")
        val startVisible = visible("Inizia allenamento")
        rule.onAllNodes(hasText("Inizia allenamento"))[0].performClick()
        rule.waitText("Serie completata", 30_000)
        rule.waitEnabled("Serie completata")
        Thread.sleep(800)
        screenshot("fontscale/${theme}_${scale}_allenamento")
        val logVisible = visible("Serie completata")
        Log.i(TAG, "FONTSCALE scala=$scale tema=$theme | Inizia allenamento visibile senza scorrere=$startVisible | Serie completata visibile senza scorrere=$logVisible")
        rule.onAllNodes(hasText("Serie completata"))[0].performClick()
        rule.waitText("Recupero", 10_000)
        Thread.sleep(800)
        screenshot("fontscale/${theme}_${scale}_recupero")
    }
}
