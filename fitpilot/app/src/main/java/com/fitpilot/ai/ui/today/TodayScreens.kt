package com.fitpilot.ai.ui.today

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    composable(Routes.ACTIVE_WORKOUT) { ActiveWorkoutScreen(nav, activity) }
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
    val checkIn by c.db.tracking().observeCheckIn(pid, today).collectAsState(initial = null)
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
            nav.navigate(Routes.ACTIVE_WORKOUT)
        }
    }

    Scaffold(topBar = { AppTopBar("Oggi") }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.s, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Text("${greeting()}${if (profileName.isNotBlank()) ", $profileName" else ""}", style = MaterialTheme.typography.headlineMedium)
                Text(fmtDay(today, "EEEE d MMMM"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            active?.let { s ->
                item {
                    SectionCard(title = "Allenamento in corso", onClick = { nav.navigate(Routes.ACTIVE_WORKOUT) }) {
                        Text(s.templateName, style = MaterialTheme.typography.titleMedium)
                        Text("Iniziato alle " + java.time.Instant.ofEpochMilli(s.startedAt).atZone(c.repo.zone()).toLocalTime().withNano(0).withSecond(0))
                        Button(onClick = { nav.navigate(Routes.ACTIVE_WORKOUT) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("RIPRENDI ALLENAMENTO") }
                    }
                }
            }
            when (val r = plan) {
                null -> item { LoadingBox("Preparo l'allenamento di oggi…") }
                else -> {
                    val p = r.getOrNull()
                    if (r.isFailure) item { InfoBanner("Non è stato possibile calcolare l'allenamento di oggi. Rigenera il programma dal tab Allenamenti.", BannerTone.WARNING) }
                    else if (p == null) item {
                        EmptyState("Nessun programma attivo", "Genera un programma per ricevere l'allenamento del giorno.", "Vai ai programmi", { nav.navigate(Routes.WORKOUTS) })
                    } else {
                        if (p.safety.blockAllTraining) item {
                            InfoBanner(p.safety.messages.joinToString("\n"), BannerTone.DANGER)
                        } else if (p.safety.messages.isNotEmpty()) item { InfoBanner(p.safety.messages.joinToString("\n"), BannerTone.WARNING) }
                        if (p.messages.isNotEmpty()) item { InfoBanner(p.messages.joinToString("\n")) }
                        item { WorkoutCard(nav, p, active == null && !p.safety.blockAllTraining && !starting) { start(p) } }
                        item {
                            SectionCard(title = "Quanto tempo hai oggi?") {
                                val opts = listOf(20, 30, 45, 60, 90)
                                FlowRowCompat {
                                    opts.forEach { m ->
                                        FilterChip(selected = minutes == m, onClick = {
                                            minutes = if (minutes == m) null else m
                                            scope.launch { p.scheduled?.let { s -> c.repo.setAdaptedMinutes(s.id, minutes) } }
                                        }, label = { Text("$m min") }, modifier = Modifier.padding(end = Spacing.s))
                                    }
                                }
                                Text("Adatto esercizi, serie e recuperi mantenendo le priorità del programma.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        item { RecoveryCard(p, checkIn != null) { nav.navigate(Routes.CHECKIN) } }
                    }
                }
            }
            item { WeekCard(schedule, today) { nav.navigate(Routes.CALENDAR) } }
            nutritionTargets?.let { t ->
                item {
                    SectionCard(title = "Nutrizione", onClick = { nav.navigate(Routes.NUTRITION) }) {
                        Text("Obiettivo indicativo: ${t.kcal} kcal · ${t.proteinG} g proteine · ${fmtNum(t.waterMl / 1000.0)} L acqua")
                        TextButton(onClick = { nav.navigate(Routes.NUTRITION) }) { Text("Apri il diario") }
                    }
                }
            }
            item {
                SectionCard(title = "Chiedi al coach", onClick = { nav.navigate(Routes.COACH) }) {
                    Text("“Cosa devo fare oggi?”, “Quanto peso devo usare?”, “Ho solo 30 minuti”…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun WorkoutCard(nav: NavHostController, p: TodayPlan, canStart: Boolean, onStart: () -> Unit) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    val minutes = p.template.copy(exercises = p.exercises).estimatedMinutes()
    val muscles = p.exercises.flatMap { lib[it.exerciseId]?.primaryMuscles.orEmpty() }.distinct()
    SectionCard {
        Text(if (p.isToday) "Allenamento di oggi" else "Prossimo allenamento" + (p.scheduled?.let { " · " + fmtDay(it.epochDay) } ?: ""),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(p.template.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${p.exercises.size} esercizi · circa $minutes min" + (p.weekPlan?.let { " · settimana ${it.week}" } ?: ""))
        if (p.weekPlan?.phase == WeekPhase.DELOAD) InfoBanner("Settimana di scarico: meno serie e carichi più leggeri per recuperare.")
        if (muscles.isNotEmpty()) Text("Muscoli principali: " + muscles.take(6).joinToString { it.labelIt }, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(Spacing.s))
        p.exercises.forEach { pe ->
            val ex = lib[pe.exerciseId]
            val rec = p.recommendations[pe.exerciseId]
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ex?.nameIt ?: pe.exerciseId, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text("${pe.sets}×${pe.repMin}-${pe.repMax}" + (rec?.weightKg?.let { " · ${fmtKg(it)}" } ?: ""), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(Spacing.m))
        Button(
            onClick = onStart, enabled = canStart && p.exercises.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { contentDescription = "Inizia allenamento ${p.template.name}" },
        ) {
            Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(Spacing.s))
            Text("INIZIA ALLENAMENTO", style = MaterialTheme.typography.titleMedium)
        }
        TextButton(onClick = { nav.navigate(Routes.PROGRAM) }) { Text("Perché questi esercizi?") }
    }
}

@Composable
private fun RecoveryCard(p: TodayPlan, hasCheckIn: Boolean, openCheckIn: () -> Unit) {
    SectionCard(title = "Recupero", onClick = openCheckIn) {
        val r = p.recovery
        Text(r.labelIt + (r.score?.let { " · $it/100" } ?: ""), style = MaterialTheme.typography.titleMedium)
        r.explanation.take(3).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        if (r.readiness == Readiness.HIGH_FATIGUE) Text("Oggi volume ridotto e niente aumenti di carico.", color = MaterialTheme.colorScheme.tertiary)
        OutlinedButton(onClick = openCheckIn, modifier = Modifier.fillMaxWidth()) { Text(if (hasCheckIn) "Modifica il check-in di oggi" else "Fai il check-in (30 secondi)") }
    }
}

@Composable
private fun WeekCard(schedule: List<ScheduledSessionEntity>, today: Long, open: () -> Unit) {
    val monday = com.fitpilot.engine.analytics.AnalyticsEngine.weekStart(today)
    val week = schedule.filter { it.epochDay in monday..(monday + 6) }
    SectionCard(title = "Questa settimana", onClick = open) {
        if (week.isEmpty()) Text("Nessuna seduta pianificata questa settimana.")
        else {
            val done = week.count { it.status == SessionStatus.COMPLETED.name }
            Text("$done di ${week.size} sedute completate", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { done.toFloat() / week.size }, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s))
            week.sortedBy { it.epochDay }.forEach { s ->
                val label = when (s.status) {
                    SessionStatus.COMPLETED.name -> "✓ completata"; SessionStatus.MISSED.name -> "saltata"; SessionStatus.SKIPPED.name -> "annullata"
                    else -> if (s.epochDay == today) "oggi" else "pianificata"
                }
                Text("${fmtDay(s.epochDay)} — $label", style = MaterialTheme.typography.bodyMedium)
            }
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

    Scaffold(topBar = { AppTopBar("Check-in di oggi", onBack = { nav.popBackStack() }) }) { padding ->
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
                            FilterChip(minutes == m, { minutes = if (minutes == m) null else m }, { Text("$m min") }, Modifier.padding(end = Spacing.s))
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
                        if (safety?.messages.isNullOrEmpty()) nav.popBackStack()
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
