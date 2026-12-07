package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.theme.FitIcons

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.ProfileBundle
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Registers every destination of the Profile area. */
fun NavGraphBuilder.profileGraph(nav: NavHostController) {
    composable(Routes.PROFILE) { ProfileScreen(nav) }
    composable(Routes.PROFILE_EDIT) { ProfileEditScreen(nav) }
    composable(Routes.GYMS) { GymsScreen(nav) }
    composable(Routes.SETTINGS) { SettingsScreen(nav) }
    composable(Routes.DATA) { DataScreen(nav) }
    composable(Routes.CALCULATORS) { CalculatorsScreen(nav) }
    composable(Routes.HEALTH) { HealthScreen(nav) }
    composable(Routes.COACH_SETTINGS) { CoachSettingsScreen(nav) }
    composable(Routes.PRIVACY) { PrivacyScreen(nav) }
    composable(Routes.ABOUT) { AboutScreen(nav) }
}

private data class Entry(val route: String, val title: String, val subtitle: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val ENTRIES = listOf(
    Entry(Routes.COACH, "Coach", "Domande e spiegazioni sul tuo allenamento", com.fitpilot.ai.ui.theme.FitIcons.Coach),
    Entry(Routes.NUTRITION, "Alimentazione", "Diario alimentare, ricette e lista della spesa", com.fitpilot.ai.ui.theme.FitIcons.Flame),
    Entry(Routes.PROFILE_EDIT, "Modifica profilo", "Dati personali, obiettivi, giorni, limitazioni", com.fitpilot.ai.ui.theme.FitIcons.Profile),
    Entry(Routes.GYMS, "Palestre e attrezzatura", "Attrezzi disponibili, dischi e incrementi di carico", com.fitpilot.ai.ui.theme.FitIcons.Dumbbell),
    Entry(Routes.CALCULATORS, "Calcolatori", "Dischi, riscaldamento, 1RM e carichi per ripetizioni", com.fitpilot.ai.ui.theme.FitIcons.Calculator),
    Entry(Routes.SETTINGS, "Impostazioni", "Tema, notifiche, recupero, promemoria", com.fitpilot.ai.ui.theme.FitIcons.Settings),
    Entry(Routes.COACH_SETTINGS, "Coach AI esterno", "Fornitore opzionale, chiave API e consenso", com.fitpilot.ai.ui.theme.FitIcons.Coach),
    Entry(Routes.HEALTH, "Health Connect", "Peso, passi, sonno e allenamenti dal telefono", com.fitpilot.ai.ui.theme.FitIcons.Heart),
    Entry(Routes.DATA, "Backup ed esportazione", "Backup, ripristino, CSV, calendario, eliminazione dati", com.fitpilot.ai.ui.theme.FitIcons.Download),
    Entry(Routes.PRIVACY, "Privacy", "Come vengono trattati i tuoi dati", com.fitpilot.ai.ui.theme.FitIcons.Lock),
    Entry(Routes.ABOUT, "Informazioni e licenze", "Versione, licenze, avvertenze", com.fitpilot.ai.ui.theme.FitIcons.Info),
)

/** Kind of regeneration offered after a change to vacation or home mode. */
private enum class RegenReason { VACATION, HOME }

@Composable
fun ProfileScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val settings = rememberSettings()
    val scope = rememberCoroutineScope()
    val profiles by remember { c.db.profiles().observeAll() }.collectAsState(initial = emptyList())
    val entity by remember(pid) { c.db.profiles().observe(pid) }.collectAsState(initial = null)
    val goals by remember(pid) { c.db.profiles().observeGoals(pid) }.collectAsState(initial = emptyList())
    val measures by remember(pid) { c.db.tracking().observeMeasurements(pid) }.collectAsState(initial = emptyList())
    val bundle by produceState<ProfileBundle?>(null, pid, entity, goals, settings.homeMode) { value = c.repo.loadBundle(pid) }
    val today = remember { c.repo.today() }
    var confirmNewProfile by remember { mutableStateOf(false) }
    var switchTo by remember { mutableStateOf<Long?>(null) }
    var regen by remember { mutableStateOf<RegenReason?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    val onVacation = settings.vacationUntilEpochDay >= today
    val currentWeight = measures.lastOrNull { it.type == MeasureType.WEIGHT.name }?.value

    Scaffold(topBar = { AppTopBar("Profilo e impostazioni", onBack = { nav.back() }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                val b = bundle
                if (b == null) LoadingBox()
                else SectionCard(title = b.profile.name.ifBlank { "Profilo" }, onClick = { nav.go(Routes.PROFILE_EDIT) }) {
                    val p = b.profile
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        StatTile("Età", "${p.age} anni", Modifier.weight(1f))
                        StatTile("Altezza", "${fmtNum(p.heightCm, 0)} cm", Modifier.weight(1f))
                        StatTile("Peso attuale", (currentWeight ?: p.weightKg)?.let { fmtNum(it, 1) + " kg" } ?: "—", Modifier.weight(1f),
                            hint = if (currentWeight == null) "dal profilo" else "ultima pesata")
                    }
                    Text("Obiettivi", style = MaterialTheme.typography.titleSmall)
                    p.goals.sortedBy { it.priority }.forEach { g ->
                        val prio = when (g.priority) { 1 -> "Principale"; 2 -> "Secondario"; else -> "Terziario" }
                        Text("$prio: ${g.goal.labelIt}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("Esperienza: ${p.experience.labelIt}", style = MaterialTheme.typography.bodyMedium)
                    Text("${p.daysPerWeek} giorni a settimana · ${p.sessionMinutes} minuti a seduta", style = MaterialTheme.typography.bodyMedium)
                    Text("Palestra attiva: ${b.gym.name}" + if (settings.homeMode) " (modalità casa)" else "", style = MaterialTheme.typography.bodyMedium)
                    if (p.activeLimitations.isNotEmpty()) Text(
                        "Limitazioni: " + p.activeLimitations.joinToString { "${it.area.labelIt} ${it.side.labelIt} (${it.severity.labelIt.lowercase()})" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { nav.go(Routes.PROFILE_EDIT) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(FitIcons.Edit, contentDescription = null); Spacer(Modifier.width(Spacing.s)); Text("Modifica profilo")
                    }
                }
            }

            item {
                SectionCard(title = "Modalità vacanza") {
                    Text(
                        "Durante la vacanza le sessioni non svolte non vengono contate come saltate e la progressione non viene penalizzata. " +
                            "Al rientro puoi rigenerare il calendario a partire dal giorno dopo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        if (onVacation) "Attiva fino a ${fmtDay(settings.vacationUntilEpochDay, "EEEE d MMMM")}" else "Non attiva",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    SegmentedChoice(
                        options = listOf("Disattiva", "7 giorni", "14 giorni"),
                        selected = if (!onVacation) 0 else if (settings.vacationUntilEpochDay - today <= 7) 1 else 2,
                        onSelect = { i ->
                            if (working) return@SegmentedChoice
                            working = true
                            scope.launch {
                                val until = when (i) { 1 -> today + 7; 2 -> today + 14; else -> 0L }
                                c.settings.update { it.copy(vacationUntilEpochDay = until) }
                                val msgs = runCatching { c.repo.refreshSchedule(pid) }.getOrDefault(emptyList())
                                if (msgs.isNotEmpty()) { message = msgs.joinToString("\n") }
                                working = false
                                regen = RegenReason.VACATION
                            }
                        },
                    )
                }
            }

            item {
                SectionCard(title = "Modalità casa") {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Allenati a casa", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = settings.homeMode, enabled = !working, onCheckedChange = { on ->
                            scope.launch {
                                c.settings.update { it.copy(homeMode = on) }
                                regen = RegenReason.HOME
                            }
                        })
                    }
                    Text(
                        "Con la modalità casa il programma usa solo l'attrezzatura di base (corpo libero, tappetino, manubri, elastici, corda, step) " +
                            "presente anche nella palestra attiva. Per applicarla agli allenamenti futuri va rigenerato il programma.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            item {
                SectionCard(title = "Profili") {
                    profiles.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable(role = Role.RadioButton) { if (p.id != pid) { switchTo = p.id } },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = p.id == pid, onClick = null)
                            Spacer(Modifier.width(Spacing.s))
                            Text(p.name.ifBlank { "Profilo ${p.id}" } + if (p.id == pid) " (attivo)" else "", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    OutlinedButton(onClick = { confirmNewProfile = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(FitIcons.Plus, contentDescription = null); Spacer(Modifier.width(Spacing.s)); Text("Nuovo profilo")
                    }
                }
            }

            item {
                Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    ENTRIES.forEachIndexed { i, e ->
                        ListItem(
                            leadingContent = { Icon(e.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            headlineContent = { Text(e.title, style = MaterialTheme.typography.titleSmall) },
                            supportingContent = { Text(e.subtitle, style = MaterialTheme.typography.bodySmall) },
                            trailingContent = { Icon(com.fitpilot.ai.ui.theme.FitIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                            modifier = Modifier.clickable { nav.go(e.route) },
                        )
                        if (i < ENTRIES.size - 1) HorizontalDivider(Modifier.padding(horizontal = Spacing.l), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }

    if (confirmNewProfile) ConfirmDialog(
        title = "Creare un nuovo profilo?",
        text = "Verrà avviata la configurazione guidata per un nuovo profilo. I profili esistenti e i loro dati restano salvati e potrai tornare a usarli da questa schermata.",
        confirm = "Continua",
        onConfirm = {
            confirmNewProfile = false
            scope.launch { c.settings.update { it.copy(activeProfileId = 0) } }
        },
        onDismiss = { confirmNewProfile = false },
    )

    switchTo?.let { id ->
        val name = profiles.firstOrNull { it.id == id }?.name.orEmpty()
        ConfirmDialog(
            title = "Cambiare profilo?",
            text = "Il profilo attivo diventerà \"${name.ifBlank { "Profilo $id" }}\". Programma, storico e impostazioni del coach seguiranno il profilo scelto.",
            confirm = "Cambia",
            onConfirm = {
                switchTo = null
                scope.launch { c.settings.update { it.copy(activeProfileId = id) } }
            },
            onDismiss = { switchTo = null },
        )
    }

    regen?.let { reason ->
        val text = when (reason) {
            RegenReason.VACATION -> if (settings.vacationUntilEpochDay >= today)
                "Vuoi rigenerare il programma in modo che riparta il giorno dopo la vacanza (${fmtDay(settings.vacationUntilEpochDay + 1, "d MMMM")})? Storico e progressi restano invariati."
            else "Vuoi rigenerare il programma a partire da oggi? Storico e progressi restano invariati."
            RegenReason.HOME -> "Vuoi rigenerare il programma con l'attrezzatura " + (if (settings.homeMode) "di casa" else "della palestra") +
                "? Storico e progressi restano invariati; gli esercizi compatibili vengono mantenuti."
        }
        ConfirmDialog(
            title = "Rigenerare il programma?",
            text = text,
            confirm = "Rigenera", dismiss = "Non ora",
            onConfirm = {
                regen = null
                working = true
                scope.launch {
                    val weeks = c.db.programs().active(pid)?.weeks?.takeIf { it > 0 } ?: 8
                    val s = c.settings.current()
                    val start = if (reason == RegenReason.VACATION && s.vacationUntilEpochDay >= c.repo.today()) s.vacationUntilEpochDay + 1 else c.repo.today()
                    message = runCatching { c.repo.generateProgram(pid, weeks, startDay = start) }
                        .fold({ "Programma rigenerato." }, { "Non è stato possibile rigenerare il programma." })
                    working = false
                }
            },
            onDismiss = { regen = null },
        )
    }

    message?.let { m ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
}
