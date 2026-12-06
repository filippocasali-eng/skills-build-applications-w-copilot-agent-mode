package com.fitpilot.ai

import com.fitpilot.ai.features.coach.CoachSnapshot
import com.fitpilot.ai.features.nutrition.NutritionRepository
import com.fitpilot.ai.features.security.BackupCrypto
import com.fitpilot.engine.coach.ProgressInfo
import com.fitpilot.engine.coach.RecompInfo
import org.junit.Assert.*
import org.junit.Test

class PureLogicTest {
    @Test
    fun backupCryptoRoundTripAndWrongPassword() {
        val data = "dati di prova".toByteArray()
        val enc = BackupCrypto.encrypt(data, "pw".toCharArray())
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertArrayEquals(data, BackupCrypto.decrypt(enc, "pw".toCharArray()))
        assertThrows(Exception::class.java) { BackupCrypto.decrypt(enc, "no".toCharArray()) }
    }

    @Test
    fun openFoodFactsParsing() {
        val body = """{"status":1,"product":{"product_name_it":"Yogurt greco","brands":"Marca","serving_quantity":"170",
            "nutriments":{"energy-kcal_100g":97,"proteins_100g":9,"carbohydrates_100g":3.9,"fat_100g":5,"fiber_100g":0}}}"""
        val f = NutritionRepository.parseOff("8001234567890", body)!!
        assertEquals("off_8001234567890", f.id)
        assertEquals(97.0, f.kcal, 0.01)
        assertEquals(170.0, f.defaultPortionG, 0.01)
        assertTrue(f.source.contains("Open Food Facts"))
        assertNull(NutritionRepository.parseOff("1", """{"status":0}"""))
        assertNull("missing macros", NutritionRepository.parseOff("1", """{"status":1,"product":{"nutriments":{"energy-kcal_100g":10}}}"""))
    }

    @Test
    fun minimizedContextHasNoName() {
        val snap = CoachSnapshot("NomeSegreto", null, emptyMap(), ProgressInfo(2, 1, 0, emptyList(), emptyList(), null), emptyList(),
            RecompInfo(null, null, null, null, 0), null, null, emptyList())
        val json = snap.minimizedJson("Ricomposizione", "Intermedio")
        assertFalse(json.contains("NomeSegreto"))
        assertTrue(json.contains("Ricomposizione"))
    }

    private fun set(session: Long, ex: String, idx: Int, w: Double, at: Long, warm: Boolean = false) =
        com.fitpilot.ai.data.db.SetLogEntity(sessionId = session, exerciseId = ex, setIndex = idx, weightKg = w, reps = 8, durationSec = null,
            distanceM = null, rir = null, rpe = null, isWarmup = warm, isDropSet = false, pain = false, side = "", note = "", completedAt = at)

    @Test
    fun previousPerformanceUsesLatestOtherSessionPerExercise() {
        val day = 86_400_000L
        val all = listOf(
            set(1, "squat", 1, 80.0, 10 * day), set(1, "squat", 2, 80.0, 10 * day + 60_000),
            set(2, "squat", 2, 85.0, 17 * day + 60_000), set(2, "squat", 1, 85.0, 17 * day), set(2, "squat", 1, 40.0, 17 * day - 60_000, warm = true),
            set(2, "bench", 1, 60.0, 17 * day + 120_000),
            set(3, "squat", 1, 999.0, 20 * day), // the running session: must be ignored
        )
        val prev = com.fitpilot.ai.ui.workout.previousPerformance(all, currentSessionId = 3, zone = java.time.ZoneOffset.UTC)
        val squat = prev.getValue("squat")
        assertEquals(17L, squat.epochDay)
        assertEquals(listOf(40.0, 85.0, 85.0), squat.sets.map { it.weightKg })
        assertTrue(squat.sets.first().isWarmup)
        assertEquals(listOf(60.0), prev.getValue("bench").sets.map { it.weightKg })
        assertTrue(com.fitpilot.ai.ui.workout.previousPerformance(emptyList(), 1, java.time.ZoneOffset.UTC).isEmpty())
    }
}
