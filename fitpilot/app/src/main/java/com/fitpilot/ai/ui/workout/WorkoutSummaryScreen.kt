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
import androidx.compose.ui.draw.clipToBounds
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
    /** Per exercise: name id, number of work sets, best set (heaviest, then most reps). */
    val perExercise: List<Triple<String, Int, com.fitpilot.engine.model.SetRecord?>> = emptyList(),
    /** Per exercise: comparison with the best set of the last earlier session that had it (null when not comparable). */
    val comparison: Map<String, String> = emptyMap(),
    /** True when this is the first completed session of the profile. */
    val first: Boolean = false,
)

/** Built entirely from the database, so it also works after process death. */
@Composable
fun WorkoutSummaryScreen(nav: NavHostController, sessionId: Long) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val lib by c.repo.library.collectAsState()
    // Keyed on the library too, and the profile comes from the session row (not from settings, which start at -1),
    // so the comparison and the next-session advice are right also on the first frame and after process death.
    val data by produceState<SummaryData?>(null, sessionId, lib.size) {
        val s = c.db.workouts().get(sessionId) ?: return@produceState
        val pid = s.profileId
        val sets = c.db.workouts().sets(sessionId).map { it.toRecord() }
        val work = sets.filter { !it.isWarmup }
        val prev = c.db.workouts().completed(pid).filter { it.templateName == s.templateName && it.id != s.id && it.startedAt < s.startedAt }.maxByOrNull { it.startedAt }
        val prevVol = prev?.let { p -> c.db.workouts().sets(p.id).map { it.toRecord() }.sumOf { AnalyticsEngine.setVolume(it, lib) } }
        val best = { l: List<com.fitpilot.engine.model.SetRecord> -> l.maxWithOrNull(compareBy({ it.weightKg ?: 0.0 }, { it.reps ?: 0 })) }
        // Same exercise only (never a variant), from the most recent earlier completed session that contains it.
        val earlier = c.db.workouts().allCompletedSets(pid).filter { it.sessionId != s.id && it.completedAt < s.startedAt && !it.isWarmup }
        val comparison = work.groupBy { it.exerciseId }.mapNotNull { (id, l) ->
            val last = earlier.filter { it.exerciseId == id }.maxByOrNull { it.completedAt } ?: return@mapNotNull null
            val prevBest = best(earlier.filter { it.sessionId == last.sessionId && it.exerciseId == id }.map { it.toRecord() }) ?: return@mapNotNull null
            val today = best(l) ?: return@mapNotNull null
            com.fitpilot.ai.data.Insights.compareBest(prevBest.weightKg, prevBest.reps, today.weightKg, today.reps)?.let { id to it }
        }.toMap()
        val firstSession = c.db.workouts().completed(pid).none { it.id != s.id && it.startedAt < s.startedAt }
        value = SummaryData(
            s.templateName, c.workouts.elapsedMs(s, s.endedAt ?: c.repo.now()) / 60_000, work.map { it.exerciseId }.distinct().size, work.size,
            sets.sumOf { AnalyticsEngine.setVolume(it, lib) }, s.sessionRpe, AnalyticsEngine.setsPerMuscle(sets, lib), prevVol,
            c.db.tracking().recordsForSession(sessionId), c.db.tracking().recommendations(pid).filter { it.sessionId == sessionId },
            work.groupBy { it.exerciseId }.map { (id, l) -> Triple(id, l.size, l.maxWithOrNull(compareBy({ it.weightKg ?: 0.0 }, { it.reps ?: 0 }))) },
            comparison, firstSession,
        )
    }
    val haptics = rememberHaptics()
    LaunchedEffect(data?.records?.size) { if ((data?.records?.size ?: 0) > 0) haptics.success() }
    Scaffold(topBar = { AppTopBar("Riepilogo", onBack = { nav.back() }) }, bottomBar = {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.l, vertical = Spacing.m), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                data?.let { d ->
                    // Shared only when the user taps it, to the app they choose; the text has no personal or health data.
                    OutlinedButton({
                        val text = com.fitpilot.ai.data.Insights.shareText(d.name, d.durationMin, d.sets, d.volume, d.records.size)
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                        runCatching { ctx.startActivity(android.content.Intent.createChooser(send, "Condividi allenamento")) }
                    }, Modifier.weight(1f).heightIn(min = 64.dp), shape = RoundedCornerShape(20.dp)) {
                        Icon(FitIcons.Share, null); Spacer(Modifier.width(6.dp)); Text("Condividi", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Button({ nav.go(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } } },
                    Modifier.weight(1f).heightIn(min = 64.dp), shape = RoundedCornerShape(20.dp)) {
                    Text("Fine", style = MaterialTheme.typography.titleLarge)
                }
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
                    // States what happened, with real data only: saved, first session, or nothing logged.
                    val title = when { d.sets == 0 -> "Seduta chiusa senza serie"; d.first -> "Prima seduta registrata"; else -> "Allenamento salvato" }
                    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                    Text(d.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d.sets == 0) Text("Nessuna serie confermata: non entra nei progressi.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else if (d.first) Text("Da qui in poi vedrai il confronto con l'ultima volta per ogni esercizio.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d.records.isNotEmpty()) Pill("${d.records.size} " + if (d.records.size == 1) "nuovo record" else "nuovi record", icon = FitIcons.Trophy,
                        container = MaterialTheme.colorScheme.tertiaryContainer, content = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(top = Spacing.xs))
                }
            }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    val rows = listOf("Durata" to "${d.durationMin} min", "Volume (peso × rip.)" to "${fmtThousands(d.volume)} kg", "Serie" to "${d.sets}",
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
            if (d.perExercise.isNotEmpty()) item {
                SectionCard(title = "Esercizi") {
                    d.perExercise.forEachIndexed { i, (id, n, best) ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lib[id]?.nameIt ?: id, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                                Text("$n serie" + (d.comparison[id]?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall,
                                    color = if (d.comparison[id] != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            best?.let { b ->
                                Text(listOfNotNull(b.weightKg?.takeIf { it > 0 }?.let { fmtKg(it) }, b.reps?.let { "× $it" }, b.durationSec?.let { "$it s" }).joinToString(" "),
                                    style = FitTheme.metrics.small)
                            }
                        }
                        if (i < d.perExercise.size - 1) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Text("A destra la serie migliore di oggi; il confronto è con la serie migliore dell'ultima volta sullo stesso esercizio.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ nav.go(com.fitpilot.ai.ui.Routes.HISTORY) }, Modifier.heightIn(min = 48.dp)) { Text("Apri lo storico") }
                }
            }
            item {
                SectionCard(title = "Record personali") {
                    if (d.records.isEmpty()) Text("Nessun record questa volta: la costanza conta più del singolo allenamento.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Row(Modifier.fillMaxWidth().height(260.dp).clipToBounds().semantics(mergeDescendants = true) {
                        contentDescription = "Figura: muscoli allenati in questa seduta, colore più intenso per più serie"
                    }, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { com.fitpilot.ai.ui.musclemap.MuscleMapView(values, Modifier.fillMaxHeight()) }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { com.fitpilot.ai.ui.musclemap.MuscleMapView(values, Modifier.fillMaxHeight(), back = true) }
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

