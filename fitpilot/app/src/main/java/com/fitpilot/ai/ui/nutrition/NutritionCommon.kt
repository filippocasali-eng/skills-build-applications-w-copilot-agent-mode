package com.fitpilot.ai.ui.nutrition

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitpilot.ai.AppContainer
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.data.toDomain
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.ItLocale
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.NumberField
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.components.toDoubleIt
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.nutrition.Food
import com.fitpilot.engine.nutrition.Macros
import com.fitpilot.engine.nutrition.NutritionEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalTime

/** Extra barcode route with optional preset day and meal (Routes.BARCODE also works, defaulting to today). */
internal const val SCAN_ROUTE = "nutrition/scan?day={day}&meal={meal}"
internal fun scanRoute(day: Long, meal: Meal?): String = if (meal == null) "nutrition/scan?day=$day" else "nutrition/scan?day=$day&meal=${meal.name}"

internal const val SOURCES_NOTE =
    "Fonti dei dati nutrizionali: U.S. Department of Agriculture, Agricultural Research Service, FoodData Central (CC0 1.0); " +
        "Tabelle di composizione degli alimenti CREA (valori rielaborati e arrotondati). " +
        "Prodotti scansionati: Open Food Facts, licenza Open Database License (ODbL) – © Open Food Facts contributors. " +
        "Valori per 100 g di parte edibile; possono differire dall'etichetta del prodotto."

internal const val OFF_NOTE = "Dati da Open Food Facts (openfoodfacts.org), licenza ODbL – © Open Food Facts contributors. Verifica sempre l'etichetta."

internal fun screenPadding(padding: PaddingValues): PaddingValues = PaddingValues(
    start = Spacing.l, end = Spacing.l,
    top = padding.calculateTopPadding() + Spacing.l,
    bottom = padding.calculateBottomPadding() + Spacing.l,
)

internal fun kcalText(v: Double): String = fmtNum(v, 0) + " kcal"
internal fun gText(v: Double): String = fmtNum(v, if (v < 10) 1 else 0) + " g"
internal fun macroLine(m: Macros): String = "Proteine ${gText(m.protein)} · Carboidrati ${gText(m.carbs)} · Grassi ${gText(m.fat)}"
internal fun eurText(v: Double): String = String.format(ItLocale, "%.2f €", v)
internal fun gramsQty(g: Double): String = if (g >= 1000) fmtNum(g / 1000.0, 2) + " kg" else fmtNum(g, 0) + " g"

internal fun categoryLabel(c: String): String = when (c) {
    "FRUTTA_SECCA" -> "Frutta secca"
    "PERSONALIZZATO" -> "Personalizzati"
    "CONFEZIONATO" -> "Confezionati"
    "LATTICINI" -> "Latticini"
    else -> c.replace('_', ' ').lowercase(ItLocale).replaceFirstChar { it.uppercase() }
}

/** Reasonable default meal for the current time of day. */
internal fun defaultMealNow(): Meal {
    val h = LocalTime.now().hour
    return when {
        h < 11 -> Meal.COLAZIONE
        h < 15 -> Meal.PRANZO
        h < 18 -> Meal.SPUNTINO
        else -> Meal.CENA
    }
}

internal fun foodsFlow(c: AppContainer): Flow<List<Food>> = c.db.nutrition().observeFoods().map { l -> l.map { it.toDomain() } }

@Composable
internal fun MealChips(selected: Meal, onSelect: (Meal) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        items(Meal.entries.toList()) { m -> FilterChip(selected = m == selected, onClick = { onSelect(m) }, label = { Text(m.labelIt) }) }
    }
}

