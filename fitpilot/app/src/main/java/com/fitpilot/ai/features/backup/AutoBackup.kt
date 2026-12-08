package com.fitpilot.ai.features.backup

import android.content.Context
import com.fitpilot.ai.features.security.SecretStore
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fitpilot.ai.container
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Weekly automatic backup into a folder the user picked (for example one synced by their own cloud app). The file is
 * the same as a manual backup, without photos and always encrypted with the user's password. The password is kept in
 * [com.fitpilot.ai.features.security.SecretStore] (Android Keystore), never in plain settings, logs or backups. Only the
 * newest [KEEP] automatic files are kept; files the user made by hand are never touched.
 *
 * The configuration lives in its own preferences file, not in the app settings, so a restore on a new phone does not
 * bring back a folder permission that only existed on the old one.
 */
object AutoBackup {
    const val KEEP = 4
    const val PREFIX = "FitPilot-auto-"
    private const val PREFS = "auto_backup"
    private const val K_URI = "folder_uri"
    private const val K_LAST = "last_ok_ms"
    private const val K_ERROR = "last_error"
    private const val SECRET = "auto_backup_password"
    private const val WORK_PERIODIC = "fitpilot_auto_backup"
    private const val WORK_NOW = "fitpilot_auto_backup_now"

    data class State(val folderUri: String?, val lastOkMs: Long, val lastError: String?) {
        val enabled: Boolean get() = folderUri != null
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun state(ctx: Context): State = prefs(ctx).let { p ->
        State(p.getString(K_URI, null), p.getLong(K_LAST, 0), p.getString(K_ERROR, null))
    }

    /** Readable name of the chosen folder (last path segment of the tree), for display only. */
    fun folderLabel(uri: String?): String? = uri?.let { Uri.decode(it).substringAfterLast(':').substringAfterLast('/').ifBlank { "cartella scelta" } }

    fun enable(ctx: Context, tree: Uri, password: String) {
        val app = ctx.applicationContext
        app.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        app.container.secrets.put(SECRET, password)
        prefs(app).edit().putString(K_URI, tree.toString()).remove(K_ERROR).apply()
        val weekly = PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK_PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, weekly)
        runNow(app)
    }

    fun runNow(ctx: Context) {
        WorkManager.getInstance(ctx.applicationContext)
            .enqueueUniqueWork(WORK_NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
    }

    fun disable(ctx: Context, secrets: SecretStore = ctx.container.secrets) {
        val app = ctx.applicationContext
        val uri = state(app).folderUri
        // WorkManager may be unavailable (e.g. not initialised); disabling must still clear the rest.
        runCatching {
            val wm = WorkManager.getInstance(app)
            wm.cancelUniqueWork(WORK_PERIODIC)
            wm.cancelUniqueWork(WORK_NOW)
        }
        uri?.let { u -> runCatching { app.contentResolver.releasePersistableUriPermission(Uri.parse(u), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } }
        secrets.remove(SECRET)
        prefs(app).edit().clear().apply()
    }

    /** Automatic backup files to delete so that only the newest [keep] remain (names sort by date). */
    fun toDelete(names: List<String>, keep: Int = KEEP): List<String> =
        names.filter { it.startsWith(PREFIX) }.sortedDescending().drop(keep)

    fun fileName(now: LocalDateTime): String = PREFIX + DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(now) + ".fpbackup"

    /** Writes one backup now. Returns null on success, otherwise a short Italian reason (no personal data). */
    suspend fun perform(ctx: Context): String? {
        val app = ctx.applicationContext
        val uri = state(app).folderUri ?: return null
        val result = runCatching {
            val c = app.container
            val password = c.secrets.get(SECRET) ?: error("password non disponibile: riattiva il backup automatico")
            val bytes = c.backup.createBackup(includePhotos = false, password = password.toCharArray())
            val cr = app.contentResolver
            val tree = Uri.parse(uri)
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
            val doc = DocumentsContract.createDocument(cr, parent, "application/octet-stream", fileName(LocalDateTime.now()))
                ?: error("impossibile creare il file nella cartella")
            cr.openOutputStream(doc, "w")?.use { it.write(bytes) } ?: error("impossibile scrivere il file")
            // Keep only the newest automatic files.
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
            val found = mutableListOf<Pair<String, String>>()
            cr.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cur ->
                while (cur.moveToNext()) found += cur.getString(0) to (cur.getString(1) ?: "")
            }
            val names = toDelete(found.map { it.second }).toSet()
            found.filter { it.second in names }.forEach { (id, _) -> runCatching { DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, id)) } }
        }
        val p = prefs(app).edit()
        return if (result.isSuccess) { p.putLong(K_LAST, System.currentTimeMillis()).remove(K_ERROR).apply(); null }
        else {
            val reason = when (val e = result.exceptionOrNull()) {
                is SecurityException -> "la cartella non è più accessibile: sceglila di nuovo"
                else -> e?.message?.takeIf { it.length < 120 } ?: "errore di scrittura"
            }
            p.putString(K_ERROR, reason).apply(); reason
        }
    }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // Failures are recorded and shown in Backup ed esportazione; the weekly schedule simply tries again next time.
        AutoBackup.perform(applicationContext)
        return Result.success()
    }
}
