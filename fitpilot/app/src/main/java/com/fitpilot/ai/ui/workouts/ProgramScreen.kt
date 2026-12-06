package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.SplitType
import com.fitpilot.engine.progression.ProgressionEngine
import com.fitpilot.engine.training.TrainingEngine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun ProgramScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val lib by c.repo.library.collectAsState()
    val programState by remember(pid) { c.db.programs().observeActive(pid).map { Loaded(it) } }.collectAsState(initial = null)
    val program = programState?.value
    val templateEntities by remember(program?.id) {
        program?.let { c.db.programs().observeTemplates(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val bundle by produceState<com.fitpilot.ai.data.ProfileBundle?>(null, pid) { value = c.repo.loadBundle(pid) }
    var showRegen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val today = c.repo.today()

    Scaffold(
        topBar = { AppTopBar("Programma", onBack = { nav.back() }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (programState == null) { item { LoadingBox() }; return@LazyColumn }
            if (busy) item { LoadingBox("Generazione del programma…") }
            if (program == null) {
                item {
                    EmptyState(
                        title = "Nessun programma attivo",
                        message = "Il programma viene generato dal tuo profilo (obiettivi, giorni, attrezzatura e limitazioni).",
                        actionLabel = "Genera programma", onAction = { showRegen = true },
                    )
                }
                return@LazyColumn
            }
            val templates = templateEntities.map { c.repo.templateOf(it) }
            val plans = c.repo.weekPlans(program)
            val week = currentWeek(program, today)

            item {
                SectionCard(title = program.name) {
                    Text("Struttura: ${program.split.toEnumOr(SplitType.CUSTOM).labelIt}", style = MaterialTheme.typography.bodyMedium)
                    Text("${program.daysPerWeek} giorni a settimana · ${program.weeks} settimane · inizio ${fmtDay(program.startEpochDay)}",
                        style = MaterialTheme.typography.bodyMedium)
                    Text(if (week != null) "Settimana attuale: $week" else "Programma concluso", style = MaterialTheme.typography.titleSmall)
                    FlowRowCompat {
                        Button(onClick = { showRegen = true }, enabled = !busy) { Text("Rigenera programma") }
                        OutlinedButton(onClick = { nav.go(Routes.routineEditor(program.id)) }) { Text("Modifica esercizi") }
                        OutlinedButton(onClick = { nav.go(Routes.CALENDAR) }) { Text("Calendario") }
                    }
                }
            }

            val rationale = c.repo.rationale(program)
            if (rationale.isNotEmpty()) item {
                SectionCard(title = "Perché questo programma") {
                    rationale.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }

            items(templates, key = { "t" + it.index }) { t ->
                SectionCard(title = t.name) {
                    Text("${t.focus} · circa ${t.estimatedMinutes()} minuti", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (t.exercises.isEmpty()) Text("Nessun esercizio in questa seduta.")
                    t.exercises.forEachIndexed { i, pe ->
                        val ex = lib[pe.exerciseId]
                        Column(Modifier.fillMaxWidth()) {
                            Text("${i + 1}. ${exName(lib, pe.exerciseId)}" + (pe.supersetGroup?.let { " (superserie $it)" } ?: ""),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Dettagli esercizio") { nav.go(Routes.exerciseDetail(pe.exerciseId)) }
                                    .wrapContentHeight(Alignment.CenterVertically))
                            Text(prescriptionText(pe, ex), style = MaterialTheme.typography.bodySmall)
                            if (pe.rationale.isNotBlank()) Expandable("Perché questo esercizio") {
                                Text(pe.rationale, style = MaterialTheme.typography.bodySmall)
                                if (pe.alternatives.isNotEmpty()) Text("Alternative: " + pe.alternatives.joinToString { exName(lib, it) },
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (plans.isNotEmpty()) item {
                SectionCard(title = "Periodizzazione") {
                    Row(Modifier.fillMaxWidth()) {
                        listOf("Sett.", "Fase", "Serie ×", "RIR").forEachIndexed { i, h ->
                            Text(h, Modifier.weight(if (i == 1) 2f else 1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    plans.forEach { wp ->
                        val current = wp.week == week
                        Row(Modifier.fillMaxWidth()) {
                            val st = if (current) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium
                            Text("${wp.week}" + if (current) " (ora)" else "", Modifier.weight(1f), style = st)
                            Text(wp.phase.labelIt, Modifier.weight(2f), style = st)
                            Text(ProgressionEngine.fmt(wp.setMultiplier), Modifier.weight(1f), style = st)
                            Text((if (wp.rirOffset > 0) "+" else "") + wp.rirOffset, Modifier.weight(1f), style = st)
                        }
                    }
                    Text("\"Serie ×\" moltiplica le serie previste; \"RIR\" indica di quante ripetizioni in riserva cambia l'obiettivo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item {
                val perMuscle = TrainingEngine.weeklySetsPerMuscle(templates, lib, program.daysPerWeek)
                    .entries.sortedByDescending { it.value }.map { it.key.labelIt to it.value }
                val target = bundle?.let { TrainingEngine.weeklySetTarget(it.profile) }
                SectionCard(title = "Serie settimanali per muscolo") {
                    Text("Calcolate dalle sedute attuali (muscoli secondari contano mezza serie).", style = MaterialTheme.typography.bodySmall)
                    BarList(perMuscle, unit = "serie")
                    target?.let { Text("Volume indicativo per i muscoli principali: ${it.first}–${it.last} serie a settimana.", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }

    if (showRegen) {
        RegenerateDialog(
            initialWeeks = program?.weeks ?: 8,
            onDismiss = { showRegen = false },
            onConfirm = { weeks, split ->
                showRegen = false
                busy = true
                scope.launch {
                    val r = runCatching { c.repo.generateProgram(pid, weeks, split) }
                    busy = false
                    snackbar.showSnackbar(if (r.isSuccess) "Nuovo programma generato." else "Impossibile generare il programma: controlla profilo e attrezzatura.")
                }
            },
        )
    }
}

@Composable
private fun RegenerateDialog(initialWeeks: Int, onDismiss: () -> Unit, onConfirm: (Int, SplitType?) -> Unit) {
    var weeks by remember { mutableIntStateOf(if (initialWeeks in TrainingEngine.SUPPORTED_WEEKS) initialWeeks else 8) }
    var split by remember { mutableStateOf<SplitType?>(null) }
    val splitOptions: List<SplitType?> = listOf<SplitType?>(null) + SplitType.entries.filter { it != SplitType.CUSTOM }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rigenera programma") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text("Durata", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(TrainingEngine.SUPPORTED_WEEKS, setOf(weeks), { "$it settimane" }, { weeks = it })
                Text("Struttura", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(splitOptions, setOf(split), { it?.labelIt ?: "Automatica (consigliata)" }, { split = it })
                InfoBanner(
                    "Il nuovo programma parte da oggi. Dove possibile mantiene gli stessi esercizi (continuità delle progressioni) " +
                        "e preferisce quelli di cui hai già uno storico. Lo storico degli allenamenti e i record restano intatti; " +
                        "le sedute future del programma attuale vengono sostituite.",
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(weeks, split) }) { Text("Rigenera") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
