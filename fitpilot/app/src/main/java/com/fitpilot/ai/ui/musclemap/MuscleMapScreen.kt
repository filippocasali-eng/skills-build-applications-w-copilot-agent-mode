package com.fitpilot.ai.ui.musclemap

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.TodayPlan
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.SegmentedChoice
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.progress.rememberSessionSummaries
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.model.SessionSummary
import com.fitpilot.engine.recovery.MuscleRecovery
import com.fitpilot.engine.recovery.RecoveryResult

private enum class MapMode(val labelIt: String) { TODAY("Oggi"), WEEK("Questa settimana"), RECOVERY("Recupero"), NEGLECTED("Trascurati") }

/** Reference used to scale weekly hard sets to full intensity on the map. */
private const val FULL_WEEKLY_SETS = 10.0
private const val NEGLECT_THRESHOLD = 4.0

private class MapData(val plan: TodayPlan?, val recovery: RecoveryResult?)

@Composable
fun MuscleMapScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val lib by c.repo.library.collectAsState()
    val sessionsState = rememberSessionSummaries(pid)
    val sessions = sessionsState.value
    var back by rememberSaveable { mutableStateOf(false) }
    var modeIdx by rememberSaveable { mutableStateOf(1) }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = selectedName?.let { n -> Muscle.entries.firstOrNull { it.name == n } }
    val mode = MapMode.entries[modeIdx]

    val extra by produceState<MapData?>(initialValue = null, pid, sessions) {
        if (pid <= 0) return@produceState
        val plan = runCatching { c.repo.todayPlan(pid) }.getOrNull()
        val rec = runCatching { c.repo.recovery(pid) }.getOrNull()
        value = MapData(plan, rec)
    }

    Scaffold(topBar = { AppTopBar("Mappa muscolare", onBack = { nav.back() }) }) { padding ->
        if (sessions == null || pid <= 0) {
            Column(Modifier.padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        val today = c.repo.today()
        val weekStart = AnalyticsEngine.weekStart(today)
        val thisWeek = sessions.filter { it.dateEpochDay >= weekStart && it.dateEpochDay <= today }
        val weekSets: Map<Muscle, Double> = remember(thisWeek, lib) { AnalyticsEngine.setsPerMuscle(thisWeek.flatMap { it.sets }, lib) }
        val last4 = sessions.filter { it.dateEpochDay > today - 28 && it.dateEpochDay <= today }
        val last2 = sessions.filter { it.dateEpochDay > today - 14 && it.dateEpochDay <= today }
        val neglected: List<Pair<Muscle, Double>> = remember(last2, lib) { AnalyticsEngine.neglectedMuscles(last2, lib, NEGLECT_THRESHOLD, 2) }
        val plan = extra?.plan
        val planPrimary: Set<Muscle> = plan?.exercises.orEmpty().mapNotNull { lib[it.exerciseId] }.flatMap { it.primaryMuscles }.toSet()
        val planSecondary: Set<Muscle> = plan?.exercises.orEmpty().mapNotNull { lib[it.exerciseId] }.flatMap { it.secondaryMuscles }.toSet() - planPrimary
        val recovery = extra?.recovery

        val values: Map<Muscle, Float> = when (mode) {
            MapMode.TODAY -> emptyMap()
            MapMode.WEEK -> weekSets.mapValues { (it.value / FULL_WEEKLY_SETS).coerceIn(0.0, 1.0).toFloat() }
            MapMode.RECOVERY -> recovery?.muscles.orEmpty().mapValues { (_, st) ->
                when (st.state) { MuscleRecovery.FATIGUED -> 1f; MuscleRecovery.RECOVERING -> 0.55f; MuscleRecovery.READY -> 0.15f; MuscleRecovery.NO_DATA -> 0f }
            }
            MapMode.NEGLECTED -> neglected.associate { (m, v) -> m to (1.0 - v / NEGLECT_THRESHOLD).coerceIn(0.1, 1.0).toFloat() }
        }
        val primary = if (mode == MapMode.TODAY) planPrimary else emptySet()
        val secondary = if (mode == MapMode.TODAY) planSecondary else emptySet()

        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { SegmentedChoice(MapMode.entries.map { it.labelIt }, modeIdx, { modeIdx = it }) }
            item { SegmentedChoice(listOf("Fronte", "Retro"), if (back) 1 else 0, { back = it == 1 }) }
            item { ModeExplanation(mode, plan, sessions.isEmpty(), recovery) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    MuscleMapView(
                        values = values, modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth(0.75f), back = back, selected = selected,
                        onMuscleClick = { m -> selectedName = if (selectedName == m.name) null else m.name },
                        primary = primary, secondary = secondary,
                    )
                }
            }
            item {
                Text("Tocca un muscolo sulla figura o nell'elenco sotto per i dettagli.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected != null) {
                item {
                    MuscleDetailCard(
                        muscle = selected, back = back, weekSets = weekSets[selected] ?: 0.0, last4 = last4, lib = lib, recovery = recovery,
                        planRole = when (selected) { in planPrimary -> "principale"; in planSecondary -> "secondario"; else -> null }, hasPlan = plan != null,
                        onClose = { selectedName = null }, onExercise = { id -> nav.go(Routes.exerciseDetail(id)) },
                    )
                }
            }
            item {
                SectionCard {
                    MuscleLegend(
                        showIntensity = mode != MapMode.TODAY, showRoles = mode == MapMode.TODAY,
                        scaleNote = when (mode) {
                            MapMode.TODAY -> null
                            MapMode.WEEK -> "Tinta piena = ${fmtNum(FULL_WEEKLY_SETS, 0)} o più serie allenanti nella settimana (serie del muscolo secondario contate 0,5; riscaldamento escluso)."
                            MapMode.RECOVERY -> "Più scuro = più affaticato (stima euristica, non una misura fisiologica)."
                            MapMode.NEGLECTED -> "Più scuro = meno serie nelle ultime 2 settimane rispetto a ${fmtNum(NEGLECT_THRESHOLD, 0)} serie a settimana."
                        },
                    )
                }
            }
            item { Text("Elenco muscoli", style = MaterialTheme.typography.titleMedium) }
            val listMuscles: List<Muscle> = when (mode) {
                MapMode.NEGLECTED -> Muscle.TRACKED
                else -> Muscle.entries.toList()
            }
            items(listMuscles, key = { it.name }) { m ->
                val text = when (mode) {
                    MapMode.TODAY -> when (m) { in planPrimary -> "Principale oggi"; in planSecondary -> "Secondario oggi"; else -> "Non coinvolto oggi" }
                    MapMode.WEEK -> "${fmtNum(weekSets[m] ?: 0.0)} serie allenanti"
                    MapMode.RECOVERY -> recovery?.muscles?.get(m)?.state?.labelIt ?: "Nessun dato"
                    MapMode.NEGLECTED -> neglected.firstOrNull { it.first == m }?.let { "Trascurato: ${fmtNum(it.second)} serie/settimana" }
                        ?: "Allenato a sufficienza"
                }
                val view = when {
                    m in musclesInView(false) && m in musclesInView(true) -> "fronte e retro"
                    m in musclesInView(true) -> "retro"
                    else -> "fronte"
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = "Mostra dettagli") {
                            selectedName = m.name
                            back = m !in musclesInView(false)
                        }
                        .semantics(mergeDescendants = true) { contentDescription = "${m.labelIt}: $text. Vista $view." }
                        .padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(m.labelIt, style = MaterialTheme.typography.bodyLarge, fontWeight = if (m == selected) FontWeight.Bold else FontWeight.Normal)
                        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun ModeExplanation(mode: MapMode, plan: TodayPlan?, noSessions: Boolean, recovery: RecoveryResult?) {
    when (mode) {
        MapMode.TODAY -> InfoBanner(
            if (plan == null) "Nessun allenamento pianificato: crea o attiva un programma nella sezione Allenamenti."
            else "Muscoli dell'allenamento \"${plan.template.name}\"" + (if (plan.isToday) " di oggi." else " (prossima seduta in programma).") +
                " Principali: riempimento pieno; secondari: tratteggio.",
        )
        MapMode.WEEK -> InfoBanner(
            if (noSessions) "Nessun allenamento completato: la mappa si colorerà man mano che registri le serie."
            else "Serie allenanti per muscolo da lunedì a oggi (serie con RIR ≤ 4 o RIR non indicato, riscaldamento escluso).",
        )
        MapMode.RECOVERY -> InfoBanner(
            if (recovery == null) "Calcolo del recupero in corso…"
            else "${recovery.labelIt}. Stima basata su serie degli ultimi giorni con decadimento nel tempo: indicativa, ascolta sempre le tue sensazioni.",
        )
        MapMode.NEGLECTED -> InfoBanner(
            if (noSessions) "Servono allenamenti registrati per individuare i muscoli trascurati."
            else "Muscoli monitorati con meno di ${fmtNum(NEGLECT_THRESHOLD, 0)} serie allenanti a settimana nelle ultime 2 settimane.",
        )
    }
}

@Composable
private fun MuscleDetailCard(
    muscle: Muscle,
    back: Boolean,
    weekSets: Double,
    last4: List<SessionSummary>,
    lib: ExerciseLibrary,
    recovery: RecoveryResult?,
    planRole: String?,
    hasPlan: Boolean,
    onClose: () -> Unit,
    onExercise: (String) -> Unit,
) {
    var showAll by rememberSaveable(muscle.name) { mutableStateOf(false) }
    // Frequency: sessions in the last 4 weeks with at least one hard set involving the muscle.
    var asPrimary = 0
    var asSecondary = 0
    var touching = 0
    last4.forEach { s ->
        var touched = false
        s.sets.filter { AnalyticsEngine.isHardSet(it) }.forEach { set ->
            val e = lib[set.exerciseId]
            if (e != null && e.isResistance) {
                if (muscle in e.primaryMuscles) { asPrimary++; touched = true } else if (muscle in e.secondaryMuscles) { asSecondary++; touched = true }
            }
        }
        if (touched) touching++
    }
    val freq = touching / 4.0
    val state = recovery?.muscles?.get(muscle)
    val exercises = lib.byMuscle(muscle)
    val secondaryExercises = lib.all.filter { muscle in it.secondaryMuscles }.size
    val visible = musclesInView(back)

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(muscle.labelIt, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Chiudi dettagli") }
        }
        Text("Gruppo: ${muscle.group.labelIt}", style = MaterialTheme.typography.bodyMedium)
        if (muscle !in visible) Text("Visibile nella vista ${if (back) "frontale" else "posteriore"}.", style = MaterialTheme.typography.bodySmall)
        Text("Serie allenanti questa settimana: ${fmtNum(weekSets)}", style = MaterialTheme.typography.bodyMedium)
        Text("Frequenza: ${fmtNum(freq)} sedute a settimana (media ultime 4 settimane)", style = MaterialTheme.typography.bodyMedium)
        Text("Ultime 4 settimane: $asPrimary serie come muscolo principale, $asSecondary come secondario (contate 0,5 nel volume).", style = MaterialTheme.typography.bodyMedium)
        val hours: Double? = state?.hoursSinceTrained
        val recText = when {
            state == null -> "non disponibile"
            hours != null -> "${state.state.labelIt} (ultimo allenamento circa ${fmtNum(hours, 0)} ore fa)"
            else -> state.state.labelIt
        }
        Text("Recupero stimato: $recText", style = MaterialTheme.typography.bodyMedium)
        if (hasPlan) Text("Ruolo nel prossimo allenamento: ${planRole ?: "non coinvolto"}", style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider()
        Text("Esercizi con ${muscle.labelIt.lowercase()} come muscolo principale (${exercises.size})", style = MaterialTheme.typography.titleSmall)
        if (exercises.isEmpty()) Text("Nessun esercizio in libreria lo allena come muscolo principale.", style = MaterialTheme.typography.bodySmall)
        val shown = if (showAll) exercises else exercises.take(8)
        shown.forEach { e ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Apri esercizio") { onExercise(e.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(e.nameIt, style = MaterialTheme.typography.bodyMedium)
                    Text(e.equipment.joinToString { it.labelIt }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
        if (exercises.size > 8) TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Mostra meno" else "Mostra tutti (${exercises.size})") }
        if (secondaryExercises > 0) Text("Altri $secondaryExercises esercizi lo coinvolgono come muscolo secondario.", style = MaterialTheme.typography.bodySmall)
    }
}
