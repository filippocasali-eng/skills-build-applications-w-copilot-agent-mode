package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.ProfileDraft
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.*
import kotlinx.coroutines.launch

private val DAY_LABELS = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")
private val WEEK_OPTIONS = listOf(4, 6, 8, 12)
private const val MAX_GOALS = 3

private fun prioLabel(p: Int) = when (p) { 1 -> "principale"; 2 -> "secondario"; else -> "terziario" }

@Composable
fun ProfileEditScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(ProfileDraft()) }
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var regenerate by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(pid) {
        val d = c.repo.draftOf(pid)
        if (d != null) {
            draft = d
            name = d.name
            age = d.age.toString()
            height = fmtNum(d.heightCm, if (d.heightCm % 1.0 == 0.0) 0 else 1)
            weight = fmtNum(d.weightKg, 1)
            target = d.targetWeightKg?.let { fmtNum(it, 1) }.orEmpty()
        }
        loaded = true
    }

    // Ordered list of selected goals: position = priority (1 = primary).
    val orderedGoals = draft.goals.sortedBy { it.priority }.map { it.goal }
    fun setGoals(list: List<Goal>) { draft = draft.copy(goals = list.mapIndexed { i, g -> GoalPriority(g, i + 1) }) }

    fun validate(): List<String> {
        val e = mutableListOf<String>()
        if (name.isBlank()) e += "Inserisci un nome."
        val a = age.toIntOrNull()
        if (a == null || a !in 14..99) e += "L'età deve essere compresa tra 14 e 99 anni."
        val h = height.toDoubleIt()
        if (h == null || h < 120.0 || h > 230.0) e += "L'altezza deve essere compresa tra 120 e 230 cm."
        val w = weight.toDoubleIt()
        if (w == null || w < 35.0 || w > 250.0) e += "Il peso deve essere compreso tra 35 e 250 kg."
        if (target.isNotBlank()) {
            val t = target.toDoubleIt()
            if (t == null || t < 35.0 || t > 250.0) e += "Il peso obiettivo deve essere compreso tra 35 e 250 kg (oppure lascialo vuoto)."
        }
        if (draft.goals.isEmpty()) e += "Seleziona almeno un obiettivo."
        if (draft.daysPerWeek !in 1..7) e += "I giorni di allenamento devono essere tra 1 e 7."
        if (draft.sessionMinutes !in 20..120) e += "La durata della seduta deve essere tra 20 e 120 minuti."
        return e
    }

    Scaffold(topBar = { AppTopBar("Modifica profilo", onBack = { nav.back() }) }) { padding ->
        if (!loaded) { Box(Modifier.padding(padding)) { LoadingBox() }; return@Scaffold }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                SectionCard(title = "Dati personali") {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        NumberField("Età", age, { age = it }, Modifier.weight(1f), suffix = "anni", decimal = false)
                        NumberField("Altezza", height, { height = it }, Modifier.weight(1f), suffix = "cm")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        NumberField("Peso", weight, { weight = it }, Modifier.weight(1f), suffix = "kg")
                        NumberField("Peso obiettivo", target, { target = it }, Modifier.weight(1f), suffix = "kg")
                    }
                    Text("Il peso obiettivo è facoltativo.", style = MaterialTheme.typography.bodySmall)
                    Text("Sesso (per le stime energetiche)", style = MaterialTheme.typography.titleSmall)
                    ChoiceChips(Sex.entries, setOf(draft.sex), { it.labelIt }, { draft = draft.copy(sex = it) })
                    Text("Esperienza", style = MaterialTheme.typography.titleSmall)
                    ChoiceChips(Experience.entries, setOf(draft.experience), { it.labelIt }, { draft = draft.copy(experience = it) })
                    Text("Livello di attività quotidiana", style = MaterialTheme.typography.titleSmall)
                    ChoiceChips(ActivityLevel.entries, setOf(draft.activityLevel), { it.labelIt }, { draft = draft.copy(activityLevel = it) })
                }
            }

            item {
                SectionCard(title = "Obiettivi") {
                    Text(
                        "Scegli fino a $MAX_GOALS obiettivi. Il primo è l'obiettivo principale; usa le frecce per cambiare l'ordine di priorità.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    orderedGoals.forEachIndexed { i, g ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}. ${g.labelIt} (${prioLabel(i + 1)})", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = {
                                val l = orderedGoals.toMutableList(); l.removeAt(i); l.add(i - 1, g); setGoals(l)
                            }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Aumenta priorità di ${g.labelIt}") }
                            IconButton(onClick = {
                                val l = orderedGoals.toMutableList(); l.removeAt(i); l.add(i + 1, g); setGoals(l)
                            }, enabled = i < orderedGoals.size - 1) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Riduci priorità di ${g.labelIt}") }
                        }
                    }
                    ChoiceChips(Goal.entries, orderedGoals.toSet(), { it.labelIt }, { g ->
                        if (g in orderedGoals) { setGoals(orderedGoals - g) }
                        else if (orderedGoals.size < MAX_GOALS) { setGoals(orderedGoals + g) }
                        else { errors = listOf("Puoi scegliere al massimo $MAX_GOALS obiettivi: deselezionane uno prima di aggiungerne un altro.") }
                    })
                }
            }

            item {
                SectionCard(title = "Disponibilità") {
                    Stepper("Giorni a settimana", "${draft.daysPerWeek}",
                        onMinus = { draft = draft.copy(daysPerWeek = (draft.daysPerWeek - 1).coerceAtLeast(1)) },
                        onPlus = { draft = draft.copy(daysPerWeek = (draft.daysPerWeek + 1).coerceAtMost(7)) })
                    Text("Giorni preferiti", style = MaterialTheme.typography.titleSmall)
                    ChoiceChips((1..7).toList(), draft.preferredDays, { DAY_LABELS[it - 1] }, { d ->
                        draft = draft.copy(preferredDays = if (d in draft.preferredDays) draft.preferredDays - d else draft.preferredDays + d)
                    })
                    val pref = draft.preferredDays.size
                    if (pref < draft.daysPerWeek) Text(
                        "Hai scelto $pref giorni preferiti su ${draft.daysPerWeek}: gli altri verranno assegnati automaticamente.",
                        style = MaterialTheme.typography.bodySmall,
                    ) else if (pref > draft.daysPerWeek) Text(
                        "Hai scelto più giorni preferiti dei giorni di allenamento: verranno usati i primi ${draft.daysPerWeek} della settimana.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Stepper("Minuti per seduta", "${draft.sessionMinutes}",
                        onMinus = { draft = draft.copy(sessionMinutes = (draft.sessionMinutes - 5).coerceIn(20, 120)) },
                        onPlus = { draft = draft.copy(sessionMinutes = (draft.sessionMinutes + 5).coerceIn(20, 120)) })
                    Text("Durata del programma", style = MaterialTheme.typography.titleSmall)
                    SegmentedChoice(WEEK_OPTIONS.map { "$it settimane" }, WEEK_OPTIONS.indexOf(draft.programWeeks).coerceAtLeast(0),
                        { draft = draft.copy(programWeeks = WEEK_OPTIONS[it]) })
                    if (draft.programWeeks !in WEEK_OPTIONS) Text("Durata attuale: ${draft.programWeeks} settimane.", style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                SectionCard(title = "Preferenze di allenamento") {
                    SwitchRow("Preferisco i macchinari", draft.prefersMachines) { draft = draft.copy(prefersMachines = it) }
                    SwitchRow("Includi cardio", draft.includeCardio) { draft = draft.copy(includeCardio = it) }
                    SwitchRow("Includi mobilità", draft.includeMobility) { draft = draft.copy(includeMobility = it) }
                    Text("Muscoli prioritari", style = MaterialTheme.typography.titleSmall)
                    Text("Riceveranno qualche serie in più nel programma.", style = MaterialTheme.typography.bodySmall)
                    ChoiceChips(Muscle.entries, draft.priorityMuscles, { it.labelIt }, { m ->
                        draft = draft.copy(priorityMuscles = if (m in draft.priorityMuscles) draft.priorityMuscles - m else draft.priorityMuscles + m)
                    })
                }
            }

            item {
                SectionCard(title = "Limitazioni e zone delicate") {
                    Text(
                        "Indica zone da trattare con prudenza (es. spalla destra). Il programma eviterà o limiterà gli esercizi che le sollecitano. " +
                            "Non sostituisce il parere di un medico o fisioterapista.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    draft.limitations.forEachIndexed { i, l ->
                        LimitationEditor(
                            l,
                            onChange = { n -> draft = draft.copy(limitations = draft.limitations.toMutableList().also { it[i] = n }) },
                            onRemove = { draft = draft.copy(limitations = draft.limitations.toMutableList().also { it.removeAt(i) }) },
                        )
                        HorizontalDivider()
                    }
                    OutlinedButton(onClick = { draft = draft.copy(limitations = draft.limitations + Limitation(BodyArea.SHOULDER)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(Spacing.s)); Text("Aggiungi limitazione")
                    }
                }
            }

            item {
                SectionCard {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Checkbox) { regenerate = !regenerate },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = regenerate, onCheckedChange = null)
                        Spacer(Modifier.width(Spacing.s))
                        Text("Rigenera programma", style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        "Obiettivi, giorni, durata, preferenze e limitazioni influenzano il programma solo se lo rigeneri. " +
                            "La rigenerazione crea un nuovo programma da oggi: storico degli allenamenti, record e progressi restano invariati " +
                            "e gli esercizi compatibili vengono mantenuti.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            if (errors.isNotEmpty()) item { InfoBanner(errors.joinToString("\n"), BannerTone.DANGER) }

            item {
                Button(
                    onClick = {
                        val e = validate()
                        errors = e
                        if (e.isEmpty()) {
                            saving = true
                            val d = draft.copy(
                                name = name.trim(), age = age.toInt(), heightCm = height.toDoubleIt()!!, weightKg = weight.toDoubleIt()!!,
                                targetWeightKg = target.toDoubleIt(),
                                limitations = draft.limitations.map { it.copy(note = it.note.trim().take(200)) },
                            )
                            scope.launch {
                                val ok = runCatching { c.repo.updateProfile(pid, d, regenerate) }.isSuccess
                                saving = false
                                if (ok) { nav.back() } else { errors = listOf("Salvataggio non riuscito. Riprova.") }
                            }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(if (saving) "Salvataggio…" else "Salva") }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LimitationEditor(l: Limitation, onChange: (Limitation) -> Unit, onRemove: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${l.area.labelIt} – ${l.side.labelIt}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Delete, contentDescription = "Rimuovi limitazione ${l.area.labelIt}") }
        }
        Text("Zona", style = MaterialTheme.typography.labelMedium)
        ChoiceChips(BodyArea.entries, setOf(l.area), { it.labelIt }, { onChange(l.copy(area = it)) })
        Text("Lato", style = MaterialTheme.typography.labelMedium)
        ChoiceChips(Side.entries, setOf(l.side), { it.labelIt.replaceFirstChar { ch -> ch.uppercase() } }, { onChange(l.copy(side = it)) })
        Text("Gravità", style = MaterialTheme.typography.labelMedium)
        ChoiceChips(LimitationSeverity.entries, setOf(l.severity), { it.labelIt }, { onChange(l.copy(severity = it)) })
        OutlinedTextField(l.note, { onChange(l.copy(note = it.take(200))) }, label = { Text("Nota (facoltativa)") }, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Attiva", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = l.active, onCheckedChange = { onChange(l.copy(active = it)) })
        }
    }
}
