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
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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

private fun greeting(): String = when (LocalTime.now().hour) { in 5..11 -> "Buongiorno"; in 12..17 -> "Buon pomeriggio"; else -> "Buonasera" }

@Composable
fun TodayScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableStateOf<Int?>(null) }
    val today = remember { c.repo.today() }
    val active by produceState<com.fitpilot.ai.data.db.WorkoutSessionEntity?>(null, reload) { value = c.workouts.active() }
    val plan by produceState<Result<TodayPlan?>?>(null, pid, reload, minutes) { value = runCatching { c.repo.todayPlan(pid, minutes) } }
    val profileName by produceState("", pid) { value = c.db.profiles().get(pid)?.name.orEmpty() }
    val checkIn by remember(pid, today) { c.db.tracking().observeCheckIn(pid, today) }.collectAsState(initial = null)
    val program by produceState<com.fitpilot.ai.data.db.ProgramEntity?>(null, pid, reload) { value = c.db.programs().active(pid) }
    val schedule by produceState(emptyList<ScheduledSessionEntity>(), program) { value = program?.let { c.db.programs().scheduled(it.id) }.orEmpty() }
    val nutritionTargets by produceState<com.fitpilot.engine.nutrition.NutritionTargets?>(null, pid) { value = c.nutrition.targets(pid) }
    var starting by remember { mutableStateOf(false) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun start(p: TodayPlan) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        starting = true
        scope.launch {
            startPlannedWorkout(ctx, pid, p)
            starting = false
            nav.go(Routes.ACTIVE_WORKOUT)
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Column(Modifier.padding(bottom = Spacing.xs).semantics(mergeDescendants = true) {}) {
                    Text("${greeting()}${if (profileName.isNotBlank()) ", $profileName" else ""}", style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() })
                    Text(fmtDay(today, "EEEE d MMMM").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            active?.let { s ->
                item { ActiveSessionBanner(s.templateName, java.time.Instant.ofEpochMilli(s.startedAt).atZone(c.repo.zone()).toLocalTime().withNano(0).withSecond(0).toString()) { nav.go(Routes.ACTIVE_WORKOUT) } }
            }
            when (val r = plan) {
                null -> item { LoadingBox("Preparo l'allenamento di oggi…") }
                else -> {
                    val p = r.getOrNull()
                    if (r.isFailure) item { ErrorState("Non è stato possibile calcolare l'allenamento di oggi. Puoi rigenerare il programma dal tab Allenamenti.") { reload++ } }
                    else if (p == null) item {
                        EmptyState("Nessun programma attivo", "Genera un programma per ricevere l'allenamento del giorno.", "Vai ai programmi", { nav.go(Routes.WORKOUTS) }, FitIcons.Dumbbell)
                    } else {
                        if (p.safety.blockAllTraining) item {
                            InfoBanner(p.safety.messages.joinToString("\n"), BannerTone.DANGER)
                        } else if (p.safety.messages.isNotEmpty()) item { InfoBanner(p.safety.messages.joinToString("\n"), BannerTone.WARNING) }
                        if (p.messages.isNotEmpty()) item { InfoBanner(p.messages.joinToString("\n")) }
                        item {
                            WorkoutHero(nav, p, active == null && !p.safety.blockAllTraining && !starting, starting, minutes, onMinutes = { m ->
                                minutes = m
                                scope.launch { p.scheduled?.let { s -> c.repo.setAdaptedMinutes(s.id, m) } }
                            }) { start(p) }
                        }
                        item { RecoveryCard(p, checkIn != null) { nav.go(Routes.CHECKIN) } }
                    }
                }
            }
            item { WeekCard(schedule, today) { nav.go(Routes.CALENDAR) } }
            item {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    QuickRow("Nutrizione", nutritionTargets?.let { "Obiettivo ${it.kcal} kcal · ${it.proteinG} g di proteine" } ?: "Diario e obiettivi", FitIcons.Flame) { nav.go(Routes.NUTRITION) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    QuickRow("Chiedi al coach", "Adatta la seduta: tempo, attrezzi, fastidi", FitIcons.Coach) { nav.go(Routes.COACH) }
                }
            }
        }
    }
}

