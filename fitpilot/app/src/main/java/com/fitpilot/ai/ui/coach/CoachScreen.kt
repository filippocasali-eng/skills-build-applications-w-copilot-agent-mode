package com.fitpilot.ai.ui.coach

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.fitpilot.ai.data.CoachProvider
import com.fitpilot.ai.data.db.CoachMessageEntity
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.BannerTone
import com.fitpilot.ai.ui.components.ConfirmDialog
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.FlowRowCompat
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.ItLocale
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.coach.CoachAction
import com.fitpilot.engine.coach.CoachActionType
import com.fitpilot.engine.schedule.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Registers the Coach tab. */
fun NavGraphBuilder.coachGraph(nav: NavHostController) {
    composable(Routes.COACH) { CoachScreen(nav) }
}

/**
 * Suggested questions. Each text was checked against the keyword rules of LocalCoach.parse so that it reaches the
 * intended intent (e.g. "panca piana con bilanciere" is the exact library name, needed for the exercise lookup).
 */
private val SUGGESTIONS = listOf(
    "Cosa devo fare oggi?",                                       // TODAY_WORKOUT ("oggi")
    "Perché questi esercizi?",                                    // WHY_EXERCISES ("perche questi")
    "Quanto peso devo usare nella panca piana con bilanciere?",   // HOW_MUCH_WEIGHT ("quanto peso") + exercise
    "Perché non aumento il carico?",                              // WHY_NO_INCREASE ("perche non aument")
    "Ho solo 30 minuti",                                          // SHORT_TIME ("solo \\d+ minut")
    "Ho saltato un allenamento",                                  // MISSED_SESSION ("saltato")
    "Come sto andando con i progressi?",                          // PROGRESS ("come sto andando")
    "Quali muscoli sto trascurando?",                             // NEGLECTED_MUSCLES ("trascur")
    "Sto andando bene con la ricomposizione?",                    // RECOMPOSITION ("ricomposizione")
    "Ho dolore alla spalla",                                      // PAIN ("dolore")
)

private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM HH:mm", ItLocale)

private fun sourceLabel(source: String): String = when (source) {
    "LOCAL" -> "Coach locale"
    "USER" -> "Tu"
    else -> runCatching { CoachProvider.valueOf(source).labelIt + " (AI esterna)" }.getOrDefault(source)
}

private fun confirmText(a: CoachAction): String = when (a.type) {
    CoachActionType.ADAPT_DURATION -> "La prossima sessione pianificata verrà adattata a ${a.minutes ?: "?"} minuti, mantenendo gli esercizi principali e riducendo gli accessori. La troverai nella schermata Oggi."
    CoachActionType.RESCHEDULE_MISSED -> "Le sessioni passate non svolte verranno segnate come saltate e le prossime sessioni scorreranno di conseguenza. Lo storico degli allenamenti non viene modificato."
    CoachActionType.SWAP_EXERCISE -> "Si aprirà la scheda dell'esercizio con le alternative. La sostituzione vera e propria si fa durante l'allenamento, dalla modalità allenamento."
    CoachActionType.START_WORKOUT -> "Vuoi iniziare l'allenamento adesso?"
    CoachActionType.OPEN_CHECKIN -> "Vuoi aprire il check-in di oggi?"
    CoachActionType.OPEN_NUTRITION -> "Vuoi aprire la sezione nutrizione?"
}

