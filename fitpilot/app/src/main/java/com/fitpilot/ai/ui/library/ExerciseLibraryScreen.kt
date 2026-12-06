package com.fitpilot.ai.ui.library

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.ProfileBundle
import com.fitpilot.ai.data.toEntity
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.library.TextNormalizer
import com.fitpilot.engine.model.*
import com.fitpilot.engine.safety.SafetyAssessment
import com.fitpilot.engine.swap.SwapEngine
import com.fitpilot.engine.swap.SwapReason
import kotlinx.coroutines.launch

/**
 * Exercise catalogue. pick = null: browse; "add": return a chosen id; "swap:<id>": show smart alternatives first.
 * The choice is returned through previousBackStackEntry.savedStateHandle[Routes.PICKED_EXERCISE].
 */
@Composable
fun ExerciseLibraryScreen(nav: NavHostController, pick: String?) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val lib by c.repo.library.collectAsState()
    val prefs by remember(pid) { c.db.profiles().observePrefs(pid) }.collectAsState(initial = emptyList())
    val bundle by produceState<ProfileBundle?>(null, pid) { value = c.repo.loadBundle(pid) }
    val swapOriginalId = pick?.takeIf { it.startsWith("swap:") }?.removePrefix("swap:")
    val pickMode = pick != null

    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var pattern by rememberSaveable { mutableStateOf<String?>(null) }
    var difficulty by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var onlyFav by rememberSaveable { mutableStateOf(false) }
    var onlyGym by rememberSaveable { mutableStateOf(false) }
    var onlyCustom by rememberSaveable { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }

    val favs = prefs.filter { it.favorite }.map { it.exerciseId }.toSet()
    val excluded = prefs.filter { it.excluded }.map { it.exerciseId }.toSet()
    val gymEquipment = bundle?.gym?.equipment

    fun choose(id: String) {
        if (pickMode) {
            nav.previousBackStackEntry?.savedStateHandle?.set(Routes.PICKED_EXERCISE, id)
            nav.back()
        } else nav.go(Routes.exerciseDetail(id))
    }

    val results = remember(lib, query, group, equipment, pattern, difficulty, type, onlyFav, onlyGym, onlyCustom, favs, gymEquipment) {
        val base = if (query.isBlank()) lib.all else lib.search(query, limit = maxOf(1, lib.size))
        base.filter { e ->
            (group == null || e.primaryMuscles.any { it.group.name == group }) &&
                (equipment == null || e.equipment.any { it.name == equipment }) &&
                (pattern == null || e.pattern.name == pattern) &&
                (difficulty == null || e.difficulty.name == difficulty) &&
                (type == null || e.type.name == type) &&
                (!onlyFav || e.id in favs) &&
                (!onlyCustom || e.custom) &&
                (!onlyGym || gymEquipment == null || e.isAvailableWith(gymEquipment))
        }
    }
    val activeFilters = listOf(group, equipment, pattern, difficulty, type).count { it != null }

    Scaffold(
        topBar = {
            AppTopBar(
                when {
                    swapOriginalId != null -> "Sostituisci esercizio"
                    pickMode -> "Scegli un esercizio"
                    else -> "Libreria esercizi"
                },
                onBack = { nav.back() },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (!pickMode) ExtendedFloatingActionButton(onClick = { showCreate = true }, icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Esercizio personalizzato") })
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            if (swapOriginalId != null) {
                item { SwapSection(swapOriginalId, bundle, excluded, onChoose = { choose(it) }) }
            }
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(60) }, singleLine = true,
                    label = { Text("Cerca (italiano, inglese o sinonimi)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, contentDescription = "Cancella ricerca") } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                FlowRowCompat {
                    FilterChip(selected = onlyFav, onClick = { onlyFav = !onlyFav }, label = { Text("Solo preferiti") })
                    FilterChip(selected = onlyGym, onClick = { onlyGym = !onlyGym }, label = { Text("Solo disponibili nella mia palestra") })
                    FilterChip(selected = onlyCustom, onClick = { onlyCustom = !onlyCustom }, label = { Text("Solo personalizzati") })
                }
            }
            item {
                Expandable(if (activeFilters > 0) "Filtri ($activeFilters attivi)" else "Filtri") {
                    FilterGroup("Gruppo muscolare", MuscleGroup.entries, group, { it.labelIt }) { group = it }
                    FilterGroup("Attrezzatura", Equipment.entries, equipment, { it.labelIt }) { equipment = it }
                    FilterGroup("Schema motorio", MovementPattern.entries, pattern, { it.labelIt }) { pattern = it }
                    FilterGroup("Difficoltà", Difficulty.entries, difficulty, { it.labelIt }) { difficulty = it }
                    FilterGroup("Tipo", ExerciseType.entries, type, { it.labelIt }) { type = it }
                    if (activeFilters > 0) TextButton(onClick = { group = null; equipment = null; pattern = null; difficulty = null; type = null }) {
                        Text("Azzera filtri")
                    }
                }
            }
            item {
                Text("${results.size} esercizi", style = MaterialTheme.typography.labelLarge)
            }
            if (lib.size == 0) item { LoadingBox("Caricamento libreria…") }
            else if (results.isEmpty()) item {
                EmptyState("Nessun esercizio trovato", "Modifica la ricerca o i filtri" + if (!pickMode) ", oppure crea un esercizio personalizzato." else ".")
            }
            items(results, key = { it.id }) { e ->
                ExerciseRow(
                    e = e, favorite = e.id in favs, excluded = e.id in excluded,
                    available = gymEquipment?.let { e.isAvailableWith(it) },
                    onClick = { choose(e.id) },
                    onInfo = if (pickMode) ({ nav.go(Routes.exerciseDetail(e.id)) }) else null,
                    onFavorite = { scope.launch { c.repo.setExercisePref(pid, e.id, favorite = e.id !in favs) } },
                )
            }
        }
    }

    if (showCreate) {
        CustomExerciseDialog(
            onDismiss = { showCreate = false },
            onSave = { ex ->
                showCreate = false
                scope.launch {
                    var id = ex.id
                    var n = 2
                    while (lib[id] != null) { id = ex.id + "_" + n; n++ }
                    c.db.exercises().upsert(ex.copy(id = id).toEntity())
                    c.repo.reloadLibrary()
                    snackbar.showSnackbar("Esercizio \"${ex.nameIt}\" creato.")
                }
            },
        )
    }
}

