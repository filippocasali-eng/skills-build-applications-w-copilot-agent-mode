package com.fitpilot.ai.ui.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitpilot.ai.data.ProfileDraft
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.*
import kotlinx.coroutines.launch

private val DAY_LABELS = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")

private enum class GymKind(val label: String, val equipment: Set<Equipment>) {
    COMMERCIAL("Palestra commerciale", Equipment.COMMERCIAL_GYM),
    HOME("Casa (manubri, elastici, tappetino)", Equipment.HOME_BASIC),
    TRAVEL("Viaggio / corpo libero", Equipment.TRAVEL),
}

/**
 * First-launch setup (target < 3 minutes, no account, works offline). If a private preset was bundled in the APK
 * (assets/profile_preset.json, never committed to the repository) its values prefill the form and must be confirmed.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val c = rememberContainer()
    val scope = rememberCoroutineScope()
    val preset = remember { c.repo.readPreset() }
    var d by remember { mutableStateOf(preset ?: ProfileDraft()) }
    var step by remember { mutableIntStateOf(0) }
    var gymKind by remember { mutableStateOf(GymKind.COMMERCIAL) }
    var experienceConfirmed by remember { mutableStateOf(preset == null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // At most 4 screens: who you are, goals, when and where, limits + summary.
    val steps = 4

    Scaffold(
        topBar = {
            Column {
                AppTopBar("Configurazione ${step + 1} di $steps", onBack = if (step > 0) ({ step-- }) else null)
                LinearProgressIndicator(progress = { (step + 1f) / steps }, modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l).height(4.dp),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.l)) {
                    error?.let { InfoBanner(it, BannerTone.WARNING); Spacer(Modifier.height(Spacing.s)) }
                    Button(
                        onClick = {
                            error = validate(step, d, experienceConfirmed)
                            if (error != null) return@Button
                            if (step < steps - 1) step++ else {
                                busy = true
                                scope.launch {
                                    runCatching { c.repo.createProfile(d.copy(equipment = gymKind.equipment)) }
                                        .onSuccess { onDone() }
                                        .onFailure { android.util.Log.w("FitPilot", "createProfile failed", it); error = "Non è stato possibile creare il profilo. Riprova." }
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    ) { Text(if (step < steps - 1) "Continua" else if (busy) "Creo il programma…" else "Crea il mio programma") }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            when (step) {
                0 -> { Welcome(preset != null); Basics(d) { d = it } }
                1 -> Goals(d) { d = it }
                2 -> {
                    Availability(d) { d = it }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ExperienceAndGym(d, gymKind, experienceConfirmed, preset != null, { d = it }, { gymKind = it }, { experienceConfirmed = it })
                }
                3 -> Limits(d) { d = it }
            }
        }
    }
}

private fun validate(step: Int, d: ProfileDraft, expConfirmed: Boolean): String? = when (step) {
    0 -> when {
        d.name.isBlank() -> "Inserisci un nome (resta solo su questo dispositivo)."
        d.age !in 14..99 -> "Età non valida (14–99)."
        d.heightCm !in 120.0..230.0 -> "Altezza non valida (120–230 cm)."
        d.weightKg !in 35.0..250.0 -> "Peso non valido (35–250 kg)."
        else -> null
    }
    1 -> if (d.goals.isEmpty()) "Scegli almeno un obiettivo." else null
    2 -> if (d.preferredDays.size < d.daysPerWeek) "Seleziona almeno ${d.daysPerWeek} giorni preferiti."
        else if (!expConfirmed) "Conferma il tuo livello di esperienza." else null
    else -> null
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })

@Composable
private fun Welcome(hasPreset: Boolean) {
    // Decorative intro image (only here, never in set logging): hidden from TalkBack.
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(com.fitpilot.ai.R.drawable.fp_welcome_equipment), contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 2f).clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)),
    )
    Text("FitPilot AI", style = MaterialTheme.typography.displayMedium, modifier = Modifier.semantics { heading() })
    Text("Il tuo coach di allenamento personale, offline e privato.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SectionCard {
        listOf(
            com.fitpilot.ai.ui.theme.FitIcons.Check to "Nessun account, nessun abbonamento, nessuna pubblicità.",
            com.fitpilot.ai.ui.theme.FitIcons.Profile to "I tuoi dati restano su questo dispositivo.",
            com.fitpilot.ai.ui.theme.FitIcons.Info to "Il programma è generato da regole trasparenti: ogni scelta è spiegata.",
            com.fitpilot.ai.ui.theme.FitIcons.Heart to "Non sostituisce il parere di un medico o di un professionista sanitario.",
        ).forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(Spacing.m))
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (hasPreset) InfoBanner("Ho precompilato il profilo con i dati preimpostati. Controllali e correggili nei prossimi passaggi.")
    Text("4 passaggi, circa 2 minuti.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Basics(d: ProfileDraft, set: (ProfileDraft) -> Unit) {
    Spacer(Modifier.height(Spacing.s))
    Title("Chi sei")
    OutlinedTextField(d.name, { set(d.copy(name = it.take(40))) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    SegmentedChoice(Sex.entries.map { it.labelIt }, Sex.entries.indexOf(d.sex), { set(d.copy(sex = Sex.entries[it])) })
    Text("Usato solo per stimare il fabbisogno calorico, non per decidere i carichi.", style = MaterialTheme.typography.bodySmall)
    Stepper("Età", "${d.age} anni", { set(d.copy(age = (d.age - 1).coerceAtLeast(14))) }, { set(d.copy(age = (d.age + 1).coerceAtMost(99))) })
    var h by remember { mutableStateOf(fmtNum(d.heightCm, 0)) }
    var w by remember { mutableStateOf(fmtNum(d.weightKg, 1)) }
    NumberField("Altezza", h, { h = it; it.toDoubleIt()?.let { v -> set(d.copy(heightCm = v)) } }, suffix = "cm", isError = h.toDoubleIt()?.let { it !in 120.0..230.0 } ?: true)
    NumberField("Peso attuale", w, { w = it; it.toDoubleIt()?.let { v -> set(d.copy(weightKg = v)) } }, suffix = "kg", isError = w.toDoubleIt()?.let { it !in 35.0..250.0 } ?: true)
    Text("Livello di attività fuori dalla palestra", style = MaterialTheme.typography.titleSmall)
    ActivityLevel.entries.forEach { a ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(d.activityLevel == a, role = Role.RadioButton) { set(d.copy(activityLevel = a)) },
            verticalAlignment = Alignment.CenterVertically) {
            RadioButton(d.activityLevel == a, onClick = null); Spacer(Modifier.width(Spacing.m))
            Text(a.labelIt)
        }
    }
}

@Composable
private fun Goals(d: ProfileDraft, set: (ProfileDraft) -> Unit) {
    Title("I tuoi obiettivi")
    Text("Tocca in ordine di importanza: il primo è l'obiettivo principale (massimo 4).", style = MaterialTheme.typography.bodyMedium)
    Goal.entries.forEach { g ->
        val idx = d.goals.sortedBy { it.priority }.indexOfFirst { it.goal == g }
        val selected = idx >= 0
        FilterChip(
            selected = selected,
            onClick = {
                val ordered = d.goals.sortedBy { it.priority }.map { it.goal }.toMutableList()
                if (selected) ordered.remove(g) else if (ordered.size < 4) ordered.add(g)
                set(d.copy(goals = ordered.mapIndexed { i, x -> GoalPriority(x, (i + 1).coerceAtMost(3)) }))
            },
            label = { Text(if (selected) "${idx + 1}. ${g.labelIt}" + if (idx == 0) " (principale)" else "" else g.labelIt) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(d.includeCardio, role = Role.Checkbox) { set(d.copy(includeCardio = it)) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(d.includeCardio, onCheckedChange = null); Spacer(Modifier.width(Spacing.m)); Text("Includi lavoro cardio")
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(d.includeMobility, role = Role.Checkbox) { set(d.copy(includeMobility = it)) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(d.includeMobility, onCheckedChange = null); Spacer(Modifier.width(Spacing.m)); Text("Includi mobilità")
    }
}

@Composable
private fun Availability(d: ProfileDraft, set: (ProfileDraft) -> Unit) {
    Title("Quanto tempo hai")
    Stepper("Allenamenti a settimana", "${d.daysPerWeek}", { set(d.copy(daysPerWeek = (d.daysPerWeek - 1).coerceAtLeast(1))) },
        { set(d.copy(daysPerWeek = (d.daysPerWeek + 1).coerceAtMost(6))) })
    Text("Giorni preferiti", style = MaterialTheme.typography.titleSmall)
    ChoiceChips((1..7).toList(), d.preferredDays, { DAY_LABELS[it - 1] }, { day ->
        set(d.copy(preferredDays = if (day in d.preferredDays) d.preferredDays - day else d.preferredDays + day))
    })
    Stepper("Durata di una seduta", "${d.sessionMinutes} min", { set(d.copy(sessionMinutes = (d.sessionMinutes - 5).coerceAtLeast(20))) },
        { set(d.copy(sessionMinutes = (d.sessionMinutes + 5).coerceAtMost(120))) })
    Text("Durata del blocco di allenamento", style = MaterialTheme.typography.titleSmall)
    val weeks = listOf(4, 6, 8, 12)
    SegmentedChoice(weeks.map { "$it sett." }, weeks.indexOf(d.programWeeks).coerceAtLeast(0), { set(d.copy(programWeeks = weeks[it])) })
}

@Composable
private fun ExperienceAndGym(
    d: ProfileDraft, gym: GymKind, confirmed: Boolean, fromPreset: Boolean,
    set: (ProfileDraft) -> Unit, setGym: (GymKind) -> Unit, setConfirmed: (Boolean) -> Unit,
) {
    Title("Esperienza e attrezzatura")
    if (fromPreset && !confirmed) InfoBanner("Il livello di esperienza è da confermare: sceglilo qui sotto.", BannerTone.WARNING)
    Experience.entries.forEach { e ->
        // The whole row is the target (label included), not only the 20dp radio circle.
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(d.experience == e && confirmed, role = Role.RadioButton) { set(d.copy(experience = e)); setConfirmed(true) },
            verticalAlignment = Alignment.CenterVertically) {
            RadioButton(d.experience == e && confirmed, onClick = null)
            Spacer(Modifier.width(Spacing.m)); Text(e.labelIt)
        }
    }
    Text("Dove ti alleni", style = MaterialTheme.typography.titleSmall)
    GymKind.entries.forEach { k ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(gym == k, role = Role.RadioButton) { setGym(k) }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(gym == k, onClick = null); Spacer(Modifier.width(Spacing.m)); Text(k.label)
        }
    }
    OutlinedTextField(d.gymName, { set(d.copy(gymName = it.take(40))) }, label = { Text("Nome della palestra") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Text("Potrai configurare attrezzi, incrementi dei pesi e più palestre dal Profilo.", style = MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(d.prefersMachines, role = Role.Checkbox) { set(d.copy(prefersMachines = it)) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(d.prefersMachines, onCheckedChange = null); Spacer(Modifier.width(Spacing.m)); Text("Preferisco i macchinari ai pesi liberi")
    }
}

@Composable
private fun Limits(d: ProfileDraft, set: (ProfileDraft) -> Unit) {
    Title("Limitazioni fisiche")
    Text("Segnala zone da proteggere: il programma eviterà gli esercizi che le sollecitano e non aumenterà i carichi collegati.",
        style = MaterialTheme.typography.bodyMedium)
    BodyArea.entries.forEach { area ->
        val lim = d.limitations.firstOrNull { it.area == area }
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(lim != null, { on ->
                    set(d.copy(limitations = if (on) d.limitations + Limitation(area) else d.limitations.filterNot { it.area == area }))
                })
                Text(area.labelIt, style = MaterialTheme.typography.titleSmall)
            }
            if (lim != null) {
                fun upd(l: Limitation) = set(d.copy(limitations = d.limitations.map { if (it.area == area) l else it }))
                SegmentedChoice(Side.entries.map { it.labelIt }, Side.entries.indexOf(lim.side), { upd(lim.copy(side = Side.entries[it])) })
                Spacer(Modifier.height(Spacing.xs))
                SegmentedChoice(LimitationSeverity.entries.map { it.labelIt }, LimitationSeverity.entries.indexOf(lim.severity), { upd(lim.copy(severity = LimitationSeverity.entries[it])) })
            }
        }
    }
    InfoBanner("FitPilot non fa diagnosi. In caso di dolore importante o persistente rivolgiti a un professionista sanitario.")
    SectionCard(title = "Riepilogo") {
        Text("${d.name}, ${d.age} anni, ${fmtNum(d.heightCm, 0)} cm, ${fmtNum(d.weightKg)} kg")
        Text("Obiettivo principale: ${d.goals.minByOrNull { it.priority }?.goal?.labelIt ?: "—"}")
        Text("${d.daysPerWeek} allenamenti/settimana da ${d.sessionMinutes} minuti, blocco di ${d.programWeeks} settimane")
        Text("Esperienza: ${d.experience.labelIt}")
    }
}
