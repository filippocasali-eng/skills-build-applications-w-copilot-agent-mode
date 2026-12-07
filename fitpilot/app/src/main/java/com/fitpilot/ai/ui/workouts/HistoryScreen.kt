package com.fitpilot.ai.ui.workouts

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.Codec
import com.fitpilot.ai.data.db.PersonalRecordEntity
import com.fitpilot.ai.data.db.SetLogEntity
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.data.toRecord
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.RecordType
import com.fitpilot.engine.model.PlannedExercise
import com.fitpilot.engine.schedule.SessionStatus
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

@Composable
fun HistoryScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val sessionsState by remember(pid) { c.db.workouts().observeCompleted(pid).map { Loaded(it) } }.collectAsState(initial = null)
    val allSets by remember(pid) { c.db.workouts().observeAllCompletedSets(pid) }.collectAsState(initial = emptyList())
    val bySession = remember(allSets) { allSets.groupBy { it.sessionId } }

    Scaffold(topBar = { AppTopBar("Storico allenamenti", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            val sessions = sessionsState?.value
            if (sessions == null) { item { LoadingBox() }; return@LazyColumn }
            if (sessions.isEmpty()) {
                item {
                    EmptyState("Nessun allenamento completato", "Quando concludi una seduta la trovi qui con durata, serie e volume.",
                        actionLabel = "Torna agli allenamenti", onAction = { nav.back() })
                }
                return@LazyColumn
            }
            item { Text("${sessions.size} sedute completate", style = MaterialTheme.typography.bodyMedium) }
            items(sessions, key = { it.id }) { s ->
                val sets = bySession[s.id].orEmpty()
                val work = sets.filter { !it.isWarmup }
                val volume = sets.sumOf { AnalyticsEngine.setVolume(it.toRecord(), c.repo.library.value) }
                val day = Instant.ofEpochMilli(s.startedAt).atZone(c.repo.zone()).toLocalDate().toEpochDay()
                SectionCard(title = s.templateName, onClick = { nav.go(Routes.sessionDetail(s.id)) }) {
                    Text(fmtDay(day, "EEEE d MMMM yyyy"), style = MaterialTheme.typography.bodyMedium)
                    Text("Durata ${fmtDuration(c.workouts.elapsedMs(s, s.endedAt ?: s.startedAt))} · ${work.size} serie · " +
                        "volume ${fmtThousands(volume)} kg" + (s.sessionRpe?.let { " · RPE seduta $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun SessionDetailScreen(nav: NavHostController, sessionId: Long) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val lib by c.repo.library.collectAsState()
    val sessionState by remember(sessionId) { c.db.workouts().observe(sessionId).map { Loaded(it) } }.collectAsState(initial = null)
    val sets by remember(sessionId) { c.db.workouts().observeSets(sessionId) }.collectAsState(initial = emptyList())
    val records by produceState<List<PersonalRecordEntity>>(emptyList(), sessionId) { value = c.db.tracking().recordsForSession(sessionId) }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(topBar = { AppTopBar("Dettaglio seduta", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (sessionState == null) { item { LoadingBox() }; return@LazyColumn }
            val s = sessionState?.value
            if (s == null) {
                item { EmptyState("Seduta non trovata", "Potrebbe essere stata eliminata.", actionLabel = "Indietro", onAction = { nav.back() }) }
                return@LazyColumn
            }
            val plan = Codec.plannedList(s.planJson)
            val day = Instant.ofEpochMilli(s.startedAt).atZone(c.repo.zone()).toLocalDate().toEpochDay()
            val work = sets.filter { !it.isWarmup }
            val volume = sets.sumOf { AnalyticsEngine.setVolume(it.toRecord(), c.repo.library.value) }
            item {
                SectionCard(title = s.templateName) {
                    Text(fmtDay(day, "EEEE d MMMM yyyy"), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        StatTile("Durata", fmtDuration(c.workouts.elapsedMs(s, s.endedAt ?: s.startedAt)), Modifier.weight(1f))
                        StatTile("Serie", "${work.size}", Modifier.weight(1f))
                        StatTile("Volume", "${fmtThousands(volume)} kg", Modifier.weight(1f))
                    }
                    s.sessionRpe?.let { Text("Fatica percepita della seduta (RPE): $it/10", style = MaterialTheme.typography.bodyMedium) }
                    if (s.isDeload) Text("Seduta in settimana di scarico.", style = MaterialTheme.typography.bodySmall)
                    if (s.notes.isNotBlank()) Text("Note: ${s.notes}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (records.isNotEmpty()) item {
                SectionCard(title = "Record di questa seduta") {
                    records.forEach { r ->
                        Text("${exName(lib, r.exerciseId)}: ${r.type.toEnumOr(RecordType.MAX_WEIGHT).labelIt} – ${r.detail}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            val order = (plan.map { it.exerciseId } + sets.map { it.exerciseId }).distinct()
            val grouped = sets.groupBy { it.exerciseId }
            val ids = order.filter { grouped.containsKey(it) }
            if (ids.isEmpty()) item { Text("Nessuna serie registrata in questa seduta.") }
            items(ids, key = { "ex_$it" }) { id ->
                val ex = lib[id]
                SectionCard(title = exName(lib, id), onClick = { nav.go(Routes.exerciseDetail(id)) }) {
                    grouped[id].orEmpty().sortedWith(compareBy<SetLogEntity>({ !it.isWarmup }, { it.setIndex }, { it.side })).forEach { st ->
                        Column {
                            Text((if (st.isWarmup) "Riscaldamento ${st.setIndex + 1}" else "Serie ${st.setIndex + 1}") + ": " + setText(st, ex),
                                style = MaterialTheme.typography.bodyMedium, fontWeight = if (st.isWarmup) FontWeight.Normal else FontWeight.SemiBold)
                            if (st.note.isNotBlank()) Text("Nota: ${st.note}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                FlowRowCompat {
                    Button(enabled = !busy, onClick = {
                        busy = true
                        scope.launch {
                            val routine: List<PlannedExercise> = plan.filter { pe -> grouped.containsKey(pe.exerciseId) }.ifEmpty {
                                ids.mapIndexedNotNull { i, id -> lib[id]?.let { ex ->
                                    newPlanned(ex, i).copy(sets = grouped[id].orEmpty().count { !it.isWarmup }.coerceIn(1, 10))
                                } }
                            }.map { it.copy(rationale = it.rationale.ifBlank { "Dalla seduta del ${fmtDay(day)}." }) }
                            val id = c.repo.saveRoutine(pid, s.templateName, routine)
                            busy = false
                            nav.go(Routes.routineEditor(id))
                        }
                    }) { Text("Ripeti come routine") }
                    TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text("Elimina seduta")
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Eliminare la seduta?",
            text = "Le serie registrate e i record ottenuti in questa seduta verranno eliminati definitivamente. Statistiche e progressioni verranno ricalcolate senza questa seduta.",
            confirm = "Elimina", destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    val s = c.db.workouts().get(sessionId)
                    c.db.tracking().deleteRecordsForSession(sessionId)
                    c.db.workouts().delete(sessionId)
                    // The linked calendar slot is no longer completed.
                    s?.scheduledId?.let { sid ->
                        c.db.programs().scheduledById(sid)?.let { sch ->
                            val st = if (sch.epochDay < c.repo.today()) SessionStatus.MISSED else SessionStatus.PLANNED
                            c.repo.setSessionStatus(sid, st)
                        }
                    }
                    nav.back()
                }
            },
        )
    }
}
