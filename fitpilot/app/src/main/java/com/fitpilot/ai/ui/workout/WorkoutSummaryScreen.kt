package com.fitpilot.ai.ui.workout

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.db.PersonalRecordEntity
import com.fitpilot.ai.data.db.RecommendationEntity
import com.fitpilot.ai.data.toRecord
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.RecordType
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.progression.ProgressionAction

private class SummaryData(
    val name: String, val durationMin: Long, val exercises: Int, val sets: Int, val volume: Double, val rpe: Int?,
    val muscles: Map<Muscle, Double>, val previousVolume: Double?, val records: List<PersonalRecordEntity>, val recs: List<RecommendationEntity>,
)

/** Built entirely from the database, so it also works after process death. */
@Composable
fun WorkoutSummaryScreen(nav: NavHostController, sessionId: Long) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val lib by c.repo.library.collectAsState()
    val data by produceState<SummaryData?>(null, sessionId) {
        val s = c.db.workouts().get(sessionId) ?: return@produceState
        val sets = c.db.workouts().sets(sessionId).map { it.toRecord() }
        val work = sets.filter { !it.isWarmup }
        val prev = c.db.workouts().completed(pid).filter { it.templateName == s.templateName && it.id != s.id && it.startedAt < s.startedAt }.maxByOrNull { it.startedAt }
        val prevVol = prev?.let { p -> c.db.workouts().sets(p.id).map { it.toRecord() }.sumOf { AnalyticsEngine.setVolume(it) } }
        value = SummaryData(
            s.templateName, c.workouts.elapsedMs(s, s.endedAt ?: c.repo.now()) / 60_000, work.map { it.exerciseId }.distinct().size, work.size,
            sets.sumOf { AnalyticsEngine.setVolume(it) }, s.sessionRpe, AnalyticsEngine.setsPerMuscle(sets, lib), prevVol,
            c.db.tracking().recordsForSession(sessionId), c.db.tracking().recommendations(pid).filter { it.sessionId == sessionId },
        )
    }
    Scaffold(topBar = { AppTopBar("Riepilogo", onBack = { nav.back() }) }) { padding ->
        val d = data
        if (d == null) { Box(Modifier.padding(padding)) { LoadingBox() }; return@Scaffold }
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.s, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { Text("Ottimo lavoro! ${d.name} completato.", style = MaterialTheme.typography.headlineSmall) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Durata", "${d.durationMin} min", Modifier.weight(1f))
                    StatTile("Esercizi", "${d.exercises}", Modifier.weight(1f))
                    StatTile("Serie", "${d.sets}", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Volume", "${fmtNum(d.volume, 0)} kg", Modifier.weight(1f), hint = "Serie allenanti, escluso riscaldamento")
                    StatTile("Fatica percepita", d.rpe?.let { "$it/10" } ?: "—", Modifier.weight(1f))
                }
            }
            d.previousVolume?.let { pv ->
                item {
                    val diff = if (pv > 0) (d.volume - pv) / pv * 100 else null
                    InfoBanner("Rispetto all'ultima seduta uguale: " + (diff?.let { (if (it >= 0) "+" else "") + fmtNum(it, 0) + "% di volume" } ?: "nessun confronto disponibile") +
                        ". Il volume varia anche per scarichi e adattamenti: guarda la tendenza, non la singola seduta.")
                }
            }
            item {
                SectionCard(title = "Record personali") {
                    if (d.records.isEmpty()) Text("Nessun nuovo record in questa seduta.")
                    d.records.forEach { r ->
                        val type = runCatching { RecordType.valueOf(r.type).labelIt }.getOrDefault(r.type)
                        Text("🏆 ${lib[r.exerciseId]?.nameIt ?: r.exerciseId}: $type ${fmtNum(r.value)}" + if (r.detail.isNotBlank()) " (${r.detail})" else "")
                    }
                }
            }
            if (d.muscles.isNotEmpty()) item {
                SectionCard(title = "Muscoli allenati (serie)") {
                    BarList(d.muscles.entries.sortedByDescending { it.value }.map { it.key.labelIt to it.value }, unit = "serie")
                }
            }
            item {
                SectionCard(title = "Prossima seduta") {
                    if (d.recs.isEmpty()) Text("Nessuna indicazione: registra carichi e ripetizioni per ricevere la progressione.")
                    d.recs.forEach { r ->
                        val action = runCatching { ProgressionAction.valueOf(r.action).labelIt }.getOrDefault(r.action)
                        Text("${lib[r.exerciseId]?.nameIt ?: r.exerciseId}: $action" + (r.weightKg?.let { " → ${fmtKg(it)}" } ?: "") + " × ${r.targetReps}",
                            style = MaterialTheme.typography.titleSmall)
                        Text(r.reason, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = Spacing.s))
                    }
                }
            }
            item {
                Button({ nav.go(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } } }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Fine") }
            }
        }
    }
}