@Composable
private fun ActiveSessionBanner(name: String, startedAt: String, onResume: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface, shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text("In corso dalle $startedAt", style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = onResume, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inversePrimary, contentColor = MaterialTheme.colorScheme.inverseSurface),
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Riprendi allenamento $name" }) { Text("Riprendi", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun QuickRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 64.dp).padding(vertical = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.l))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(FitIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun WorkoutHero(nav: NavHostController, p: TodayPlan, canStart: Boolean, starting: Boolean, minutes: Int?, onMinutes: (Int?) -> Unit, onStart: () -> Unit) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    val haptics = rememberHaptics()
    val estimated = p.template.copy(exercises = p.exercises).estimatedMinutes()
    val muscles = p.exercises.flatMap { lib[it.exerciseId]?.primaryMuscles.orEmpty() }.distinct()
    val totalSets = p.exercises.sumOf { it.sets }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(p.template.name, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                val whenText = if (p.isToday) null else "Prossima: " + (p.scheduled?.let { fmtDay(it.epochDay) } ?: "")
                // Non-breaking spaces keep "22 serie" together when the line wraps.
                Text(listOfNotNull(whenText, "~$estimated\u00A0min", "${p.exercises.size}\u00A0esercizi", "$totalSets\u00A0serie", p.weekPlan?.let { "settimana\u00A0${it.week}" })
                    .joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (p.weekPlan?.phase == WeekPhase.DELOAD) Pill("Settimana di scarico", container = MaterialTheme.colorScheme.recoveryContainer, content = MaterialTheme.colorScheme.onRecoveryContainer)
            }
            Button(
                onClick = { haptics.confirm(); onStart() }, enabled = canStart && p.exercises.isNotEmpty(),
                shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = Spacing.xl),
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { contentDescription = "Inizia allenamento ${p.template.name}" },
            ) {
                if (starting) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Icon(FitIcons.Play, null)
                Spacer(Modifier.width(Spacing.s))
                Text("INIZIA ALLENAMENTO", style = MaterialTheme.typography.titleLarge)
            }
            if (p.weekPlan?.phase == WeekPhase.DELOAD) Text("Meno serie e carichi più leggeri per recuperare.", style = MaterialTheme.typography.bodyMedium)
            if (muscles.isNotEmpty()) FlowRowCompat { muscles.take(6).forEach { Pill(it.labelIt, container = MaterialTheme.colorScheme.surfaceContainerLowest) } }
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(vertical = Spacing.xs)) {
                p.exercises.forEachIndexed { i, pe ->
                    val ex = lib[pe.exerciseId]
                    val rec = p.recommendations[pe.exerciseId]
                    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = 10.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", style = FitTheme.metrics.small, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                        Text(ex?.nameIt ?: pe.exerciseId, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${pe.sets}×${pe.repMin}-${pe.repMax}", style = MaterialTheme.typography.labelLarge)
                            rec?.weightKg?.takeIf { ex?.logging == com.fitpilot.engine.model.LoggingMode.WEIGHT_REPS && (ex?.loadType != com.fitpilot.engine.model.LoadType.BODYWEIGHT) }?.let { Text(fmtKg(it) + if (ex?.loadType == com.fitpilot.engine.model.LoadType.DUMBBELL) " per manubrio" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    if (i < p.exercises.size - 1) HorizontalDivider(Modifier.padding(horizontal = Spacing.m), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text("Quanto tempo hai oggi?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    listOf(20, 30, 45, 60, 90).forEach { m ->
                        FilterChip(selected = minutes == m, onClick = { haptics.tick(); onMinutes(if (minutes == m) null else m) }, label = { Text("$m min") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
            TextButton(onClick = { nav.go(Routes.PROGRAM) }, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) { Text("Perché questi esercizi?") }
        }
    }
}

@Composable
private fun RecoveryCard(p: TodayPlan, hasCheckIn: Boolean, openCheckIn: () -> Unit) {
    val r = p.recovery
    val color = when (r.readiness) {
        Readiness.HIGH_FATIGUE -> MaterialTheme.colorScheme.error
        Readiness.PARTIAL -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    Column(Modifier.fillMaxWidth().padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SectionHeader("Recupero")
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Recupero ${r.score?.let { "$it su 100" } ?: "non calcolato"}: ${r.labelIt}"
        }) {
            Text(r.score?.toString() ?: "—", style = FitTheme.metrics.large, color = color)
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text(r.labelIt, style = MaterialTheme.typography.titleMedium)
                r.explanation.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
            }
        }
        r.explanation.drop(1).take(2).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (r.readiness == Readiness.HIGH_FATIGUE) Text("Oggi volume ridotto e niente aumenti di carico.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = openCheckIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (hasCheckIn) "Modifica il check-in di oggi" else "Fai il check-in (30 secondi)") }
    }
}

@Composable
private fun WeekCard(schedule: List<ScheduledSessionEntity>, today: Long, open: () -> Unit) {
    val monday = com.fitpilot.engine.analytics.AnalyticsEngine.weekStart(today)
    val week = schedule.filter { it.epochDay in monday..(monday + 6) }
    val done = week.count { it.status == SessionStatus.COMPLETED.name }
    Column(Modifier.fillMaxWidth().padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        SectionHeader("Questa settimana", action = "Calendario", onAction = open)
        Text(if (week.isEmpty()) (schedule.filter { it.epochDay > monday + 6 }.minByOrNull { it.epochDay }?.let { "Nessuna seduta questa settimana: si riparte ${fmtDay(it.epochDay)}." } ?: "Nessuna seduta questa settimana.") else "$done di ${week.size} sedute completate", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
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
