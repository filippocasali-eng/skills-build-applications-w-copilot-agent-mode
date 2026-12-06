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
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import com.fitpilot.ai.ui.theme.FitIcons
import com.fitpilot.ai.ui.theme.FitTheme
import com.fitpilot.ai.ui.theme.GymTouch
import com.fitpilot.ai.ui.theme.rememberHaptics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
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
import com.fitpilot.ai.ui.workouts.restText
import com.fitpilot.ai.ui.theme.recoveryContainer
import com.fitpilot.ai.ui.theme.onRecoveryContainer
import kotlinx.coroutines.async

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
    val session by remember(pid) { c.db.workouts().observeActive(pid) }.collectAsState(initial = null)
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

    val sets by remember(s.id) { c.db.workouts().observeSets(s.id) }.collectAsState(initial = emptyList())
    val plan = remember(s.planJson) { c.workouts.plan(s) }
    val ctxData by produceState<GymContext?>(null, s.id, s.planJson) { value = loadContext(c, pid, s, plan) }
    // Wall-clock ticker running on Dispatchers.Default: the delay lives outside the composition's frame clock, so the
    // UI stays idle between ticks (no perpetual recomposition work), which also keeps UI tests able to synchronise.
    val ticker = remember {
        kotlinx.coroutines.flow.flow { while (true) { emit(System.currentTimeMillis()); delay(500) } }
            .flowOn(kotlinx.coroutines.Dispatchers.Default)
    }
    // Read only by the small composables that show time (and by derived states), so the screen itself does not
    // recompose twice a second.
    val nowState = ticker.collectAsState(initial = System.currentTimeMillis())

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
    val haptics = rememberHaptics()

    val index = s.currentIndex.coerceIn(0, (plan.size - 1).coerceAtLeast(0))
    val current = plan.getOrNull(index)
    val ex = current?.let { lib[it.exerciseId] }
    val currentSets = current?.let { pe -> sets.filter { it.exerciseId == pe.exerciseId } }.orEmpty()
    val prev = current?.let { ctxData?.previous?.get(it.exerciseId) }
    val input = if (ex != null && current != null) rememberSetInput(ex, current, currentSets, ctxData?.recs?.get(current.exerciseId), prev, ctxData?.gym, ctxData != null) else null
    val totalSets = plan.sumOf { it.sets }
    val doneSets = sets.count { !it.isWarmup }

    // Rest over: one haptic pulse if the screen is visible (the notification also vibrates when enabled in settings).
    val restEnd = s.restEndsAt
    val paused = s.pausedAt != null
    val restRunning by remember(restEnd, paused) { derivedStateOf { restEnd != null && !paused && restEnd > nowState.value } }
    var restWasRunning by remember { mutableStateOf(false) }
    LaunchedEffect(restRunning) {
        if (restWasRunning && !restRunning && restEnd != null) haptics.success()
        restWasRunning = restRunning
    }

    val snackbar = remember { SnackbarHostState() }
    // Ignores a second tap while the previous set is being written (a fast double tap must not log or overwrite twice).
    var logging by remember { mutableStateOf(false) }

    fun log(pain: Boolean) {
        if (logging) return
        val pe = current ?: return
        val i = input ?: return
        val e = ex ?: return
        val usesWeight = e.logging == LoggingMode.WEIGHT_REPS || e.logging == LoggingMode.ASSISTED_REPS
        val w = if (usesWeight) i.weight else null
        val r = if (e.isTimed) null else i.reps
        val d = if (e.isTimed) i.duration else null
        val rir = i.rir; val drop = i.drop; val side = i.side
        haptics.confirm()
        i.drop = false
        logging = true
        scope.launch {
            val already = sets.filter { it.exerciseId == pe.exerciseId && !it.isWarmup && it.side == side }
            val idx = (already.maxOfOrNull { it.setIndex } ?: 0) + 1
            val groupNext = plan.indexOfFirst { it.supersetGroup != null && it.supersetGroup == pe.supersetGroup && it.order > pe.order }
            val inSuperset = pe.supersetGroup != null && groupNext >= 0
            val prevIndex = index
            val logged = try {
                c.workouts.logSet(s.id, pe.exerciseId, idx, w, r, d, rir = rir, warmup = false, dropSet = drop, pain = pain, side = side,
                    restSeconds = if (drop || inSuperset) null else pe.restSeconds)
            } finally { logging = false }
            if (logged != null) launch {
                val what = listOfNotNull(w?.let { fmtKg(it) }, r?.let { "× $it" }, d?.let { "$it s" }).joinToString(" ")
                snackbar.currentSnackbarData?.dismiss()
                val res = snackbar.showSnackbar("Serie $idx registrata: $what", actionLabel = "Annulla", duration = SnackbarDuration.Long)
                if (res == SnackbarResult.ActionPerformed) {
                    haptics.reject()
                    c.db.workouts().sets(s.id).firstOrNull { it.id == logged }?.let { c.workouts.deleteSet(it); c.workouts.skipRest(s.id) }
                    c.workouts.setCurrent(s.id, prevIndex)
                }
            }
            if (!drop) {
                val workDone = already.size + 1
                if (inSuperset) c.workouts.setCurrent(s.id, groupNext)
                else if (pe.supersetGroup != null) {
                    val first = plan.indexOfFirst { it.supersetGroup == pe.supersetGroup }
                    if (workDone < pe.sets) { c.workouts.startRest(s.id, pe.restSeconds); c.workouts.setCurrent(s.id, first) }
                    else { c.workouts.startRest(s.id, pe.restSeconds); if (index < plan.size - 1) c.workouts.setCurrent(s.id, index + 1) }
                } else if (workDone >= pe.sets && side != "L" && index < plan.size - 1) c.workouts.setCurrent(s.id, index + 1)
            }
            if (pain) showPain = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                AppTopBar(s.templateName, onBack = { nav.back() }) {
                    ElapsedText({ fmtDuration(c.workouts.elapsedMs(s, nowState.value)) })
                    IconButton(onClick = { haptics.tick(); scope.launch { if (s.pausedAt == null) c.workouts.pause(s.id) else c.workouts.resume(s.id) } }, modifier = Modifier.size(48.dp)) {
                        Icon(if (s.pausedAt == null) FitIcons.Pause else FitIcons.Play, if (s.pausedAt == null) "Metti in pausa" else "Riprendi")
                    }
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) { Icon(FitIcons.More, "Altre azioni") }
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
                        DropdownMenuItem({ Text("Scarta allenamento", color = MaterialTheme.colorScheme.error) }, { showMenu = false; showDiscard = true })
                    }
                }
                LinearProgressIndicator(
                    progress = { if (totalSets > 0) (doneSets.toFloat() / totalSets).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().height(3.dp).semantics { contentDescription = "$doneSets serie su $totalSets" },
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt, gapSize = 0.dp, drawStopIndicator = {},
                )
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    if (ex != null && input != null && current != null) {
                        LogPanel(ex, input, ctxData?.gym)
                        Button(
                            onClick = { log(false) },
                            // Enabled only once the recommendation and history are loaded, so a fast tap never logs the placeholder load.
                            enabled = ctxData != null && !logging,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = GymTouch + 8.dp),
                        ) {
                            Icon(FitIcons.Check, null); Spacer(Modifier.width(Spacing.s))
                            Text("SERIE COMPLETATA", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ex != null) TextButton({ log(true) }, Modifier.heightIn(min = 48.dp), enabled = ctxData != null) { Text("Serie con dolore", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = { showFinish = true }, modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Termina allenamento") }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.m, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (s.pausedAt != null) item { InfoBanner("Allenamento in pausa. Il tempo di pausa non viene conteggiato.") }
            undoMsg?.let { item { InfoBanner(it) } }
            s.restEndsAt?.let { end ->
                if (restRunning) item {
                    RestPanel(end, s.restTotalSec, nowState, plan.getOrNull(index)?.let { pe ->
                        val n = sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup } + 1
                        val p = ctxData?.previous?.get(pe.exerciseId)?.sets?.filter { !it.isWarmup }?.getOrNull(n - 1)
                        (lib[pe.exerciseId]?.nameIt ?: "") + " · serie $n" + (p?.let { " · prec. " + setText(it) } ?: "")
                    }, { haptics.tick(); scope.launch { c.workouts.adjustRest(s.id, it) } }, { haptics.tick(); scope.launch { c.workouts.skipRest(s.id) } })
                }
            }
            item {
                Text("Esercizio ${index + 1} di ${plan.size} · $doneSets di $totalSets serie", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Spacing.s))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    itemsIndexed(plan) { i, pe ->
                        val done = sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup }
                        val complete = done >= pe.sets
                        FilterChip(i == index, { haptics.tick(); scope.launch { c.workouts.setCurrent(s.id, i) } },
                            label = { Text("${i + 1}. ${lib[pe.exerciseId]?.nameIt?.take(18) ?: pe.exerciseId}", maxLines = 1) },
                            leadingIcon = if (complete) ({ Icon(FitIcons.Check, null, Modifier.size(16.dp)) }) else null,
                            trailingIcon = if (!complete) ({ Text("$done/${pe.sets}", style = MaterialTheme.typography.labelSmall) }) else null,
                            modifier = Modifier.heightIn(min = 40.dp))
                    }
                }
            }
            if (current == null || ex == null || input == null) {
                item { EmptyState("Nessun esercizio", "Aggiungi un esercizio per iniziare.", "Aggiungi esercizio", { pendingSwap = null; nav.go(Routes.library("add")) }, FitIcons.Dumbbell) }
            } else {
                item {
                    ExerciseCard(
                        pe = current, ex = ex, sets = currentSets, gym = ctxData?.gym, rec = ctxData?.recs?.get(current.exerciseId), prev = prev, input = input,
                        safety = ctxData?.safety,
                        paired = plan.filter { it.supersetGroup != null && it.supersetGroup == current.supersetGroup && it.exerciseId != current.exerciseId }.mapNotNull { lib[it.exerciseId]?.nameIt },
                        onWarmup = { w, r -> haptics.tick(); scope.launch { val n = currentSets.count { it.isWarmup } + 1; c.workouts.logSet(s.id, current.exerciseId, n, w, r, warmup = true) } },
                        onDelete = { set ->
                            haptics.reject()
                            scope.launch {
                                c.workouts.deleteSet(set)
                                snackbar.currentSnackbarData?.dismiss()
                                val res = snackbar.showSnackbar("Serie ${set.setIndex} eliminata", actionLabel = "Annulla", duration = SnackbarDuration.Long)
                                if (res == SnackbarResult.ActionPerformed) c.workouts.logSet(s.id, set.exerciseId, set.setIndex, set.weightKg, set.reps, set.durationSec, set.distanceM,
                                    set.rir, set.rpe, set.isWarmup, set.isDropSet, set.pain, set.side, set.note, restSeconds = null)
                            }
                        },
                        onEdit = { updated -> haptics.confirm(); scope.launch { c.workouts.updateSet(updated) } },
                        onSwap = { showSwap = true },
                        onAddSet = { haptics.tick(); scope.launch { c.workouts.addSet(s.id, current.exerciseId) } },
                        onDetails = { nav.go(Routes.exerciseDetail(current.exerciseId)) },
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
    if (showFinish) FinishDialog(sets.count { !it.isWarmup }, totalSets, onDismiss = { showFinish = false }) { rpe, notes ->
        showFinish = false
        val safety = ctxData?.safety ?: SafetyAssessment.CLEAR
        val appCtx = ctx.applicationContext
        val hc = settings.healthConnectEnabled
        scope.launch {
            // Persistence runs in the application scope: a rotation or back press during "finish" cannot cancel it half way.
            val summary = c.appScope.async {
                val r = c.workouts.finish(s.id, rpe, notes.ifBlank { s.notes }, safety)
                WorkoutService.stop(appCtx)
                StartWorkoutWidget.refresh(appCtx)
                if (r != null && hc) c.db.workouts().get(s.id)?.let { e -> runCatching { c.health.writeWorkout(e.id, e.templateName, e.startedAt, e.endedAt ?: e.startedAt) } }
                r
            }.await()
            if (summary != null) nav.go(Routes.workoutSummary(summary.sessionId)) { popUpTo(Routes.TODAY) }
        }
    }
}

/** Swap target chosen in the library (kept across navigation). */
private var pendingSwap: String? = null


/** Values being edited for the next set; hoisted so the card (options) and the thumb-zone panel (steppers) share them. */
@Stable
class SetInput(weight: Double?, reps: Int, duration: Int, side: String) {
    var weight by mutableStateOf(weight)
    var reps by mutableIntStateOf(reps)
    var duration by mutableIntStateOf(duration)
    var rir by mutableStateOf<Int?>(null)
    var side by mutableStateOf(side)
    var drop by mutableStateOf(false)
    var editWeight by mutableStateOf(false)
}

@Composable
private fun rememberSetInput(ex: Exercise, pe: PlannedExercise, sets: List<SetLogEntity>, rec: Recommendation?, prev: PrevPerf?, gym: Gym?, loaded: Boolean): SetInput {
    val inc = gym?.increments ?: LoadIncrements()
    val usesWeight = ex.logging == LoggingMode.WEIGHT_REPS || ex.logging == LoggingMode.ASSISTED_REPS
    val lastWork = sets.filter { !it.isWarmup }.maxByOrNull { it.completedAt }
    val prevFirst = prev?.sets?.firstOrNull { !it.isWarmup }
    // Re-prefilled when the context (recommendation + history) arrives and after every logged set, so the next set is
    // one tap when done as suggested. 1.0.0 remembered before the context loaded and showed the minimum load ("1 kg").
    return remember(ex.id, loaded, sets.count { !it.isWarmup }) {
        SetInput(
            weight = lastWork?.weightKg ?: rec?.weightKg ?: prevFirst?.weightKg ?: (if (usesWeight) LoadMath.minimumLoad(ex.loadType, inc) else null),
            reps = lastWork?.reps ?: rec?.targetReps ?: prevFirst?.reps ?: pe.repMax,
            duration = lastWork?.durationSec ?: prevFirst?.durationSec ?: 30,
            // Unilateral: after the right side, the next set defaults to the left one.
            side = if (!ex.unilateral) "" else if (lastWork?.side == "R") "L" else "R",
        )
    }
}

class GymContext(
    val gym: Gym?, val recs: Map<String, Recommendation>, val safety: SafetyAssessment, val excluded: Set<String>, val withHistory: Set<String>,
    val previous: Map<String, PrevPerf> = emptyMap(),
)

private suspend fun loadContext(c: com.fitpilot.ai.AppContainer, pid: Long, s: WorkoutSessionEntity, plan: List<PlannedExercise>): GymContext {
    val b = c.repo.loadBundle(pid)
    val gym = b?.gym
    val safety = b?.let { c.repo.safetyToday(pid, it.profile) } ?: SafetyAssessment.CLEAR
    val readiness = c.repo.recovery(pid).readiness
    val recs = if (gym == null) emptyMap() else plan.mapNotNull { pe ->
        c.repo.recommendationFor(pid, pe, gym, s.isDeload, readiness, safety)?.let { pe.exerciseId to it }
    }.toMap()
    val excluded = c.db.profiles().prefs(pid).filter { it.excluded }.map { it.exerciseId }.toSet()
    val all = c.db.workouts().allCompletedSets(pid)
    return GymContext(gym, recs, safety, excluded, all.map { it.exerciseId }.toSet(), previousPerformance(all, s.id, c.repo.zone()))
}

/** " per manubrio" for dumbbells: loads are per dumbbell (discrete dumbbell list), which beginners otherwise misread. */
private fun loadSuffix(ex: Exercise): String = if (ex.loadType == com.fitpilot.engine.model.LoadType.DUMBBELL) " per manubrio" else ""

private fun setText(set: SetLogEntity): String =
    listOfNotNull(set.weightKg?.let { fmtKg(it) }, set.reps?.let { "× $it" }, set.durationSec?.let { "$it s" }).joinToString(" ")

/** Steppers in the thumb zone: load + reps (or duration), side-by-side so a set is logged without scrolling. */
@Composable
private fun LogPanel(ex: Exercise, input: SetInput, gym: Gym?) {
    val inc = gym?.increments ?: LoadIncrements()
    val usesWeight = ex.logging == LoggingMode.WEIGHT_REPS || ex.logging == LoggingMode.ASSISTED_REPS
    val step = LoadMath.stepFor(ex.loadType, inc)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xl), verticalAlignment = Alignment.Top) {
        if (usesWeight) {
            Stepper(if (ex.loadType == com.fitpilot.engine.model.LoadType.DUMBBELL) "Carico per manubrio" else "Carico", input.weight?.let { fmtKg(it) } ?: "—",
                { input.weight = input.weight?.let { (LoadMath.nextDown(it, ex.loadType, inc)).coerceAtLeast(0.0) } },
                { input.weight = (input.weight ?: 0.0).let { LoadMath.nextUp(it, ex.loadType, inc) ?: (it + step) } },
                Modifier.weight(1f), onClickValue = { input.editWeight = !input.editWeight })
        }
        if (ex.isTimed) Stepper("Durata", "${input.duration} s", { input.duration = (input.duration - 5).coerceAtLeast(5) }, { input.duration = (input.duration + 5).coerceAtMost(3600) }, Modifier.weight(1f))
        else Stepper("Ripetizioni", "${input.reps}", { input.reps = (input.reps - 1).coerceAtLeast(0) }, { input.reps = (input.reps + 1).coerceAtMost(100) }, Modifier.weight(1f))
    }
    // Reps in reserve: in the thumb zone, so it can be set for every set without scrolling.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("Rip. in riserva", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        (0..4).forEach { v ->
            FilterChip(input.rir == v, { input.rir = if (input.rir == v) null else v }, { Text(if (v == 4) "4+" else "$v") },
                Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).semantics { contentDescription = "$v ripetizioni in riserva" })
        }
    }
    if (usesWeight && input.editWeight) {
        var t by remember { mutableStateOf(input.weight?.let { fmtNum(it, 2) }.orEmpty()) }
        NumberField("Carico esatto (kg)", t, { t = it; it.toDoubleIt()?.takeIf { v -> v in 0.0..1000.0 }?.let { v -> input.weight = v } }, Modifier.fillMaxWidth(), suffix = "kg")
    }
}

