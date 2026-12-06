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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.fitpilot.ai.ui.theme.FitIcons
import com.fitpilot.ai.ui.theme.FitTheme
import com.fitpilot.ai.ui.theme.rememberHaptics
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
    val haptics = rememberHaptics()
    LaunchedEffect(data?.records?.size) { if ((data?.records?.size ?: 0) > 0) haptics.success() }
    Scaffold(topBar = { AppTopBar("Riepilogo", onBack = { nav.back() }) }, bottomBar = {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Button({ nav.go(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } } },
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.l, vertical = Spacing.m).heightIn(min = 64.dp), shape = RoundedCornerShape(20.dp)) {
                Text("Fine", style = MaterialTheme.typography.titleLarge)
            }
        }
    }) { padding ->
        val d = data
        if (d == null) { Box(Modifier.padding(padding)) { LoadingBox() }; return@Scaffold }
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.s, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Allenamento completato", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                    Text(d.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d.records.isNotEmpty()) Pill("${d.records.size} " + if (d.records.size == 1) "nuovo record" else "nuovi record", icon = FitIcons.Trophy,
                        container = MaterialTheme.colorScheme.tertiaryContainer, content = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(top = Spacing.xs))
                }
            }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    val rows = listOf("Durata" to "${d.durationMin} min", "Volume" to "${fmtThousands(d.volume)} kg", "Serie" to "${d.sets}",
                        "Esercizi" to "${d.exercises}", "Fatica percepita" to (d.rpe?.let { "$it/10" } ?: "—"))
                    rows.forEachIndexed { i, (k, v) ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = Spacing.l).semantics(mergeDescendants = true) {},
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(k, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text(v, style = FitTheme.metrics.small)
                        }
                        if (i < rows.size - 1) HorizontalDivider(Modifier.padding(horizontal = Spacing.l), color = MaterialTheme.colorScheme.outlineVariant)
                    }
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
                                Icon(FitIcons.Trophy, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(Spacing.m))
                            Column {
                                Text(lib[r.exerciseId]?.nameIt ?: r.exerciseId, style = MaterialTheme.typography.titleSmall)
                                Text("$type ${fmtNum(r.value)}" + if (r.detail.isNotBlank()) " (${r.detail})" else "", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (d.muscles.isNotEmpty()) item {
                SectionCard(title = "Muscoli allenati") {
                    val max = d.muscles.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
                    val values = d.muscles.mapValues { (it.value / max).toFloat().coerceIn(0.15f, 1f) }
                    Row(Modifier.fillMaxWidth().heightIn(max = 240.dp).semantics(mergeDescendants = true) {
                        contentDescription = "Figura: muscoli allenati in questa seduta, colore più intenso per più serie"
                    }, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        com.fitpilot.ai.ui.musclemap.MuscleMapView(values, Modifier.weight(1f))
                        com.fitpilot.ai.ui.musclemap.MuscleMapView(values, Modifier.weight(1f), back = true)
                    }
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
        }
    }
}

