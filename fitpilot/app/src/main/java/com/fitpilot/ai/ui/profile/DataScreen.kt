package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.features.backup.CsvImportResult
import com.fitpilot.ai.features.reminders.Reminders
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class CsvKind(val label: String, val file: String) {
    WORKOUTS("allenamenti", "allenamenti"), MEASUREMENTS("misure", "misure"), NUTRITION("nutrizione", "nutrizione")
}

@Composable
fun DataScreen(nav: NavHostController) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()

    var includePhotos by rememberSaveable { mutableStateOf(true) }
    var usePassword by rememberSaveable { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var password2 by remember { mutableStateOf("") }
    var pendingCsv by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var importResult by remember { mutableStateOf<CsvImportResult?>(null) }
    // Restore flow
    var restoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var restoreEncrypted by remember { mutableStateOf(false) }
    var restorePassword by remember { mutableStateOf("") }
    var askRestoreConfirm by remember { mutableStateOf(false) }
    // Delete flow
    var deleteStep by remember { mutableStateOf(0) }
    var deleteText by remember { mutableStateOf("") }

    // Automatic weekly backup: password first, then the folder (Android's folder picker).
    var autoState by remember { mutableStateOf(com.fitpilot.ai.features.backup.AutoBackup.state(ctx)) }
    var autoAsk by remember { mutableStateOf(false) }
    var autoPw by remember { mutableStateOf("") }
    var autoPw2 by remember { mutableStateOf("") }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        val pw = autoPw
        autoPw = ""; autoPw2 = ""
        if (uri != null && pw.length >= 8) {
            val ok = runCatching { com.fitpilot.ai.features.backup.AutoBackup.enable(ctx, uri, pw) }.isSuccess
            autoState = com.fitpilot.ai.features.backup.AutoBackup.state(ctx)
            message = if (ok) "Backup automatico attivo: il primo viene creato adesso, poi uno ogni settimana."
                else "Non è stato possibile usare questa cartella: scegline un'altra."
        }
    }
    LaunchedEffect(Unit) {
        // Refresh the status a few times after enabling (the first backup runs in the background).
        repeat(10) { kotlinx.coroutines.delay(1500); autoState = com.fitpilot.ai.features.backup.AutoBackup.state(ctx) }
    }

    fun runTask(label: String, block: suspend () -> String?) {
        if (busy != null) return
        busy = label
        scope.launch {
            val r = runCatching { block() }
            busy = null
            if (r.isFailure) {
                message = "Operazione non riuscita: controlla il file e riprova."
            } else {
                val msg = r.getOrNull()
                if (msg != null) message = msg
            }
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) {
            val pw = if (usePassword) password.toCharArray() else null
            val photos = includePhotos
            runTask("Creazione del backup…") {
                withContext(Dispatchers.IO) {
                    val bytes = c.backup.createBackup(photos, pw)
                    c.backup.write(uri, bytes)
                }
                password = ""
                password2 = ""
                val text = if (pw != null) "Backup salvato e protetto da password. Conserva la password: senza di essa il backup non è recuperabile." else "Backup salvato. Conservalo in un luogo sicuro (es. cloud personale o computer)."
                text
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runTask("Lettura del file…") {
            val bytes = withContext(Dispatchers.IO) { c.backup.read(uri) }
            restoreBytes = bytes
            restoreEncrypted = c.backup.isEncrypted(bytes)
            restorePassword = ""
            askRestoreConfirm = true
            null
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        val kind = pendingCsv?.let { runCatching { CsvKind.valueOf(it) }.getOrNull() }
        pendingCsv = null
        if (uri != null && kind != null) runTask("Esportazione CSV…") {
            val text = when (kind) {
                CsvKind.WORKOUTS -> c.backup.exportWorkoutsCsv(pid)
                CsvKind.MEASUREMENTS -> c.backup.exportMeasurementsCsv(pid)
                CsvKind.NUTRITION -> c.backup.exportNutritionCsv(pid)
            }
            withContext(Dispatchers.IO) { c.backup.write(uri, text.toByteArray(Charsets.UTF_8)) }
            "File CSV (${kind.label}) esportato."
        }
    }

    val icsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) { uri: Uri? ->
        if (uri != null) runTask("Esportazione calendario…") {
            val ics = c.backup.exportIcs(pid) ?: return@runTask "Nessun programma attivo da esportare."
            withContext(Dispatchers.IO) { c.backup.write(uri, ics.toByteArray(Charsets.UTF_8)) }
            "Calendario esportato: puoi importarlo nell'app Calendario."
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runTask("Importazione allenamenti…") {
            val text = withContext(Dispatchers.IO) { String(c.backup.read(uri), Charsets.UTF_8) }
            importResult = c.backup.importWorkoutsCsv(pid, text)
            null
        }
    }

    val stamp = remember { LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) }
    val passwordOk = !usePassword || (password.length >= 8 && password == password2)

    Scaffold(topBar = { AppTopBar("Backup ed esportazione", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            busy?.let { b ->
                item {
                    Column(Modifier.fillMaxWidth()) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(b, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                SectionCard(title = "Backup automatico") {
                    val st = autoState
                    if (!st.enabled) {
                        Text("Ogni settimana FitPilot salva da solo un backup cifrato in una cartella che scegli tu (per esempio una cartella " +
                            "sincronizzata con il tuo cloud). Così, se cambi o perdi il telefono, i tuoi allenamenti non vanno persi.",
                            style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { autoAsk = true }, enabled = busy == null, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text("Attiva backup automatico")
                        }
                    } else {
                        Text("Attivo · cartella: ${com.fitpilot.ai.features.backup.AutoBackup.folderLabel(st.folderUri)}", style = MaterialTheme.typography.titleSmall)
                        Text(if (st.lastOkMs > 0) "Ultimo backup: " + java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", java.util.Locale.ITALIAN)
                            .format(java.time.Instant.ofEpochMilli(st.lastOkMs).atZone(java.time.ZoneId.systemDefault())) else "Primo backup in corso…",
                            style = MaterialTheme.typography.bodySmall)
                        st.lastError?.let { Text("Ultimo tentativo non riuscito: $it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        Text("Vengono conservati gli ultimi ${com.fitpilot.ai.features.backup.AutoBackup.KEEP} backup automatici, senza foto, cifrati con la tua password. " +
                            "Per ripristinarli su un altro telefono usa «Ripristina backup» e la stessa password.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            OutlinedButton(onClick = { com.fitpilot.ai.features.backup.AutoBackup.runNow(ctx); message = "Backup in corso: lo stato si aggiorna tra pochi secondi." },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Esegui ora") }
                            OutlinedButton(onClick = { com.fitpilot.ai.features.backup.AutoBackup.disable(ctx); autoState = com.fitpilot.ai.features.backup.AutoBackup.state(ctx) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Disattiva") }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Backup completo") {
                    Text(
                        "Salva tutti i dati (profili, programmi, allenamenti, misure, nutrizione, impostazioni) in un unico file. " +
                            "Consensi e chiavi API non vengono inclusi e vanno ridati sul nuovo dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    CheckRow("Includi le foto dei progressi", includePhotos) { includePhotos = it }
                    CheckRow("Proteggi con password (consigliato)", usePassword) { usePassword = it }
                    if (usePassword) {
                        OutlinedTextField(password, { password = it }, label = { Text("Password (almeno 8 caratteri)") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                            isError = password.isNotEmpty() && password.length < 8)
                        OutlinedTextField(password2, { password2 = it }, label = { Text("Conferma password") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                            isError = password2.isNotEmpty() && password2 != password)
                        if (password2.isNotEmpty() && password2 != password) Text("Le password non coincidono.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Text("Se dimentichi la password il backup non potrà essere ripristinato.", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { backupLauncher.launch(c.backup.backupFileName()) },
                        enabled = busy == null && passwordOk,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text("Crea backup") }
                }
            }
            item {
                SectionCard(title = "Ripristina backup") {
                    Text("Sostituisce tutti i dati attuali con quelli del file di backup scelto.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("*/*")) }, enabled = busy == null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Scegli file di backup")
                    }
                }
            }
            item {
                SectionCard(title = "Esporta CSV") {
                    Text("File leggibili con fogli di calcolo, per il profilo attivo.", style = MaterialTheme.typography.bodySmall)
                    FlowRowCompat {
                        CsvKind.entries.forEach { k ->
                            OutlinedButton(onClick = {
                                pendingCsv = k.name
                                csvLauncher.launch("FitPilot-${k.file}-$stamp.csv")
                            }, enabled = busy == null, modifier = Modifier.heightIn(min = 48.dp)) { Text(k.label.replaceFirstChar { it.uppercase() }) }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Importa allenamenti da CSV") {
                    Text(
                        "Supporta esportazioni di Strong, Hevy e FitPilot. Gli esercizi vengono abbinati alla libreria per nome; " +
                            "gli allenamenti già presenti (stessa data e ora di inizio) vengono ignorati.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")) },
                        enabled = busy == null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Scegli file CSV") }
                    importResult?.let { r ->
                        InfoBanner("Importati ${r.sessions} allenamenti e ${r.sets} serie.", if (r.sessions > 0) BannerTone.INFO else BannerTone.WARNING)
                        if (r.unmatched.isNotEmpty()) {
                            Text("Esercizi non riconosciuti (${r.unmatched.size}), le loro serie non sono state importate:", style = MaterialTheme.typography.titleSmall)
                            Text(r.unmatched.take(30).joinToString(", ") + if (r.unmatched.size > 30) "…" else "", style = MaterialTheme.typography.bodySmall)
                        }
                        if (r.errors.isNotEmpty()) {
                            Text("Righe con errori (${r.errors.size}):", style = MaterialTheme.typography.titleSmall)
                            Text(r.errors.take(20).joinToString("\n") + if (r.errors.size > 20) "\n…" else "", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Calendario") {
                    Text("Esporta le sessioni pianificate in formato .ics per importarle nell'app Calendario (all'orario del promemoria).", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        scope.launch {
                            if (c.db.programs().active(pid) == null) {
                                message = "Nessun programma attivo da esportare."
                            } else {
                                icsLauncher.launch("FitPilot-calendario-$stamp.ics")
                            }
                        }
                    }, enabled = busy == null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Esporta calendario") }
                }
            }
            item {
                SectionCard(title = "Elimina tutti i dati") {
                    Text(
                        "Cancella definitivamente dal dispositivo tutti i profili, allenamenti, misure, foto, impostazioni e chiavi salvate. " +
                            "L'operazione non può essere annullata: crea prima un backup se vuoi conservare i dati.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        onClick = { deleteStep = 1; deleteText = "" },
                        enabled = busy == null,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text("Elimina tutti i dati") }
                }
            }
        }
    }

    // ---- Restore dialogs ----
    if (askRestoreConfirm && restoreBytes != null) {
        AlertDialog(
            onDismissRequest = { askRestoreConfirm = false; restoreBytes = null; restorePassword = "" },
            title = { Text("Ripristinare il backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Text("Tutti i dati attuali verranno sostituiti da quelli del backup. L'operazione non può essere annullata.")
                    if (restoreEncrypted) OutlinedTextField(restorePassword, { restorePassword = it }, label = { Text("Password del backup") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bytes = restoreBytes
                        val pw = if (restoreEncrypted) restorePassword.toCharArray() else null
                        askRestoreConfirm = false; restoreBytes = null; restorePassword = ""
                        if (bytes != null) runTask("Ripristino in corso…") {
                            val r = withContext(Dispatchers.IO + NonCancellable) { c.backup.restore(bytes, pw) }
                            if (r.ok) {
                                val s = c.settings.current()
                                if (s.reminderEnabled) Reminders.schedule(ctx, s.reminderHour, s.reminderMinute) else Reminders.cancel(ctx)
                            }
                            r.message
                        }
                    },
                    enabled = !restoreEncrypted || restorePassword.isNotEmpty(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Sostituisci i dati") }
            },
            dismissButton = { TextButton(onClick = { askRestoreConfirm = false; restoreBytes = null; restorePassword = "" }) { Text("Annulla") } },
        )
    }

    // ---- Delete dialogs (double confirmation) ----
    if (autoAsk) AlertDialog(
        onDismissRequest = { autoAsk = false; autoPw = ""; autoPw2 = "" },
        title = { Text("Password del backup automatico") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text("I backup automatici sono sempre cifrati. Scegli una password che ricorderai: servirà per ripristinarli su un altro telefono.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(autoPw, { autoPw = it }, label = { Text("Password (almeno 8 caratteri)") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), isError = autoPw.isNotEmpty() && autoPw.length < 8)
                OutlinedTextField(autoPw2, { autoPw2 = it }, label = { Text("Conferma password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), isError = autoPw2.isNotEmpty() && autoPw2 != autoPw)
                Text("Poi scegli la cartella in cui salvarli.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton({ autoAsk = false; folderLauncher.launch(null) }, enabled = autoPw.length >= 8 && autoPw == autoPw2, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Scegli cartella")
            }
        },
        dismissButton = { TextButton({ autoAsk = false; autoPw = ""; autoPw2 = "" }, Modifier.heightIn(min = 48.dp)) { Text("Annulla") } },
    )
    if (deleteStep == 1) ConfirmDialog(
        title = "Eliminare tutti i dati?",
        text = "Verranno cancellati definitivamente tutti i profili, gli allenamenti, le misure, le foto, le impostazioni e le chiavi API salvate su questo dispositivo.",
        confirm = "Continua", destructive = true,
        onConfirm = { deleteStep = 2 },
        onDismiss = { deleteStep = 0 },
    )
    if (deleteStep == 2) AlertDialog(
        onDismissRequest = { deleteStep = 0 },
        title = { Text("Conferma definitiva") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text("Per confermare scrivi ELIMINA nel campo qui sotto.")
                OutlinedTextField(deleteText, { deleteText = it.take(20) }, singleLine = true, label = { Text("Scrivi ELIMINA") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    deleteStep = 0
                    runTask("Eliminazione in corso…") {
                        Reminders.cancel(ctx)
                        withContext(Dispatchers.IO + NonCancellable) { c.backup.deleteEverything() }
                        "Tutti i dati sono stati eliminati."
                    }
                },
                enabled = deleteText.trim() == "ELIMINA",
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Elimina definitivamente") }
        },
        dismissButton = { TextButton(onClick = { deleteStep = 0 }) { Text("Annulla") } },
    )

    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
