package com.fitpilot.ai

import android.Manifest
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fitpilot.ai.ui.media.ExerciseMediaRepo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Run by CI with the notification permission revoked and airplane mode on (see the workflow), synthetic data only.
 * Checks that a whole session works offline and without notifications, that bundled exercise images decode with no
 * network, and that a backup written to a real file restores the same data.
 */
@RunWith(AndroidJUnit4::class)
class RobustnessTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val watchdog = Watchdog("robust")
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val c get() = ctx.container

    @Before fun setUp() { watchdog.start() }
    @After fun tearDown() { watchdog.stop() }

    private fun line(s: String) = Log.i(TAG, "ROBUST $s")

    @Test fun offlineWithoutNotifications() {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val offline = cm.activeNetwork == null
        val notifGranted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        line("rete assente=$offline, permesso notifiche concesso=$notifGranted")

        rule.completeOnboarding()
        // The system permission dialog may appear on start: dismiss it as "don't allow" if present.
        rule.clickTextNoScroll("Inizia allenamento")
        runCatching {
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 4").close()
        }
        rule.waitText("Salva serie", 30_000)
        val sid = runBlocking { c.workouts.active()!!.id }
        rule.waitEnabled("Salva serie")
        rule.onAllNodes(hasText("Salva serie"))[0].performClick()
        rule.waitUntil(10_000) { runBlocking { c.db.workouts().sets(sid).size } == 1 }
        val restStarted = runCatching { rule.waitUntil(5_000) { runBlocking { c.workouts.active()?.restEndsAt } != null } }.isSuccess
        assertTrue("rest timer starts without notifications", restStarted)
        rule.waitText("Recupero")
        screenshot("robust/offline_no_notif_recupero")
        line("PASS | serie registrata e recupero avviato offline senza permesso notifiche")

        // Offline images: bundled frames decode from assets with no network.
        val withMedia = runBlocking { c.workouts.plan(c.workouts.active()!!) }.map { it.exerciseId }.firstOrNull { ExerciseMediaRepo.hasMedia(ctx, it) }
        if (withMedia != null) {
            val f = ExerciseMediaRepo.frames(ctx, withMedia)
            val bmp = runBlocking { ExerciseMediaRepo.bitmap(ctx, f.first().path, 256) }
            assertNotNull("frame decodes offline", bmp)
            line("PASS | immagine di $withMedia caricata offline (${bmp!!.width}x${bmp.height})")
        } else line("INFO | nessun esercizio della seduta ha immagini approvate: fallback testuale")

        rule.clickTextNoScroll("Termina")
        rule.clickTextNoScroll("Termina e salva")
        rule.waitText("Riepilogo", 20_000)
        line("PASS | seduta salvata offline")

        // Backup -> real file -> delete everything -> restore from the file.
        runBlocking {
            val pid = c.settings.current().activeProfileId
            val sessions = c.db.workouts().completed(pid).size
            val sets = c.db.workouts().allCompletedSets(pid).size
            val file = File(ctx.cacheDir, "roundtrip.fitpilot")
            file.writeBytes(c.backup.createBackup(includePhotos = false, password = "prova".toCharArray()))
            c.backup.deleteEverything()
            assertEquals(0, c.db.profiles().all().size)
            val res = c.backup.restore(file.readBytes(), "prova".toCharArray())
            assertTrue(res.message, res.ok)
            assertEquals(sessions, c.db.workouts().completed(pid).size)
            assertEquals(sets, c.db.workouts().allCompletedSets(pid).size)
            file.delete()
            line("PASS | backup su file e ripristino: $sessions sedute, $sets serie")
        }
    }
}

/** Step 1 of the process-death check: leaves an active session with 2 sets and a long rest running. */
@RunWith(AndroidJUnit4::class)
class ProcessDeathSetup {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val c get() = InstrumentationRegistry.getInstrumentation().targetContext.container

    @Test fun leaveActiveSession() {
        rule.completeOnboarding()
        rule.clickTextNoScroll("Inizia allenamento")
        runCatching { InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("input keyevent 4").close() }
        rule.waitText("Salva serie", 30_000)
        runBlocking {
            val s = c.workouts.active()!!
            val pe = c.workouts.plan(s).first()
            c.workouts.logNextSet(s.id, pe.exerciseId, 20.0, 10, null, null, false, false, "", null)
            c.workouts.logNextSet(s.id, pe.exerciseId, 20.0, 9, null, null, false, false, "", 600)
        }
        Log.i(TAG, "PROCESS_DEATH setup done")
    }
}

/** Step 2, after `am force-stop`: the session, its sets and the rest end time must be intact and resumable. */
@RunWith(AndroidJUnit4::class)
class ProcessDeathVerify {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val c get() = InstrumentationRegistry.getInstrumentation().targetContext.container

    @Test fun sessionSurvives() {
        val s = runBlocking { c.workouts.active() }
        assertNotNull("active session restored after process death", s)
        assertEquals(2, runBlocking { c.db.workouts().sets(s!!.id).size })
        assertTrue("rest end time kept", (s!!.restEndsAt ?: 0) > System.currentTimeMillis())
        // Today names the exercise to resume ("Riprendi · <esercizio>") and one tap reopens the session.
        rule.waitText("Riprendi ·", 20_000)
        screenshot("robust/process_death_oggi")
        rule.clickTextNoScroll("Riprendi ·", substring = true)
        rule.waitText("Recupero", 20_000)
        rule.onAllNodes(hasText("Salva serie"))[0].assertIsDisplayed()
        screenshot("robust/process_death_ripresa")
        Log.i(TAG, "ROBUST PASS | sessione, serie e recupero intatti dopo la chiusura forzata del processo; ripresa da Oggi con 1 tocco")
    }
}

/** After installing this version over the previous one (CI installs 1.1.0 first and runs its own E2E): data kept. */
@RunWith(AndroidJUnit4::class)
class UpgradeVerify {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val c get() = InstrumentationRegistry.getInstrumentation().targetContext.container

    @Test fun dataKeptAfterUpgrade() {
        val pid = runBlocking { c.settings.current().activeProfileId }
        assertTrue("profile kept", pid > 0)
        val completedList = runBlocking { c.db.workouts().completed(pid) }
        val completed = completedList.size
        assertTrue("completed sessions kept", completed >= 1)
        val sets = runBlocking { completedList.sumOf { c.db.workouts().sets(it.id).size } }
        assertTrue("logged sets kept", sets >= 1)
        val program = runBlocking { c.db.programs().active(pid) }
        assertNotNull("active program kept", program)
        val gyms = runBlocking { c.db.profiles().gyms(pid).size }
        assertTrue("gyms kept", gyms >= 1)
        rule.waitText("Oggi", 20_000)
        screenshot("robust/upgrade_oggi")
        Log.i(TAG, "ROBUST PASS | aggiornamento: profilo, $completed sedute completate, $sets serie, programma attivo e $gyms palestre conservati")
    }
}
