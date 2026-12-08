package com.fitpilot.ai.ui.workouts

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.FitIcons
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.*
import kotlinx.coroutines.launch

/** A goal as offered in the wizard: what it is for, in a few words, and the exercise whose picture illustrates it. */
private data class GoalOption(val goal: Goal, val title: String, val line: String, val pictureOf: String)

private val MAIN_GOALS = listOf(
    GoalOption(Goal.STRENGTH, "Forza", "Carichi alti, poche ripetizioni", "barbell_back_squat"),
    GoalOption(Goal.HYPERTROPHY, "Massa muscolare", "Più muscolo, volume medio-alto", "dumbbell_curl"),
    GoalOption(Goal.FAT_LOSS, "Dimagrimento", "Pesi + cardio, preservi il muscolo", "mountain_climber"),
    GoalOption(Goal.MUSCULAR_ENDURANCE, "Resistenza", "Più ripetizioni, recuperi brevi", "kettlebell_swing"),
    GoalOption(Goal.DEFINITION, "Tonificazione", "Definizione e forma", "dumbbell_lateral_raise"),
    GoalOption(Goal.GENERAL_FITNESS, "Forma fisica", "Equilibrio tra forza e salute", "push_up"),
    GoalOption(Goal.MOBILITY, "Mobilità", "Articolazioni più libere", "worlds_greatest_stretch"),
    GoalOption(Goal.RETURN_TO_TRAINING, "Ripartenza", "Rientro graduale dopo una pausa", "treadmill_incline_walk"),
)
private val OTHER_GOALS = listOf(Goal.RECOMPOSITION, Goal.ATHLETIC, Goal.LONGEVITY, Goal.MAINTENANCE)

/** Where the user trains: decides which equipment the plan may use. */
internal enum class Place(val label: String, val gymName: String, val equipment: Set<Equipment>) {
    GYM("Palestra", "Palestra", Equipment.COMMERCIAL_GYM),
    HOME("Casa", "Casa", Equipment.HOME_BASIC),
    BODYWEIGHT("Corpo libero", "Corpo libero", Equipment.TRAVEL);

    companion object {
        /** Gym-type equipment (bar, machines or cables) means a gym; dumbbells without them a home setup; else body weight. */
        fun of(eq: Set<Equipment>): Place = when {
            Equipment.BARBELL in eq || Equipment.MACHINE in eq || Equipment.CABLE in eq -> GYM
            Equipment.DUMBBELL in eq || Equipment.KETTLEBELL in eq -> HOME
            else -> BODYWEIGHT
        }
    }
}

/** Days of the week used when the number of sessions changes (Monday = 1): spread out, with rest days in between. */
internal fun defaultDays(n: Int): Set<Int> = when (n) {
    1 -> setOf(3); 2 -> setOf(1, 4); 3 -> setOf(1, 3, 5); 4 -> setOf(1, 2, 4, 5); 5 -> setOf(1, 2, 3, 4, 5); 6 -> setOf(1, 2, 3, 4, 5, 6)
    else -> (1..7).toSet()
}

/**
 * "Nuovo piano": choose a goal, say how much time you have, and the plan is generated automatically (deterministic
 * engine, same rules as onboarding) and shown day by day with pictures. Three steps, each on one screen.
 */
