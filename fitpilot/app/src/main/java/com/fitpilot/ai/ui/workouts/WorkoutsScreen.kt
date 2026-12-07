package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.ui.theme.FitIcons

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.db.ProgramEntity
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.SplitType
import com.fitpilot.engine.model.WeekPhase
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun WorkoutsScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val lib by c.repo.library.collectAsState()

    val programState by remember(pid) { c.db.programs().observeActive(pid).map { Loaded(it) } }.collectAsState(initial = null)
    val program = programState?.value
    val all by remember(pid) { c.db.programs().observeAll(pid) }.collectAsState(initial = emptyList())
    val routines = all.filter { it.isTemplate }
    val scheduled by remember(program?.id) {
        program?.let { c.db.programs().observeScheduled(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val templates by remember(program?.id) {
        program?.let { c.db.programs().observeTemplates(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val activeSession by remember(pid) { c.db.workouts().observeActive(pid) }.collectAsState(initial = null)

    var showNewRoutine by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProgramEntity?>(null) }
    val today = c.repo.today()

    fun startSession(name: String, exercises: List<com.fitpilot.engine.model.PlannedExercise>) {
        scope.launch {
            if (c.workouts.active(pid) != null) {
                snackbar.showSnackbar("Hai già un allenamento in corso: lo riapro.")
            } else {
                val gymId = c.repo.loadBundle(pid)?.gym?.id ?: 0L
                c.workouts.start(pid, name, exercises, null, null, gymId, false)
            }
            nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true }
        }
    }

    Scaffold(
        topBar = { AppTopBar("Piano", actions = { ProfileAvatarButton { nav.go(Routes.PROFILE) } }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            activeSession?.let { s ->
                item {
                    SectionCard(title = "Allenamento in corso", onClick = { nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true } }) {
                        Text("${s.templateName} – tocca per riprendere.")
                    }
                }
            }

            // Active program
            item {
                when {
                    programState == null -> LoadingBox()
                    program == null -> SectionCard(title = "Programma") {
                        EmptyState(
                            title = "Nessun programma attivo",
                            message = "Genera un programma personalizzato in base al tuo profilo per avere un calendario e le progressioni.",
                            actionLabel = "Vai al programma", onAction = { nav.go(Routes.PROGRAM) },
                        )
                    }
                    else -> ProgramCard(c.repo.weekPlans(program), program, today, onClick = { nav.go(Routes.PROGRAM) })
                }
            }

            // This week
            if (program != null) {
                item {
                    val monday = mondayOf(today)
                    val week = scheduled.filter { it.epochDay in monday..(monday + 6) }
                    SectionCard(title = "Questa settimana", onClick = { nav.go(Routes.CALENDAR) }) {
                        if (week.isEmpty()) Text(scheduled.filter { it.epochDay > monday + 6 }.minByOrNull { it.epochDay }?.let { "Nessuna seduta questa settimana: il programma riprende ${fmtDay(it.epochDay)}." }
                            ?: "Nessuna seduta questa settimana.", style = MaterialTheme.typography.bodyMedium)
                        week.forEach { s ->
                            val tName = templates.firstOrNull { it.dayIndex == s.templateIndex }?.name ?: "Seduta"
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(fmtDay(s.epochDay) + (if (s.epochDay == today) " (oggi)" else ""), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text("$tName · ${statusText(s.status)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text("Tocca per aprire il calendario.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { startSession("Allenamento libero", emptyList()) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(com.fitpilot.ai.ui.theme.FitIcons.Play, contentDescription = null)
                    Spacer(Modifier.width(Spacing.s))
                    Text("Avvia allenamento libero")
                }
            }

            if (program != null) item {
                FlowRowCompat {
                    TextButton(onClick = { nav.go(Routes.PROFILE_EDIT) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Modifica giorni e obiettivi") }
                    TextButton(onClick = { nav.go(Routes.GYMS) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Modifica attrezzatura") }
                }
            }

            item {
                FlowRowCompat {
                    OutlinedButton(onClick = { nav.go(Routes.CALENDAR) }) {
                        Icon(FitIcons.Calendar, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Calendario")
                    }
                    OutlinedButton(onClick = { nav.go(Routes.HISTORY) }) {
                        Icon(com.fitpilot.ai.ui.theme.FitIcons.History, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Storico")
                    }
                    OutlinedButton(onClick = { nav.go(Routes.library()) }) {
                        Icon(FitIcons.Book, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Libreria esercizi")
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Le mie schede", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = { showNewRoutine = true }) {
                        Icon(FitIcons.Plus, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Crea una scheda")
                    }
                }
            }
            if (routines.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nessuna routine salvata",
                        message = "Crea una routine con i tuoi esercizi oppure salva una seduta passata dallo storico con \"Ripeti come routine\".",
                        icon = FitIcons.Dumbbell,
                    )
                }
            }
            items(routines, key = { it.id }) { r ->
                val tpl by remember(r.id) { c.db.programs().observeTemplates(r.id) }.collectAsState(initial = emptyList())
                val exercises = tpl.firstOrNull()?.let { c.repo.templateOf(it).exercises }.orEmpty()
                SectionCard(title = r.name) {
                    Text(
                        if (exercises.isEmpty()) "Nessun esercizio: aggiungine dalla modifica."
                        else "${exercises.size} esercizi · circa ${com.fitpilot.engine.model.DurationEstimator.minutes(exercises)} min",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (exercises.isNotEmpty()) Text(
                        exercises.take(4).joinToString { exName(lib, it.exerciseId) } + if (exercises.size > 4) "…" else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRowCompat {
                        Button(onClick = { startSession(r.name, exercises) }, enabled = exercises.isNotEmpty()) { Text("Avvia") }
                        OutlinedButton(onClick = { nav.go(Routes.routineEditor(r.id)) }) { Text("Modifica") }
                        OutlinedButton(onClick = {
                            scope.launch {
                                c.repo.duplicateProgram(r.id)
                                snackbar.showSnackbar("Routine duplicata.")
                            }
                        }) { Text("Duplica") }
                        TextButton(onClick = { deleteTarget = r }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Elimina") }
                    }
                }
            }
        }
    }

    if (showNewRoutine) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewRoutine = false },
            title = { Text("Nuova routine") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Nome della routine") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    showNewRoutine = false
                    scope.launch {
                        val id = c.repo.saveRoutine(pid, name.trim().ifBlank { "Routine" }, emptyList())
                        nav.go(Routes.routineEditor(id))
                    }
                }) { Text("Crea") }
            },
            dismissButton = { TextButton(onClick = { showNewRoutine = false }) { Text("Annulla") } },
        )
    }
    deleteTarget?.let { r ->
        ConfirmDialog(
            title = "Eliminare la routine?", text = "La routine \"${r.name}\" verrà eliminata. Lo storico degli allenamenti già svolti resta invariato.",
            confirm = "Elimina", destructive = true,
            onConfirm = { deleteTarget = null; scope.launch { c.db.programs().delete(r.id) } },
            onDismiss = { deleteTarget = null },
        )
    }
}

/** Current program week (1-based) counted from the Monday of the start week; null when the program has ended. */
internal fun currentWeek(p: ProgramEntity, today: Long): Int? {
    val w = ((today - mondayOf(p.startEpochDay)) / 7 + 1).toInt()
    return if (w > p.weeks) null else w.coerceAtLeast(1)
}

@Composable
private fun ProgramCard(plans: List<com.fitpilot.engine.model.WeekPlan>, p: ProgramEntity, today: Long, onClick: () -> Unit) {
    val week = currentWeek(p, today)
    val plan = week?.let { w -> plans.firstOrNull { it.week == w } }
    SectionCard(title = p.name, onClick = onClick) {
        Text("Struttura: ${p.split.toEnumOr(SplitType.CUSTOM).labelIt} · ${p.daysPerWeek} giorni/settimana · ${p.weeks} settimane",
            style = MaterialTheme.typography.bodyMedium)
        if (week == null) {
            InfoBanner("Programma concluso: rigeneralo per continuare a progredire.", BannerTone.WARNING)
        } else {
            Text("Settimana $week di ${p.weeks}" + (plan?.let { " · fase: ${it.phase.labelIt}" } ?: ""),
                style = MaterialTheme.typography.titleSmall)
            if (plan?.phase == WeekPhase.DELOAD) InfoBanner("Settimana di scarico: volume e intensità ridotti per favorire il recupero.")
        }
        Text("Tocca per dettagli, motivazioni e rigenerazione.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
