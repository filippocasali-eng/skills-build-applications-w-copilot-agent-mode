package com.fitpilot.ai.features.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.fitpilot.ai.BuildConfig
import com.fitpilot.ai.data.AppJson
import com.fitpilot.ai.data.AppSettings
import com.fitpilot.ai.data.Codec
import com.fitpilot.ai.data.FitRepository
import com.fitpilot.ai.data.SettingsStore
import com.fitpilot.ai.data.db.AppDatabase
import com.fitpilot.ai.data.db.DbSnapshot
import com.fitpilot.ai.data.db.SetLogEntity
import com.fitpilot.ai.data.db.WorkoutSessionEntity
import com.fitpilot.ai.data.db.restore
import com.fitpilot.ai.data.db.snapshot
import com.fitpilot.ai.features.security.BackupCrypto
import com.fitpilot.ai.features.security.SecretStore
import com.fitpilot.engine.io.Csv
import com.fitpilot.engine.io.WorkoutCsvImporter
import com.fitpilot.engine.model.ExerciseType
import com.fitpilot.engine.model.PlannedExercise
import com.fitpilot.engine.model.SlotRole
import com.fitpilot.engine.schedule.IcsExporter
import com.fitpilot.engine.schedule.SessionStatus
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupManifest(
    val format: String = FORMAT,
    val schemaVersion: Int,
    val appVersion: String,
    val createdAtMs: Long,
    val sha256: String,
    val photos: List<String>,
) { companion object { const val FORMAT = "fitpilot-backup" } }

@Serializable
data class BackupPayload(val db: DbSnapshot, val settings: AppSettings)

data class RestoreResult(val ok: Boolean, val message: String)
data class CsvImportResult(val sessions: Int, val sets: Int, val unmatched: List<String>, val errors: List<String>)

/**
 * Local backup/restore (ZIP: manifest + JSON payload + optional private photos), optionally encrypted with a password.
 * API keys are never exported. A SHA-256 checksum verifies integrity before anything is replaced.
 */
class BackupManager(private val context: Context, private val repo: FitRepository, private val settings: SettingsStore, private val secrets: SecretStore) {
    private val db: AppDatabase get() = repo.db
    private val photosDir get() = File(context.filesDir, "photos")