@Composable
fun PlanWizardScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val draft by produceState<com.fitpilot.ai.data.ProfileDraft?>(null, pid) { value = c.repo.draftOf(pid) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var goal by rememberSaveable { mutableStateOf<Goal?>(null) }
    var days by rememberSaveable { mutableIntStateOf(3) }
    var minutes by rememberSaveable { mutableIntStateOf(60) }
    var weeks by rememberSaveable { mutableIntStateOf(8) }
    var level by rememberSaveable { mutableStateOf(Experience.BEGINNER) }
    var cardio by rememberSaveable { mutableStateOf(false) }
    val currentGym by produceState<Gym?>(null, pid) { value = c.repo.loadBundle(pid)?.gym }
    var place by rememberSaveable { mutableStateOf<Place?>(null) }
    LaunchedEffect(currentGym) { val g = currentGym; if (place == null && g != null) place = Place.of(g.equipment) }
    var initialised by rememberSaveable { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<List<WorkoutTemplate>?>(null) }
    var programName by remember { mutableStateOf("") }

    LaunchedEffect(draft) {
        val d = draft ?: return@LaunchedEffect
        if (initialised) return@LaunchedEffect
        goal = d.goals.minByOrNull { it.priority }?.goal
        days = d.daysPerWeek.coerceIn(1, 6); minutes = d.sessionMinutes; weeks = d.programWeeks.takeIf { it in setOf(4, 8, 12) } ?: 8
        level = d.experience; cardio = d.includeCardio
        initialised = true
    }

    fun create() {
        val d = draft ?: return
        val g = goal ?: return
        working = true; error = null
        scope.launch {
            val newDraft = d.copy(
                goals = listOf(GoalPriority(g, 1)) + d.goals.filter { it.goal != g && it.priority > 1 }.take(1).map { it.copy(priority = 2) },
                daysPerWeek = days,
                preferredDays = if (d.preferredDays.size == days) d.preferredDays else defaultDays(days),
                sessionMinutes = minutes, programWeeks = weeks, experience = level, includeCardio = cardio,
            )
            val where = place
            val r = runCatching {
                // Switch the active gym first, so the plan is generated with the equipment of the chosen place.
                if (where != null && currentGym?.let { Place.of(it.equipment) } != where)
                    c.repo.activateGymWhere(pid, { Place.of(it) == where }, where.gymName, where.equipment)
                c.repo.updateProfile(pid, newDraft, regenerate = true)
                val p = c.db.programs().active(pid) ?: error("no program")
                programName = p.name
                c.db.programs().templates(p.id).map { c.repo.templateOf(it) }
            }
            working = false
            r.onSuccess { result = it; step = 2 }.onFailure { error = "Non è stato possibile creare il piano. Riprova." }
        }
    }

    Scaffold(
        topBar = { AppTopBar(if (step == 2) "Il tuo piano" else "Nuovo piano · passo ${step + 1} di 3", onBack = { if (step == 1) step = 0 else nav.back() }) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                    when (step) {
                        0 -> Button({ step = 1 }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = goal != null, shape = RoundedCornerShape(20.dp)) {
                            Text("Avanti", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.width(6.dp)); Icon(FitIcons.ChevronRight, null)
                        }
                        1 -> Button({ create() }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !working && draft != null, shape = RoundedCornerShape(20.dp)) {
                            if (working) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Icon(FitIcons.Check, null)
                            Spacer(Modifier.width(Spacing.s)); Text("Crea il mio piano", style = MaterialTheme.typography.titleMedium)
                        }
                        else -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            OutlinedButton({ nav.go(Routes.PROGRAM) { popUpTo(Routes.WORKOUTS) } }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Dettagli") }
                            Button({ nav.backTo(Routes.TODAY, false) }, Modifier.weight(1f).heightIn(min = 56.dp), shape = RoundedCornerShape(20.dp)) {
                                Icon(FitIcons.Play, null); Spacer(Modifier.width(6.dp)); Text("Vai a Oggi")
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).padding(horizontal = Spacing.l)) {
            when (step) {
                0 -> GoalStep(goal) { goal = it; if (it == Goal.FAT_LOSS || it == Goal.MUSCULAR_ENDURANCE || it == Goal.RECOMPOSITION) cardio = true }
                1 -> TimeStep(place, { place = it }, days, { days = it }, minutes, { minutes = it }, weeks, { weeks = it }, level, { level = it }, cardio, { cardio = it })
                else -> ResultStep(programName, goal, result.orEmpty(), days, minutes)
            }
        }
    }
}

@Composable
private fun GoalStep(selected: Goal?, onSelect: (Goal) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text("Qual è il tuo obiettivo?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Spacing.s).semantics { heading() })
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            MAIN_GOALS.chunked(2).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    row.forEach { o -> GoalCard(o, selected == o.goal, Modifier.weight(1f).fillMaxHeight()) { onSelect(o.goal) } }
                }
            }
        }
        Text("Altri obiettivi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRowCompat {
            OTHER_GOALS.forEach { g ->
                FilterChip(selected == g, { onSelect(g) }, { Text(g.labelIt) }, Modifier.padding(end = Spacing.s).heightIn(min = 48.dp))
            }
        }
        Spacer(Modifier.height(Spacing.xs))
    }
}