@Composable
fun CoachScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val settings = rememberSettings()
    val scope = rememberCoroutineScope()
    val messagesFlow = remember(pid) { c.db.coach().observe(pid) }
    val messages by messagesFlow.collectAsState(initial = emptyList())
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    var useGenerative by rememberSaveable { mutableStateOf(true) }
    var pendingAction by remember { mutableStateOf<CoachAction?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val generativeAvailable = settings.coachProvider != CoachProvider.NONE && settings.coachConsent

    // Item count of the LazyColumn below (banner, optional toggle, optional empty state, messages, progress, warning).
    val itemCount = 1 + (if (generativeAvailable) 1 else 0) + (if (messages.isEmpty() && !busy) 1 else 0) +
        messages.size + (if (busy) 1 else 0) + (if (warning != null) 1 else 0)
    LaunchedEffect(messages.size, busy, warning) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(itemCount - 1)
    }

    fun send(text: String) {
        val q = text.trim()
        if (q.isEmpty() || busy || pid <= 0) return
        busy = true
        warning = null
        input = ""
        val generative = generativeAvailable && useGenerative
        scope.launch {
            val res = runCatching { withContext(Dispatchers.Default) { c.coach.ask(pid, q, generative) } }
            warning = res.getOrNull()?.warning ?: if (res.isFailure) "Non è stato possibile ottenere una risposta. Riprova." else null
            busy = false
        }
    }

    fun goToday() {
        nav.go(Routes.TODAY) {
            popUpTo(nav.graph.findStartDestination().id)
            launchSingleTop = true
        }
    }

    fun execute(a: CoachAction) {
        when (a.type) {
            CoachActionType.ADAPT_DURATION -> scope.launch {
                val minutes = a.minutes
                if (minutes == null) { info = "Durata non indicata: azione non applicabile."; return@launch }
                val program = c.db.programs().active(pid)
                val today = c.repo.today()
                val next = program?.let { p ->
                    c.db.programs().scheduled(p.id).firstOrNull { it.status == SessionStatus.PLANNED.name && it.epochDay >= today }
                }
                if (next == null) {
                    info = "Non c'è una sessione pianificata da adattare."
                } else {
                    c.repo.setAdaptedMinutes(next.id, minutes)
                    goToday()
                }
            }
            CoachActionType.RESCHEDULE_MISSED -> scope.launch {
                val msgs = runCatching { c.repo.refreshSchedule(pid) }.getOrElse { listOf("Non è stato possibile aggiornare il calendario.") }
                info = if (msgs.isEmpty()) "Il calendario è già aggiornato: nessuna sessione da riorganizzare." else msgs.joinToString("\n")
            }
            CoachActionType.SWAP_EXERCISE -> {
                val id = a.exerciseId
                if (id == null) { info = "Esercizio non indicato." } else { nav.go(Routes.exerciseDetail(id)) }
            }
            CoachActionType.START_WORKOUT -> nav.go(Routes.ACTIVE_WORKOUT)
            CoachActionType.OPEN_CHECKIN -> nav.go(Routes.CHECKIN)
            CoachActionType.OPEN_NUTRITION -> nav.go(Routes.NUTRITION)
        }
    }

    Scaffold(
        topBar = {
            AppTopBar("Coach", actions = {
                if (messages.isNotEmpty()) IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Cancella conversazione")
                }
            })
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))) {
                Column(Modifier.fillMaxWidth().padding(vertical = Spacing.s)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = Spacing.l),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        items(SUGGESTIONS) { s ->
                            SuggestionChip(onClick = { send(s) }, label = { Text(s) }, enabled = !busy)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it.take(1000) },
                            placeholder = { Text("Scrivi una domanda…") },
                            modifier = Modifier.weight(1f),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { send(input) }),
                        )
                        Spacer(Modifier.width(Spacing.s))
                        FilledIconButton(onClick = { send(input) }, enabled = !busy && input.isNotBlank(), modifier = Modifier.size(52.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Invia")
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                InfoBanner("Il coach non è un professionista sanitario. Le risposte si basano sui tuoi dati e su regole di allenamento generali: per dolore o problemi di salute rivolgiti a un medico.", BannerTone.INFO)
            }
            if (generativeAvailable) item {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Usa coach AI esterno", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${settings.coachProvider.labelIt} (${settings.coachProvider.host}). Riceve solo un contesto ridotto. " +
                                "Le domande su dolore e sicurezza ricevono sempre la risposta del coach locale.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = useGenerative, onCheckedChange = { useGenerative = it },
                        modifier = Modifier.semantics { contentDescription = "Usa coach AI esterno" })
                }
            }
            if (messages.isEmpty() && !busy) item {
                EmptyState(
                    "Chiedi al tuo coach",
                    "Tocca una domanda suggerita qui sotto o scrivi la tua. Il coach usa i tuoi dati reali: programma, storico, check-in, misure e nutrizione.",
                )
            }
            items(messages, key = { it.id }) { m ->
                MessageBubble(m, actions = if (m.fromUser) emptyList() else c.coach.actionsOf(m), onAction = { a ->
                    if (a.requiresConfirmation) { pendingAction = a } else { execute(a) }
                })
            }
            if (busy) item {
                Column(Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Il coach sta rispondendo…", style = MaterialTheme.typography.bodySmall)
                }
            }
            warning?.let { w -> item { InfoBanner(w, BannerTone.WARNING) } }
        }
    }

    pendingAction?.let { a ->
        ConfirmDialog(
            title = a.label,
            text = confirmText(a),
            confirm = "Conferma",
            onConfirm = { pendingAction = null; execute(a) },
            onDismiss = { pendingAction = null },
        )
    }
    info?.let { msg ->
        AlertDialog(
            onDismissRequest = { info = null },
            title = { Text("Coach") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { info = null }) { Text("OK") } },
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = "Cancellare la conversazione?",
            text = "Tutti i messaggi con il coach di questo profilo verranno eliminati. I tuoi dati di allenamento non vengono toccati.",
            confirm = "Cancella", destructive = true,
            onConfirm = {
                confirmClear = false
                warning = null
                scope.launch { c.coach.clear(pid) }
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun MessageBubble(m: CoachMessageEntity, actions: List<CoachAction>, onAction: (CoachAction) -> Unit) {
    val time = remember(m.createdAt) { Instant.ofEpochMilli(m.createdAt).atZone(ZoneId.systemDefault()).format(timeFmt) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start) {
        Text(
            (if (m.fromUser) "Tu" else sourceLabel(m.source)) + " · " + time,
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            color = if (m.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (m.fromUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            Text(m.text, Modifier.padding(Spacing.m), style = MaterialTheme.typography.bodyMedium)
        }
        if (actions.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xs))
            FlowRowCompat {
                actions.forEach { a ->
                    FilledTonalButton(onClick = { onAction(a) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(a.label) }
                }
            }
        }
    }
}