/**
 * Food picker: search + category filter, then grams with a live macro preview.
 * [onScan] and custom-food creation are optional extra entry points.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FoodPickerSheet(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onPick: (Food, Double) -> Unit,
    onScan: (() -> Unit)? = null,
) {
    val c = rememberContainer()
    val foodsState = remember { foodsFlow(c) }.collectAsState(initial = null)
    val foods = foodsState.value
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Food?>(null) }
    var gramsText by rememberSaveable { mutableStateOf("") }
    var showCustom by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            val sel = selected
            if (sel != null) {
                PortionEditor(sel, gramsText, { gramsText = it })
                val grams = gramsText.toDoubleIt()
                val valid = grams != null && grams in 1.0..3000.0
                if (!valid) Text("Inserisci una quantità tra 1 e 3000 g.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    OutlinedButton(onClick = { selected = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Indietro") }
                    Button(onClick = { if (grams != null && valid) onPick(sel, grams) }, enabled = valid, modifier = Modifier.heightIn(min = 48.dp)) { Text(confirmLabel) }
                }
            } else {
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Cerca alimento") }, leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                )
                if (foods == null) {
                    LoadingBox()
                } else {
                    val categories = foods.map { it.category }.distinct().sorted()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        item { FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Tutte") }) }
                        items(categories) { cat ->
                            FilterChip(selected = category == cat, onClick = { category = if (category == cat) null else cat }, label = { Text(categoryLabel(cat)) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        if (onScan != null) OutlinedButton(onClick = onScan, modifier = Modifier.heightIn(min = 48.dp)) { Text("Scansiona codice a barre") }
                        OutlinedButton(onClick = { showCustom = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Create, contentDescription = null); Text(" Crea alimento")
                        }
                    }
                    val results = c.nutrition.search(foods, query).filter { category == null || it.category == category }
                    if (results.isEmpty()) {
                        Text("Nessun alimento trovato. Puoi crearne uno personalizzato.", style = MaterialTheme.typography.bodyMedium)
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(results, key = { it.id }) { f ->
                            Column(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                    .clickable(role = Role.Button, onClickLabel = "Seleziona ${f.nameIt}") {
                                        selected = f; gramsText = fmtNum(f.defaultPortionG, 0)
                                    }
                                    .padding(vertical = Spacing.s),
                            ) {
                                Text(f.nameIt, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${categoryLabel(f.category)} · per 100 g: ${kcalText(f.kcal)}, P ${gText(f.protein)}, C ${gText(f.carbs)}, G ${gText(f.fat)}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
    if (showCustom) {
        CustomFoodDialog(initialBarcode = null, initialName = query, onDismiss = { showCustom = false }, onSaved = { f ->
            showCustom = false; selected = f; gramsText = fmtNum(f.defaultPortionG, 0)
        })
    }
}

/** Per-100 g values, grams input and live preview of the portion. */
@Composable
internal fun PortionEditor(food: Food, gramsText: String, onGrams: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(food.nameIt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Per 100 g: ${kcalText(food.kcal)} · Proteine ${gText(food.protein)} · Carboidrati ${gText(food.carbs)} · Grassi ${gText(food.fat)}" +
                if (food.fiber > 0) " · Fibre ${gText(food.fiber)}" else "",
            style = MaterialTheme.typography.bodySmall,
        )
        if (food.source.isNotBlank()) Text("Fonte: ${food.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        NumberField(label = "Quantità", value = gramsText, onValue = onGrams, suffix = "g", modifier = Modifier.fillMaxWidth(),
            isError = gramsText.toDoubleIt()?.let { it !in 1.0..3000.0 } ?: true)
        Text("Porzione tipica (${food.portionLabel}): ${fmtNum(food.defaultPortionG, 0)} g", style = MaterialTheme.typography.bodySmall)
        val g = gramsText.toDoubleIt()
        if (g != null && g > 0) {
            val m = NutritionEngine.portion(food, g)
            InfoBanner("Per ${fmtNum(g, 0)} g: ${kcalText(m.kcal)}\n${macroLine(m)}")
        }
    }
}

/** Custom food form (values per 100 g) validated by NutritionRepository.saveCustomFood. */
@Composable
internal fun CustomFoodDialog(initialBarcode: String?, initialName: String = "", onDismiss: () -> Unit, onSaved: (Food) -> Unit) {
    val c = rememberContainer()
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(initialName) }
    var barcode by rememberSaveable { mutableStateOf(initialBarcode.orEmpty()) }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var fiber by rememberSaveable { mutableStateOf("0") }
    var portion by rememberSaveable { mutableStateOf("100") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crea alimento") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text("Inserisci i valori per 100 g come riportati in etichetta.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                NumberField("Energia", kcal, { kcal = it }, Modifier.fillMaxWidth(), suffix = "kcal")
                NumberField("Proteine", protein, { protein = it }, Modifier.fillMaxWidth(), suffix = "g")
                NumberField("Carboidrati", carbs, { carbs = it }, Modifier.fillMaxWidth(), suffix = "g")
                NumberField("Grassi", fat, { fat = it }, Modifier.fillMaxWidth(), suffix = "g")
                NumberField("Fibre", fiber, { fiber = it }, Modifier.fillMaxWidth(), suffix = "g")
                NumberField("Porzione tipica", portion, { portion = it }, Modifier.fillMaxWidth(), suffix = "g")
                OutlinedTextField(
                    value = barcode, onValueChange = { s -> barcode = s.filter { it.isDigit() }.take(14) },
                    label = { Text("Codice a barre (facoltativo)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val k = kcal.toDoubleIt(); val p = protein.toDoubleIt(); val cb = carbs.toDoubleIt(); val f = fat.toDoubleIt()
                val fb = fiber.toDoubleIt() ?: 0.0; val po = portion.toDoubleIt() ?: 100.0
                if (k == null || p == null || cb == null || f == null) { error = "Compila energia, proteine, carboidrati e grassi."; return@TextButton }
                if (barcode.isNotEmpty() && barcode.length !in 8..14) { error = "Il codice a barre deve avere da 8 a 14 cifre."; return@TextButton }
                saving = true
                scope.launch {
                    val (food, msg) = c.nutrition.saveCustomFood(name, k, p, cb, f, fb, po, barcode.takeIf { it.isNotEmpty() })
                    saving = false
                    if (food != null) onSaved(food) else error = msg ?: "Impossibile salvare l'alimento."
                }
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
internal fun AddFoodButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Add, contentDescription = null); Text(" $label") }
    }
}