@Composable
private fun <T : Enum<T>> FilterGroup(title: String, options: List<T>, selected: String?, label: (T) -> String, onSelect: (String?) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRowCompat {
        options.forEach { o ->
            FilterChip(selected = o.name == selected, onClick = { onSelect(if (o.name == selected) null else o.name) }, label = { Text(label(o)) })
        }
    }
}

@Composable
private fun ExerciseRow(
    e: Exercise, favorite: Boolean, excluded: Boolean, available: Boolean?,
    onClick: () -> Unit, onInfo: (() -> Unit)?, onFavorite: () -> Unit,
) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.nameIt, style = MaterialTheme.typography.titleSmall)
                Text(e.primaryMuscles.joinToString { it.labelIt } + " · " + e.difficulty.labelIt, style = MaterialTheme.typography.bodySmall)
                Text(e.equipment.joinToString { it.labelIt }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val tags = buildList {
                    if (e.custom) add("Personalizzato")
                    if (excluded) add("Escluso dai programmi")
                    if (available == false) add("Attrezzatura non disponibile")
                }
                if (tags.isNotEmpty()) Text(tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
            if (onInfo != null) IconButton(onClick = onInfo) { Icon(Icons.Default.Info, contentDescription = "Dettagli ${e.nameIt}") }
            IconButton(onClick = onFavorite) {
                Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (favorite) "Rimuovi ${e.nameIt} dai preferiti" else "Aggiungi ${e.nameIt} ai preferiti")
            }
        }
    }
}

