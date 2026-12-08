package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.ui.theme.FitIcons

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
    val goal by produceState<com.fitpilot.engine.model.Goal?>(null, pid, program?.id) {
        value = c.repo.loadBundle(pid)?.profile?.goals?.minByOrNull { it.priority }?.goal
    }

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
                    Surface(onClick = { nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true } }, color = MaterialTheme.colorScheme.primaryContainer,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                            Icon(FitIcons.Play, null); Spacer(Modifier.width(Spacing.s))
                            Text("Allenamento in corso: ${s.templateName}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Icon(FitIcons.ChevronRight, null)
                        }
                    }
                }
            }

            item {
                when {
                    programState == null -> LoadingBox()
                    program == null -> PlanHero(null, null, null, emptyList(), emptyList(), today,
                        onNewPlan = { nav.go(Routes.PLAN_WIZARD) }, onDetails = {}, onCalendar = {})
                    else -> PlanHero(program, goal, currentWeek(program, today), c.repo.weekPlans(program), scheduled, today,
                        onNewPlan = { nav.go(Routes.PLAN_WIZARD) }, onDetails = { nav.go(Routes.PROGRAM) }, onCalendar = { nav.go(Routes.CALENDAR) })
                }
            }

            item {
                ShortcutGrid(listOf<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>>(
                    Triple(FitIcons.Play, "Allenamento libero") { startSession("Allenamento libero", emptyList()) },
                    Triple(FitIcons.Calendar, "Calendario") { nav.go(Routes.CALENDAR) },
                    Triple(com.fitpilot.ai.ui.theme.FitIcons.History, "Storico") { nav.go(Routes.HISTORY) },
                    Triple(FitIcons.Book, "Libreria esercizi") { nav.go(Routes.library()) },
                    Triple(FitIcons.Info, "Programma") { nav.go(Routes.PROGRAM) },
                    Triple(FitIcons.Dumbbell, "Attrezzatura") { nav.go(Routes.GYMS) },
                ))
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


/**
 * The plan at a glance: goal, week and phase, the seven days of this week (planned, done, today) and the two actions
 * that matter: a new plan by goal, or the details of this one. With no plan it invites to create one.
 */
@Composable
private fun PlanHero(
    p: ProgramEntity?, goal: com.fitpilot.engine.model.Goal?, week: Int?, plans: List<com.fitpilot.engine.model.WeekPlan>,
    scheduled: List<com.fitpilot.ai.data.db.ScheduledSessionEntity>, today: Long,
    onNewPlan: () -> Unit, onDetails: () -> Unit, onCalendar: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (p == null) {
                Text("Nessun piano attivo", style = MaterialTheme.typography.headlineSmall)
                Text("Scegli il tuo obiettivo (forza, massa, dimagrimento, resistenza…) e il piano viene creato in automatico.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onNewPlan, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Icon(FitIcons.Plus, null); Spacer(Modifier.width(6.dp)); Text("Crea il tuo piano") }
                return@Column
            }
            Text(goal?.labelIt ?: "Il tuo piano", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(p.name, style = MaterialTheme.typography.titleLarge, maxLines = 2)
            val phase = week?.let { w -> plans.firstOrNull { it.week == w }?.phase?.labelIt }
            Text(if (week == null) "Piano concluso: creane uno nuovo per continuare a progredire." else "Settimana $week di ${p.weeks}" + (phase?.let { " · $it" } ?: "") + " · ${p.daysPerWeek} allenamenti",
                style = MaterialTheme.typography.bodyMedium, color = if (week == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            // This week: L M M G V S D with planned / done marks; tap opens the calendar.
            val monday = mondayOf(today)
            Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Apri il calendario", onClick = onCalendar).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("L", "M", "M", "G", "V", "S", "D").forEachIndexed { i, d ->
                    val day = monday + i
                    val s = scheduled.firstOrNull { it.epochDay == day }
                    val done = s?.status == "COMPLETED"
                    val bg = when { done -> MaterialTheme.colorScheme.secondary; s != null -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.surfaceContainerHighest }
                    val fg = when { done -> MaterialTheme.colorScheme.onSecondary; s != null -> MaterialTheme.colorScheme.onPrimary; else -> MaterialTheme.colorScheme.onSurfaceVariant }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(bg)
                            .then(if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, androidx.compose.foundation.shape.CircleShape) else Modifier),
                            contentAlignment = Alignment.Center) {
                            if (done) Icon(FitIcons.Check, null, tint = fg, modifier = Modifier.size(18.dp))
                            else Text(d, style = MaterialTheme.typography.labelLarge, color = fg)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                FilledTonalButton(onNewPlan, Modifier.weight(1f).heightIn(min = 48.dp)) { Icon(FitIcons.Plus, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Nuovo piano") }
                OutlinedButton(onDetails, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Dettagli") }
            }
        }
    }
}