/** Picture card: the exercise picture fills the card, title and one line on a dark gradient for contrast. */
@Composable
private fun GoalCard(o: GoalOption, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick, shape = shape,
        border = if (selected) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.semantics { role = Role.RadioButton; this.selected = selected; contentDescription = "${o.title}: ${o.line}" },
    ) {
        Box {
            com.fitpilot.ai.ui.media.ExerciseTile(o.pictureOf, null, Modifier.fillMaxSize(), corner = 0.dp) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest))
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
            Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                Text(o.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(o.line, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f), maxLines = 2)
            }
            if (selected) Icon(FitIcons.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(2.dp))
        }
    }
}

@Composable
private fun TimeStep(
    place: Place?, onPlace: (Place) -> Unit,
    days: Int, onDays: (Int) -> Unit, minutes: Int, onMinutes: (Int) -> Unit, weeks: Int, onWeeks: (Int) -> Unit,
    level: Experience, onLevel: (Experience) -> Unit, cardio: Boolean, onCardio: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = Spacing.s, bottom = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Text("Quanto tempo hai?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Question(FitIcons.Dumbbell, "Dove ti alleni") {
            SegmentedChoice(Place.entries.map { it.label }, place?.ordinal ?: 0, { onPlace(Place.entries[it]) })
            Text(when (place ?: Place.GYM) {
                Place.GYM -> "Bilancieri, manubri, macchine e cavi."
                Place.HOME -> "Manubri, elastici, tappetino, corda e step."
                Place.BODYWEIGHT -> "Solo corpo libero, elastici e tappetino: ovunque, anche in viaggio."
            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Question(FitIcons.Calendar, "Allenamenti a settimana") {
            SegmentedChoice((2..6).map { "$it" }, days - 2, { onDays(it + 2) })
        }
        Question(FitIcons.Timer, "Durata di ogni allenamento") {
            SegmentedChoice(listOf(30, 45, 60, 75, 90).map { "$it′" }, listOf(30, 45, 60, 75, 90).indexOf(minutes).coerceAtLeast(0), { onMinutes(listOf(30, 45, 60, 75, 90)[it]) })
        }
        Question(FitIcons.Trophy, "Il tuo livello") {
            SegmentedChoice(listOf("Principiante", "Intermedio", "Avanzato"), level.ordinal, { onLevel(Experience.entries[it]) })
        }
        Question(FitIcons.History, "Durata del piano") {
            SegmentedChoice(listOf("4 settimane", "8 settimane", "12 settimane"), listOf(4, 8, 12).indexOf(weeks).coerceAtLeast(1), { onWeeks(listOf(4, 8, 12)[it]) })
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(FitIcons.Heart, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text("Aggiungi cardio", style = MaterialTheme.typography.titleSmall)
                Text("Consigliato per dimagrimento e resistenza", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(cardio, onCardio)
        }
    }
}

@Composable
private fun Question(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.s))
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        content()
    }
}

@Composable
private fun ResultStep(name: String, goal: Goal?, templates: List<WorkoutTemplate>, days: Int, minutes: Int) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.s), contentPadding = PaddingValues(vertical = Spacing.s)) {
        item {
            Column {
                Text(name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text("${goal?.labelIt ?: ""} · $days allenamenti a settimana · circa $minutes min", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Pronto: lo trovi in Oggi, giorno per giorno. Carichi e progressioni si adattano a quello che registri.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
        items(templates) { t ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${t.exercises.size} esercizi · ${DurationEstimator.minutes(t.exercises)} min", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        t.exercises.take(5).forEach { pe ->
                            Box(Modifier.weight(1f).aspectRatio(1f)) {
                                com.fitpilot.ai.ui.media.ExerciseTile(pe.exerciseId, lib[pe.exerciseId]?.pattern, Modifier.fillMaxSize(), corner = 12.dp)
                            }
                        }
                        repeat(5 - t.exercises.take(5).size) { Spacer(Modifier.weight(1f)) }
                    }
                    Text(t.exercises.joinToString(" · ") { lib[it.exerciseId]?.nameIt ?: it.exerciseId }, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
        }
    }
}