@Composable
private fun SwapSection(originalId: String, bundle: ProfileBundle?, excluded: Set<String>, onChoose: (String) -> Unit) {
    val c = rememberContainer()
    val lib by c.repo.library.collectAsState()
    val original = lib[originalId]
    var reason by rememberSaveable { mutableStateOf(SwapReason.MACHINE_BUSY) }
    val safety by produceState(SafetyAssessment.CLEAR, bundle) {
        value = bundle?.let { c.repo.safetyToday(it.id, it.profile) } ?: SafetyAssessment.CLEAR
    }
    val history by produceState(emptySet<String>(), bundle) {
        value = bundle?.let { b -> c.db.workouts().allCompletedSets(b.id).map { it.exerciseId }.toSet() } ?: emptySet()
    }
    SectionCard(title = if (original != null) "Alternative a ${original.nameIt}" else "Alternative") {
        if (original == null || bundle == null) {
            Text(if (original == null) "Esercizio originale non trovato: scegli dall'elenco qui sotto." else "Caricamento…")
            return@SectionCard
        }
        Text("Motivo della sostituzione", style = MaterialTheme.typography.titleSmall)
        SegmentedChoice(SwapReason.entries.map { it.labelIt }, SwapReason.entries.indexOf(reason), { reason = SwapReason.entries[it] })
        val res = remember(original, reason, lib, bundle, safety, history, excluded) {
            SwapEngine.alternatives(original, reason, lib, bundle.gym.equipment, excluded = excluded, safety = safety, withHistory = history)
        }
        res.message?.let { InfoBanner(it, if (reason == SwapReason.PAIN) BannerTone.WARNING else BannerTone.INFO) }
        res.candidates.forEach { cand ->
            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onChoose(cand.exercise.id) }.padding(vertical = 6.dp)) {
                Text(cand.exercise.nameIt, style = MaterialTheme.typography.titleSmall)
                if (cand.why.isNotBlank()) Text(cand.why, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Form for a user-defined exercise. Ids are prefixed with "custom_" and only use [a-z0-9_] (parser requirement). */
@Composable
private fun CustomExerciseDialog(onDismiss: () -> Unit, onSave: (Exercise) -> Unit) {
    var name by remember { mutableStateOf("") }
    var primary by remember { mutableStateOf(setOf<Muscle>()) }
    var secondary by remember { mutableStateOf(setOf<Muscle>()) }
    var equipment by remember { mutableStateOf(setOf(Equipment.NONE)) }
    var pattern by remember { mutableStateOf(MovementPattern.HORIZONTAL_PUSH) }
    var type by remember { mutableStateOf(ExerciseType.COMPOUND) }
    var difficulty by remember { mutableStateOf(Difficulty.BEGINNER) }
    var logging by remember { mutableStateOf(LoggingMode.WEIGHT_REPS) }
    var loadType by remember { mutableStateOf(LoadType.DUMBBELL) }
    var repMin by remember { mutableStateOf("8") }
    var repMax by remember { mutableStateOf("12") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuovo esercizio") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Muscoli principali", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(Muscle.entries, primary, { it.labelIt }, { m -> primary = if (m in primary) primary - m else primary + m })
                Text("Muscoli secondari", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(Muscle.entries.filter { it !in primary }, secondary, { it.labelIt }, { m -> secondary = if (m in secondary) secondary - m else secondary + m })
                Text("Attrezzatura", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(Equipment.entries, equipment, { it.labelIt }, { e -> equipment = if (e in equipment) equipment - e else equipment + e })
                Text("Schema motorio", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(MovementPattern.entries, setOf(pattern), { it.labelIt }, { pattern = it })
                Text("Tipo", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(ExerciseType.entries, setOf(type), { it.labelIt }, { type = it })
                Text("Difficoltà", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(Difficulty.entries, setOf(difficulty), { it.labelIt }, { difficulty = it })
                Text("Registrazione", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(LoggingMode.entries, setOf(logging), { loggingLabel(it) }, { logging = it })
                Text("Tipo di carico", style = MaterialTheme.typography.titleSmall)
                ChoiceChips(LoadType.entries, setOf(loadType), { loadTypeLabel(it) }, { loadType = it })
                val timed = logging == LoggingMode.DURATION || logging == LoggingMode.DISTANCE_DURATION
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    NumberField(if (timed) "Minimo (s)" else "Rip. minime", repMin, { repMin = it }, Modifier.weight(1f), decimal = false)
                    NumberField(if (timed) "Massimo (s)" else "Rip. massime", repMax, { repMax = it }, Modifier.weight(1f), decimal = false)
                }
                error?.let { InfoBanner(it, BannerTone.WARNING) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val min = repMin.toIntOrNull()
                val max = repMax.toIntOrNull()
                error = when {
                    name.isBlank() -> "Inserisci un nome."
                    primary.isEmpty() -> "Scegli almeno un muscolo principale."
                    min == null || max == null || min <= 0 || min > max -> "Intervallo di ripetizioni non valido (minimo ≤ massimo, maggiore di zero)."
                    else -> null
                }
                if (error == null && min != null && max != null) {
                val slug = TextNormalizer.normalize(name).replace(' ', '_').filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(40).ifBlank { "esercizio" }
                val eq = equipment.ifEmpty { setOf(Equipment.NONE) }
                onSave(
                    Exercise(
                        id = "custom_$slug", nameIt = name.trim(), nameEn = name.trim(), primaryMuscles = primary,
                        secondaryMuscles = secondary - primary, pattern = pattern, equipment = eq, difficulty = difficulty, type = type,
                        logging = logging, loadType = loadType, homeFriendly = eq.all { it in Equipment.HOME_BASIC },
                        defaultRepMin = min, defaultRepMax = max, source = "Creato dall'utente", custom = true,
                    ),
                )
                }
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
