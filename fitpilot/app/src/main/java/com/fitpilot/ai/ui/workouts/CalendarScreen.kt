package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.db.ScheduledSessionEntity
import com.fitpilot.ai.data.db.WorkoutTemplateEntity
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.WeekPhase
import com.fitpilot.engine.schedule.ScheduledSession
import com.fitpilot.engine.schedule.Scheduler
import com.fitpilot.engine.schedule.SessionStatus
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private val DOW = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")

@Composable
fun CalendarScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val programState by remember(pid) { c.db.programs().observeActive(pid).map { Loaded(it) } }.collectAsState(initial = null)
    val program = programState?.value
    val scheduled by remember(program?.id) {
        program?.let { c.db.programs().observeScheduled(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val templates by remember(program?.id) {
        program?.let { c.db.programs().observeTemplates(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var messages by remember { mutableStateOf<List<String>>(emptyList()) }
    val today = c.repo.today()

    LaunchedEffect(pid) { if (pid > 0) messages = c.repo.refreshSchedule(pid) }

    Scaffold(
        topBar = { AppTopBar("Calendario", onBack = { nav.back() }) },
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
            if (program == null) {
                item {
                    EmptyState("Nessun programma attivo", "Genera un programma per vedere le sedute nel calendario.",
                        actionLabel = "Vai al programma", onAction = { nav.go(Routes.PROGRAM) })
                }
                return@LazyColumn
            }
            item {
                val domain = scheduled.map { ScheduledSession(it.id, it.epochDay, it.templateIndex, it.week, statusOf(it.status)) }
                val adh = Scheduler.adherence(domain, today)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Aderenza", adh?.let { "${(it * 100).roundToInt()}%" } ?: "—", Modifier.weight(1f),
                        hint = if (adh == null) "Nessuna seduta ancora dovuta" else "Sedute completate su quelle dovute")
                    StatTile("Completate", "${scheduled.count { it.status == SessionStatus.COMPLETED.name }}", Modifier.weight(1f),
                        hint = "su ${scheduled.size} pianificate")
                }
            }
            messages.forEach { m -> item { InfoBanner(m) } }
            item {
                OutlinedButton(onClick = {
                    scope.launch {
                        val res = c.repo.refreshSchedule(pid)
                        messages = res
                        if (res.isEmpty()) snackbar.showSnackbar("Nessuna seduta saltata da riprogrammare.")
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Riprogramma sedute saltate") }
            }
            item {
                SegmentedChoice(listOf("Settimana", "Mese"), mode, { mode = it; offset = 0 })
            }
            item {
                val title = if (mode == 0) {
                    val start = mondayOf(today) + offset * 7L
                    "${fmtDay(start, "d MMM")} – ${fmtDay(start + 6, "d MMM yyyy")}"
                } else {
                    LocalDate.ofEpochDay(today).withDayOfMonth(1).plusMonths(offset.toLong()).toEpochDay().let { fmtDay(it, "MMMM yyyy") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { offset-- }) { Icon(Icons.Default.KeyboardArrowLeft, contentDescription = if (mode == 0) "Settimana precedente" else "Mese precedente") }
                    Text(title, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { offset++ }) { Icon(Icons.Default.KeyboardArrowRight, contentDescription = if (mode == 0) "Settimana successiva" else "Mese successivo") }
                }
            }
            if (mode == 0) {
                val start = mondayOf(today) + offset * 7L
                (0 until 7).forEach { i ->
                    val day = start + i
                    item {
                        val sessions = scheduled.filter { it.epochDay == day }
                        SectionCard {
                            Text(fmtDay(day, "EEEE d MMMM") + if (day == today) " · oggi" else "", style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal)
                            if (sessions.isEmpty()) Text("Riposo", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            sessions.forEach { s ->
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selectedId = s.id }, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(templateName(templates, s), style = MaterialTheme.typography.bodyLarge)
                                        Text("Settimana ${s.week} · ${statusText(s.status)}" + (s.adaptedMinutes?.let { " · adattata a $it min" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Opzioni seduta")
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    MonthGrid(today, offset, scheduled, templates, onSelect = { selectedId = it })
                }
                item {
                    Text("Legenda: Prev. = pianificata, Fatto = completata, Salt. = non svolta, Ann. = annullata. Le celle vuote sono giorni di riposo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    val selected = scheduled.firstOrNull { it.id == selectedId }
    if (selected != null && program != null) {
        SessionSheet(
            session = selected, name = templateName(templates, selected), today = today,
            onDismiss = { selectedId = null },
            onMove = { day ->
                scope.launch {
                    val ok = c.repo.moveSession(selected.id, day)
                    snackbar.showSnackbar(if (ok) "Seduta spostata a ${fmtDay(day)}." else "Impossibile spostare: quel giorno c'è già una seduta pianificata.")
                }
            },
            onStatus = { st -> scope.launch { c.repo.setSessionStatus(selected.id, st) } },
            onMinutes = { m -> scope.launch { c.repo.setAdaptedMinutes(selected.id, m) } },
            onStart = {
                selectedId = null
                scope.launch {
                    if (c.workouts.active() != null) {
                        snackbar.showSnackbar("Hai già un allenamento in corso: lo riapro.")
                        nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true }
                        return@launch
                    }
                    val plan = c.repo.todayPlan(pid)
                    if (plan != null && plan.safety.blockAllTraining) {
                        snackbar.showSnackbar(plan.safety.messages.firstOrNull() ?: "Oggi è meglio non allenarsi.")
                        return@launch
                    }
                    val gymId = c.repo.loadBundle(pid)?.gym?.id ?: 0L
                    val tEntity = templates.firstOrNull { it.dayIndex == selected.templateIndex }
                    val usePlan = plan != null && plan.scheduled?.id == selected.id
                    val exercises = if (usePlan) plan!!.exercises else tEntity?.let { c.repo.templateOf(it).exercises }.orEmpty()
                    val deload = c.repo.weekPlans(program).firstOrNull { it.week == selected.week }?.phase == WeekPhase.DELOAD
                    c.workouts.start(pid, tEntity?.name ?: "Allenamento", exercises, selected.id, program.id, gymId, deload)
                    nav.go(Routes.ACTIVE_WORKOUT) { launchSingleTop = true }
                }
            },
        )
    }
}

private fun templateName(templates: List<WorkoutTemplateEntity>, s: ScheduledSessionEntity): String =
    templates.firstOrNull { it.dayIndex == s.templateIndex }?.name ?: "Seduta"

@Composable
private fun MonthGrid(today: Long, offset: Int, scheduled: List<ScheduledSessionEntity>, templates: List<WorkoutTemplateEntity>, onSelect: (Long) -> Unit) {
    val first = LocalDate.ofEpochDay(today).withDayOfMonth(1).plusMonths(offset.toLong())
    val firstDay = first.toEpochDay()
    val lastDay = first.plusMonths(1).toEpochDay() - 1
    val gridStart = mondayOf(firstDay)
    val weeks = ((lastDay - gridStart) / 7 + 1).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DOW.forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) }
        }
        (0 until weeks).forEach { w ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (0 until 7).forEach { d ->
                    val day = gridStart + w * 7 + d
                    val inMonth = day in firstDay..lastDay
                    val s = if (inMonth) scheduled.firstOrNull { it.epochDay == day } else null
                    val bg = when {
                        s == null -> MaterialTheme.colorScheme.surface
                        statusOf(s.status) == SessionStatus.COMPLETED -> MaterialTheme.colorScheme.secondaryContainer
                        statusOf(s.status) == SessionStatus.PLANNED -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val desc = if (!inMonth) "" else fmtDay(day, "EEEE d MMMM") + (s?.let { ": ${templateName(templates, it)}, ${statusText(it.status)}" } ?: ": riposo")
                    Surface(
                        color = bg, shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            .then(if (s != null) Modifier.clickable { onSelect(s.id) } else Modifier)
                            .semantics { if (inMonth) contentDescription = desc },
                    ) {
                        if (inMonth) Column(Modifier.padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${LocalDate.ofEpochDay(day).dayOfMonth}", style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal)
                            if (s != null) Text(statusShort(s.status), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionSheet(
    session: ScheduledSessionEntity, name: String, today: Long,
    onDismiss: () -> Unit, onMove: (Long) -> Unit, onStatus: (SessionStatus) -> Unit, onMinutes: (Int?) -> Unit, onStart: () -> Unit,
) {
    val status = statusOf(session.status)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.l).padding(bottom = Spacing.xl)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(name, style = MaterialTheme.typography.titleLarge)
            Text("${fmtDay(session.epochDay, "EEEE d MMMM")} · settimana ${session.week} · ${statusText(session.status)}",
                style = MaterialTheme.typography.bodyMedium)
            if (status == SessionStatus.COMPLETED) {
                Text("Seduta già completata: la trovi nello storico.", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            if (session.epochDay == today && status == SessionStatus.PLANNED) {
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Avvia ora") }
            }
            Text("Sposta a un altro giorno", style = MaterialTheme.typography.titleSmall)
            FlowRowCompat {
                (0L until 14L).map { today + it }.filter { it != session.epochDay }.forEach { d ->
                    AssistChip(onClick = { onMove(d) }, label = { Text(fmtDay(d, "EEE d")) })
                }
            }
            if (status == SessionStatus.PLANNED || status == SessionStatus.MISSED) {
                OutlinedButton(onClick = { onStatus(SessionStatus.SKIPPED) }, modifier = Modifier.fillMaxWidth()) { Text("Segna come annullata") }
            }
            if (status == SessionStatus.SKIPPED && session.epochDay >= today) {
                OutlinedButton(onClick = { onStatus(SessionStatus.PLANNED) }, modifier = Modifier.fillMaxWidth()) { Text("Ripristina come pianificata") }
            }
            if (status == SessionStatus.PLANNED) {
                Text("Oggi ho solo…", style = MaterialTheme.typography.titleSmall)
                val opts: List<Int?> = listOf(20, 30, 45, 60, 90, null)
                ChoiceChips(opts, setOf(session.adaptedMinutes), { it?.let { m -> "$m minuti" } ?: "Durata piena" }, { onMinutes(it) })
                Text("La seduta viene accorciata mantenendo gli esercizi principali.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
