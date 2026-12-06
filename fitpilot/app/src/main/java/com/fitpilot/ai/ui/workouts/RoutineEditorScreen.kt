package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.db.ProgramEntity
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.DurationEstimator
import com.fitpilot.engine.model.PlannedExercise
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Edits the templates of a program (a user routine has exactly one). Every change is saved immediately through
 * FitRepository.updateTemplateExercises, so nothing is lost when leaving to pick an exercise from the library.
 */
@Composable
fun RoutineEditorScreen(nav: NavHostController, entry: NavBackStackEntry, programId: Long) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val lib by c.repo.library.collectAsState()
    val all by remember(pid) { c.db.programs().observeAll(pid) }.collectAsState(initial = emptyList())
    val program: ProgramEntity? = all.firstOrNull { it.id == programId }
    val templatesState by remember(programId) { c.db.programs().observeTemplates(programId).map { Loaded(it) } }.collectAsState(initial = null)
    val templates = templatesState?.value.orEmpty()
    var selIndex by rememberSaveable { mutableIntStateOf(0) }
    val current = templates.getOrNull(selIndex.coerceIn(0, (templates.size - 1).coerceAtLeast(0)))
    val mutex = remember { Mutex() }
    var showRename by remember { mutableStateOf(false) }

    // Local mirror of the list: source of truth while on screen, persisted on every change.
    var items by remember(current?.id) { mutableStateOf(current?.let { c.repo.templateOf(it).exercises } ?: emptyList()) }
    fun commit(list: List<PlannedExercise>) {
        val t = current ?: return
        items = list
        scope.launch { mutex.withLock { c.repo.updateTemplateExercises(t.id, list) } }
    }

    // Result from the library picker.
    // SavedStateHandle is read inside an effect, never during composition (the entry may not be CREATED yet).
    var picked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(entry) { entry.savedStateHandle.getStateFlow<String?>(Routes.PICKED_EXERCISE, null).collect { picked = it } }
    LaunchedEffect(picked, current?.id) {
        val id = picked ?: return@LaunchedEffect
        if (current == null) return@LaunchedEffect
        entry.savedStateHandle.remove<String>(Routes.PICKED_EXERCISE)
        picked = null
        val ex = lib[id]
        when {
            ex == null -> snackbar.showSnackbar("Esercizio non trovato.")
            items.any { it.exerciseId == id } -> snackbar.showSnackbar("${ex.nameIt} è già presente.")
            else -> { commit(items + newPlanned(ex, items.size)); snackbar.showSnackbar("${ex.nameIt} aggiunto.") }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(program?.name ?: "Routine", onBack = { nav.back() }) {
                if (program != null) IconButton(onClick = { showRename = true }) { Icon(Icons.Default.Edit, contentDescription = "Rinomina") }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (templatesState == null) { item { LoadingBox() }; return@LazyColumn }
            if (current == null) {
                item { EmptyState("Nessuna seduta da modificare", "Questa routine o programma non contiene sedute.", actionLabel = "Indietro", onAction = { nav.back() }) }
                return@LazyColumn
            }
            if (templates.size > 1) item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Seduta da modificare", style = MaterialTheme.typography.titleSmall)
                    SegmentedChoice(templates.map { it.name }, selIndex.coerceIn(0, templates.size - 1), { selIndex = it })
                }
            }
            item { Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(
                    "${items.size} esercizi · circa ${DurationEstimator.minutes(items)} minuti. Le modifiche vengono salvate automaticamente.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (program != null && !program.isTemplate) InfoBanner("Stai modificando una seduta del programma attivo: le prossime sedute useranno questi esercizi.")
            } }
            if (items.isEmpty()) item {
                EmptyState("Nessun esercizio", "Aggiungi esercizi dalla libreria.")
            }
            itemsIndexed(items, key = { idx, pe -> "${pe.exerciseId}#$idx" }) { i, pe ->
                val ex = lib[pe.exerciseId]
                val timed = ex?.isTimed == true
                fun upd(f: (PlannedExercise) -> PlannedExercise) { commit(items.mapIndexed { j, p -> if (j == i) f(p) else p }) }
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { nav.go(Routes.exerciseDetail(pe.exerciseId)) }) {
                            Text("${i + 1}. ${exName(lib, pe.exerciseId)}", style = MaterialTheme.typography.titleSmall)
                            Text(prescriptionText(pe, ex), style = MaterialTheme.typography.bodySmall)
                            pe.supersetGroup?.let { Text("Superserie $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                        }
                        IconButton(onClick = { commit(items.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Sposta su")
                        }
                        IconButton(onClick = { commit(items.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }, enabled = i < items.size - 1) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Sposta giù")
                        }
                        IconButton(onClick = { commit(items.filterIndexed { j, _ -> j != i }.let(::cleanSupersets)) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Rimuovi ${exName(lib, pe.exerciseId)}")
                        }
                    }
                    if (i > 0) {
                        val prev = items[i - 1]
                        val linked = pe.supersetGroup != null && pe.supersetGroup == prev.supersetGroup
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("In superserie con l'esercizio precedente", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = linked, onCheckedChange = { on ->
                                val list = items.toMutableList()
                                if (on) {
                                    val g = prev.supersetGroup ?: ((list.mapNotNull { it.supersetGroup }.maxOrNull() ?: 0) + 1)
                                    list[i - 1] = prev.copy(supersetGroup = g)
                                    list[i] = pe.copy(supersetGroup = g)
                                } else list[i] = pe.copy(supersetGroup = null)
                                commit(cleanSupersets(list))
                            })
                        }
                    }
                    Expandable("Serie, ripetizioni, RIR e recupero") {
                        FlowRowCompat {
                            Stepper("Serie", "${pe.sets}", { upd { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) } }, { upd { it.copy(sets = (it.sets + 1).coerceAtMost(10)) } })
                            Stepper(if (timed) "Secondi min" else "Rip. min", "${pe.repMin}",
                                { upd { it.copy(repMin = (it.repMin - if (timed) 5 else 1).coerceAtLeast(1)) } },
                                { upd { val v = it.repMin + if (timed) 5 else 1; it.copy(repMin = v, repMax = maxOf(it.repMax, v)) } })
                            Stepper(if (timed) "Secondi max" else "Rip. max", "${pe.repMax}",
                                { upd { val v = (it.repMax - if (timed) 5 else 1).coerceAtLeast(1); it.copy(repMax = v, repMin = minOf(it.repMin, v)) } },
                                { upd { it.copy(repMax = (it.repMax + if (timed) 5 else 1).coerceAtMost(if (timed) 3600 else 100)) } })
                            if (!timed) Stepper("RIR", "${pe.targetRir}", { upd { it.copy(targetRir = (it.targetRir - 1).coerceAtLeast(0)) } },
                                { upd { it.copy(targetRir = (it.targetRir + 1).coerceAtMost(5)) } })
                            Stepper("Recupero", restText(pe.restSeconds), { upd { it.copy(restSeconds = (it.restSeconds - 15).coerceAtLeast(15)) } },
                                { upd { it.copy(restSeconds = (it.restSeconds + 15).coerceAtMost(600)) } })
                            Stepper("Riscaldamento", "${pe.warmupSets}", { upd { it.copy(warmupSets = (it.warmupSets - 1).coerceAtLeast(0)) } },
                                { upd { it.copy(warmupSets = (it.warmupSets + 1).coerceAtMost(4)) } })
                        }
                        Text("RIR = ripetizioni lasciate in riserva a fine serie.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                FlowRowCompat {
                    OutlinedButton(onClick = { nav.go(Routes.library("add")) }) {
                        Icon(Icons.Default.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Aggiungi esercizio")
                    }
                    Button(enabled = items.isNotEmpty(), onClick = {
                        scope.launch {
                            if (c.workouts.active() != null) {
                                snackbar.showSnackbar("Hai già un allenamento in corso: lo riapro.")
                            } else {
                                mutex.withLock { }
                                val gymId = c.repo.loadBundle(pid)?.gym?.id ?: 0L
                                val pId = program?.takeIf { !it.isTemplate }?.id
                                c.workouts.start(pid, current.name, items, null, pId, gymId, false)
                            }
                            nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true }
                        }
                    }) { Text("Avvia") }
                }
            }
        }
    }

    if (showRename && program != null) {
        var name by remember { mutableStateOf(program.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Rinomina") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Nome") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    showRename = false
                    val n = name.trim().ifBlank { program.name }
                    scope.launch {
                        mutex.withLock {
                            c.db.programs().get(program.id)?.let { c.db.programs().update(it.copy(name = n)) }
                            if (program.isTemplate) c.db.programs().templates(program.id).forEach { t -> c.db.programs().updateTemplate(t.copy(name = n)) }
                        }
                    }
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Annulla") } },
        )
    }
}

/** Removes superset groups left with a single exercise. */
private fun cleanSupersets(list: List<PlannedExercise>): List<PlannedExercise> {
    val counts = list.mapNotNull { it.supersetGroup }.groupingBy { it }.eachCount()
    return list.map { if (it.supersetGroup != null && (counts[it.supersetGroup] ?: 0) < 2) it.copy(supersetGroup = null) else it }
}
