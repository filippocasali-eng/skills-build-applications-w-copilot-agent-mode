package com.bilanciafit.app

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bilanciafit.app.data.Measurement
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sin

/**
 * Walks the whole app as a user would: onboarding, a weighing with the demo scale,
 * every tab, manual entry, profile creation. Saves a screenshot of each screen.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EndToEndTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(700)
        val inst = InstrumentationRegistry.getInstrumentation()
        val bmp: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
        val dir = File(inst.targetContext.getExternalFilesDir(null), "screens").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i("BilanciaE2E", "screenshot $name")
    }

    @Test
    fun fullJourney() {
        // 1. Onboarding
        rule.waitUntilAtLeastOneExists(hasTestTag("start"), 15_000)
        shot("01_onboarding")
        rule.onNodeWithTag("name").performTextInput("Filippo")
        rule.onNodeWithTag("height").performTextClearance()
        rule.onNodeWithTag("height").performTextInput("180")
        rule.onNodeWithTag("goal").performTextInput("75")
        rule.onNodeWithTag("start").performScrollTo().performClick()

        // 2. Empty home
        rule.waitUntilAtLeastOneExists(hasTestTag("first_weigh"), 10_000)
        shot("02_home_empty")

        // 3. Weighing with the demo scale: live, stable, analysed, saved
        rule.onNodeWithTag("first_weigh").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("demo"), 5_000)
        rule.onNodeWithTag("demo").performScrollTo().performClick()
        Thread.sleep(2500)
        shot("03_weighing_live")
        rule.waitUntilAtLeastOneExists(hasTestTag("result"), 25_000)
        shot("04_weighing_result")
        val app = rule.activity.application as BilanciaApp
        val saved = runBlocking { app.db.dao().allMeasurements() }
        assertEquals(1, saved.size)
        assertTrue("demo weight", saved[0].weightKg in 70.0..76.0)
        assertTrue("demo impedance", (saved[0].impedance ?: 0) in 480..500)

        // 4. Add 60 days of history so charts and insights have something to show
        val pid = saved[0].profileId
        val now = System.currentTimeMillis()
        runBlocking {
            for (d in 60 downTo 1) {
                val kg = 79.5 - (60 - d) * 0.075 + sin(d * 1.3) * 0.35
                app.db.dao().insert(Measurement(profileId = pid, timeMs = now - d * 86_400_000L, weightKg = Math.round(kg * 10) / 10.0, impedance = 470 + (d % 7) * 4))
            }
        }
        rule.onNodeWithTag("see_results").performScrollTo().performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("weigh_now"), 10_000)
        shot("05_home")
        rule.onNodeWithTag("metric_FAT").performScrollTo()
        shot("06_home_metrics")
        rule.onNodeWithTag("metric_FAT").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Vedi tutto l'andamento"), 5_000)
        shot("07_metric_detail")
        rule.onNodeWithText("Vedi tutto l'andamento").performScrollTo().performClick()

        // 5. Trends
        rule.waitUntilAtLeastOneExists(hasTestTag("chart"), 10_000)
        shot("08_trends_fat")
        rule.onNodeWithText("Peso").performClick()
        shot("09_trends_weight")

        // 6. History + manual entry
        rule.onNodeWithTag("tab_HISTORY").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("add_manual"), 5_000)
        shot("10_history")
        rule.onNodeWithTag("add_manual").performClick()
        rule.onNodeWithTag("manual_weight").performTextInput("74,2")
        rule.onNodeWithTag("manual_save").performClick()
        rule.waitUntil(10_000) { runBlocking { app.db.dao().allMeasurements() }.size == 62 }

        // 7. Settings
        rule.onNodeWithTag("tab_MORE").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Profili"), 5_000)
        shot("11_settings")

        // 8. Weigh tab with scale controls
        rule.onNodeWithTag("tab_WEIGH").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("connect"), 5_000)
        shot("12_weigh_idle")
        Log.i("BilanciaE2E", "JOURNEY OK")
    }
}
