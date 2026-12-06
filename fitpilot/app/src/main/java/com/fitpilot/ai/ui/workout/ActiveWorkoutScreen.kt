package com.fitpilot.ai.ui.workout

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.fitpilot.ai.MainActivity
import com.fitpilot.ai.data.db.SetLogEntity
import com.fitpilot.ai.data.db.WorkoutSessionEntity
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.ai.widget.StartWorkoutWidget
import com.fitpilot.ai.workout.WorkoutService
import com.fitpilot.engine.model.*
import com.fitpilot.engine.progression.LoadMath
import com.fitpilot.engine.progression.Readiness
import com.fitpilot.engine.progression.Recommendation
import com.fitpilot.engine.safety.PainReport
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.swap.SwapEngine
import com.fitpilot.engine.swap.SwapReason
import com.fitpilot.engine.recovery.CheckIn
import com.fitpilot.ai.data.pains
import com.fitpilot.ai.data.systemic
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Gym mode. Every tap is persisted immediately (auto-save); timers are derived from persisted timestamps, so the screen
 * can be closed or the process killed without losing the session.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(nav: NavHostController, activity: MainActivity, entry: androidx.navigation.NavBackStackEntry) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val settings = rememberSettings()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lib by c.repo.library.collectAsState()
    val session by c.db.workouts().observeActive(pid).collectAsState(initial = null)
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(pid) { delay(300); loaded = true }

    DisposableEffect(settings.keepScreenOn) {
        activity.keepScreenOn(settings.keepScreenOn)
        onDispose { activity.keepScreenOn(false) }
    }

    val s = session
    if (s == null) {
        Scaffold(topBar = { AppTopBar("Allenamento", onBack = { nav.back() }) }) { p ->
            Box(Modifier.padding(p)) {
                if (!loaded) LoadingBox() else EmptyState("Nessun allenamento in corso", "Avvia l'allenamento di oggi dalla schermata Oggi o un allenamento libero dal tab Allenamenti.",
                    "Vai a Oggi", { nav.go(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true } } })
            }
        }
        return
    }

    val sets by c.db.workouts().observeSets(s.id).collectAsState(initial = emptyList())
    val plan = remember(s.planJson) { c.workouts.plan(s) }
    val ctxData by produceState<GymContext?>(null, s.id, s.planJson) { value = loadContext(c, pid, s, plan) }
    // Wall-clock ticker running on Dispatchers.Default: the delay lives outside the composition's frame clock, so the
    // UI stays idle between ticks (no perpetual recomposition work), which also keeps UI tests able to synchronise.
    val ticker = remember {
        kotlinx.coroutines.flow.flow { while (true) { emit(System.currentTimeMillis()); delay(500) } }
            .flowOn(kotlinx.coroutines.Dispatchers.Default)
    }
    val now by ticker.collectAsState(initial = System.currentTimeMillis())

    // Result from the exercise library (add / swap).
    // Read in an effect (never during composition): the entry's SavedStateHandle is only available once the entry is
    // CREATED, which is not yet the case on the first composition right after navigating here.
    val planSize by rememberUpdatedState(plan.size)
    LaunchedEffect(entry, s.id) {
        val handle = entry.savedStateHandle
        handle.getStateFlow<String?>(Routes.PICKED_EXERCISE, null).collect { id ->
            if (id == null) return@collect
            handle[Routes.PICKED_EXERCISE] = null
            val ex = c.repo.library.value[id] ?: return@collect
            val swapTarget = pendingSwap
            if (swapTarget != null) { c.workouts.swapExercise(s.id, swapTarget, ex, "scelto dalla libreria"); pendingSwap = null }
            else { c.workouts.addExercise(s.id, ex); c.workouts.setCurrent(s.id, planSize) }
        }
    }

    var showFinish by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSwap by remember { mutableStateOf(false) }
    var showPain by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var undoMsg by remember { mutableStateOf<String?>(null) }

    val index = s.currentIndex.coerceIn(0, (plan.size - 1).coerceAtLeast(0))
    val current = plan.getOrNull(index)
    val ex = current?.let { lib[it.exerciseId] }

    Scaffold(
        topBar = {
            AppTopBar(s.templateName, onBack = { nav.back() }) {
                IconButton(onClick = { scope.launch { if (s.pausedAt == null) c.workouts.pause(s.id) else c.workouts.resume(s.id) } }) {
                    Text(if (s.pausedAt == null) "⏸" else "▶", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = if (s.pausedAt == null) "Metti in pausa" else "Riprendi" })
                }
                IconButton(onClick = { showMenu = true }) { Icon(Icons.Filled.MoreVert, "Altre azioni") }
                DropdownMenu(showMenu, { showMenu = false }) {
                    if (current != null) {
                        DropdownMenuItem({ Text("Sostituisci esercizio") }, { showMenu = false; showSwap = true })
                        DropdownMenuItem({ Text("Aggiungi una serie") }, { showMenu = false; scope.launch { c.workouts.addSet(s.id, current.exerciseId) } })
                        DropdownMenuItem({ Text("Sposta prima") }, { showMenu = false; scope.launch { c.workouts.move(s.id, index, index - 1); c.workouts.setCurrent(s.id, index - 1) } }, enabled = index > 0)
                        DropdownMenuItem({ Text("Sposta dopo") }, { showMenu = false; scope.launch { c.workouts.move(s.id, index, index + 1); c.workouts.setCurrent(s.id, index + 1) } }, enabled = index < plan.size - 1)
                        DropdownMenuItem({ Text("Rimuovi esercizio") }, { showMenu = false; scope.launch { c.workouts.removeExercise(s.id, current.exerciseId) } })
                        DropdownMenuItem({ Text("Dettagli esercizio") }, { showMenu = false; nav.go(Routes.exerciseDetail(current.exerciseId)) })
                    }
                    DropdownMenuItem({ Text("Aggiungi esercizio") }, { showMenu = false; pendingSwap = null; nav.go(Routes.library("add")) })
                    DropdownMenuItem({ Text("Segnala dolore") }, { showMenu = false; showPain = true })
                    DropdownMenuItem({ Text("Note allenamento") }, { showMenu = false; showNotes = true })
                    DropdownMenuItem({ Text("Annulla ultima serie") }, {
                        showMenu = false
                        scope.launch { undoMsg = c.workouts.undoLastSet(s.id)?.let { "Serie annullata." } ?: "Nessuna serie da annullare." }
                    })
                    DropdownMenuItem({ Text("Scarta allenamento") }, { showMenu = false; showDiscard = true })
                }
            }
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Durata", style = MaterialTheme.typography.labelMedium)
                        Text(fmtDuration(c.workouts.elapsedMs(s, now)), style = MaterialTheme.typography.titleLarge)
                    }
                    Button(onClick = { showFinish = true }, modifier = Modifier.heightIn(min = 52.dp)) { Text("Termina allenamento") }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.s, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (s.pausedAt != null) item { InfoBanner("Allenamento in pausa. Il tempo di pausa non viene conteggiato.") }
            undoMsg?.let { item { InfoBanner(it) } }
            s.restEndsAt?.let { end ->
                if (end > now && s.pausedAt == null) item { RestBanner(end, s.restTotalSec, now, { scope.launch { c.workouts.adjustRest(s.id, it) } }, { scope.launch { c.workouts.skipRest(s.id) } }) }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    itemsIndexed(plan) { i, pe ->
                        val done = sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup }
                        FilterChip(i == index, { scope.launch { c.workouts.setCurrent(s.id, i) } },
                            { Text("${i + 1}. ${lib[pe.exerciseId]?.nameIt?.take(18) ?: pe.exerciseId} ${if (done >= pe.sets) "✓" else "$done/${pe.sets}"}") })
                    }
                }
            }
            if (current == null || ex == null) {
                item { EmptyState("Nessun esercizio", "Aggiungi un esercizio per iniziare.", "Aggiungi esercizio", { pendingSwap = null; nav.go(Routes.library("add")) }) }
            } else {
                item {
                    ExerciseCard(
                        s = s, pe = current, ex = ex, sets = sets.filter { it.exerciseId == current.exerciseId }, gym = ctxData?.gym,
                        rec = ctxData?.recs?.get(current.exerciseId), safety = ctxData?.safety, paired = plan.filter { it.supersetGroup != null && it.supersetGroup == current.supersetGroup && it.exerciseId != current.exerciseId }.mapNotNull { lib[it.exerciseId]?.nameIt },
                        onLog = { w, r, d, rir, warm, drop, side, pain ->
                            scope.launch {
                                val already = sets.filter { it.exerciseId == current.exerciseId && it.isWarmup == warm && it.side == side }
                                val idx = (already.maxOfOrNull { it.setIndex } ?: 0) + 1
                                val groupNext = plan.indexOfFirst { it.supersetGroup != null && it.supersetGroup == current.supersetGroup && it.order > current.order }
                                val inSuperset = current.supersetGroup != null && groupNext >= 0
                                c.workouts.logSet(s.id, current.exerciseId, idx, w, r, d, rir = rir, warmup = warm, dropSet = drop, pain = pain, side = side,
                                    restSeconds = if (warm || drop || inSuperset) null else current.restSeconds)
                                if (!warm && !drop) {
                                    val workDone = already.size + 1
                                    if (inSuperset) c.workouts.setCurrent(s.id, groupNext)
                                    else if (current.supersetGroup != null) {
                                        val first = plan.indexOfFirst { it.supersetGroup == current.supersetGroup }
                                        if (workDone < current.sets) { c.workouts.startRest(s.id, current.restSeconds); c.workouts.setCurrent(s.id, first) }
                                        else { c.workouts.startRest(s.id, current.restSeconds); if (index < plan.size - 1) c.workouts.setCurrent(s.id, index + 1) }
                                    } else if (workDone >= current.sets && side != "L" && index < plan.size - 1) c.workouts.setCurrent(s.id, index + 1)
                                }
                                if (pain) showPain = true
                            }
                        },
                        onDelete = { set -> scope.launch { c.workouts.deleteSet(set) } },
                    )
                }
                if (current.rationale.isNotBlank()) item { Expandable("Perché questo esercizio") { Text(current.rationale) } }
                ctxData?.recs?.get(current.exerciseId)?.let { r -> item { Expandable("Come è stato scelto il carico") { Text(r.reason) } } }
            }
        }
    }

    if (showSwap && current != null && ex != null) {
        SwapSheet(ex, ctxData, plan.map { it.exerciseId }.toSet(), onDismiss = { showSwap = false }, onLibrary = {
            showSwap = false; pendingSwap = current.exerciseId; nav.go(Routes.library("swap:${current.exerciseId}"))
        }) { repl, reason ->
            showSwap = false
            scope.launch { c.workouts.swapExercise(s.id, current.exerciseId, repl, reason) }
        }
    }
    if (showPain) PainDialog(onDismiss = { showPain = false }) { area, intensity ->
        showPain = false
        scope.launch {
            val today = c.repo.today()
            val existing = c.db.tracking().checkIn(pid, today)
            val pains = existing?.pains().orEmpty().filterNot { it.area == area } + PainReport(area, intensity)
            val ci = existing?.let { CheckIn(it.epochDay, it.energy, it.sleepQuality, it.sleepHours, it.stress, it.motivation, it.soreness, it.availableMinutes) } ?: CheckIn(today)
            c.repo.saveCheckIn(pid, ci, pains, existing?.systemic() ?: com.fitpilot.engine.safety.SystemicSymptoms())
            val b = c.repo.loadBundle(pid)
            val safety = b?.let { c.repo.safetyToday(pid, it.profile) }
            undoMsg = (if (intensity >= 7) "Dolore importante: interrompi gli esercizi che lo provocano. Se persiste, rivolgiti a un professionista sanitario. " else "Dolore registrato. ") +
                "Gli esercizi che sollecitano ${area.labelIt.lowercase()} vengono sconsigliati e i loro carichi non aumenteranno." +
                (safety?.let { sa -> val bad = plan.mapNotNull { lib[it.exerciseId] }.filterNot { sa.allows(it) }; if (bad.isNotEmpty()) " Da sostituire: " + bad.joinToString { it.nameIt } + "." else "" } ?: "")
        }
    }
    if (showNotes) {
        var text by remember { mutableStateOf(s.notes) }
        AlertDialog(onDismissRequest = { showNotes = false }, title = { Text("Note allenamento") },
            text = { OutlinedTextField(text, { text = it.take(1000) }, minLines = 3, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton({ showNotes = false; scope.launch { c.workouts.setNotes(s.id, text) } }) { Text("Salva") } },
            dismissButton = { TextButton({ showNotes = false }) { Text("Annulla") } })
    }
    if (showDiscard) ConfirmDialog("Scartare l'allenamento?", "Le serie registrate in questa seduta verranno ignorate nelle statistiche.", "Scarta", destructive = true,
        onConfirm = {
            showDiscard = false
            scope.launch { c.workouts.discard(s.id); WorkoutService.stop(ctx); StartWorkoutWidget.refresh(ctx); nav.backTo(Routes.TODAY, false) }
        }, onDismiss = { showDiscard = false })
    if (showFinish) FinishDialog(sets.count { !it.isWarmup }, onDismiss = { showFinish = false }) { rpe, notes ->
        showFinish = false
        scope.launch {
            val safety = ctxData?.safety ?: SafetyAssessment.CLEAR
            val summary = c.workouts.finish(s.id, rpe, notes.ifBlank { s.notes }, safety)
            WorkoutService.stop(ctx)
            StartWorkoutWidget.refresh(ctx)
            if (summary != null) {
                if (settings.healthConnectEnabled) c.db.workouts().get(s.id)?.let { e -> c.health.writeWorkout(e.id, e.templateName, e.startedAt, e.endedAt ?: e.startedAt) }
                nav.go(Routes.workoutSummary(summary.sessionId)) { popUpTo(Routes.TODAY) }
            }
        }
    }
}

