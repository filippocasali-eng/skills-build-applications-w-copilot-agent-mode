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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    var record by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(record) { if (record != null) { delay(10_000); record = null } }
    // Ignores a second tap while the previous set is being written (a fast double tap must not log or overwrite twice).
    var logging by remember { mutableStateOf(false) }
    // The write is fast enough to finish between the two taps of a double tap: a tap within 500 ms of the
    // previous accepted one is treated as the same tap. A next set is never logged that fast in practice.
    var lastTapAt by remember { mutableStateOf(0L) }

    fun log() {
        if (logging) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastTapAt < 500) return
        val pe = current ?: return
        val i = input ?: return
        val e = ex ?: return
        val v = SetModes.values(e, i.weight, i.reps, i.duration, i.distance, i.jumps, i.band)
        val rir = i.rir; val drop = i.drop; val side = i.side
        haptics.confirm()
        i.drop = false
        lastTapAt = now
        logging = true
        scope.launch {
            val already = sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup && it.side == side }
            val groupNext = plan.indexOfFirst { it.supersetGroup != null && it.supersetGroup == pe.supersetGroup && it.order > pe.order }
            val inSuperset = pe.supersetGroup != null && groupNext >= 0
            val prevIndex = index
            // One tap = one set written (set number computed inside the transaction) + rest started. The rest never logs anything by itself.
            // A storage error must not crash the session: the set is reported as not saved and can be logged again.
            val result = try {
                runCatching {
                    c.workouts.logNextSet(s.id, pe.exerciseId, v.weightKg, v.reps, v.durationSec, rir, drop, pain = false, side = side,
                        restSeconds = if (drop || inSuperset) null else pe.restSeconds, distanceM = v.distanceM, note = v.note)
                }
            } finally { logging = false }
            if (result.isFailure) {
                android.util.Log.w("FitPilot", "logNextSet failed", result.exceptionOrNull())
                snackbar.showSnackbar("Serie non salvata: riprova."); return@launch
            }
            val logged = result.getOrNull()
            if (logged == null) { snackbar.showSnackbar("Valori non validi: controlla i campi."); return@launch }
            val (loggedId, idx) = logged
            // Live record: only for free weights (comparable over time) and only when there is history to beat.
            if (!drop && SetModes.mode(e) == SetMode.LOAD_REPS && com.fitpilot.ai.data.Insights.recordEligible(e.loadType)) {
                val newE = v.weightKg?.takeIf { it > 0 }?.let { w -> v.reps?.let { r -> LoadMath.estimate1RM(w, r) } }
                val before = ctxData?.best?.get(pe.exerciseId)
                val bar = listOfNotNull(before, sets.filter { it.exerciseId == pe.exerciseId }.mapNotNull { com.fitpilot.ai.data.Insights.e1rm(it) }.maxOrNull()).maxOrNull()
                if (before != null && com.fitpilot.ai.data.Insights.isRecord(newE, bar)) {
                    haptics.success()
                    record = "Nuovo record su ${e.nameIt}: massimale stimato ${fmtKg(newE!!)} (prima ${fmtKg(bar!!)})"
                    android.util.Log.i("FitPilot", "live record shown")
                }
            }
            launch {
                val what = setText(v.weightKg, v.reps, v.durationSec, v.distanceM, v.note, SetModes.mode(e))
                snackbar.currentSnackbarData?.dismiss()
                val res = snackbar.showSnackbar("Serie $idx registrata: $what", actionLabel = "Annulla", duration = SnackbarDuration.Long)
                if (res == SnackbarResult.ActionPerformed) {
                    haptics.reject()
                    c.workouts.undoSet(s.id, loggedId, prevIndex)
                }
            }
            if (!drop) {
                val workDone = already + 1
                if (inSuperset) c.workouts.setCurrent(s.id, groupNext)
                else if (pe.supersetGroup != null) {
                    val first = plan.indexOfFirst { it.supersetGroup == pe.supersetGroup }
                    if (workDone < pe.sets) { c.workouts.startRest(s.id, pe.restSeconds); c.workouts.setCurrent(s.id, first) }
                    else { c.workouts.startRest(s.id, pe.restSeconds); if (index < plan.size - 1) c.workouts.setCurrent(s.id, index + 1) }
                } else if (workDone >= pe.sets && side != "R" && index < plan.size - 1) c.workouts.setCurrent(s.id, index + 1)
            }
        }
    }

    var showHowTo by remember { mutableStateOf(false) }
    var showLessTime by remember { mutableStateOf(false) }
    val mode = ex?.let { SetModes.mode(it) }
    val workSetsHere = currentSets.count { !it.isWarmup && (input == null || it.side == input.side) }
    val setNumber = (workSetsHere + 1)
    var editing by remember { mutableStateOf<SetLogEntity?>(null) }
    var showList by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    // Estimated minutes left: the sets still to do, with their rests (same estimator as the plan).
    val remainingMin = remember(plan, sets) {
        val left = plan.mapNotNull { pe ->
            val done = sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup }
            (pe.sets - done).takeIf { it > 0 }?.let { pe.copy(sets = it, warmupSets = 0) }
        }
        if (left.isEmpty()) 0 else DurationEstimator.minutes(left)
    }
    val allDone = totalSets > 0 && plan.all { pe -> sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup } >= pe.sets }

    // One page per exercise: swiping (or the arrows) moves between exercises; the settled page is the current exercise.
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = index) { plan.size }
    val currentIndex by rememberUpdatedState(index)
    LaunchedEffect(index, plan.size) { if (index < plan.size && pager.currentPage != index) pager.animateScrollToPage(index) }
    LaunchedEffect(pager, s.id) {
        snapshotFlow { pager.settledPage }.collect { p -> if (p != currentIndex && p < plan.size) c.workouts.setCurrent(s.id, p) }
    }

    Scaffold(
        // The "Serie registrata · Annulla" message is shown at the top (below the bar), not above the bottom panel:
        // there it covered «Come si esegue / Sostituisci / Dettagli» for 10 s after every set, right when a busy
        // machine is noticed.
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                AppTopBar(if (plan.isNotEmpty()) "${index + 1} di ${plan.size}" else s.templateName, onBack = { nav.back() }) {
                    Column(horizontalAlignment = Alignment.End) {
                        ElapsedText({ fmtDuration(c.workouts.elapsedMs(s, nowState.value)) })
                        if (remainingMin > 0) Text("~$remainingMin′ alla fine", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    IconButton(onClick = { showList = true }, modifier = Modifier.size(48.dp)) { Icon(com.fitpilot.ai.ui.theme.Lucide.ListChecks, "Elenco esercizi") }
                    TextButton(onClick = { showFinish = true }, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Termina", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) { Icon(FitIcons.More, "Altre azioni") }
                    DropdownMenu(showMenu, { showMenu = false }) {
                        DropdownMenuItem({ Text("Avverto dolore", color = MaterialTheme.colorScheme.error) }, { showMenu = false; showPain = true },
                            leadingIcon = { Icon(FitIcons.Warning, null, tint = MaterialTheme.colorScheme.error) })
                        DropdownMenuItem({ Text("Ho meno tempo") }, { showMenu = false; showLessTime = true }, leadingIcon = { Icon(FitIcons.Timer, null) })
                        DropdownMenuItem({ Text(if (s.pausedAt == null) "Metti in pausa" else "Riprendi") }, {
                            showMenu = false; haptics.tick(); scope.launch { if (s.pausedAt == null) c.workouts.pause(s.id) else c.workouts.resume(s.id) }
                        }, leadingIcon = { Icon(if (s.pausedAt == null) FitIcons.Pause else FitIcons.Play, null) })
                        HorizontalDivider()
                        if (current != null) {
                            DropdownMenuItem({ Text("Aggiungi una serie") }, { showMenu = false; scope.launch { c.workouts.addSet(s.id, current.exerciseId) } })
                            DropdownMenuItem({ Text("Sposta prima") }, { showMenu = false; scope.launch { c.workouts.move(s.id, index, index - 1); c.workouts.setCurrent(s.id, index - 1) } }, enabled = index > 0)
                            DropdownMenuItem({ Text("Sposta dopo") }, { showMenu = false; scope.launch { c.workouts.move(s.id, index, index + 1); c.workouts.setCurrent(s.id, index + 1) } }, enabled = index < plan.size - 1)
                            DropdownMenuItem({ Text("Rimuovi esercizio") }, { showMenu = false; scope.launch { c.workouts.removeExercise(s.id, current.exerciseId) } })
                        }
                        DropdownMenuItem({ Text("Aggiungi esercizio") }, { showMenu = false; pendingSwap = null; nav.go(Routes.library("add")) })
                        DropdownMenuItem({ Text("Note allenamento") }, { showMenu = false; showNotes = true })
                        DropdownMenuItem({ Text("Annulla ultima serie") }, {
                            showMenu = false
                            scope.launch { undoMsg = c.workouts.undoLastSet(s.id)?.let { "Ultima serie annullata." } ?: "Nessuna serie da annullare." }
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
                // imePadding: with the number keyboard open, the field being edited, its unit and "Salva serie" stay above it.
                Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    if (ex != null && input != null && current != null) {
                        LogPanel(ex, input, ctxData?.gym)
                        if (allDone) Text("Tutte le serie previste sono fatte: puoi terminare o fare una serie extra.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        if (allDone) Button(onClick = { showFinish = true }, shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Icon(FitIcons.CheckCircle, null); Spacer(Modifier.width(Spacing.s)); Text("Termina allenamento", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { log() },
                            // Enabled only once the recommendation and history are loaded, so a fast tap never logs the placeholder load.
                            enabled = ctxData != null && !logging,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = GymTouch + 8.dp)
                                .semantics { contentDescription = "Salva serie: registra la serie $setNumber e avvia il recupero" },
                        ) {
                            Icon(FitIcons.Check, null); Spacer(Modifier.width(Spacing.s))
                            Text("Salva serie", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())) {
            if (s.pausedAt != null) CompactNote("Allenamento in pausa: il tempo di pausa non viene conteggiato. Riprendi dal menu ⋮.")
            undoMsg?.let { m -> CompactNote(m) { undoMsg = null } }
            record?.let { m -> RecordBanner(m) { record = null } }
            if (current == null || ex == null || input == null) {
                EmptyState("Nessun esercizio", "Aggiungi un esercizio per iniziare.", "Aggiungi esercizio", { pendingSwap = null; nav.go(Routes.library("add")) }, FitIcons.Dumbbell)
            } else {
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                    val pe = plan.getOrNull(page) ?: return@HorizontalPager
                    val e = lib[pe.exerciseId] ?: return@HorizontalPager
                    val here = page == index
                    val peSets = sets.filter { it.exerciseId == pe.exerciseId }
                    ExercisePage(
                        pe = pe, ex = e, sets = peSets, position = page, count = plan.size,
                        prev = ctxData?.previous?.get(pe.exerciseId), rec = ctxData?.recs?.get(pe.exerciseId), safety = ctxData?.safety,
                        paired = plan.filter { it.supersetGroup != null && it.supersetGroup == pe.supersetGroup && it.exerciseId != pe.exerciseId }.mapNotNull { lib[it.exerciseId]?.nameIt },
                        side = if (here) input.side else "R",
                        plates = if (e.loadType == com.fitpilot.engine.model.LoadType.BARBELL && SetModes.mode(e) == SetMode.LOAD_REPS)
                            (if (here) input.weight else ctxData?.recs?.get(pe.exerciseId)?.weightKg)
                                ?.let { w -> com.fitpilot.ai.data.Insights.platesText(w, ctxData?.gym?.increments ?: LoadIncrements()) } else null,
                        setNumber = if (here) setNumber else peSets.count { !it.isWarmup } + 1,
                        onSide = { if (here) input.side = it },
                        rest = if (here && restRunning && restEnd != null) ({
                            RestPanel(restEnd, s.restTotalSec, nowState, plan.getOrNull(index)?.let { n ->
                                val k = sets.count { it.exerciseId == n.exerciseId && !it.isWarmup } + 1
                                (lib[n.exerciseId]?.nameIt ?: "") + " · serie $k"
                            }, { haptics.tick(); scope.launch { c.workouts.adjustRest(s.id, it) } }, { haptics.tick(); scope.launch { c.workouts.skipRest(s.id) } })
                        }) else null,
                        onPrev = { scope.launch { pager.animateScrollToPage((page - 1).coerceAtLeast(0)) } },
                        onNext = { scope.launch { pager.animateScrollToPage((page + 1).coerceAtMost(plan.size - 1)) } },
                        onHowTo = { showHowTo = true }, onSwap = { showSwap = true }, onDetails = { showDetails = true },
                        onEditSet = { editing = it },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).padding(top = padding.calculateTopPadding()))
        }
    }

    editing?.let { set ->
        val e = lib[set.exerciseId]
        EditSetDialog(set, e?.isTimed == true, e?.let { SetModes.loadOptional(SetModes.mode(it)) } == true,
            onDismiss = { editing = null },
            onDelete = {
                editing = null
                haptics.reject()
                scope.launch {
                    c.workouts.undoSet(s.id, set.id, null)
                    snackbar.currentSnackbarData?.dismiss()
                    val res = snackbar.showSnackbar("Serie ${set.setIndex} eliminata", actionLabel = "Annulla", duration = SnackbarDuration.Long)
                    // Restored with its original values and time, so it goes back to the same position.
                    if (res == SnackbarResult.ActionPerformed) c.workouts.restoreSet(set)
                }
            },
        ) { updated -> editing = null; haptics.confirm(); scope.launch { c.workouts.updateSet(updated) } }
    }
    if (showList) ExerciseListSheet(plan, lib, sets, index, onDismiss = { showList = false },
        onAdd = { showList = false; pendingSwap = null; nav.go(Routes.library("add")) }) { i ->
        showList = false; haptics.tick(); scope.launch { c.workouts.setCurrent(s.id, i) }
    }
    if (showDetails && current != null && ex != null) DetailsSheet(
        pe = current, ex = ex, sets = currentSets, prev = prev, rec = ctxData?.recs?.get(current.exerciseId), gym = ctxData?.gym,
        trend = ctxData?.let { cd -> remember(cd, current.exerciseId) { com.fitpilot.ai.data.Insights.trend(cd.history, current.exerciseId, cd.zone) } }.orEmpty(),
        onDismiss = { showDetails = false },
        onWarmup = { w, r -> haptics.tick(); scope.launch { val n = currentSets.count { it.isWarmup } + 1; c.workouts.logSet(s.id, current.exerciseId, n, w, r, warmup = true) } },
        onOpenExercise = { showDetails = false; nav.go(Routes.exerciseDetail(current.exerciseId)) },
        onPain = { showDetails = false; showPain = true },
    )

    if (showHowTo && ex != null) HowToSheet(ex) { showHowTo = false }
    if (showLessTime) LessTimeDialog(onDismiss = { showLessTime = false }) { minutes ->
        showLessTime = false
        scope.launch {
            val removed = c.workouts.adaptRemaining(s.id, minutes)
            undoMsg = if (removed > 0) "Seduta accorciata a circa $minutes minuti: $removed serie in meno, esercizi principali mantenuti."
                else "La seduta rimanente sta già in circa $minutes minuti: nessuna modifica."
        }
    }

    if (showSwap && current != null && ex != null) {
        SwapSheet(ex, ctxData, plan.map { it.exerciseId }.toSet(), onDismiss = { showSwap = false }, onLibrary = {
            showSwap = false; pendingSwap = current.exerciseId; nav.go(Routes.library("swap:${current.exerciseId}"))
        }, onSkip = {
            // No compatible alternative: skip this exercise; sets already logged stay in the session.
            showSwap = false; scope.launch { c.workouts.removeExercise(s.id, current.exerciseId) }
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
    if (showFinish) FinishDialog(sets.count { !it.isWarmup }, totalSets, onDismiss = { showFinish = false },
        onInterrupt = { showFinish = false; nav.backTo(Routes.TODAY, false) }) { rpe, notes ->
        showFinish = false
        val safety = ctxData?.safety ?: SafetyAssessment.CLEAR
        val appCtx = ctx.applicationContext
        val hc = settings.healthConnectEnabled
        scope.launch {
            // Persistence runs in the application scope: a rotation or back press during "finish" cannot cancel it half way.
            val summary = c.appScope.async {
                val r = runCatching { c.workouts.finish(s.id, rpe, notes.ifBlank { s.notes }, safety) }
                    .onFailure { android.util.Log.w("FitPilot", "finish failed", it) }.getOrNull()
                if (r != null) { WorkoutService.stop(appCtx); StartWorkoutWidget.refresh(appCtx) }
                if (r != null && hc) c.db.workouts().get(s.id)?.let { e -> runCatching { c.health.writeWorkout(e.id, e.templateName, e.startedAt, e.endedAt ?: e.startedAt) } }
                r
            }.await()
            if (summary != null) nav.go(Routes.workoutSummary(summary.sessionId)) { popUpTo(Routes.TODAY) }
            else if (c.workouts.active(pid)?.id == s.id) snackbar.showSnackbar("Non è stato possibile chiudere l'allenamento: le serie sono salvate, riprova.")
        }
    }
}

/** Swap target chosen in the library (kept across navigation). */
private var pendingSwap: String? = null


/** Values being edited for the next set; hoisted so the card (options) and the thumb-zone panel (steppers) share them. */
@Stable
class SetInput(weight: Double?, reps: Int, duration: Int, side: String, distance: String = "", jumps: Int? = null, band: String? = null) {
    var weight by mutableStateOf(weight)
    var reps by mutableIntStateOf(reps)
    var duration by mutableIntStateOf(duration)
    var rir by mutableStateOf<Int?>(null)
    var side by mutableStateOf(side)
    var drop by mutableStateOf(false)
    var editWeight by mutableStateOf(false)
    /** Optional distance in metres as typed (Italian format); blank = not recorded. */
    var distance by mutableStateOf(distance)
    /** Jump rope only: optional number of jumps. */
    var jumps by mutableStateOf(jumps)
    /** Band-assisted only: band identified by name, never converted to kg. */
    var band by mutableStateOf(band)
    var effortOpen by mutableStateOf(false)
}

@Composable
private fun rememberSetInput(ex: Exercise, pe: PlannedExercise, sets: List<SetLogEntity>, rec: Recommendation?, prev: PrevPerf?, gym: Gym?, loaded: Boolean): SetInput {
    val inc = gym?.increments ?: LoadIncrements()
    val mode = SetModes.mode(ex)
    val usesWeight = SetModes.usesLoad(mode) && !SetModes.loadOptional(mode)
    val lastWork = sets.filter { !it.isWarmup }.maxByOrNull { it.completedAt }
    val prevFirst = prev?.sets?.firstOrNull { !it.isWarmup }
    // Re-prefilled when the context (recommendation + history) arrives and after every logged set, so the next set is
    // one tap when done as suggested. 1.0.0 remembered before the context loaded and showed the minimum load ("1 kg").
    return remember(ex.id, loaded, sets.count { !it.isWarmup }) {
        SetInput(
            weight = if (!SetModes.usesLoad(mode)) null
                else lastWork?.weightKg ?: rec?.weightKg ?: prevFirst?.weightKg ?: (if (usesWeight) LoadMath.minimumLoad(ex.loadType, inc) else null),
            reps = lastWork?.reps ?: rec?.targetReps ?: prevFirst?.reps ?: pe.repMax,
            duration = lastWork?.durationSec ?: prevFirst?.durationSec ?: (if (mode == SetMode.CARDIO || mode == SetMode.JUMP_ROPE) pe.repMax.coerceAtLeast(60) else pe.repMax.coerceAtLeast(20)),
            distance = (lastWork?.distanceM ?: prevFirst?.distanceM)?.let { fmtDistanceInput(it) }.orEmpty(),
            jumps = if (mode == SetMode.JUMP_ROPE) (lastWork?.reps ?: prevFirst?.reps) else null,
            band = if (mode == SetMode.ASSISTED_BAND) ((lastWork ?: prevFirst)?.note?.let { SetModes.bandOf(it) } ?: SetModes.BANDS[1]) else null,
            // Unilateral: after the right side, the next set defaults to the left one.
            side = if (!ex.unilateral) "" else if (lastWork?.side == "R") "L" else "R",
        )
    }
}

class GymContext(
    val gym: Gym?, val recs: Map<String, Recommendation>, val safety: SafetyAssessment, val excluded: Set<String>, val withHistory: Set<String>,
    val previous: Map<String, PrevPerf> = emptyMap(),
    /** Best estimated 1RM per exercise in earlier sessions (for the live record). */
    val best: Map<String, Double> = emptyMap(),
    /** Sets of earlier completed sessions (for the per-exercise trend in Dettagli). */
    val history: List<SetLogEntity> = emptyList(),
    val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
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
    val earlier = all.filter { it.sessionId != s.id }
    return GymContext(gym, recs, safety, excluded, all.map { it.exerciseId }.toSet(), previousPerformance(all, s.id, c.repo.zone()),
        best = com.fitpilot.ai.data.Insights.bestE1rm(earlier), history = earlier, zone = c.repo.zone())
}

/** How a load is meant: per dumbbell, or for a barbell the total including the bar (never silently doubled). */
private fun loadSuffix(ex: Exercise): String = com.fitpilot.ai.ui.today.loadSuffix(ex.loadType)

internal fun fmtDistanceInput(m: Double): String = if (m % 1.0 == 0.0) m.toLong().toString() else fmtNum(m, 1)

private fun fmtSecs(sec: Int): String = if (sec >= 60) "%d:%02d min".format(sec / 60, sec % 60) else "$sec s"

private fun setText(set: SetLogEntity, mode: SetMode): String = setText(set.weightKg, set.reps, set.durationSec, set.distanceM, set.note, mode)

/** Text of a logged set in the words of its mode ("assistenza 25 kg × 8", "elastico Medio × 6", "2:00 min · 120 salti"). */
internal fun setText(weightKg: Double?, reps: Int?, durationSec: Int?, distanceM: Double?, note: String, mode: SetMode): String = when (mode) {
    SetMode.ASSISTED_LOAD -> listOfNotNull(weightKg?.let { "assistenza " + fmtKg(it) }, reps?.let { "× $it" }).joinToString(" ")
    SetMode.ASSISTED_BAND -> listOfNotNull(SetModes.bandOf(note)?.let { "elastico $it" }, reps?.let { "× $it" }).joinToString(" ")
    SetMode.JUMP_ROPE -> listOfNotNull(durationSec?.let { fmtSecs(it) }, reps?.let { "$it salti" }).joinToString(" · ")
    SetMode.CARRY, SetMode.CARDIO, SetMode.DURATION -> listOfNotNull(durationSec?.let { fmtSecs(it) }, weightKg?.let { fmtKg(it) },
        distanceM?.let { if (it >= 1000) fmtNum(it / 1000, 2) + " km" else fmtDistanceInput(it) + " m" }).joinToString(" · ")
    else -> listOfNotNull(weightKg?.let { fmtKg(it) }, reps?.let { "× $it" }, durationSec?.let { "$it s" }).joinToString(" ")
}

/**
 * Controls in the thumb zone, specific to how the exercise is recorded (SetModes): load/assistance + reps, reps only,
 * band + reps, time (+ optional load and distance for carries, + optional distance for cardio, + optional jumps for the
 * jump rope). Effort (RIR) is optional and folded away.
 */
@Composable
private fun LogPanel(ex: Exercise, input: SetInput, gym: Gym?) {
    val inc = gym?.increments ?: LoadIncrements()
    val mode = SetModes.mode(ex)
    val step = LoadMath.stepFor(ex.loadType, inc)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.Top) {
        if (SetModes.usesLoad(mode)) {
            val optional = SetModes.loadOptional(mode)
            Stepper(SetModes.loadLabel(ex), input.weight?.takeIf { !optional || it > 0 }?.let { fmtKg(it) } ?: if (optional) "Nessuno" else "—",
                { input.weight = input.weight?.let { LoadMath.nextDown(it, ex.loadType, inc).coerceAtLeast(0.0) }?.takeIf { !optional || it > 0 } },
                { input.weight = (input.weight ?: 0.0).let { LoadMath.nextUp(it, ex.loadType, inc) ?: (it + step) } },
                Modifier.weight(1f), onClickValue = { input.editWeight = !input.editWeight })
        }
        when {
            SetModes.usesDuration(mode) -> Stepper("Durata", fmtTime(input.duration),
                { input.duration = (input.duration - if (input.duration > 120) 15 else 5).coerceAtLeast(5) },
                { input.duration = (input.duration + if (input.duration >= 120) 15 else 5).coerceAtMost(36_000) }, Modifier.weight(1f))
            mode == SetMode.ASSISTED_BAND -> Unit
            else -> Stepper(SetModes.repsLabel(ex) + if (ex.unilateral) " (${if (input.side == "R") "dx" else "sx"})" else "", "${input.reps}",
                { input.reps = (input.reps - 1).coerceAtLeast(0) }, { input.reps = (input.reps + 1).coerceAtMost(100) }, Modifier.weight(1f))
        }
    }
    if (mode == SetMode.ASSISTED_LOAD) Text("Più assistenza = esercizio più facile. Progredisci riducendola.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (mode == SetMode.ASSISTED_BAND) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Elastico", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRowCompat { SetModes.BANDS.forEach { b -> FilterChip(input.band == b, { input.band = b }, { Text(b) }, Modifier.padding(end = 4.dp).heightIn(min = 48.dp)) } }
            }
            Stepper(SetModes.repsLabel(ex), "${input.reps}", { input.reps = (input.reps - 1).coerceAtLeast(0) }, { input.reps = (input.reps + 1).coerceAtMost(100) }, Modifier.weight(1f))
        }
    }
    if (SetModes.usesDistance(mode) || mode == SetMode.JUMP_ROPE) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (SetModes.usesDistance(mode)) NumberField("Distanza (m, facoltativa)", input.distance, { input.distance = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }.take(7) },
            Modifier.weight(1f), suffix = "m")
        if (mode == SetMode.JUMP_ROPE) NumberField("Salti (facoltativo)", input.jumps?.toString().orEmpty(), { t -> input.jumps = t.filter(Char::isDigit).take(5).toIntOrNull() },
            Modifier.weight(1f))
    }
    if (SetModes.usesLoad(mode) && input.editWeight) {
        var t by remember { mutableStateOf(input.weight?.let { fmtNum(it, 2) }.orEmpty()) }
        NumberField(SetModes.loadLabel(ex) + " esatto (kg)", t, { t = it; it.toDoubleIt()?.takeIf { v -> v in 0.0..1000.0 }?.let { v -> input.weight = v } }, Modifier.fillMaxWidth(), suffix = "kg")
    }
    if (SetModes.usesReps(mode)) {
        // The button takes all the width the "Drop set" chip leaves, so the label never breaks inside a word.
        if (!input.effortOpen) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            TextButton({ input.effortOpen = true }, Modifier.heightIn(min = 48.dp).weight(1f, fill = false)) {
                Text(input.rir?.let { "Sforzo: $it in riserva" } ?: "Aggiungi sforzo", maxLines = 2)
            }
            if (mode == SetMode.LOAD_REPS) FilterChip(input.drop, { input.drop = !input.drop }, { Text("Drop set") }, Modifier.heightIn(min = 48.dp))
        } else Column {
            Text("Quante ripetizioni avresti potuto fare ancora?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                (0..4).forEach { v ->
                    FilterChip(input.rir == v, { input.rir = if (input.rir == v) null else v }, { Text(if (v == 4) "4+" else "$v") },
                        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).semantics { contentDescription = "$v ripetizioni in riserva" })
                }
                TextButton({ input.effortOpen = false }, Modifier.heightIn(min = 48.dp)) { Text("Chiudi") }
            }
        }
    }
}

private fun fmtTime(sec: Int): String = if (sec >= 60) "%d:%02d".format(sec / 60, sec % 60) else "$sec s"


/** Icon above a short label: used for secondary actions so they read at a glance. */
@Composable
private fun ActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary, compact: Boolean = false,
) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp),
        modifier = modifier.heightIn(min = if (compact) 56.dp else 64.dp)) {
        Column(Modifier.padding(vertical = if (compact) 6.dp else 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size(if (compact) 20.dp else 24.dp), tint = tint)
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HowToSheet(ex: Exercise, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            item { Text("Come si esegue: ${ex.nameIt}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) }
            item { com.fitpilot.ai.ui.media.ExerciseHeroImage(ex.id, ex.nameIt, ex.pattern, onClick = {}) }
            if (ex.instructions.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    ex.instructions.forEachIndexed { i, t -> Text("${i + 1}. $t", style = MaterialTheme.typography.bodyLarge) }
                }
            }
            if (ex.commonMistakes.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text("Errori comuni", style = MaterialTheme.typography.titleMedium)
                    ex.commonMistakes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
            item { Spacer(Modifier.height(Spacing.xxl)) }
        }
    }
}

@Composable
private fun LessTimeDialog(onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Quanto tempo ti resta?") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text("Accorcio gli esercizi non ancora iniziati: prima tolgo serie degli accessori, poi gli esercizi facoltativi. " +
                "Le serie già registrate restano.", style = MaterialTheme.typography.bodyMedium)
            FlowRowCompat { listOf(10, 15, 20, 30).forEach { m -> FilledTonalButton({ onPick(m) }, Modifier.padding(end = Spacing.s).heightIn(min = 48.dp)) { Text("$m min") } } }
        }
    }, confirmButton = {}, dismissButton = { TextButton(onDismiss, Modifier.heightIn(min = 48.dp)) { Text("Annulla") } })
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
                    OutlinedButton({ adjust(15) }, colors = outline, border = androidx.compose.foundation.BorderStroke(1.dp, on.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text("+15 s") }
                }
                Button(skip, Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary)) { Text("Salta") }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapSheet(ex: Exercise, ctx: GymContext?, inSession: Set<String>, onDismiss: () -> Unit, onLibrary: () -> Unit, onSkip: () -> Unit, onPick: (Exercise, String) -> Unit) {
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
            if (result.candidates.isEmpty()) item {
                Text("Nessuna alternativa compatibile con attrezzatura, esclusioni e zone da proteggere. Puoi saltare questo esercizio: " +
                    "le serie già fatte restano registrate.")
                Button(onSkip, Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = Spacing.s)) { Text("Salta questo esercizio") }
            }
            result.candidates.forEach { cand ->
                item {
                    SectionCard(onClick = { onPick(cand.exercise, reason.labelIt.lowercase()) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.fitpilot.ai.ui.media.ExerciseThumb(cand.exercise.id, 64.dp, pattern = cand.exercise.pattern)
                            Spacer(Modifier.width(Spacing.m))
                            Column(Modifier.weight(1f)) {
                                Text(cand.exercise.nameIt, style = MaterialTheme.typography.titleMedium)
                                Text(cand.why, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item { OutlinedButton(onLibrary, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(FitIcons.Search, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Cerca nella libreria") } }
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
private fun EditSetDialog(set: SetLogEntity, timed: Boolean, loadOptional: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (SetLogEntity) -> Unit) {
    var w by remember { mutableStateOf(set.weightKg?.let { fmtNum(it, 2).trimEnd('0').trimEnd(',') }.orEmpty()) }
    var r by remember { mutableStateOf((if (timed) set.durationSec else set.reps)?.toString().orEmpty()) }
    val weight = w.toDoubleIt()?.takeIf { it in 0.0..1000.0 }
    val count = r.toIntOrNull()?.takeIf { it in 0..if (timed) 36_000 else 500 }
    // A cleared load is accepted only where the load is optional (carries); elsewhere it is an error, never silently ignored.
    val weightOk = if (set.weightKg == null && !loadOptional) true else if (w.isBlank()) loadOptional else weight != null
    val valid = weightOk && count != null
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Modifica serie ${set.setIndex}") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (set.weightKg != null || loadOptional) OutlinedTextField(w, { w = it.take(7) }, label = { Text(if (loadOptional) "Carico (kg, facoltativo)" else "Carico (kg)") }, singleLine = true,
                isError = !weightOk, supportingText = if (!weightOk) ({ Text(if (w.isBlank()) "Inserisci il carico" else "Valore non valido") }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(r, { r = it.filter(Char::isDigit).take(5) }, label = { Text(if (timed) "Secondi" else "Ripetizioni") }, singleLine = true,
                isError = r.isNotBlank() && count == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = {
        TextButton({
            val newW = if (set.weightKg == null && !loadOptional) null else if (w.isBlank()) null else weight
            onSave(if (timed) set.copy(weightKg = newW, durationSec = count) else set.copy(weightKg = newW, reps = count))
        }, enabled = valid) { Text("Salva") }
    }, dismissButton = {
        Row {
            TextButton(onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Elimina") }
            TextButton(onDismiss) { Text("Annulla") }
        }
    })
}

@Composable
private fun FinishDialog(workSets: Int, plannedSets: Int, onDismiss: () -> Unit, onInterrupt: () -> Unit, onFinish: (Int?, String) -> Unit) {
    var rpe by remember { mutableStateOf<Int?>(null) }
    var notes by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Terminare l'allenamento?") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (workSets == 0) Text("Non hai registrato serie: l'allenamento non avrà dati.", color = MaterialTheme.colorScheme.error)
            else if (plannedSets > workSets) Text("Hai completato $workSets di $plannedSets serie. \"Termina e salva\" conserva la seduta parziale; " +
                "\"Interrompi\" la lascia aperta per riprenderla più tardi.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Quanto è stato faticoso? (facoltativo: 1 = molto facile, 10 = massimale)")
            FlowRowCompat { (1..10).forEach { v -> FilterChip(rpe == v, { rpe = if (rpe == v) null else v }, { Text("$v") }, Modifier.padding(end = 4.dp).heightIn(min = 48.dp)) } }
            OutlinedTextField(notes, { notes = it.take(500) }, label = { Text("Note (facoltative)") }, modifier = Modifier.fillMaxWidth())
            TextButton(onInterrupt, Modifier.heightIn(min = 48.dp)) { Text("Interrompi e riprendi più tardi") }
        }
    }, confirmButton = { TextButton({ onFinish(rpe, notes) }, Modifier.heightIn(min = 48.dp)) { Text("Termina e salva") } },
        dismissButton = { TextButton(onDismiss, Modifier.heightIn(min = 48.dp)) { Text("Continua") } })
}

/** Elapsed time in the top bar: the only place (with the rest panel) that reads the ticker. */
@Composable
private fun ElapsedText(text: () -> String) {
    val t = text()
    Text(t, style = FitTheme.metrics.small, modifier = Modifier.padding(end = Spacing.xs).semantics { contentDescription = "Durata $t" })
}

/** One-line note (pause, undo result) with an optional close button; never pushes the layout far down. */
@Composable
private fun CompactNote(text: String, onClose: (() -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.padding(start = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 3, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
            if (onClose != null) IconButton(onClose, Modifier.size(48.dp)) { Icon(FitIcons.Close, "Chiudi avviso", Modifier.size(18.dp)) }
        }
    }
}

/** Celebrates a new estimated record right after the set (closes by itself after a few seconds). */
@Composable
private fun RecordBanner(text: String, onClose: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(start = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Icon(FitIcons.Trophy, null, Modifier.size(28.dp))
            Spacer(Modifier.width(Spacing.s))
            Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 3, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            IconButton(onClose, Modifier.size(48.dp)) { Icon(FitIcons.Close, "Chiudi", Modifier.size(18.dp)) }
        }
    }
}

/**
 * One exercise of the session, laid out to fit one screen: name with previous/next arrows, the A/B picture (or the rest
 * timer while resting) taking whatever height is left, today's target, last time, set chips and three actions. On very
 * short screens (large system fonts) the same content scrolls instead, with a smaller picture.
 */
@Composable
private fun ExercisePage(
    pe: PlannedExercise, ex: Exercise, sets: List<SetLogEntity>, position: Int, count: Int,
    prev: PrevPerf?, rec: Recommendation?, safety: SafetyAssessment?, paired: List<String>,
    side: String, setNumber: Int, onSide: (String) -> Unit, rest: (@Composable () -> Unit)?, plates: String?,
    onPrev: () -> Unit, onNext: () -> Unit, onHowTo: () -> Unit, onSwap: () -> Unit, onDetails: () -> Unit,
    onEditSet: (SetLogEntity) -> Unit,
) {
    val mode = SetModes.mode(ex)
    val unit = if (ex.isTimed) "s" else if (ex.unilateral) "rip. per lato" else "rip."
    val work = sets.filter { !it.isWarmup }.sortedBy { it.completedAt }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomy = maxHeight >= 420.dp
        val picture: @Composable (Modifier) -> Unit = { m ->
            Box(m.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (rest != null) rest() else com.fitpilot.ai.ui.media.ExerciseFramesFlexible(ex.id, ex.nameIt, ex.pattern, onHowTo, Modifier.fillMaxSize())
            }
        }
        Column(
            Modifier.fillMaxSize().then(if (roomy) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(horizontal = Spacing.l, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onPrev, enabled = position > 0, modifier = Modifier.size(48.dp)) { Icon(FitIcons.ChevronLeft, "Esercizio precedente") }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ex.nameIt, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = 2,
                        modifier = Modifier.semantics { heading() })
                    Text(
                        "Serie ${setNumber.coerceAtMost(maxOf(pe.sets, setNumber))} di ${pe.sets} · ${pe.repMin}–${pe.repMax} $unit" +
                            if (ex.unilateral) (if (side == "R") " · destro" else " · sinistro") else "",
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                IconButton(onNext, enabled = position < count - 1, modifier = Modifier.size(48.dp)) { Icon(FitIcons.ChevronRight, "Esercizio successivo") }
            }
            if (safety != null && !safety.allows(ex)) Text("Sconsigliato oggi per le zone segnalate: valuta di sostituirlo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            if (paired.isNotEmpty()) Text("In superserie con: ${paired.joinToString()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            if (roomy) picture(Modifier.weight(1f)) else picture(Modifier.height(if (rest != null) 150.dp else 140.dp))
            val last = prev?.sets?.filter { !it.isWarmup }.orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(FitIcons.History, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (prev != null && last.isNotEmpty()) "Ultima volta (${fmtDay(prev.epochDay, "d MMM")}): " + last.joinToString(", ") { setText(it, mode) }
                    else "Prima volta: scegli un carico che ti lasci 2–3 ripetizioni di margine.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                )
            }
            rec?.takeIf { mode == SetMode.LOAD_REPS || mode == SetMode.ASSISTED_LOAD }?.let { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(FitIcons.Bolt, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Proposta: " + (r.weightKg?.let { (if (mode == SetMode.ASSISTED_LOAD) "assistenza " else "") + fmtKg(it) + " × " } ?: "") +
                        "${r.targetReps} · ${r.action.labelIt.lowercase()}", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
            plates?.let { t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(FitIcons.Dumbbell, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(t, style = MaterialTheme.typography.bodyMedium, maxLines = 2, modifier = Modifier.semantics { contentDescription = "Dischi: $t" })
                }
            }
            SetChips(pe, work, mode, onEditSet)
            if (ex.unilateral) SegmentedChoice(listOf("Lato destro", "Lato sinistro"), if (side == "R") 0 else 1, { onSide(if (it == 0) "R" else "L") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                ActionTile(FitIcons.Book, "Come si esegue", onHowTo, Modifier.weight(1f), compact = true)
                ActionTile(FitIcons.Swap, "Sostituisci", onSwap, Modifier.weight(1f), compact = true)
                ActionTile(FitIcons.Info, "Dettagli", onDetails, Modifier.weight(1f), compact = true)
            }
        }
    }
}

/** Planned sets as chips: done (with what was logged, tap to correct or delete), the next one, and the remaining ones. */
@Composable
private fun SetChips(pe: PlannedExercise, work: List<SetLogEntity>, mode: SetMode, onEditSet: (SetLogEntity) -> Unit) {
    val rows = maxOf(pe.sets, work.size + 1)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        items(rows) { i ->
            val set = work.getOrNull(i)
            val isNext = i == work.size
            val label = set?.let { setText(it, mode) } ?: if (isNext) "adesso" else "${pe.repMin}–${pe.repMax}"
            Surface(
                onClick = { set?.let(onEditSet) }, enabled = set != null, shape = RoundedCornerShape(14.dp),
                color = when { set != null -> MaterialTheme.colorScheme.recoveryContainer; isNext -> MaterialTheme.colorScheme.surface; else -> MaterialTheme.colorScheme.surfaceContainerHigh },
                contentColor = if (set != null) MaterialTheme.colorScheme.onRecoveryContainer else MaterialTheme.colorScheme.onSurface,
                border = if (isNext) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.heightIn(min = 48.dp).semantics {
                    contentDescription = "Serie ${i + 1}: " + (set?.let { setText(it, mode) + ", tocca per modificare o eliminare" } ?: if (isNext) "da fare adesso" else "prevista")
                },
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (set != null) { Icon(FitIcons.Check, null, Modifier.size(14.dp)); Spacer(Modifier.width(2.dp)) }
                        Text("${i + 1}" + (set?.side?.takeIf { it.isNotEmpty() }?.let { if (it == "L") " sx" else " dx" } ?: ""), style = MaterialTheme.typography.labelSmall)
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        color = if (isNext) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Unspecified)
                }
            }
        }
    }
}

/** All exercises of the session with picture and progress; tap to jump to one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseListSheet(
    plan: List<PlannedExercise>, lib: com.fitpilot.engine.library.ExerciseLibrary, sets: List<SetLogEntity>, current: Int,
    onDismiss: () -> Unit, onAdd: () -> Unit, onPick: (Int) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            item { Text("Esercizi della seduta", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = Spacing.s).semantics { heading() }) }
            itemsIndexed(plan) { i, pe ->
                val e = lib[pe.exerciseId]
                val done = sets.count { it.exerciseId == pe.exerciseId && !it.isWarmup }
                Surface(onClick = { onPick(i) }, shape = RoundedCornerShape(16.dp),
                    color = if (i == current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.fitpilot.ai.ui.media.ExerciseThumb(pe.exerciseId, 56.dp, pattern = e?.pattern)
                        Spacer(Modifier.width(Spacing.m))
                        Column(Modifier.weight(1f)) {
                            Text("${i + 1}. " + (e?.nameIt ?: pe.exerciseId), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                            Text("$done di ${pe.sets} serie · ${pe.repMin}–${pe.repMax}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (done >= pe.sets) Icon(FitIcons.CheckCircle, "Completato", tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            item {
                OutlinedButton(onAdd, Modifier.fillMaxWidth().padding(top = Spacing.s).heightIn(min = 48.dp)) {
                    Icon(FitIcons.Plus, null); Spacer(Modifier.width(6.dp)); Text("Aggiungi esercizio")
                }
            }
            item { Spacer(Modifier.height(Spacing.xxl)) }
        }
    }
}

/** Secondary information kept off the main screen: warm-up, last time set by set, why this exercise and this load. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsSheet(
    pe: PlannedExercise, ex: Exercise, sets: List<SetLogEntity>, prev: PrevPerf?, rec: Recommendation?, gym: Gym?,
    trend: List<Pair<Long, Double>>,
    onDismiss: () -> Unit, onWarmup: (Double, Int) -> Unit, onOpenExercise: () -> Unit, onPain: () -> Unit,
) {
    val mode = SetModes.mode(ex)
    val inc = gym?.increments ?: LoadIncrements()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            item { Text(ex.nameIt, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) }
            val warm = sets.count { it.isWarmup }
            if (pe.warmupSets > 0 && mode == SetMode.LOAD_REPS && (rec?.weightKg ?: 0.0) > 0) {
                val plan = LoadMath.warmup(rec!!.weightKg!!, ex.loadType, inc, rec.targetReps)
                if (plan.isNotEmpty()) item {
                    SectionCard(title = "Riscaldamento ($warm/${plan.size})") {
                        plan.forEach { w ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${w.label}: ${fmtKg(w.weight)} × ${w.reps}", Modifier.weight(1f))
                                TextButton({ onWarmup(w.weight, w.reps) }, Modifier.heightIn(min = 48.dp)) { Text("Fatto") }
                            }
                        }
                    }
                }
            }
            val last = prev?.sets?.filter { !it.isWarmup }.orEmpty()
            if (prev != null && last.isNotEmpty()) item {
                SectionCard(title = "Ultima volta · ${fmtDay(prev.epochDay, "EEEE d MMMM")}") {
                    last.forEachIndexed { i, set -> Text("Serie ${i + 1}: ${setText(set, mode)}", style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (trend.size >= 2) item {
                SectionCard(title = "I tuoi progressi") {
                    val first = trend.first().second; val lastV = trend.last().second
                    val diff = lastV - first
                    Text("Massimale stimato: ${fmtKg(lastV)} · " + when {
                        diff > 0.05 -> "+${fmtKg(diff)} in ${trend.size} sedute"
                        diff < -0.05 -> "${fmtKg(diff)} in ${trend.size} sedute"
                        else -> "stabile in ${trend.size} sedute"
                    }, style = MaterialTheme.typography.bodyMedium)
                    LineChart(trend.map { ChartPoint(it.first, it.second) }, unit = "kg", height = 120)
                }
            }
            if (pe.rationale.isNotBlank()) item { SectionCard(title = "Perché questo esercizio") { Text(pe.rationale) } }
            rec?.let { r -> item { SectionCard(title = "Come è stato scelto il carico") { Text(r.reason) } } }
            item { Text("Recupero tra le serie: ${restText(pe.restSeconds)}", style = MaterialTheme.typography.bodyMedium) }
            item {
                OutlinedButton(onPain, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Icon(FitIcons.Warning, null); Spacer(Modifier.width(6.dp)); Text("Avverto dolore")
                }
            }
            item {
                OutlinedButton(onOpenExercise, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Icon(FitIcons.Book, null); Spacer(Modifier.width(6.dp)); Text("Scheda completa dell'esercizio")
                }
            }
            item { Spacer(Modifier.height(Spacing.xxl)) }
        }
    }
}
