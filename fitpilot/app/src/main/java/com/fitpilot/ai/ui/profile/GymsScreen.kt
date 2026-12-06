package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.toDomain
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.Equipment
import com.fitpilot.engine.model.Gym
import com.fitpilot.engine.model.LoadIncrements
import kotlinx.coroutines.launch

/** "25; 20; 15" ↔ list. Semicolons separate values because the comma is the Italian decimal separator. */
private fun listToText(l: List<Double>): String = l.joinToString("; ") { numText(it) }
private fun textToList(s: String): List<Double>? {
    val parts = s.split(';', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    val values = parts.map { it.toDoubleIt() ?: return null }
    if (values.any { it <= 0.0 || it > 500.0 }) return null
    return values.distinct().sorted()
}
private fun numText(v: Double): String = fmtNum(v, 2).trimEnd('0').trimEnd(',')

/** Editable text state for a gym. */
private class GymForm(g: Gym) {
    val id = g.id
    var name by mutableStateOf(g.name)
    var equipment by mutableStateOf(g.equipment)
    var barbell by mutableStateOf(numText(g.increments.barbellKg))
    var bar by mutableStateOf(numText(g.increments.barbellBarKg))
    var plates by mutableStateOf(listToText(g.increments.plates.sortedDescending()))
    var dumbbells by mutableStateOf(listToText(g.increments.dumbbells.sorted()))
    var kettlebells by mutableStateOf(listToText(g.increments.kettlebells.sorted()))
    var machine by mutableStateOf(numText(g.increments.machineKg))
    var cable by mutableStateOf(numText(g.increments.cableKg))
    var smith by mutableStateOf(numText(g.increments.smithKg))
    var plateLoaded by mutableStateOf(numText(g.increments.plateLoadedKg))
    var assisted by mutableStateOf(numText(g.increments.assistedKg))

    /** Returns the gym or the list of validation errors. */
    fun build(): Pair<Gym?, List<String>> {
        val e = mutableListOf<String>()
        if (name.isBlank()) e += "Inserisci il nome della palestra."
        if (equipment.isEmpty()) e += "Seleziona almeno un'attrezzatura (anche solo \"Corpo libero\")."
        fun step(label: String, s: String, max: Double = 50.0): Double {
            val v = s.toDoubleIt()
            if (v == null || v <= 0.0 || v > max) { e += "$label: inserisci un valore tra 0 e ${fmtThousands(max)} kg."; return 1.0 }
            return v
        }
        val barbellKg = step("Incremento bilanciere", barbell)
        val barKg = step("Peso del bilanciere", bar, 40.0)
        val machineKg = step("Incremento macchinari", machine)
        val cableKg = step("Incremento cavi", cable)
        val smithKg = step("Incremento multipower", smith)
        val plateLoadedKg = step("Incremento macchine a dischi", plateLoaded)
        val assistedKg = step("Incremento macchine assistite", assisted)
        val p = textToList(plates)
        if (p == null || p.isEmpty()) e += "Dischi: inserisci i pesi separati da punto e virgola (es. 20; 10; 5; 2,5; 1,25)."
        val d = textToList(dumbbells)
        if (d == null || d.isEmpty()) e += "Manubri: inserisci i pesi separati da punto e virgola (es. 2; 4; 6; 8)."
        val k = textToList(kettlebells)
        if (k == null || k.isEmpty()) e += "Kettlebell: inserisci i pesi separati da punto e virgola (es. 8; 12; 16)."
        if (e.isNotEmpty()) return null to e
        val inc = LoadIncrements(
            barbellKg = barbellKg, barbellBarKg = barKg, plates = p!!.sortedDescending(), dumbbells = d!!, kettlebells = k!!,
            machineKg = machineKg, cableKg = cableKg, smithKg = smithKg, plateLoadedKg = plateLoadedKg, assistedKg = assistedKg,
        )
        return Gym(id = id, name = name.trim().take(40), equipment = equipment, increments = inc) to emptyList()
    }
}

@Composable
fun GymsScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val gyms by remember(pid) { c.db.profiles().observeGyms(pid) }.collectAsState(initial = emptyList())
    val profile by remember(pid) { c.db.profiles().observe(pid) }.collectAsState(initial = null)
    var form by remember { mutableStateOf<GymForm?>(null) }
    var makeActive by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var offerRegen by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val activeId = profile?.activeGymId ?: gyms.firstOrNull()?.id

    val editing = form
    BackHandler(enabled = editing != null) { form = null; errors = emptyList() }
    Scaffold(topBar = {
        AppTopBar(if (editing == null) "Palestre" else if (editing.id == 0L) "Nuova palestra" else "Modifica palestra",
            onBack = { if (form != null) { form = null; errors = emptyList() } else nav.back() })
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (editing == null) {
                item {
                    Text(
                        "Il programma usa l'attrezzatura della palestra attiva e arrotonda i carichi agli incrementi reali disponibili. " +
                            "I carichi su macchine e cavi vengono confrontati solo all'interno della stessa palestra.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (gyms.isEmpty()) item { EmptyState("Nessuna palestra", "Aggiungi la palestra in cui ti alleni per adattare esercizi e carichi.") }
                items(gyms, key = { it.id }) { ge ->
                    val g = ge.toDomain()
                    val isActive = g.id == activeId
                    SectionCard(title = g.name) {
                        if (isActive) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(Spacing.xs)); Text("Palestra attiva", style = MaterialTheme.typography.labelLarge)
                        }
                        Text("${g.equipment.size} tipi di attrezzatura · bilanciere ${fmtKg(g.increments.barbellBarKg)} · incremento ${fmtKg(g.increments.barbellKg)}",
                            style = MaterialTheme.typography.bodySmall)
                        FlowRowCompat {
                            OutlinedButton(onClick = { form = GymForm(g); makeActive = isActive; errors = emptyList() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Modifica") }
                            if (!isActive) FilledTonalButton(onClick = {
                                scope.launch {
                                    c.repo.saveGym(pid, g, makeActive = true)
                                    offerRegen = true
                                }
                            }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Imposta come attiva") }
                            if (!isActive && gyms.size > 1) TextButton(onClick = { deleteId = g.id }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Elimina") }
                        }
                    }
                }
                item {
                    Button(onClick = {
                        form = GymForm(Gym(0, "", Equipment.COMMERCIAL_GYM)); makeActive = gyms.isEmpty(); errors = emptyList()
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(Spacing.s)); Text("Aggiungi palestra")
                    }
                }
            } else {
                item {
                    SectionCard(title = "Nome") {
                        OutlinedTextField(editing.name, { editing.name = it.take(40) }, label = { Text("Nome della palestra") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Imposta come palestra attiva", modifier = Modifier.weight(1f))
                            Switch(checked = makeActive, onCheckedChange = { makeActive = it }, enabled = editing.id != activeId || editing.id == 0L)
                        }
                    }
                }
                item {
                    SectionCard(title = "Attrezzatura disponibile") {
                        FlowRowCompat {
                            AssistChip(onClick = { editing.equipment = Equipment.COMMERCIAL_GYM }, label = { Text("Palestra completa") })
                            AssistChip(onClick = { editing.equipment = Equipment.HOME_BASIC }, label = { Text("Casa base") })
                            AssistChip(onClick = { editing.equipment = Equipment.TRAVEL }, label = { Text("Viaggio") })
                        }
                        ChoiceChips(Equipment.entries, editing.equipment, { it.labelIt }, { eq ->
                            editing.equipment = if (eq in editing.equipment) editing.equipment - eq else editing.equipment + eq
                        })
                    }
                }
                item {
                    SectionCard(title = "Bilanciere e dischi") {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            NumberField("Peso bilanciere", editing.bar, { editing.bar = it }, Modifier.weight(1f), suffix = "kg")
                            NumberField("Incremento minimo", editing.barbell, { editing.barbell = it }, Modifier.weight(1f), suffix = "kg")
                        }
                        Text("Incremento totale minimo (es. 2,5 = due dischi da 1,25 kg).", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(editing.plates, { editing.plates = it.take(200) }, label = { Text("Dischi disponibili (kg)") },
                            supportingText = { Text("Separati da punto e virgola, es. 25; 20; 10; 5; 2,5; 1,25") }, modifier = Modifier.fillMaxWidth())
                    }
                }
                item {
                    SectionCard(title = "Manubri e kettlebell") {
                        OutlinedTextField(editing.dumbbells, { editing.dumbbells = it.take(400) }, label = { Text("Manubri disponibili (kg)") },
                            supportingText = { Text("Separati da punto e virgola") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(editing.kettlebells, { editing.kettlebells = it.take(200) }, label = { Text("Kettlebell disponibili (kg)") },
                            supportingText = { Text("Separati da punto e virgola") }, modifier = Modifier.fillMaxWidth())
                    }
                }
                item {
                    SectionCard(title = "Incrementi di macchinari e cavi") {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            NumberField("Macchinari", editing.machine, { editing.machine = it }, Modifier.weight(1f), suffix = "kg")
                            NumberField("Cavi", editing.cable, { editing.cable = it }, Modifier.weight(1f), suffix = "kg")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            NumberField("Multipower", editing.smith, { editing.smith = it }, Modifier.weight(1f), suffix = "kg")
                            NumberField("Macchine a dischi", editing.plateLoaded, { editing.plateLoaded = it }, Modifier.weight(1f), suffix = "kg")
                        }
                        NumberField("Macchine assistite", editing.assisted, { editing.assisted = it }, Modifier.fillMaxWidth(), suffix = "kg")
                    }
                }
                if (errors.isNotEmpty()) item { InfoBanner(errors.joinToString("\n"), BannerTone.DANGER) }
                item {
                    Button(onClick = {
                        val (gym, e) = editing.build()
                        errors = e
                        if (gym != null) scope.launch {
                            val equipmentChanged = gyms.firstOrNull { it.id == gym.id }?.toDomain()?.equipment != gym.equipment
                            val wasActive = gym.id != 0L && gym.id == activeId
                            val ok = runCatching { c.repo.saveGym(pid, gym, makeActive) }.isSuccess
                            if (!ok) { errors = listOf("Salvataggio non riuscito."); return@launch }
                            form = null
                            if ((makeActive && !wasActive) || (wasActive && equipmentChanged)) { offerRegen = true } else { message = "Palestra salvata." }
                        }
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Salva palestra") }
                }
            }
        }
    }

    if (offerRegen) ConfirmDialog(
        title = "Rigenerare il programma?",
        text = "La palestra attiva è cambiata. Vuoi rigenerare il programma con l'attrezzatura disponibile? Storico e progressi restano invariati e gli esercizi compatibili vengono mantenuti.",
        confirm = "Rigenera", dismiss = "Non ora",
        onConfirm = {
            offerRegen = false
            scope.launch {
                val weeks = c.db.programs().active(pid)?.weeks?.takeIf { it > 0 } ?: 8
                message = runCatching { c.repo.generateProgram(pid, weeks) }.fold({ "Programma rigenerato." }, { "Non è stato possibile rigenerare il programma." })
            }
        },
        onDismiss = { offerRegen = false },
    )

    deleteId?.let { id ->
        ConfirmDialog(
            title = "Eliminare la palestra?",
            text = "La palestra verrà rimossa. Gli allenamenti già registrati restano nello storico.",
            confirm = "Elimina", destructive = true,
            onConfirm = { deleteId = null; scope.launch { c.db.profiles().deleteGym(id) } },
            onDismiss = { deleteId = null },
        )
    }

    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}
