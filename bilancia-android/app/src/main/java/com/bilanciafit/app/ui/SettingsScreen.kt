@file:OptIn(ExperimentalMaterial3Api::class)

package com.bilanciafit.app.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bilanciafit.app.MainViewModel
import com.bilanciafit.app.data.Profile
import com.bilanciafit.engine.WeightUnit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val log by vm.ble.log.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<Profile?>(null) }
    var newBaby by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::backup) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::restoreBackup) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 32.dp)) {
        Text("Altro", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp))

        SectionTitle("Profili")
        Card {
            Column {
                profiles.orEmpty().forEach { p ->
                    ListItem(
                        headlineContent = { Text(p.name + if (p.id == active?.id) "  ✓" else "") },
                        supportingContent = {
                            Text(buildString {
                                append(if (p.baby) "Bimbo" else if (p.sex == "F") "Donna" else "Uomo")
                                append(" · ${p.person().ageAt(LocalDate.now())} anni · ${p.heightCm.toInt()} cm")
                                p.goalKg?.let { append(" · obiettivo ${vm.fmt(it)}") }
                            })
                        },
                        leadingContent = { Avatar(p.name, p.avatar) { vm.setActive(p.id) } },
                        trailingContent = { IconButton(onClick = { editing = p }) { Icon(Icons.Outlined.Edit, "Modifica ${p.name}") } },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { newBaby = false; editing = Profile(name = "", birthDate = "1990-01-01", heightCm = 170.0, avatar = profiles.orEmpty().size) }) {
                        Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(4.dp)); Text("Nuovo profilo")
                    }
                    if (profiles.orEmpty().any { !it.baby }) TextButton(onClick = {
                        newBaby = true
                        editing = Profile(name = "", birthDate = LocalDate.now().minusMonths(6).toString(), heightCm = 65.0, baby = true,
                            parentId = active?.takeIf { !it.baby }?.id, avatar = profiles.orEmpty().size)
                    }) { Icon(Icons.Outlined.ChildCare, null); Spacer(Modifier.width(4.dp)); Text("Profilo bimbo") }
                }
            }
        }

        SectionTitle("Preferenze")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Unità di peso", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WeightUnit.entries.forEachIndexed { i, u ->
                        SegmentedButton(s.unit == u, { vm.setUnit(u) }, SegmentedButtonDefaults.itemShape(i, 3), icon = {}) {
                            Text(when (u) { WeightUnit.KG -> "kg"; WeightUnit.LB -> "libbre"; WeightUnit.ST -> "stone" })
                        }
                    }
                }
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Sistema", "Chiaro", "Scuro").forEachIndexed { i, t ->
                        SegmentedButton(s.theme == i, { vm.setTheme(i) }, SegmentedButtonDefaults.itemShape(i, 3), icon = {}) { Text(t) }
                    }
                }
                SwitchRow("Usa l'impedenza della bilancia", "Più preciso. Spegnilo per avere solo stime da peso, altezza ed età.", s.useImpedance) { vm.setUseImpedance(it) }
                SwitchRow("Riconosci chi sale", "Con più profili, assegna la pesata alla persona con il peso più vicino.", s.autoUser) { vm.setAutoUser(it) }
            }
        }

        SectionTitle("Promemoria")
        Card {
            Column {
                Text("Fino a due promemoria al giorno. Non suonano se ti sei già pesato oggi.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(s.reminder1, s.reminder2).forEachIndexed { i, r ->
                    ListItem(
                        headlineContent = { Text("Promemoria ${i + 1}") },
                        supportingContent = { Text(if (r < 0) "Spento" else "Ogni giorno alle %02d:%02d".format(r / 60, r % 60)) },
                        trailingContent = {
                            Switch(r >= 0, { on ->
                                if (on) {
                                    if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    TimePickerDialog(ctx, { _, h, m ->
                                        val v = h * 60 + m
                                        if (i == 0) vm.setReminders(v, s.reminder2) else vm.setReminders(s.reminder1, v)
                                    }, if (i == 0) 7 else 21, if (i == 0) 30 else 0, true).show()
                                } else if (i == 0) vm.setReminders(-1, s.reminder2) else vm.setReminders(s.reminder1, -1)
                            })
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    )
                }
            }
        }

        SectionTitle("Bilancia")
        Card {
            Column {
                Text(s.deviceName?.let { "Associata: $it" } ?: "Nessuna bilancia associata", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        s.weightMapping != null -> "Lettura calibrata" + (s.impedanceMapping?.let { " · impedenza rilevata" } ?: " · impedenza non ancora rilevata")
                        s.deviceName != null -> "Protocollo standard oppure calibrazione alla prima pesata"
                        else -> "Collegala dalla scheda «Pesati»"
                    }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { vm.recalibrate() }, enabled = s.weightMapping != null) { Text("Ricalibra") }
                    OutlinedButton(onClick = { vm.forgetScale() }, enabled = s.deviceAddress != null) { Text("Dimentica") }
                }
            }
        }

        SectionTitle("Dati")
        Card {
            Column {
                Text("Tutto resta su questo telefono, nessun account e nessun server. Salva un backup ogni tanto.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    FilledTonalButton(onClick = { csv.launch("bilancia-fit-${LocalDate.now()}.csv") }) { Text("Esporta CSV") }
                    FilledTonalButton(onClick = { backup.launch("bilancia-fit-backup-${LocalDate.now()}.json") }) { Text("Backup") }
                }
                TextButton(onClick = { restore.launch(arrayOf("application/json", "*/*")) }) { Text("Ripristina da backup…") }
            }
        }

        SectionTitle("Diagnostica Bluetooth")
        Card {
            Column {
                Text("Se la bilancia non viene letta, copia questo registro e invialo a chi ti assiste: contiene solo i dati grezzi della bilancia.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = {
                        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("registro", log.joinToString("\n").ifEmpty { "(vuoto)" }))
                    }) { Text("Copia registro") }
                    OutlinedButton(onClick = { showLog = !showLog }) { Text(if (showLog) "Nascondi" else "Mostra") }
                }
                if (showLog) Text(log.takeLast(60).joinToString("\n").ifEmpty { "(vuoto)" }, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }

        Text("Bilancia Fit 1.0 · per bilance Bluetooth Deik FG830LB / FG220LB e compatibili.\nLe stime di composizione usano formule pubblicate (Sun 2003, Deurenberg 1991, Katch-McArdle) e non sono un dispositivo medico.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp, 20.dp))
    }

    editing?.let { p ->
        ProfileDialog(p, profiles.orEmpty(), onSave = { vm.saveProfile(it); editing = null }, onDelete = if (p.id != 0L && profiles.orEmpty().size > 1) ({ vm.deleteProfile(p); editing = null }) else null, onClose = { editing = null })
    }
}

