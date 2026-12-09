package com.fitpilot.ai.ui.today

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import com.fitpilot.ai.ui.theme.FitIcons
import com.fitpilot.ai.ui.theme.FitTheme
import com.fitpilot.ai.ui.theme.rememberHaptics
import com.fitpilot.ai.ui.theme.recoveryContainer
import com.fitpilot.ai.ui.theme.onRecoveryContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.fitpilot.ai.MainActivity
import com.fitpilot.ai.container
import com.fitpilot.ai.data.TodayPlan
import com.fitpilot.ai.data.db.ScheduledSessionEntity
import com.fitpilot.ai.data.pains
import com.fitpilot.ai.data.systemic
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.ai.ui.workout.ActiveWorkoutScreen
import com.fitpilot.ai.ui.workout.WorkoutSummaryScreen
import com.fitpilot.ai.workout.WorkoutService
import com.fitpilot.ai.widget.StartWorkoutWidget
import com.fitpilot.engine.model.BodyArea
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.model.WeekPhase
import com.fitpilot.engine.progression.Readiness
import com.fitpilot.engine.recovery.CheckIn
import com.fitpilot.engine.safety.PainReport
import com.fitpilot.engine.safety.SystemicSymptoms
import com.fitpilot.engine.schedule.SessionStatus
import kotlinx.coroutines.launch
import java.time.LocalTime

fun NavGraphBuilder.todayGraph(nav: NavHostController, activity: MainActivity) {
    composable(Routes.TODAY) { TodayScreen(nav) }
    composable(Routes.CHECKIN) { CheckInScreen(nav) }
    composable(Routes.ACTIVE_WORKOUT) { e -> ActiveWorkoutScreen(nav, activity, e) }
    composable(Routes.WORKOUT_SUMMARY, arguments = listOf(navArgument("sessionId") { type = NavType.LongType })) { e ->
        WorkoutSummaryScreen(nav, e.arguments?.getLong("sessionId") ?: 0L)
    }
}

/** Starts the given plan as a persistent session, starts the foreground timer service and opens gym mode. */
suspend fun startPlannedWorkout(ctx: android.content.Context, pid: Long, plan: TodayPlan): Long {
    val c = ctx.container
    val bundle = c.repo.loadBundle(pid)
    val id = c.workouts.start(pid, plan.template.name, plan.exercises, plan.scheduled?.id, plan.programId, bundle?.gym?.id ?: 0L,
        plan.weekPlan?.phase == WeekPhase.DELOAD)
    WorkoutService.start(ctx, id)
    StartWorkoutWidget.refresh(ctx)
    return id
}

private fun repsLabel(pe: com.fitpilot.engine.model.PlannedExercise, timed: Boolean): String =
    if (timed) "${pe.sets} × ${pe.repMin}–${pe.repMax} s" else "${pe.sets} × ${pe.repMin}–${pe.repMax}"