/** Swap target chosen in the library (kept across navigation). */
private var pendingSwap: String? = null

class GymContext(val gym: Gym?, val recs: Map<String, Recommendation>, val safety: SafetyAssessment, val excluded: Set<String>, val withHistory: Set<String>)

private suspend fun loadContext(c: com.fitpilot.ai.AppContainer, pid: Long, s: WorkoutSessionEntity, plan: List<PlannedExercise>): GymContext {
    val b = c.repo.loadBundle(pid)
    val gym = b?.gym
    val safety = b?.let { c.repo.safetyToday(pid, it.profile) } ?: SafetyAssessment.CLEAR
    val readiness = c.repo.recovery(pid).readiness
    val recs = if (gym == null) emptyMap() else plan.mapNotNull { pe ->
        c.repo.recommendationFor(pid, pe, gym, s.isDeload, readiness, safety)?.let { pe.exerciseId to it }
    }.toMap()
    val excluded = c.db.profiles().prefs(pid).filter { it.excluded }.map { it.exerciseId }.toSet()
    val history = c.db.workouts().allCompletedSets(pid).map { it.exerciseId }.toSet()
    return GymContext(gym, recs, safety, excluded, history)
}

@Composable
private fun RestBanner(end: Long, total: Int, now: Long, adjust: (Int) -> Unit, skip: () -> Unit) {
    val remaining = ((end - now) / 1000).coerceAtLeast(0)
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Recupero", style = MaterialTheme.typography.labelLarge)
            Text("%d:%02d".format(remaining / 60, remaining % 60), style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.semantics { contentDescription = "Recupero: $remaining secondi rimanenti" })
            LinearProgressIndicator(progress = { if (total > 0) 1f - remaining.toFloat() / total else 0f }, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedButton({ adjust(-15) }) { Text("−15 s") }
                OutlinedButton({ adjust(30) }) { Text("+30 s") }
                Button(skip) { Text("Salta") }
            }
        }
    }
}