@Composable
private fun RestPanel(end: Long, total: Int, nowState: State<Long>, next: String?, adjust: (Int) -> Unit, skip: () -> Unit) {
    val remaining = ((end - nowState.value) / 1000).coerceAtLeast(0)
    val fraction = if (total > 0) remaining.toFloat() / total else 0f
    val on = MaterialTheme.colorScheme.onRecoveryContainer
    Surface(color = MaterialTheme.colorScheme.recoveryContainer, contentColor = on, shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.fillMaxWidth().padding(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Ring(fraction, Modifier.size(96.dp), stroke = 8.dp, color = MaterialTheme.colorScheme.secondary, track = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Text("%d:%02d".format(remaining / 60, remaining % 60), style = FitTheme.metrics.large,
                    modifier = Modifier.semantics { contentDescription = "Recupero: $remaining secondi rimanenti" })
            }
            Spacer(Modifier.width(Spacing.l))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                // TalkBack hears milestones (every 30 s, last 10 s, end) instead of a once-per-second countdown.
                val milestone = when { remaining == 0L -> "recupero finito"; remaining <= 10 -> "meno di 10 secondi"
                    else -> "circa ${((remaining + 29) / 30) * 30} secondi" }
                Text("Recupero", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite; stateDescription = milestone })
                if (next != null) Text("Poi: $next", style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                val outline = ButtonDefaults.outlinedButtonColors(contentColor = on)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    OutlinedButton({ adjust(-15) }, colors = outline, border = androidx.compose.foundation.BorderStroke(1.dp, on.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text("−15 s") }
                    OutlinedButton({ adjust(30) }, colors = outline, border = androidx.compose.foundation.BorderStroke(1.dp, on.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text("+30 s") }
                }
                Button(skip, Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary)) { Text("Salta") }
            }
        }
    }
}

