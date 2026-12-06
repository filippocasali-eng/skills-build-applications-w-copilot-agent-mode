package com.fitpilot.ai.ui.nutrition

import com.fitpilot.ai.ui.theme.FitIcons

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.BannerTone
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.Expandable
import com.fitpilot.ai.ui.components.FlowRowCompat
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.StatTile
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.components.fmtThousands
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.nutrition.AdaptiveTdee
import com.fitpilot.engine.nutrition.Food
import com.fitpilot.engine.nutrition.Macros
import com.fitpilot.engine.nutrition.NutritionEngine
import com.fitpilot.engine.nutrition.NutritionTargets
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class DiaryRow(val id: Long, val meal: Meal?, val food: Food, val grams: Double, val macros: Macros)
private data class Loaded<T>(val done: Boolean, val value: T?)

@Composable
fun NutritionScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val today = remember { c.repo.today() }
    var day by rememberSaveable { mutableStateOf(today) }
    var pickerMeal by remember { mutableStateOf<Meal?>(null) }

    Scaffold(
        topBar = { AppTopBar("Nutrizione", onBack = { nav.back() }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (pid <= 0L) {
            LazyColumn(contentPadding = screenPadding(padding)) {
                item {
                    if (pid < 0L) LoadingBox() else EmptyState("Nessun profilo attivo", "Crea o seleziona un profilo per usare il diario alimentare.")
                }
            }
            return@Scaffold
        }
        val logs by remember(pid, day) { c.db.nutrition().observeDay(pid, day) }.collectAsState(initial = emptyList())
        val water by remember(pid, day) { c.db.nutrition().observeWater(pid, day) }.collectAsState(initial = emptyList())
        val foods by remember { foodsFlow(c) }.collectAsState(initial = emptyList())
        val targetsState by produceState(Loaded<NutritionTargets>(false, null), pid, day) { value = Loaded(true, c.nutrition.targets(pid)) }
        val adaptiveState by produceState(Loaded<AdaptiveTdee>(false, null), pid, day) { value = Loaded(true, c.nutrition.adaptiveTdee(pid)) }

        val foodMap = foods.associateBy { it.id }
        val rows = logs.mapNotNull { l ->
            foodMap[l.foodId]?.let { f -> DiaryRow(l.id, Meal.entries.firstOrNull { it.name == l.meal }, f, l.grams, NutritionEngine.portion(f, l.grams)) }
        }
        val total = rows.fold(Macros.ZERO) { a, r -> a + r.macros }
        val waterTotal = water.sumOf { it.ml }
        val targets = targetsState.value

        LazyColumn(contentPadding = screenPadding(padding), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { day -= 1 }) { Icon(FitIcons.ChevronLeft, contentDescription = "Giorno precedente") }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fmtDay(day, "EEEE d MMMM"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (day) { today -> "Oggi"; today - 1 -> "Ieri"; else -> "" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { day += 1 }, enabled = day < today) { Icon(FitIcons.ChevronRight, contentDescription = "Giorno successivo") }
                }
                if (day != today) TextButton(onClick = { day = today }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Torna a oggi") }
            }

            item { TargetsCard(targetsState.done, targets, onProfile = { nav.go(Routes.PROFILE_EDIT) }) }

            item { TotalsCard(total, targets) }

            Meal.entries.forEach { meal ->
                item(key = "meal_${meal.name}") {
                    val mealRows = rows.filter { it.meal == meal }
                    val mealTotal = mealRows.fold(Macros.ZERO) { a, r -> a + r.macros }
                    SectionCard(title = "${meal.labelIt} · ${kcalText(mealTotal.kcal)}") {
                        if (mealRows.isEmpty()) Text("Nessun alimento registrato.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        mealRows.forEach { r ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                                    Text(r.food.nameIt, style = MaterialTheme.typography.bodyLarge)
                                    Text("${fmtNum(r.grams, 0)} g · ${kcalText(r.macros.kcal)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("P ${gText(r.macros.protein)} · C ${gText(r.macros.carbs)} · G ${gText(r.macros.fat)}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        c.nutrition.deleteLog(r.id)
                                        val res = snackbar.showSnackbar("${r.food.nameIt} eliminato", actionLabel = "Annulla", duration = SnackbarDuration.Short)
                                        if (res == SnackbarResult.ActionPerformed) c.nutrition.log(pid, day, meal, r.food.id, r.grams)
                                    }
                                }) { Icon(FitIcons.Trash, contentDescription = "Elimina ${r.food.nameIt}") }
                            }
                            HorizontalDivider()
                        }
                        AddFoodButton("Aggiungi alimento") { pickerMeal = meal }
                    }
                }
            }

            item {
                // Logs with an unknown meal label (e.g. from an older backup) are still counted and shown.
                val other = rows.filter { it.meal == null }
                if (other.isNotEmpty()) SectionCard(title = "Altro") {
                    other.forEach { r ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${r.food.nameIt} · ${fmtNum(r.grams, 0)} g · ${kcalText(r.macros.kcal)}", Modifier.weight(1f))
                            IconButton(onClick = { scope.launch { c.nutrition.deleteLog(r.id) } }) { Icon(FitIcons.Trash, contentDescription = "Elimina ${r.food.nameIt}") }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Acqua") {
                    val target = targets?.waterMl
                    Text(
                        if (target != null) "$waterTotal ml su $target ml stimati" else "$waterTotal ml",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (target != null && target > 0) {
                        LinearProgressIndicator(progress = { (waterTotal.toFloat() / target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
                        Text("Il fabbisogno di liquidi è indicativo (circa 35 ml per kg) e comprende anche l'acqua contenuta negli alimenti; aumenta con caldo e allenamento.", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        FilledTonalButton(onClick = { scope.launch { c.nutrition.addWater(pid, day, 250) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+250 ml") }
                        FilledTonalButton(onClick = { scope.launch { c.nutrition.addWater(pid, day, 500) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+500 ml") }
                    }
                    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
                    water.sortedBy { it.createdAt }.forEach { w ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val time = Instant.ofEpochMilli(w.createdAt).atZone(ZoneId.systemDefault()).toLocalTime().format(timeFmt)
                            Text("${w.ml} ml · ore $time", Modifier.weight(1f))
                            IconButton(onClick = { scope.launch { c.nutrition.deleteWater(w.id) } }) { Icon(FitIcons.Trash, contentDescription = "Elimina ${w.ml} ml d'acqua") }
                        }
                    }
                }
            }

            item { AdaptiveCard(adaptiveState.done, adaptiveState.value) }

            item {
                SectionCard(title = "Strumenti") {
                    FlowRowCompat {
                        OutlinedButton(onClick = { nav.go(scanRoute(day, null)) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Scansiona codice a barre") }
                        OutlinedButton(onClick = { nav.go(Routes.RECIPES) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ricette e pasti salvati") }
                        OutlinedButton(onClick = { nav.go(Routes.SHOPPING) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Piano pasti e lista della spesa") }
                    }
                }
            }

            item {
                Text(SOURCES_NOTE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.s))
            }
        }

        val pm = pickerMeal
        if (pm != null) {
            FoodPickerSheet(
                title = "Aggiungi a ${pm.labelIt.lowercase()} – ${fmtDay(day)}",
                confirmLabel = "Aggiungi al diario",
                onDismiss = { pickerMeal = null },
                onPick = { food, grams ->
                    scope.launch {
                        val id = c.nutrition.log(pid, day, pm, food.id, grams)
                        pickerMeal = null
                        snackbar.showSnackbar(if (id != null) "${food.nameIt} aggiunto" else "Impossibile aggiungere: quantità non valida.")
                    }
                },
                onScan = { pickerMeal = null; nav.go(scanRoute(day, pm)) },
            )
        }
    }
}

@Composable
private fun TargetsCard(loaded: Boolean, t: NutritionTargets?, onProfile: () -> Unit) {
    SectionCard(title = "Obiettivi giornalieri stimati") {
        when {
            !loaded -> LoadingBox("Calcolo degli obiettivi…")
            t == null -> EmptyState(
                "Obiettivi non disponibili",
                "Servono peso, altezza, età e livello di attività nel profilo per stimare il fabbisogno.",
                actionLabel = "Completa il profilo", onAction = onProfile,
            )
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Energia", "${t.kcal} kcal", Modifier.weight(1f))
                    StatTile("Acqua", "${fmtNum(t.waterMl / 1000.0, 1)} l", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Proteine", "${t.proteinG} g", Modifier.weight(1f))
                    StatTile("Grassi", "${t.fatG} g", Modifier.weight(1f))
                    StatTile("Carboidrati", "${t.carbsG} g", Modifier.weight(1f))
                }
                t.warnings.forEach { InfoBanner(it, BannerTone.WARNING) }
                InfoBanner("Sono stime calcolate con formule standard, non indicazioni mediche. In caso di patologie, gravidanza, allattamento o disturbi alimentari rivolgiti a un medico o a un dietista.")
                Expandable("Come sono calcolati") {
                    Text("Metabolismo basale: ${t.bmr} kcal · Dispendio totale: ${t.tdee} kcal", style = MaterialTheme.typography.bodyMedium)
                    t.explanation.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

@Composable
private fun TotalsCard(total: Macros, t: NutritionTargets?) {
    SectionCard(title = "Totale del giorno") {
        ProgressLine("Energia", total.kcal, t?.kcal?.toDouble(), "kcal")
        ProgressLine("Proteine", total.protein, t?.proteinG?.toDouble(), "g")
        ProgressLine("Carboidrati", total.carbs, t?.carbsG?.toDouble(), "g")
        ProgressLine("Grassi", total.fat, t?.fatG?.toDouble(), "g")
        if (t == null) Text("Senza obiettivi vengono mostrati solo i totali.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ProgressLine(label: String, value: Double, target: Double?, unit: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            val pct = if (target != null && target > 0) " (${fmtNum(value / target * 100, 0)}%)" else ""
            Text(
                if (target != null) "${fmtThousands(value)} / ${fmtThousands(target)} $unit$pct" else "${fmtThousands(value)} $unit",
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            )
        }
        if (target != null && target > 0) {
            LinearProgressIndicator(progress = { (value / target).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
        }
    }
}

@Composable
private fun AdaptiveCard(loaded: Boolean, a: AdaptiveTdee?) {
    SectionCard(title = "Dispendio adattivo (TDEE)") {
        when {
            !loaded -> LoadingBox()
            a == null -> {
                Text("Stima non ancora disponibile.", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Per stimare il tuo dispendio reale servono, nelle ultime 4 settimane: almeno 4 pesate distribuite su almeno 14 giorni " +
                        "e almeno 10 giorni con il diario alimentare compilato. Fino ad allora gli obiettivi usano la formula standard.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Stima adattiva", "${a.estimate} kcal", Modifier.weight(1f))
                    StatTile("Da formula", "${a.formulaTdee} kcal", Modifier.weight(1f))
                }
                val conf = a.confidence
                val confLabel = when { conf >= 0.75 -> "alta"; conf >= 0.5 -> "media"; else -> "bassa" }
                Text("Affidabilità: $confLabel (${fmtNum(conf * 100, 0)}% dei giorni con diario)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(a.explanation, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (conf >= 0.5) "Con affidabilità almeno media la stima adattiva viene usata per calcolare gli obiettivi."
                    else "Con affidabilità bassa gli obiettivi continuano a usare la formula: registra i pasti con regolarità per migliorare la stima.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