@Composable
private fun SwitchRow(title: String, body: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(value, onChange)
    }
}

/** Shared by onboarding and the profile editor. */
@Composable
fun ProfileForm(p: Profile, others: List<Profile>, onChange: (Profile) -> Unit) {
    val ctx = LocalContext.current
    val birth = runCatching { LocalDate.parse(p.birthDate) }.getOrDefault(LocalDate.of(1990, 1, 1))
    var height by remember(p.id) { mutableStateOf(if (p.heightCm > 0) p.heightCm.toInt().toString() else "") }
    var goal by remember(p.id) { mutableStateOf(p.goalKg?.let { f1(it) } ?: "") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(p.name, { onChange(p.copy(name = it.take(30))) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("name"))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("M" to "Uomo", "F" to "Donna").forEachIndexed { i, (k, l) ->
                SegmentedButton(p.sex == k, { onChange(p.copy(sex = k)) }, SegmentedButtonDefaults.itemShape(i, 2), icon = {}) { Text(if (p.baby) (if (k == "M") "Maschio" else "Femmina") else l) }
            }
        }
        OutlinedButton(onClick = {
            DatePickerDialog(ctx, { _, y, m, d -> onChange(p.copy(birthDate = LocalDate.of(y, m + 1, d).toString())) }, birth.year, birth.monthValue - 1, birth.dayOfMonth)
                .apply { datePicker.maxDate = System.currentTimeMillis() }.show()
        }, modifier = Modifier.fillMaxWidth().testTag("birth")) {
            Text("Nato il " + birth.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(height, { height = it.filter(Char::isDigit).take(3); height.toDoubleOrNull()?.let { h -> onChange(p.copy(heightCm = h)) } },
                label = { Text("Altezza (cm)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag("height"))
            if (!p.baby) OutlinedTextField(goal, { goal = it; onChange(p.copy(goalKg = it.replace(',', '.').toDoubleOrNull()?.takeIf { g -> g in 20.0..300.0 })) },
                label = { Text("Obiettivo (kg)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f).testTag("goal"))
        }
        if (!p.baby) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Modalità atleta", style = MaterialTheme.typography.titleMedium)
                Text("Per chi si allena intensamente più volte a settimana", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(p.athlete, { onChange(p.copy(athlete = it)) })
        } else {
            val adults = others.filter { !it.baby }
            if (adults.isNotEmpty()) {
                Text("Chi lo tiene in braccio", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    adults.forEach { a -> FilterChip(p.parentId == a.id, { onChange(p.copy(parentId = a.id)) }, label = { Text(a.name) }) }
                }
            }
        }
    }
}

@Composable
private fun ProfileDialog(p0: Profile, all: List<Profile>, onSave: (Profile) -> Unit, onDelete: (() -> Unit)?, onClose: () -> Unit) {
    var p by remember { mutableStateOf(p0) }
    var confirm by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (p0.id == 0L) (if (p0.baby) "Nuovo profilo bimbo" else "Nuovo profilo") else "Modifica profilo") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { ProfileForm(p, all) { p = it } } },
        confirmButton = { TextButton(onClick = { onSave(p) }, enabled = p.name.isNotBlank() && p.heightCm in 30.0..250.0) { Text("Salva") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = { confirm = true }) { Text("Elimina", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onClose) { Text("Annulla") }
            }
        },
    )
    if (confirm && onDelete != null) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Eliminare ${p0.name}?") },
        text = { Text("Verranno cancellate anche tutte le sue misurazioni.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Elimina", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annulla") } },
    )
}

@Composable
fun OnboardingScreen(vm: MainViewModel) {
    var p by remember { mutableStateOf(Profile(name = "", birthDate = "1985-01-01", heightCm = 170.0)) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.systemBars).imePadding()
            .padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 24.dp)
    ) {
        ScaleFace("52,0", "kg", "La tua bilancia Deik, di nuovo al lavoro", connected = true, blinking = false)
        Text("Benvenuto in Bilancia Fit", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 20.dp))
        Text("Peso, grasso, muscoli, acqua, ossa e metabolismo dalla tua bilancia Bluetooth, con grafici e obiettivi. Niente account: i dati restano sul telefono.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
        Text("Il tuo profilo", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
        ProfileForm(p, emptyList()) { p = it }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { vm.saveProfile(p) }, enabled = p.name.isNotBlank() && p.heightCm in 100.0..250.0,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start"), colors = ButtonDefaults.buttonColors(containerColor = Coral),
        ) { Text("Inizia") }
        Text("Altezza, età e sesso servono a calcolare la composizione corporea.", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}