    suspend fun createBackup(includePhotos: Boolean, password: CharArray?): ByteArray {
        val s = settings.current()
        // Consents are not exported: they must be given again on the restoring device.
        val payload = BackupPayload(db.backup().snapshot(), s.copy(coachConsent = false, offConsent = false, healthConnectEnabled = false, healthConnectLastSync = 0))
        val json = AppJson.encodeToString(BackupPayload.serializer(), payload).toByteArray()
        val photos = if (includePhotos) photosDir.listFiles()?.filter { it.isFile }.orEmpty() else emptyList()
        val manifest = BackupManifest(schemaVersion = AppDatabase.VERSION, appVersion = BuildConfig.VERSION_NAME, createdAtMs = repo.now(), sha256 = sha256(json), photos = photos.map { it.name })
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry("manifest.json")); z.write(AppJson.encodeToString(BackupManifest.serializer(), manifest).toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("data.json")); z.write(json); z.closeEntry()
            photos.forEach { f -> z.putNextEntry(ZipEntry("photos/" + f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
        }
        val zip = bos.toByteArray()
        return if (password != null && password.isNotEmpty()) BackupCrypto.encrypt(zip, password) else zip
    }

    fun backupFileName(): String = "FitPilot-backup-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(java.time.LocalDateTime.now()) + ".fpbackup"

    fun isEncrypted(bytes: ByteArray) = BackupCrypto.isEncrypted(bytes)

    suspend fun restore(raw: ByteArray, password: CharArray?): RestoreResult {
        val zip = if (BackupCrypto.isEncrypted(raw)) {
            if (password == null || password.isEmpty()) return RestoreResult(false, "Il backup è protetto da password.")
            runCatching { BackupCrypto.decrypt(raw, password) }.getOrElse { return RestoreResult(false, "Password errata o file danneggiato.") }
        } else raw
        var manifest: BackupManifest? = null
        var data: ByteArray? = null
        val photos = mutableMapOf<String, ByteArray>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(zip)).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    val name = e.name
                    if (name.contains("..")) error("percorso non valido")
                    val bytes = z.readBytes()
                    when {
                        name == "manifest.json" -> manifest = AppJson.decodeFromString(BackupManifest.serializer(), String(bytes))
                        name == "data.json" -> data = bytes
                        name.startsWith("photos/") && name.length > 7 -> photos[name.removePrefix("photos/").substringAfterLast('/')] = bytes
                    }
                    e = z.nextEntry
                }
            }
        }.onFailure { return RestoreResult(false, "File di backup non leggibile.") }
        val m = manifest ?: return RestoreResult(false, "Manifest mancante: non è un backup FitPilot.")
        val d = data ?: return RestoreResult(false, "Dati mancanti nel backup.")
        if (m.format != BackupManifest.FORMAT) return RestoreResult(false, "Formato non riconosciuto.")
        if (m.schemaVersion > AppDatabase.VERSION) return RestoreResult(false, "Backup creato con una versione più recente dell'app: aggiorna FitPilot AI.")
        if (sha256(d) != m.sha256) return RestoreResult(false, "Checksum non valido: il file è corrotto o modificato.")
        val payload = runCatching { AppJson.decodeFromString(BackupPayload.serializer(), String(d)) }.getOrElse { return RestoreResult(false, "Contenuto del backup non valido.") }
        if (payload.db.profiles.isEmpty()) return RestoreResult(false, "Il backup non contiene profili.")
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.clearAllTables() }
        db.withTransaction { db.backup().restore(payload.db) }
        photosDir.mkdirs()
        photos.forEach { (n, b) -> File(photosDir, n).writeBytes(b) }
        val restoredActive = payload.settings.activeProfileId.takeIf { id -> payload.db.profiles.any { it.id == id } } ?: payload.db.profiles.first().id
        settings.update { payload.settings.copy(activeProfileId = restoredActive) }
        repo.reloadLibrary()
        return RestoreResult(true, "Ripristino completato: ${payload.db.profiles.size} profili, ${payload.db.workoutSessions.size} allenamenti, ${photos.size} foto.")
    }

    // ---- CSV ----

    suspend fun exportWorkoutsCsv(pid: Long): String {
        val lib = repo.library.value
        val zone = repo.zone()
        val fmtDate = DateTimeFormatter.ISO_LOCAL_DATE
        val fmtTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        val rows = db.workouts().completed(pid).sortedBy { it.startedAt }.flatMap { s ->
            val start = Instant.ofEpochMilli(s.startedAt).atZone(zone)
            val end = Instant.ofEpochMilli(s.endedAt ?: s.startedAt).atZone(zone)
            db.workouts().sets(s.id).map { x ->
                listOf(fmtDate.format(start), fmtTime.format(start), fmtTime.format(end), s.templateName, x.exerciseId, lib[x.exerciseId]?.nameIt ?: x.exerciseId,
                    x.setIndex.toString(), x.isWarmup.toString(), x.weightKg?.toString().orEmpty(), x.reps?.toString().orEmpty(), x.durationSec?.toString().orEmpty(),
                    x.distanceM?.toString().orEmpty(), x.rir?.toString().orEmpty(), x.rpe?.toString().orEmpty(), x.pain.toString(), x.note)
            }
        }
        return Csv.write(WorkoutCsvImporter.FITPILOT_HEADER, rows)
    }

    suspend fun exportMeasurementsCsv(pid: Long): String = Csv.write(listOf("date", "type", "value", "source"),
        db.tracking().measurements(pid).map { listOf(LocalDate.ofEpochDay(it.epochDay).toString(), it.type, it.value.toString(), it.source) })

    suspend fun exportNutritionCsv(pid: Long): String {
        val foods = db.nutrition().foods().associateBy { it.id }
        return Csv.write(listOf("date", "meal", "food", "grams", "kcal", "protein_g", "carbs_g", "fat_g"),
            db.nutrition().logs(pid).map { l ->
                val f = foods[l.foodId]
                fun v(x: Double?) = x?.let { "%.1f".format(java.util.Locale.ROOT, it * l.grams / 100) }.orEmpty()
                listOf(LocalDate.ofEpochDay(l.epochDay).toString(), l.meal, f?.nameIt ?: l.foodId, l.grams.toString(), v(f?.kcal), v(f?.protein), v(f?.carbs), v(f?.fat))
            })
    }

    /** Imports workout history from FitPilot, Strong or Hevy CSV exports. Exercises are matched to the local library by name. */
    suspend fun importWorkoutsCsv(pid: Long, text: String): CsvImportResult {
        val res = WorkoutCsvImporter.import(text, repo.zone())
        val lib = repo.library.value
        val gymId = repo.loadBundle(pid)?.gym?.id ?: 0L
        val unmatched = mutableSetOf<String>()
        var sessions = 0; var sets = 0
        val existingStarts = db.workouts().completed(pid).map { it.startedAt }.toSet()
        db.withTransaction {
            res.sets.groupBy { it.workoutKey }.forEach { (_, list) ->
                val first = list.first()
                if (first.startEpochMs in existingStarts) return@forEach // already imported: dedupe by start time
                val matched = list.mapNotNull { s -> lib.bestMatch(s.exerciseName)?.let { s to it } ?: run { unmatched += s.exerciseName; null } }
                if (matched.isEmpty()) return@forEach
                val plan = matched.map { it.second }.distinctBy { it.id }.mapIndexed { i, ex ->
                    PlannedExercise(ex.id, i, if (ex.type == ExerciseType.COMPOUND) SlotRole.MAIN else SlotRole.ACCESSORY, matched.count { it.second.id == ex.id && !it.first.isWarmup }.coerceIn(1, 10),
                        ex.defaultRepMin, ex.defaultRepMax, 2, 90, rationale = "Importato da CSV")
                }
                val sid = db.workouts().insert(WorkoutSessionEntity(profileId = pid, programId = null, scheduledId = null, templateName = first.workoutName.take(60), gymId = gymId,
                    startedAt = first.startEpochMs, endedAt = maxOf(first.endEpochMs, first.startEpochMs), status = "COMPLETED", planJson = Codec.plannedJson(plan), currentIndex = 0,
                    restEndsAt = null, restTotalSec = 0, pausedAt = null, pausedAccumMs = 0, sessionRpe = null, notes = "Importato", isDeload = false))
                sessions++
                val seen = mutableSetOf<String>()
                matched.forEachIndexed { i, (s, ex) ->
                    val key = "${ex.id}|${s.setIndex}|${s.isWarmup}"
                    val idx = if (key in seen) 100 + i else s.setIndex
                    seen += key
                    db.workouts().insertSet(SetLogEntity(sessionId = sid, exerciseId = ex.id, setIndex = idx, weightKg = s.weightKg, reps = s.reps, durationSec = s.durationSec,
                        distanceM = s.distanceM, rir = null, rpe = s.rpe, isWarmup = s.isWarmup, isDropSet = false, pain = false, side = "", note = s.notes.take(200),
                        completedAt = first.startEpochMs + i * 1000L))
                    sets++
                }
            }
        }
        return CsvImportResult(sessions, sets, unmatched.toList().sorted(), res.errors)
    }

    /** Calendar export of the planned sessions of the active program (RFC 5545). */
    suspend fun exportIcs(pid: Long): String? {
        val program = db.programs().active(pid) ?: return null
        val templates = db.programs().templates(program.id).associateBy { it.dayIndex }
        val s = settings.current()
        val events = db.programs().scheduled(program.id).filter { it.status == SessionStatus.PLANNED.name }.map { sc ->
            val t = templates[sc.templateIndex]
            val minutes = sc.adaptedMinutes ?: t?.let { repo.templateOf(it).estimatedMinutes() } ?: 60
            IcsExporter.Event("fitpilot-${sc.id}@fitpilot.local", sc.epochDay, "FitPilot: ${t?.name ?: "Allenamento"}", "Settimana ${sc.week} – ${program.name}", minutes)
        }
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").format(Instant.ofEpochMilli(repo.now()).atOffset(ZoneOffset.UTC))
        return IcsExporter.export(events, s.reminderHour, s.reminderMinute, repo.zone(), stamp)
    }

    // ---- Files ----

    fun write(uri: Uri, bytes: ByteArray) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("Impossibile scrivere il file") }
    fun read(uri: Uri): ByteArray = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Impossibile leggere il file")

    /** Writes a shareable file in the private cache (exposed only through the FileProvider when the user shares it). */
    fun cacheFile(name: String, content: ByteArray): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, name).apply { writeBytes(content) }
    }

    /** Irreversible deletion of every personal datum: database, settings, secrets, photos, exports. */
    suspend fun deleteEverything() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.clearAllTables() }
        AutoBackup.disable(context, secrets)
        secrets.clearAll()
        photosDir.deleteRecursively()
        File(context.cacheDir, "exports").deleteRecursively()
        settings.clearAll()
        repo.seedIfNeeded()
    }

    companion object {
        fun sha256(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    }
}