@Composable
private fun ExerciseCard(
    pe: PlannedExercise, ex: Exercise, sets: List<SetLogEntity>, gym: Gym?, rec: Recommendation?, prev: PrevPerf?, input: SetInput, safety: SafetyAssessment?, paired: List<String>,
    onWarmup: (Double, Int) -> Unit, onDelete: (SetLogEntity) -> Unit, onSwap: () -> Unit, onAddSet: () -> Unit, onDetails: () -> Unit,
    onEdit: (SetLogEntity) -> Unit = {},
) {
    var editing by remember { mutableStateOf<SetLogEntity?>(null) }
    editing?.let { e -> EditSetDialog(e, ex.isTimed, onDismiss = { editing = null }) { editing = null; onEdit(it) } }
    val inc = gym?.increments ?: LoadIncrements()
    val work = sets.filter { !it.isWarmup }.sortedBy { it.completedAt }
    val warm = sets.filter { it.isWarmup }
    val usesWeight = ex.logging == LoggingMode.WEIGHT_REPS || ex.logging == LoggingMode.ASSISTED_REPS
    val timed = ex.isTimed
    val prevWork = prev?.sets?.filter { !it.isWarmup }.orEmpty()

    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(ex.nameIt, style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.heightIn(min = 48.dp).clickable(onClickLabel = "Dettagli esercizio", onClick = onDetails).semantics { heading() })
            FlowRowCompat {
                Pill("${pe.sets} serie × ${pe.repMin}–${pe.repMax}" + if (timed) " s" else " rip.", icon = FitIcons.Dumbbell)
                Pill("~${pe.targetRir} rip. in riserva")
                Pill(restText(pe.restSeconds) + " di recupero", icon = FitIcons.Timer)
                if (paired.isNotEmpty()) Pill("Superserie", container = MaterialTheme.colorScheme.tertiaryContainer, content = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            if (paired.isNotEmpty()) Text("In superserie con: ${paired.joinToString()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            if (safety != null && !safety.allows(ex)) InfoBanner("Esercizio sconsigliato oggi per le zone segnalate: valuta di sostituirlo.", BannerTone.WARNING)
            else if (safety != null && safety.freezesProgression(ex)) InfoBanner("Carico bloccato per prudenza (zona segnalata).")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                FilledTonalButton(onSwap, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 14.dp)) { Icon(FitIcons.Swap, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Cambia esercizio") }
                FilledTonalButton(onAddSet, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 14.dp)) { Icon(FitIcons.Plus, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Aggiungi serie") }
            }
            rec?.let { r ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(FitIcons.Bolt, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(Spacing.s))
                        Text("Suggerito: " + (r.weightKg?.let { fmtKg(it) + loadSuffix(ex) + " × " } ?: "") + "${r.targetReps} rip. · ${r.action.labelIt.lowercase()}", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            if (pe.warmupSets > 0 && usesWeight && (rec?.weightKg ?: 0.0) > 0) {
                val plan = LoadMath.warmup(rec!!.weightKg!!, ex.loadType, inc, rec.targetReps)
                if (plan.isNotEmpty()) Expandable("Riscaldamento (${warm.size}/${plan.size})") {
                    plan.forEach { w ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${w.label}: ${fmtKg(w.weight)} × ${w.reps}", Modifier.weight(1f))
                            TextButton({ onWarmup(w.weight, w.reps) }, Modifier.heightIn(min = 48.dp)) { Text("Fatto") }
                        }
                    }
                }
            }
            // Set table: one row per planned set; done rows show what was logged, the next row is highlighted.
            val prevLabel = prev?.takeIf { prevWork.isNotEmpty() }?.let { "Precedente · ${fmtDay(it.epochDay, "d MMM")}" } ?: "Precedente"
            Row(Modifier.fillMaxWidth().padding(top = Spacing.xs, start = Spacing.m, end = Spacing.m).semantics(mergeDescendants = true) {
                contentDescription = if (prev != null && prevWork.isNotEmpty()) "Prestazione precedente del ${fmtDay(prev.epochDay, "d MMMM")} nella colonna Precedente" else "Nessuna prestazione precedente"
            }) {
                Overline("Serie", Modifier.width(48.dp)); Overline(prevLabel, Modifier.weight(1f)); Overline("Oggi", Modifier.weight(1f))
                Spacer(Modifier.width(48.dp))
            }
            val rows = maxOf(pe.sets, work.size + 1)
            (0 until rows).forEach { i ->
                val set = work.getOrNull(i)
                val isNext = i == work.size
                val p = prevWork.getOrNull(i)
                val bg = when { set != null -> MaterialTheme.colorScheme.recoveryContainer; isNext -> MaterialTheme.colorScheme.surfaceContainerLowest; else -> MaterialTheme.colorScheme.surfaceContainerLow }
                val fg = if (set != null) MaterialTheme.colorScheme.onRecoveryContainer else MaterialTheme.colorScheme.onSurface
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(bg)
                    .then(if (isNext) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                    // A logged set is corrected by tapping its row (load, reps or seconds).
                    .then(if (set != null) Modifier.clickable(onClickLabel = "Modifica serie ${i + 1}") { editing = set } else Modifier)
                    .padding(start = Spacing.m).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}" + (set?.side?.takeIf { it.isNotEmpty() }?.let { if (it == "L") " sx" else " dx" } ?: ""), style = FitTheme.metrics.small, color = fg, modifier = Modifier.width(48.dp))
                    Text(p?.let { setText(it) } ?: "—", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(when {
                        set != null -> setText(set) + listOfNotNull(set.rir?.let { " · RIR $it" }, if (set.isDropSet) " · drop" else null, if (set.pain) " · dolore" else null).joinToString("")
                        isNext -> "In corso"
                        else -> "${pe.repMin}-${pe.repMax}" + if (timed) " s" else " rip."
                    }, style = if (set != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        color = if (isNext) MaterialTheme.colorScheme.primary else fg, modifier = Modifier.weight(1f))
                    if (set != null) IconButton({ onDelete(set) }, Modifier.size(48.dp)) { Icon(FitIcons.Close, "Elimina serie ${i + 1}", tint = fg) }
                    else Spacer(Modifier.width(48.dp))
                }
            }
            if (work.size >= pe.sets) Text("Serie previste completate: puoi aggiungerne o passare al prossimo esercizio.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ex.unilateral) SegmentedChoice(listOf("Destro", "Sinistro"), if (input.side == "R") 0 else 1, { input.side = if (it == 0) "R" else "L" }, Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
                FilterChip(input.drop, { input.drop = !input.drop }, { Text("Drop set") }, Modifier.heightIn(min = 48.dp))
            }
        }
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
private fun EditSetDialog(set: SetLogEntity, timed: Boolean, onDismiss: () -> Unit, onSave: (SetLogEntity) -> Unit) {
    var w by remember { mutableStateOf(set.weightKg?.let { fmtNum(it, 2).trimEnd('0').trimEnd(',') }.orEmpty()) }
    var r by remember { mutableStateOf((if (timed) set.durationSec else set.reps)?.toString().orEmpty()) }
    val weight = w.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..1000.0 }
    val count = r.toIntOrNull()?.takeIf { it in 0..if (timed) 36_000 else 500 }
    val valid = (w.isBlank() || weight != null) && count != null
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Modifica serie ${set.setIndex}") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (set.weightKg != null) OutlinedTextField(w, { w = it.take(7) }, label = { Text("Carico (kg)") }, singleLine = true,
                isError = w.isNotBlank() && weight == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(r, { r = it.filter(Char::isDigit).take(5) }, label = { Text(if (timed) "Secondi" else "Ripetizioni") }, singleLine = true,
                isError = r.isNotBlank() && count == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = {
        TextButton({ onSave(if (timed) set.copy(weightKg = weight ?: set.weightKg, durationSec = count) else set.copy(weightKg = weight ?: set.weightKg, reps = count)) },
            enabled = valid) { Text("Salva") }
    }, dismissButton = { TextButton(onDismiss) { Text("Annulla") } })
}

@Composable
private fun FinishDialog(workSets: Int, plannedSets: Int, onDismiss: () -> Unit, onFinish: (Int?, String) -> Unit) {
    var rpe by remember { mutableStateOf<Int?>(null) }
    var notes by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Terminare l'allenamento?") }, text = {
        Column {
            if (workSets == 0) Text("Non hai registrato serie: l'allenamento non avrà dati.", color = MaterialTheme.colorScheme.error)
            else if (plannedSets > workSets) Text("Hai completato $workSets di $plannedSets serie. Le serie registrate restano salvate.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.s))
            Text("Quanto è stato faticoso? (1 = molto facile, 10 = massimale)")
            FlowRowCompat { (1..10).forEach { v -> FilterChip(rpe == v, { rpe = v }, { Text("$v") }, Modifier.padding(end = 4.dp)) } }
            OutlinedTextField(notes, { notes = it.take(500) }, label = { Text("Note (facoltative)") }, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { TextButton({ onFinish(rpe, notes) }) { Text("Termina") } }, dismissButton = { TextButton(onDismiss) { Text("Continua") } })
}

/** Elapsed time in the top bar: the only place (with the rest panel) that reads the ticker. */
@Composable
private fun ElapsedText(text: () -> String) {
    val t = text()
    Text(t, style = FitTheme.metrics.small, modifier = Modifier.padding(end = Spacing.xs).semantics { contentDescription = "Durata $t" })
}