@Composable
private fun ExerciseCard(
    s: WorkoutSessionEntity, pe: PlannedExercise, ex: Exercise, sets: List<SetLogEntity>, gym: Gym?, rec: Recommendation?, safety: SafetyAssessment?, paired: List<String>,
    onLog: (Double?, Int?, Int?, Int?, Boolean, Boolean, String, Boolean) -> Unit, onDelete: (SetLogEntity) -> Unit,
) {
    val inc = gym?.increments ?: LoadIncrements()
    val work = sets.filter { !it.isWarmup }.sortedBy { it.completedAt }
    val warm = sets.filter { it.isWarmup }
    val lastWork = work.lastOrNull()
    val usesWeight = ex.logging == LoggingMode.WEIGHT_REPS || ex.logging == LoggingMode.ASSISTED_REPS
    val timed = ex.isTimed
    var weight by remember(ex.id) { mutableStateOf(lastWork?.weightKg ?: rec?.weightKg ?: (if (usesWeight) LoadMath.minimumLoad(ex.loadType, inc) else null)) }
    var reps by remember(ex.id) { mutableStateOf(lastWork?.reps ?: rec?.targetReps ?: pe.repMax) }
    var duration by remember(ex.id) { mutableStateOf(lastWork?.durationSec ?: 30) }
    var rir by remember(ex.id) { mutableStateOf<Int?>(null) }
    var side by remember(ex.id) { mutableStateOf(if (ex.unilateral) "R" else "") }
    var drop by remember(ex.id) { mutableStateOf(false) }
    var editWeight by remember { mutableStateOf(false) }
    val step = LoadMath.stepFor(ex.loadType, inc)

    SectionCard {
        Text(ex.nameIt, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Obiettivo: ${pe.sets} serie × ${pe.repMin}-${pe.repMax}" + (if (timed) " s" else " rip.") + " · RIR ${pe.targetRir} · recupero ${pe.restSeconds} s",
            style = MaterialTheme.typography.bodyMedium)
        if (paired.isNotEmpty()) Text("Superserie con: ${paired.joinToString()}", color = MaterialTheme.colorScheme.secondary)
        if (safety != null && !safety.allows(ex)) InfoBanner("Esercizio sconsigliato oggi per le zone segnalate: valuta di sostituirlo.", BannerTone.WARNING)
        else if (safety != null && safety.freezesProgression(ex)) InfoBanner("Carico bloccato per prudenza (zona segnalata).")
        rec?.let { r ->
            Text("Indicazione: " + (r.weightKg?.let { fmtKg(it) + " × " } ?: "") + "${r.targetReps} rip. — ${r.action.labelIt}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (pe.warmupSets > 0 && usesWeight && (rec?.weightKg ?: 0.0) > 0) {
            val plan = LoadMath.warmup(rec!!.weightKg!!, ex.loadType, inc, rec.targetReps)
            if (plan.isNotEmpty()) Expandable("Riscaldamento (${warm.size}/${plan.size})") {
                plan.forEach { w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${w.label}: ${fmtKg(w.weight)} × ${w.reps}", Modifier.weight(1f))
                        TextButton({ onLog(w.weight, w.reps, null, null, true, false, "", false) }) { Text("Fatto") }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = Spacing.s))
        work.forEachIndexed { i, set ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.secondary)
                Text("Serie ${i + 1}${if (set.side.isNotEmpty()) " (${if (set.side == "L") "sx" else "dx"})" else ""}${if (set.isDropSet) " drop" else ""}: " +
                    listOfNotNull(set.weightKg?.let { fmtKg(it) }, set.reps?.let { "$it rip." }, set.durationSec?.let { "$it s" }, set.rir?.let { "RIR $it" }).joinToString(" · ") +
                    if (set.pain) " · dolore" else "", Modifier.weight(1f).padding(start = Spacing.s))
                TextButton({ onDelete(set) }) { Text("Elimina") }
            }
        }
        val nextNum = work.count { it.side != "L" || !ex.unilateral } + 1
        Text(if (work.size >= pe.sets) "Serie previste completate — puoi aggiungerne o passare al prossimo esercizio." else "Serie $nextNum di ${pe.sets}",
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.s))
        if (usesWeight) {
            Stepper("Carico", weight?.let { fmtKg(it) } ?: "—",
                { weight = weight?.let { (LoadMath.nextDown(it, ex.loadType, inc)).coerceAtLeast(0.0) } },
                { weight = (weight ?: 0.0).let { LoadMath.nextUp(it, ex.loadType, inc) ?: (it + step) } }, onClickValue = { editWeight = true })
            if (editWeight) {
                var t by remember { mutableStateOf(weight?.let { fmtNum(it, 2) }.orEmpty()) }
                NumberField("Carico esatto (kg)", t, { t = it; it.toDoubleIt()?.takeIf { v -> v in 0.0..1000.0 }?.let { v -> weight = v } }, suffix = "kg")
            }
        }
        if (timed) Stepper("Durata", "$duration s", { duration = (duration - 5).coerceAtLeast(5) }, { duration = (duration + 5).coerceAtMost(3600) })
        else Stepper("Ripetizioni", "$reps", { reps = (reps - 1).coerceAtLeast(0) }, { reps = (reps + 1).coerceAtMost(100) })
        Text("Ripetizioni in riserva (facoltativo)", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            (0..4).forEach { v -> FilterChip(rir == v, { rir = if (rir == v) null else v }, { Text(if (v == 4) "4+" else "$v") }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (ex.unilateral) {
                SegmentedChoice(listOf("Destro", "Sinistro"), if (side == "R") 0 else 1, { side = if (it == 0) "R" else "L" }, Modifier.weight(1f))
            }
            Spacer(Modifier.width(Spacing.s))
            FilterChip(drop, { drop = !drop }, { Text("Drop set") })
        }
        Spacer(Modifier.height(Spacing.s))
        Button(
            onClick = { onLog(if (usesWeight) weight else null, if (timed) null else reps, if (timed) duration else null, rir, false, drop, side, false); drop = false },
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics { contentDescription = "Completa la serie" },
        ) { Text("SERIE COMPLETATA", style = MaterialTheme.typography.titleLarge) }
        TextButton({ onLog(if (usesWeight) weight else null, if (timed) null else reps, if (timed) duration else null, rir, false, false, side, true) },
            modifier = Modifier.fillMaxWidth()) { Text("Completata con dolore") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapSheet(ex: Exercise, ctx: GymContext?, inSession: Set<String>, onDismiss: () -> Unit, onLibrary: () -> Unit, onPick: (Exercise, String) -> Unit) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    var reason by remember { mutableStateOf(SwapReason.MACHINE_BUSY) }
    var painArea by remember { mutableStateOf<BodyArea?>(null) }
    val result = remember(reason, painArea, ctx) {
        SwapEngine.alternatives(ex, reason, lib, ctx?.gym?.equipment ?: Equipment.COMMERCIAL_GYM, ctx?.excluded.orEmpty(), ctx?.safety ?: SafetyAssessment.CLEAR,
            ctx?.withHistory.orEmpty(), painArea, inSession)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            item { Text("Sostituisci ${ex.nameIt}", style = MaterialTheme.typography.titleLarge) }
            item {
                FlowRowCompat { SwapReason.entries.forEach { r -> FilterChip(reason == r, { reason = r }, { Text(r.labelIt) }, Modifier.padding(end = Spacing.s)) } }
            }
            if (reason == SwapReason.PAIN) item {
                FlowRowCompat { BodyArea.entries.forEach { a -> FilterChip(painArea == a, { painArea = a }, { Text(a.labelIt) }, Modifier.padding(end = Spacing.s)) } }
                Text("In caso di dolore propongo solo alternative che non sollecitano la zona. Non è una valutazione medica.", style = MaterialTheme.typography.bodySmall)
            }
            result.message?.let { m -> item { InfoBanner(m) } }
            if (result.candidates.isEmpty()) item { Text("Nessuna alternativa adatta trovata con l'attrezzatura disponibile.") }
            result.candidates.forEach { cand ->
                item {
                    SectionCard(onClick = { onPick(cand.exercise, reason.labelIt.lowercase()) }) {
                        Text(cand.exercise.nameIt, style = MaterialTheme.typography.titleMedium)
                        Text(cand.why, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { OutlinedButton(onLibrary, Modifier.fillMaxWidth()) { Text("Cerca nella libreria") } }
            item { Spacer(Modifier.height(Spacing.xxl)) }
        }
    }
}

@Composable
private fun PainDialog(onDismiss: () -> Unit, onSave: (BodyArea, Int) -> Unit) {
    var area by remember { mutableStateOf(BodyArea.SHOULDER) }
    var intensity by remember { mutableIntStateOf(4) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Segnala dolore") }, text = {
        Column {
            FlowRowCompat { BodyArea.entries.forEach { a -> FilterChip(area == a, { area = a }, { Text(a.labelIt) }, Modifier.padding(end = Spacing.s)) } }
            Stepper("Intensità (0–10)", "$intensity", { intensity = (intensity - 1).coerceAtLeast(0) }, { intensity = (intensity + 1).coerceAtMost(10) })
            Text("Non è una diagnosi: servirà a rendere più prudenti le prossime scelte.", style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton({ onSave(area, intensity) }) { Text("Registra") } }, dismissButton = { TextButton(onDismiss) { Text("Annulla") } })
}

@Composable
private fun FinishDialog(workSets: Int, onDismiss: () -> Unit, onFinish: (Int?, String) -> Unit) {
    var rpe by remember { mutableStateOf<Int?>(null) }
    var notes by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Terminare l'allenamento?") }, text = {
        Column {
            if (workSets == 0) Text("Non hai registrato serie: l'allenamento non avrà dati.", color = MaterialTheme.colorScheme.error)
            Text("Quanto è stato faticoso? (1 = molto facile, 10 = massimale)")
            FlowRowCompat { (1..10).forEach { v -> FilterChip(rpe == v, { rpe = v }, { Text("$v") }, Modifier.padding(end = 4.dp)) } }
            OutlinedTextField(notes, { notes = it.take(500) }, label = { Text("Note (facoltative)") }, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { TextButton({ onFinish(rpe, notes) }) { Text("Termina") } }, dismissButton = { TextButton(onDismiss) { Text("Continua") } })
}