@Composable
fun TodayScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = com.fitpilot.ai.ui.rememberSettings()
    var reload by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableStateOf<Int?>(null) }
    val today = remember { c.repo.today() }
    val active by remember(pid) { c.db.workouts().observeActive(pid) }.collectAsState(initial = null)
    val completed by remember(pid) { c.db.workouts().observeCompleted(pid) }.collectAsState(initial = null)
    val prefMinutes = settings.preferredMinutes.takeIf { it > 0 }
    val plan by produceState<Result<TodayPlan?>?>(null, pid, reload, minutes, prefMinutes, completed?.size) {
        value = runCatching { c.repo.todayPlan(pid, minutes, prefMinutes) }
    }
    val checkIn by remember(pid, today) { c.db.tracking().observeCheckIn(pid, today) }.collectAsState(initial = null)
    val program by produceState<com.fitpilot.ai.data.db.ProgramEntity?>(null, pid, reload) { value = c.db.programs().active(pid) }
    val schedule by produceState(emptyList<ScheduledSessionEntity>(), program, completed?.size) { value = program?.let { c.db.programs().scheduled(it.id) }.orEmpty() }
    var starting by remember { mutableStateOf(false) }
    var showExercises by remember { mutableStateOf(false) }
    // Open session: the exercise to resume and how many work sets are saved, so "Riprendi" says exactly where you are.
    val resume by produceState<Pair<String?, String>?>(null, active?.id, active?.currentIndex, active?.restEndsAt) {
        value = active?.let { s ->
            val pl = c.workouts.plan(s)
            val name = pl.getOrNull(s.currentIndex)?.exerciseId?.let { c.repo.library.value[it]?.nameIt }
            val done = c.db.workouts().sets(s.id).count { !it.isWarmup }
            name to "$done di ${pl.sumOf { it.sets }} serie salvate"
        }
    }
    val doneToday = completed?.firstOrNull()?.takeIf {
        java.time.Instant.ofEpochMilli(it.startedAt).atZone(c.repo.zone()).toLocalDate().toEpochDay() == today
    }

    // The notification permission is optional: the session and its rest timer work the same when it is denied.
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun start(p: TodayPlan) {
        if (starting) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        starting = true
        scope.launch {
            try { startPlannedWorkout(ctx, pid, p); nav.go(Routes.ACTIVE_WORKOUT) } finally { starting = false }
        }
    }

    /** Rest day: a short mobility session instead of the full workout (the full workout stays one tap away). */
    fun startMobility() {
        if (starting) return
        starting = true
        scope.launch {
            try {
                val list = c.repo.mobilitySession(pid)
                if (list.isNotEmpty()) {
                    val gymId = c.repo.loadBundle(pid)?.gym?.id ?: 0L
                    val id = c.workouts.start(pid, "Mobilità e recupero", list, null, null, gymId, false)
                    WorkoutService.start(ctx, id); StartWorkoutWidget.refresh(ctx)
                    nav.go(Routes.ACTIVE_WORKOUT)
                }
            } finally { starting = false }
        }
    }

    val haptics = rememberHaptics()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Oggi", actions = { ProfileAvatarButton { nav.go(Routes.PROFILE) } }) },
        // The one dominant action of each state sits at the bottom, in reach of the thumb on a tall display.
        bottomBar = {
            val a = active
            val p = plan?.getOrNull()
            if (a != null || p != null) Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    val big = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    val shape = RoundedCornerShape(20.dp)
                    when {
                        a != null -> Button({ haptics.confirm(); nav.go(Routes.ACTIVE_WORKOUT) }, big, shape = shape) {
                            Icon(FitIcons.Play, null); Spacer(Modifier.width(Spacing.s))
                            Text(resume?.first?.let { "Riprendi · $it" } ?: "Riprendi allenamento", style = MaterialTheme.typography.titleMedium, maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                        p != null && !p.isToday && doneToday == null -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            // Rest day: recovery is the suggested action; the full workout stays available next to it.
                            Button({ haptics.confirm(); startMobility() }, Modifier.weight(1f).heightIn(min = 56.dp), enabled = !starting, shape = shape,
                                contentPadding = PaddingValues(horizontal = Spacing.s)) {
                                Icon(FitIcons.Heart, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Mobilità", style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            }
                            OutlinedButton({ haptics.confirm(); start(p) }, Modifier.weight(1f).heightIn(min = 56.dp),
                                enabled = !p.safety.blockAllTraining && p.exercises.isNotEmpty() && !starting, shape = shape, contentPadding = PaddingValues(horizontal = Spacing.s)) {
                                Text("Inizia allenamento", style = MaterialTheme.typography.titleMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                        p != null && doneToday != null -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            // Session done: see the result first; another workout is still possible.
                            Button({ haptics.confirm(); nav.go(Routes.workoutSummary(doneToday.id)) }, Modifier.weight(1f).heightIn(min = 56.dp), shape = shape,
                                contentPadding = PaddingValues(horizontal = Spacing.s)) { Text("Vedi il risultato", style = MaterialTheme.typography.titleMedium, maxLines = 2) }
                            OutlinedButton({ haptics.confirm(); start(p) }, Modifier.weight(1f).heightIn(min = 56.dp),
                                enabled = !p.safety.blockAllTraining && p.exercises.isNotEmpty() && !starting, shape = shape, contentPadding = PaddingValues(horizontal = Spacing.s)) {
                                Text("Inizia allenamento", style = MaterialTheme.typography.titleMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                        p != null -> Button({ haptics.confirm(); start(p) }, big, enabled = !p.safety.blockAllTraining && p.exercises.isNotEmpty() && !starting, shape = shape,
                            contentPadding = PaddingValues(horizontal = Spacing.xl)) {
                            if (starting) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Icon(FitIcons.Play, null)
                            Spacer(Modifier.width(Spacing.s))
                            Text("Inizia allenamento", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            // Bottom padding = action bar height, so the last row can scroll fully above it.
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.xs, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Text(fmtDay(today, "EEEE d MMMM"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val a = active
            if (a != null) {
                item { ResumeCard(a.templateName, java.time.Instant.ofEpochMilli(a.startedAt).atZone(c.repo.zone()).toLocalTime().withNano(0).withSecond(0).toString(),
                    resume?.first, resume?.second) { nav.go(Routes.ACTIVE_WORKOUT) } }
            }
            when (val r = plan) {
                null -> item { LoadingBox("Preparo l'allenamento di oggi…") }
                else -> {
                    val p = r.getOrNull()
                    if (r.isFailure) item { ErrorState("Non è stato possibile calcolare l'allenamento di oggi.") { reload++ } }
                    else if (p == null) item {
                        EmptyState("Nessun piano attivo", "Scegli il tuo obiettivo e il piano viene creato in automatico: ogni giorno saprai cosa allenare.", "Crea il tuo piano", { nav.go(Routes.PLAN_WIZARD) }, FitIcons.Dumbbell)
                    } else {
                        if (p.safety.blockAllTraining) item { InfoBanner(p.safety.messages.joinToString("\n"), BannerTone.DANGER) }
                        else if (p.safety.messages.isNotEmpty()) item { InfoBanner(p.safety.messages.joinToString("\n"), BannerTone.WARNING) }
                        if (doneToday != null && a == null) item { DoneTodayCard(doneToday.templateName, p) { nav.go(Routes.workoutSummary(doneToday.id)) } }
                        if (a == null) item {
                            NextStepCard(
                                p = p, firstEver = completed?.isEmpty() == true, doneToday = doneToday != null,
                                canStart = !p.safety.blockAllTraining && p.exercises.isNotEmpty(), starting = starting,
                                onStart = { start(p) }, onShowExercises = { showExercises = true }, onWhy = { nav.go(Routes.PROGRAM) },
                                onMobility = { startMobility() },
                            )
                        }
                        if (a == null) item {
                            TimeAvailable(minutes ?: p.scheduled?.adaptedMinutes ?: prefMinutes, p.template.estimatedMinutes()) { m ->
                                minutes = m
                                scope.launch {
                                    c.settings.update { it.copy(preferredMinutes = m ?: 0) }
                                    p.scheduled?.let { s -> c.repo.setAdaptedMinutes(s.id, m) }
                                }
                            }
                        }
                        if (p.messages.isNotEmpty() && a == null) item { InfoBanner(p.messages.joinToString("\n")) }
                        item { RecoveryCard(p, checkIn != null) { nav.go(Routes.CHECKIN) } }
                    }
                }
            }
            item {
                val streak = remember(completed, today) {
                    val zone = c.repo.zone()
                    com.fitpilot.ai.data.Insights.weekStreak(completed.orEmpty().map { java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay() }, today)
                }
                WeekCard(schedule, today, streak) { nav.go(Routes.CALENDAR) }
            }
        }
        plan?.getOrNull()?.let { p -> if (showExercises) ExercisesSheet(nav, p) { showExercises = false } }
    }
}

@Composable
private fun ResumeCard(name: String, startedAt: String, exercise: String?, progress: String?, onResume: () -> Unit) {
    // Information only; the "Riprendi" action is in the bottom bar (the card is also tappable).
    Surface(onClick = onResume, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text("Allenamento in corso" + (exercise?.let { " · ora: $it" } ?: ""), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            Text("Iniziato alle $startedAt" + (progress?.let { " · $it" } ?: ". Le serie registrate sono salvate."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DoneTodayCard(name: String, next: TodayPlan, openSummary: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer, shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(), onClick = openSummary) {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            Icon(FitIcons.CheckCircle, null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text("Allenamento di oggi completato", style = MaterialTheme.typography.titleMedium)
                Text("$name · tocca per il riepilogo", style = MaterialTheme.typography.bodyMedium)
                next.scheduled?.takeIf { !next.isToday }?.let { Text("Prossima seduta: ${fmtDay(it.epochDay, "EEEE d MMMM")}", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun NextStepCard(p: TodayPlan, firstEver: Boolean, doneToday: Boolean, canStart: Boolean, starting: Boolean, onStart: () -> Unit,
    onShowExercises: () -> Unit, onWhy: () -> Unit, onMobility: () -> Unit) {
    val haptics = rememberHaptics()
    val estimated = p.template.copy(exercises = p.exercises).estimatedMinutes()
    val restDay = !p.isToday
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                when {
                    firstEver -> "La tua prima seduta"
                    doneToday -> "Prossima seduta"
                    restDay -> "Oggi riposo · prossimo allenamento"
                    else -> "Il tuo prossimo passo"
                },
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            )
            Text(p.template.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            Box(Modifier.clickable(onClickLabel = "Vedi tutti gli esercizi", onClick = onShowExercises)) { SessionStrip(p) }
            Text(listOfNotNull(
                "${p.exercises.size} esercizi", "circa $estimated min",
                p.weekPlan?.let { "settimana ${it.week}" },
            ).joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (restDay) p.scheduled?.let {
                Text("Previsto ${fmtDay(it.epochDay, "EEEE d MMMM")}. Oggi recuperi: se vuoi muoverti, fai 10–15 minuti di mobilità.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (p.weekPlan?.phase == WeekPhase.DELOAD) Pill("Settimana di scarico: meno serie e carichi più leggeri", container = MaterialTheme.colorScheme.recoveryContainer, content = MaterialTheme.colorScheme.onRecoveryContainer)
            // Wraps onto a second line with large fonts instead of breaking "Perché" inside the word.
            FlowRowCompat {
                TextButton(onShowExercises, Modifier.heightIn(min = 48.dp)) {
                    Icon(com.fitpilot.ai.ui.theme.Lucide.ListChecks, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Vedi esercizi")
                }
                TextButton(onWhy, Modifier.heightIn(min = 48.dp)) {
                    Icon(FitIcons.Info, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Perché questi esercizi?")
                }
            }
        }
    }
}

@Composable
private fun TimeAvailable(selected: Int?, fullMinutes: Int, onSelect: (Int?) -> Unit) {
    val haptics = rememberHaptics()
    val options = listOf<Int?>(null, 20, 30, 45, 60)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(FitIcons.Timer, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text("Tempo disponibile: " + (selected?.let { "$it min" } ?: "seduta completa (circa $fullMinutes min)"), style = MaterialTheme.typography.titleSmall)
        }
        SegmentedChoice(options.map { it?.let { m -> "$m′" } ?: "Tutto" }, options.indexOf(selected).coerceAtLeast(0), { i -> haptics.tick(); onSelect(options[i]) })
    }
}

/** All exercises of today's session, with pictures, in a sheet (Today itself stays on one screen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisesSheet(nav: NavHostController, p: TodayPlan, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.xxl).verticalScroll(rememberScrollState())) {
            ExercisePreview(nav, p, showAll = true)
        }
    }
}

@Composable
private fun ExercisePreview(nav: NavHostController, p: TodayPlan, showAll: Boolean = false) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    var all by rememberSaveable { mutableStateOf(showAll) }
    val shown = if (all) p.exercises else p.exercises.take(3)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionHeader("Gli esercizi di oggi")
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
            shown.forEachIndexed { i, pe ->
                val ex = lib[pe.exerciseId]
                val rec = p.recommendations[pe.exerciseId]
                Row(
                    Modifier.fillMaxWidth().clickable { nav.go(Routes.exerciseDetail(pe.exerciseId)) }.heightIn(min = 64.dp)
                        .padding(horizontal = Spacing.m, vertical = Spacing.s).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.fitpilot.ai.ui.media.ExerciseThumb(pe.exerciseId, 60.dp, pattern = ex?.pattern) {
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                            Icon(FitIcons.Dumbbell, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(Spacing.m))
                    Column(Modifier.weight(1f)) {
                        Text(ex?.nameIt ?: pe.exerciseId, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                        val load = rec?.weightKg?.takeIf { ex?.logging == com.fitpilot.engine.model.LoggingMode.WEIGHT_REPS && ex?.loadType != com.fitpilot.engine.model.LoadType.BODYWEIGHT }
                            ?.let { " · " + fmtKg(it) + loadSuffix(ex?.loadType) }.orEmpty()
                        Text(repsLabel(pe, ex?.isTimed == true) + load, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (i < shown.size - 1) HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        if (p.exercises.size > 3) TextButton(onClick = { all = !all }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(if (all) FitIcons.ChevronUp else FitIcons.ChevronDown, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
            Text(if (all) "Mostra meno" else "Vedi tutti e ${p.exercises.size} gli esercizi")
        }
        TextButton(onClick = { nav.go(Routes.PROGRAM) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(FitIcons.Info, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Perché questi esercizi?")
        }
    }
}

/** Pictures of the first exercises of the session, so Today shows at a glance what will be trained. */
@Composable
private fun SessionStrip(p: TodayPlan) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    val first = p.exercises.take(4)
    if (first.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs).semantics(mergeDescendants = true) {
        contentDescription = "Esercizi: " + first.joinToString { lib[it.exerciseId]?.nameIt ?: it.exerciseId }
    }, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        first.forEach { pe ->
            Box(Modifier.weight(1f).aspectRatio(1f)) {
                com.fitpilot.ai.ui.media.ExerciseTile(pe.exerciseId, lib[pe.exerciseId]?.pattern, Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Icon(FitIcons.Dumbbell, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        repeat(4 - first.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** How a load is meant: per dumbbell, or for a barbell the total including the bar. */
internal fun loadSuffix(t: com.fitpilot.engine.model.LoadType?): String = when (t) {
    com.fitpilot.engine.model.LoadType.DUMBBELL -> " per manubrio"
    com.fitpilot.engine.model.LoadType.BARBELL -> " totali, bilanciere incluso"
    else -> ""
}


@Composable
private fun RecoveryCard(p: TodayPlan, hasCheckIn: Boolean, openCheckIn: () -> Unit) {
    val r = p.recovery
    val color = when (r.readiness) {
        Readiness.HIGH_FATIGUE -> MaterialTheme.colorScheme.error
        Readiness.PARTIAL -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Text(r.score?.toString() ?: "—", style = FitTheme.metrics.large, color = color,
                modifier = Modifier.semantics { contentDescription = "Recupero ${r.score?.let { "$it su 100" } ?: "non calcolato"}" })
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text("Recupero: ${r.labelIt}", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(if (r.readiness == Readiness.HIGH_FATIGUE) "Oggi volume ridotto e niente aumenti di carico." else r.explanation.firstOrNull().orEmpty(),
                    style = MaterialTheme.typography.bodySmall, color = if (r.readiness == Readiness.HIGH_FATIGUE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                TextButton(onClick = openCheckIn, modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Icon(FitIcons.Heart, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                    Text(if (hasCheckIn) "Modifica il check-in di oggi" else "Fai il check-in (30 secondi)")
                }
            }
        }
    }
}

@Composable
private fun WeekCard(schedule: List<ScheduledSessionEntity>, today: Long, streak: Int, open: () -> Unit) {
    val monday = com.fitpilot.engine.analytics.AnalyticsEngine.weekStart(today)
    val week = schedule.filter { it.epochDay in monday..(monday + 6) }
    val done = week.count { it.status == SessionStatus.COMPLETED.name }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionHeader("Questa settimana · $done di ${week.size} fatte", action = "Calendario", onAction = open)
        if (streak >= 2) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(FitIcons.Flame, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text("$streak settimane di fila con almeno un allenamento", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (week.isEmpty()) Text(schedule.filter { it.epochDay > monday + 6 }.minByOrNull { it.epochDay }?.let { "Nessuna seduta questa settimana: si riparte ${fmtDay(it.epochDay)}." } ?: "Nessuna seduta questa settimana.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), horizontalArrangement = Arrangement.SpaceBetween) {
            (0..6).forEach { d ->
                val day = monday + d
                val s = week.firstOrNull { it.epochDay == day }
                DayDot(fmtDay(day, "EEEEE"), java.time.LocalDate.ofEpochDay(day).dayOfMonth, s?.status, day == today)
            }
        }
    }
}

@Composable
private fun DayDot(letter: String, dayOfMonth: Int, status: String?, isToday: Boolean) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg, desc) = when (status) {
        SessionStatus.COMPLETED.name -> Triple(cs.secondary, cs.onSecondary, "completata")
        SessionStatus.MISSED.name -> Triple(cs.errorContainer, cs.onErrorContainer, "saltata")
        SessionStatus.SKIPPED.name -> Triple(cs.surfaceContainerHighest, cs.onSurfaceVariant, "annullata")
        null -> Triple(cs.surfaceContainerLow, cs.onSurfaceVariant, "riposo")
        else -> Triple(cs.primaryContainer, cs.onPrimaryContainer, if (isToday) "oggi" else "pianificata")
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Giorno $dayOfMonth: $desc" }) {
        Text(letter, style = MaterialTheme.typography.labelSmall, color = if (isToday) cs.primary else cs.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xs))
        Box(Modifier.size(36.dp).clip(CircleShape).background(bg).then(if (isToday) Modifier.border(2.dp, cs.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center) {
            if (status == SessionStatus.COMPLETED.name) Icon(FitIcons.Check, null, tint = fg, modifier = Modifier.size(18.dp))
            else Text("$dayOfMonth", style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

// ------------------------------------------------------------------ check-in

@Composable
fun CheckInScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val today = remember { c.repo.today() }
    var loaded by remember { mutableStateOf(false) }
    var energy by remember { mutableStateOf<Int?>(null) }
    var sleepQ by remember { mutableStateOf<Int?>(null) }
    var sleepH by remember { mutableStateOf("") }
    var stress by remember { mutableStateOf<Int?>(null) }
    var motivation by remember { mutableStateOf<Int?>(null) }
    var soreness by remember { mutableStateOf<Int?>(null) }
    var minutes by remember { mutableStateOf<Int?>(null) }
    var pains by remember { mutableStateOf(listOf<PainReport>()) }
    var systemic by remember { mutableStateOf(SystemicSymptoms()) }
    var result by remember { mutableStateOf<List<String>?>(null) }

    LaunchedEffect(pid) {
        c.db.tracking().checkIn(pid, today)?.let { e ->
            energy = e.energy; sleepQ = e.sleepQuality; sleepH = e.sleepHours?.let { fmtNum(it) }.orEmpty(); stress = e.stress
            motivation = e.motivation; soreness = e.soreness; minutes = e.availableMinutes; pains = e.pains(); systemic = e.systemic()
        }
        loaded = true
    }

    Scaffold(topBar = { AppTopBar("Check-in di oggi", onBack = { nav.back() }) }) { padding ->
        if (!loaded) { LoadingBox(); return@Scaffold }
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.s, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { Text("Tutto facoltativo: rispondi solo a ciò che vuoi. Serve a calibrare volume e carichi di oggi.", style = MaterialTheme.typography.bodyMedium) }
            item {
                SectionCard {
                    RatingRow("Energia", energy, { energy = it }, "bassa", "alta")
                    RatingRow("Qualità del sonno", sleepQ, { sleepQ = it }, "pessima", "ottima")
                    NumberField("Ore di sonno", sleepH, { sleepH = it }, suffix = "h", isError = sleepH.isNotBlank() && sleepH.toDoubleIt()?.let { it !in 0.0..16.0 } != false)
                    RatingRow("Stress", stress, { stress = it }, "basso", "alto")
                    RatingRow("Motivazione", motivation, { motivation = it }, "bassa", "alta")
                    RatingRow("Indolenzimento muscolare", soreness, { soreness = it }, "nessuno", "forte")
                }
            }
            item {
                SectionCard(title = "Tempo disponibile") {
                    FlowRowCompat {
                        listOf(20, 30, 45, 60, 90).forEach { m ->
                            FilterChip(minutes == m, { minutes = if (minutes == m) null else m }, { Text("$m min") }, Modifier.padding(end = Spacing.s).heightIn(min = 48.dp))
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Dolore o fastidio") {
                    Text("Seleziona le zone. Gli esercizi che le sollecitano verranno evitati o resi più prudenti.", style = MaterialTheme.typography.bodySmall)
                    BodyArea.entries.forEach { area ->
                        val p = pains.firstOrNull { it.area == area }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(p != null, { on -> pains = if (on) pains + PainReport(area, 3) else pains.filterNot { it.area == area } })
                            Text(area.labelIt)
                        }
                        if (p != null) {
                            fun upd(n: PainReport) { pains = pains.map { if (it.area == area) n else it } }
                            Stepper("Intensità (0–10)", "${p.intensity}", { upd(p.copy(intensity = (p.intensity - 1).coerceAtLeast(0))) }, { upd(p.copy(intensity = (p.intensity + 1).coerceAtMost(10))) })
                            Stepper("Da quanti giorni", "${p.persistentDays}", { upd(p.copy(persistentDays = (p.persistentDays - 1).coerceAtLeast(0))) }, { upd(p.copy(persistentDays = (p.persistentDays + 1).coerceAtMost(365))) })
                            CheckRow("Dolore notturno", p.nightPain) { upd(p.copy(nightPain = it)) }
                            CheckRow("Debolezza, formicolio o intorpidimento", p.weaknessOrNumbness) { upd(p.copy(weaknessOrNumbness = it)) }
                            CheckRow("Gonfiore o trauma recente", p.swellingOrTrauma) { upd(p.copy(swellingOrTrauma = it)) }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Segnali generali") {
                    CheckRow("Dolore al petto", systemic.chestPain) { systemic = systemic.copy(chestPain = it) }
                    CheckRow("Svenimento o forti capogiri", systemic.faintingOrDizziness) { systemic = systemic.copy(faintingOrDizziness = it) }
                    CheckRow("Fiato corto insolito", systemic.unusualBreathlessness) { systemic = systemic.copy(unusualBreathlessness = it) }
                    CheckRow("Febbre o malattia", systemic.feverOrIllness) { systemic = systemic.copy(feverOrIllness = it) }
                }
            }
            result?.let { msgs ->
                item { InfoBanner(msgs.joinToString("\n").ifBlank { "Check-in salvato. Nessuna restrizione per oggi." }, if (msgs.isEmpty()) BannerTone.INFO else BannerTone.WARNING) }
            }
            item {
                Button(onClick = {
                    scope.launch {
                        c.repo.saveCheckIn(pid, CheckIn(today, energy, sleepQ, sleepH.toDoubleIt()?.takeIf { it in 0.0..16.0 }, stress, motivation, soreness, minutes), pains, systemic)
                        val bundle = c.repo.loadBundle(pid)
                        val safety = bundle?.let { c.repo.safetyToday(pid, it.profile) }
                        result = safety?.messages.orEmpty()
                        if (safety?.messages.isNullOrEmpty()) nav.back()
                    }
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Salva check-in") }
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked, onChange); Text(label)
    }
}
