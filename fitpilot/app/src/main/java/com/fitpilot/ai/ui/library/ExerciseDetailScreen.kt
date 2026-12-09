package com.fitpilot.ai.ui.library

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.ProfileBundle
import com.fitpilot.ai.data.db.PersonalRecordEntity
import com.fitpilot.ai.data.db.RecommendationEntity
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.musclemap.MuscleMapView
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.RecordType
import com.fitpilot.engine.model.ExercisePerformance
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.SessionSummary
import com.fitpilot.engine.model.SetRecord
import com.fitpilot.engine.progression.ProgressionAction
import com.fitpilot.engine.progression.ProgressionEngine
import com.fitpilot.engine.swap.SwapEngine
import com.fitpilot.engine.swap.SwapReason
import kotlinx.coroutines.launch

@Composable
fun ExerciseDetailScreen(nav: NavHostController, exerciseId: String) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val lib by c.repo.library.collectAsState()
    val ex = lib[exerciseId]
    val prefs by remember(pid) { c.db.profiles().observePrefs(pid) }.collectAsState(initial = emptyList())
    val pref = prefs.firstOrNull { it.exerciseId == exerciseId }
    val bundle by produceState<ProfileBundle?>(null, pid) { value = c.repo.loadBundle(pid) }
    val performances by produceState<List<ExercisePerformance>?>(null, pid, exerciseId, bundle) {
        val b = bundle
        value = if (b == null) null else c.repo.performances(pid, exerciseId, b.gym.id)
    }
    val summaries by produceState<List<SessionSummary>>(emptyList(), pid) { value = c.repo.sessionSummaries(pid) }
    val records by produceState<List<PersonalRecordEntity>>(emptyList(), pid, exerciseId) {
        value = c.db.tracking().records(pid).filter { it.exerciseId == exerciseId }
    }
    val recommendation by produceState<RecommendationEntity?>(null, pid, exerciseId) {
        value = c.db.tracking().recommendations(pid).firstOrNull { it.exerciseId == exerciseId }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var backView by rememberSaveable { mutableStateOf(false) }

    Scaffold(topBar = { AppTopBar(ex?.nameIt ?: "Esercizio", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (ex == null) {
                item {
                    if (lib.size == 0) LoadingBox()
                    else EmptyState("Esercizio non trovato", "Potrebbe essere un esercizio personalizzato eliminato.", actionLabel = "Indietro", onAction = { nav.back() })
                }
                return@LazyColumn
            }
            item {
                SectionCard {
                    Text(ex.nameIt, style = MaterialTheme.typography.headlineSmall)
                    if (ex.nameEn.isNotBlank() && ex.nameEn != ex.nameIt) Text(ex.nameEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ex.synonyms.isNotEmpty()) Text("Anche: " + ex.synonyms.joinToString(), style = MaterialTheme.typography.bodySmall)
                    FlowRowCompat {
                        FilterChip(selected = pref?.favorite == true, onClick = {
                            scope.launch { c.repo.setExercisePref(pid, ex.id, favorite = pref?.favorite != true) }
                        }, label = { Text(if (pref?.favorite == true) "Preferito" else "Aggiungi ai preferiti") })
                        FilterChip(selected = pref?.excluded == true, onClick = {
                            scope.launch { c.repo.setExercisePref(pid, ex.id, excluded = pref?.excluded != true) }
                        }, label = { Text(if (pref?.excluded == true) "Escluso dai programmi" else "Escludi dai programmi") })
                    }
                    if (pref?.excluded == true) Text("Non verrà scelto quando rigeneri il programma.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                if (com.fitpilot.ai.ui.media.rememberExerciseFrames(ex.id).isNotEmpty()) {
                    SectionCard(title = "Posizioni") { com.fitpilot.ai.ui.media.ExerciseFramesPanel(ex.id, ex.nameIt) }
                } else SectionCard(title = "Rappresentazione schematica") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ExercisePictogram(ex.pattern) }
                    Text("Schema generico del movimento \"${ex.pattern.labelIt}\", non una foto dell'esercizio: " +
                        "i passaggi esatti sono in \"Come si esegue\".", style = MaterialTheme.typography.bodySmall)
                    com.fitpilot.ai.ui.media.RelatedVariantSection(ex, lib)
                }
            }
            item {
                SectionCard(title = "Caratteristiche") {
                    InfoLine("Schema motorio", ex.pattern.labelIt)
                    InfoLine("Attrezzatura", ex.equipment.joinToString { it.labelIt })
                    InfoLine("Difficoltà", ex.difficulty.labelIt)
                    InfoLine("Tipo", ex.type.labelIt)
                    InfoLine("Registrazione", loggingLabel(ex.logging))
                    InfoLine("Carico", loadTypeLabel(ex.loadType))
                    InfoLine(if (ex.isTimed) "Durata consigliata" else "Ripetizioni consigliate",
                        "${ex.defaultRepMin}–${ex.defaultRepMax}" + if (ex.isTimed) " s" else "")
                    if (ex.unilateral) InfoLine("Esecuzione", "Unilaterale (un lato alla volta)")
                    bundle?.gym?.let { g ->
                        InfoLine("Nella tua palestra", if (ex.isAvailableWith(g.equipment)) "Disponibile" else "Attrezzatura mancante")
                    }
                    if (ex.custom) Text("Esercizio personalizzato creato da te.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                SectionCard(title = "Muscoli coinvolti") {
                    Text("Principali: " + ex.primaryMuscles.joinToString { it.labelIt }, style = MaterialTheme.typography.bodyMedium)
                    if (ex.secondaryMuscles.isNotEmpty()) Text("Secondari: " + ex.secondaryMuscles.joinToString { it.labelIt }, style = MaterialTheme.typography.bodyMedium)
                    SegmentedChoice(listOf("Fronte", "Retro"), if (backView) 1 else 0, { backView = it == 1 })
                    MuscleMapView(
                        values = emptyMap(),
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                        back = backView,
                        selected = null,
                        onMuscleClick = null,
                        primary = ex.primaryMuscles,
                        secondary = ex.secondaryMuscles,
                    )
                }
            }
            if (ex.description.isNotBlank() || ex.instructions.isNotEmpty()) item {
                SectionCard(title = "Come si esegue") {
                    if (ex.description.isNotBlank()) Text(ex.description, style = MaterialTheme.typography.bodyMedium)
                    ex.instructions.forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (ex.commonMistakes.isNotEmpty()) item {
                SectionCard(title = "Errori comuni") {
                    ex.commonMistakes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (ex.safety.isNotBlank() || ex.jointStress.isNotEmpty()) item {
                SectionCard(title = "Sicurezza") {
                    if (ex.safety.isNotBlank()) InfoBanner(ex.safety, BannerTone.WARNING)
                    if (ex.jointStress.isNotEmpty()) {
                        Text("Articolazioni sollecitate:", style = MaterialTheme.typography.titleSmall)
                        ex.jointStress.filterValues { it > 0 }.forEach { (area, lvl) ->
                            Text("• ${area.labelIt}: ${if (lvl >= 2) "sollecitazione elevata" else "sollecitazione moderata"}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text("Interrompi se avverti dolore e, se persiste, rivolgiti a un professionista sanitario.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (ex.source.isNotBlank()) item { Text("Fonte: ${ex.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

            // ---------------- Personal data
            recommendation?.let { r ->
                item {
                    SectionCard(title = "Prossima indicazione") {
                        val action = r.action.toEnumOr(ProgressionAction.MAINTAIN)
                        Text(action.labelIt + (r.weightKg?.let { " · ${fmtKg(it)}" } ?: "") + " · obiettivo ${r.targetReps} ripetizioni",
                            style = MaterialTheme.typography.titleSmall)
                        Text(r.reason, style = MaterialTheme.typography.bodyMedium)
                        Text("Calcolata dopo l'ultima seduta con questo esercizio.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                val perf = performances
                SectionCard(title = "Il tuo storico") {
                    when {
                        perf == null -> LoadingBox()
                        perf.isEmpty() -> Text("Non hai ancora registrato questo esercizio. Dopo la prima seduta qui vedrai carichi, ripetizioni e andamento.",
                            style = MaterialTheme.typography.bodyMedium)
                        else -> {
                            if (ex.loadType.isMachineSpecific) Text("Carichi su macchinari: mostrati solo per la palestra attiva.", style = MaterialTheme.typography.bodySmall)
                            perf.take(12).forEach { p ->
                                Row(Modifier.fillMaxWidth()) {
                                    Text(fmtDay(p.dateEpochDay, "d MMM yy"), Modifier.width(84.dp), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(p.workingSets.joinToString(", ") { setShort(it, ex.logging) }.ifBlank { "solo riscaldamento" },
                                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (perf.size > 12) Text("…e altre ${perf.size - 12} sedute.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            val gymFilter = if (ex.loadType.isMachineSpecific) bundle?.gym?.id else null
            if (ex.logging == LoggingMode.WEIGHT_REPS) {
                val e1rm = AnalyticsEngine.e1rmTrend(summaries, ex.id, gymFilter).map { ChartPoint(it.epochDay, it.value) }
                val top = AnalyticsEngine.topWeightTrend(summaries, ex.id, gymFilter).map { ChartPoint(it.epochDay, it.value) }
                if (e1rm.isNotEmpty() || top.isNotEmpty()) item {
                    SectionCard(title = "Andamento") {
                        Text("1RM stimato (kg)", style = MaterialTheme.typography.titleSmall)
                        LineChart(e1rm, unit = "kg")
                        Text("Carico massimo per seduta (kg)", style = MaterialTheme.typography.titleSmall)
                        LineChart(top, unit = "kg")
                        Text("Il 1RM è una stima calcolata dalle serie registrate, non un massimale testato.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                val reps = AnalyticsEngine.repsTrend(summaries, ex.id).map { ChartPoint(it.epochDay, it.value) }
                if (reps.isNotEmpty()) item {
                    SectionCard(title = "Andamento") {
                        Text("Ripetizioni totali per seduta", style = MaterialTheme.typography.titleSmall)
                        LineChart(reps, unit = "rip.")
                    }
                }
            }
            if (records.isNotEmpty()) item {
                SectionCard(title = "Record personali") {
                    records.forEach { r ->
                        Text("${r.type.toEnumOr(RecordType.MAX_WEIGHT).labelIt}: ${r.detail} (${fmtDay(r.epochDay, "d MMM yyyy")})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                val b = bundle
                SectionCard(title = "Alternative") {
                    if (b == null) { LoadingBox(); return@SectionCard }
                    val excluded = prefs.filter { it.excluded }.map { it.exerciseId }.toSet()
                    val res = remember(ex, lib, b, excluded) { SwapEngine.alternatives(ex, SwapReason.DISLIKED, lib, b.gym.equipment, excluded = excluded) }
                    if (res.candidates.isEmpty()) Text(res.message ?: "Nessuna alternativa disponibile con la tua attrezzatura.", style = MaterialTheme.typography.bodyMedium)
                    res.candidates.forEach { cand ->
                        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { nav.go(Routes.exerciseDetail(cand.exercise.id)) }.padding(vertical = 6.dp)) {
                            Text(cand.exercise.nameIt, style = MaterialTheme.typography.titleSmall)
                            if (cand.why.isNotBlank()) Text(cand.why, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (ex.custom) item {
                TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Elimina esercizio personalizzato")
                }
            }
        }
    }

    if (confirmDelete && ex != null) {
        ConfirmDialog(
            title = "Eliminare l'esercizio?",
            text = "\"${ex.nameIt}\" verrà rimosso dalla libreria. Le serie già registrate restano nello storico.",
            confirm = "Elimina", destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    c.db.exercises().deleteCustom(ex.id)
                    c.repo.reloadLibrary()
                    nav.back()
                }
            },
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun setShort(s: SetRecord, logging: LoggingMode): String = when (logging) {
    LoggingMode.WEIGHT_REPS -> "${s.weightKg?.let { ProgressionEngine.fmt(it) } ?: "—"}×${s.reps ?: 0}"
    LoggingMode.BODYWEIGHT_REPS -> (s.weightKg?.takeIf { it > 0 }?.let { "+${ProgressionEngine.fmt(it)} kg×" } ?: "") + "${s.reps ?: 0}"
    LoggingMode.ASSISTED_REPS -> (s.weightKg?.let { "ass. ${ProgressionEngine.fmt(it)} kg×" } ?: "") + "${s.reps ?: 0}"
    LoggingMode.DURATION -> "${s.durationSec ?: 0} s"
    LoggingMode.DISTANCE_DURATION -> listOfNotNull(s.distanceM?.let { "${ProgressionEngine.fmt(it)} m" }, s.durationSec?.let { "$it s" }).joinToString(" ")
}
