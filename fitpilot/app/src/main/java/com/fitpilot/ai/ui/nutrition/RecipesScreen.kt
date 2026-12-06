package com.fitpilot.ai.ui.nutrition

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.features.nutrition.RecipeView
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.ConfirmDialog
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.Expandable
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.NumberField
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.Stepper
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.components.toDoubleIt
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.nutrition.Food
import com.fitpilot.engine.nutrition.Macros
import com.fitpilot.engine.nutrition.NutritionEngine
import kotlinx.coroutines.launch

private class IngredientDraft(val food: Food, grams: String) {
    var grams by mutableStateOf(grams)
}

private enum class RecipeAction { LOG, PLAN }

@Composable
fun RecipesScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<RecipeView?>(null) }
    var action by remember { mutableStateOf<Pair<RecipeView, RecipeAction>?>(null) }

    Scaffold(
        topBar = { AppTopBar(if (editing) "Nuova ricetta" else "Ricette e pasti salvati", onBack = { if (editing) editing = false else nav.back() }) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (!editing && pid > 0) ExtendedFloatingActionButton(onClick = { editing = true }, icon = { Icon(Icons.Filled.Add, contentDescription = null) }, text = { Text("Nuova ricetta") })
        },
    ) { padding ->
        if (pid <= 0L) {
            LazyColumn(contentPadding = screenPadding(padding)) {
                item { if (pid < 0L) LoadingBox() else EmptyState("Nessun profilo attivo", "Crea o seleziona un profilo per salvare ricette.") }
            }
            return@Scaffold
        }
        if (editing) {
            RecipeEditor(pid, padding, onDone = { saved ->
                editing = false
                if (saved) scope.launch { snackbar.showSnackbar("Ricetta salvata") }
            })
            return@Scaffold
        }
        val trigger by remember(pid) { c.db.nutrition().observeRecipes(pid) }.collectAsState(initial = null)
        val recipes by produceState<List<RecipeView>?>(null, pid, trigger) {
            value = if (trigger == null) null else c.nutrition.recipes(pid)
        }
        val list = recipes
        LazyColumn(contentPadding = screenPadding(padding), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            when {
                list == null -> item { LoadingBox() }
                list.isEmpty() -> item {
                    EmptyState(
                        "Nessuna ricetta",
                        "Crea una ricetta o un pasto salvato combinando gli alimenti dell'archivio: potrai registrarlo nel diario con un tocco o pianificarlo nella settimana.",
                        actionLabel = "Crea ricetta", onAction = { editing = true },
                    )
                }
                else -> {
                    val saved = list.filter { it.recipe.isSavedMeal }
                    val rec = list.filter { !it.recipe.isSavedMeal }
                    if (saved.isNotEmpty()) {
                        item { Text("Pasti salvati", style = MaterialTheme.typography.titleMedium) }
                        items(saved, key = { it.recipe.id }) { r -> RecipeCard(r, onLog = { action = r to RecipeAction.LOG }, onPlan = { action = r to RecipeAction.PLAN }, onDelete = { toDelete = r }) }
                    }
                    if (rec.isNotEmpty()) {
                        item { Text("Ricette", style = MaterialTheme.typography.titleMedium) }
                        items(rec, key = { it.recipe.id }) { r -> RecipeCard(r, onLog = { action = r to RecipeAction.LOG }, onPlan = { action = r to RecipeAction.PLAN }, onDelete = { toDelete = r }) }
                    }
                    item { Text("Valori calcolati dagli alimenti dell'archivio: sono stime.", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }

    toDelete?.let { r ->
        ConfirmDialog(
            title = "Eliminare \"${r.recipe.name}\"?",
            text = "Verranno rimosse anche le pianificazioni di questa ricetta. Le voci già registrate nel diario restano.",
            confirm = "Elimina", destructive = true,
            onConfirm = { toDelete = null; scope.launch { c.nutrition.deleteRecipe(r.recipe.id); snackbar.showSnackbar("Ricetta eliminata") } },
            onDismiss = { toDelete = null },
        )
    }

    action?.let { (r, kind) ->
        RecipeActionDialog(r, kind, today = c.repo.today(), onDismiss = { action = null }, onConfirm = { day, meal, servings ->
            action = null
            scope.launch {
                if (kind == RecipeAction.LOG) {
                    c.nutrition.logRecipe(pid, day, meal, r.recipe.id, servings)
                    snackbar.showSnackbar("Registrato nel diario: ${meal.labelIt.lowercase()} di ${fmtDay(day)}")
                } else {
                    c.nutrition.planRecipe(pid, day, meal, r.recipe.id, servings)
                    snackbar.showSnackbar("Pianificato: ${meal.labelIt.lowercase()} di ${fmtDay(day)}")
                }
            }
        })
    }
}

@Composable
private fun RecipeCard(r: RecipeView, onLog: () -> Unit, onPlan: () -> Unit, onDelete: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.recipe.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    (if (r.recipe.isSavedMeal) "Pasto salvato" else "Ricetta") + " · ${r.recipe.servings} " + (if (r.recipe.servings == 1) "porzione" else "porzioni"),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Elimina ${r.recipe.name}") }
        }
        Text("Per porzione: ${kcalText(r.perServing.kcal)}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(macroLine(r.perServing), style = MaterialTheme.typography.bodySmall)
        Expandable("Ingredienti (${r.items.size})") {
            r.items.forEach { (f, g) -> Text("• ${f.nameIt}: ${fmtNum(g, 0)} g", style = MaterialTheme.typography.bodyMedium) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Button(onClick = onLog, modifier = Modifier.heightIn(min = 48.dp)) { Text("Registra nel diario") }
            OutlinedButton(onClick = onPlan, modifier = Modifier.heightIn(min = 48.dp)) { Text("Pianifica") }
        }
    }
}

@Composable
private fun RecipeActionDialog(r: RecipeView, kind: RecipeAction, today: Long, onDismiss: () -> Unit, onConfirm: (Long, Meal, Double) -> Unit) {
    var day by remember { mutableStateOf(today) }
    var meal by remember { mutableStateOf(defaultMealNow()) }
    var servings by remember { mutableStateOf(1.0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (kind == RecipeAction.LOG) "Registra \"${r.recipe.name}\"" else "Pianifica \"${r.recipe.name}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (kind == RecipeAction.PLAN) {
                    Text("Giorno", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        items((0L..6L).map { today + it }) { d ->
                            FilterChip(selected = d == day, onClick = { day = d }, label = { Text(if (d == today) "Oggi" else fmtDay(d, "EEE d")) })
                        }
                    }
                } else {
                    Text("Giorno: oggi, ${fmtDay(today)}", style = MaterialTheme.typography.bodyMedium)
                }
                Text("Pasto", style = MaterialTheme.typography.titleSmall)
                MealChips(meal) { meal = it }
                Stepper(
                    label = "Porzioni", value = fmtNum(servings, if (servings % 1.0 == 0.0) 0 else 1),
                    onMinus = { servings = (servings - 0.5).coerceAtLeast(0.5) },
                    onPlus = { servings = (servings + 0.5).coerceAtMost(10.0) },
                    modifier = Modifier.fillMaxWidth(),
                )
                val m = r.perServing
                Text("Totale: ${kcalText(m.kcal * servings)} · P ${gText(m.protein * servings)} · C ${gText(m.carbs * servings)} · G ${gText(m.fat * servings)}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(if (kind == RecipeAction.LOG) today else day, meal, servings) }) { Text(if (kind == RecipeAction.LOG) "Registra" else "Pianifica") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun RecipeEditor(pid: Long, padding: androidx.compose.foundation.layout.PaddingValues, onDone: (Boolean) -> Unit) {
    val c = rememberContainer()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var servings by remember { mutableStateOf(1) }
    var savedMeal by remember { mutableStateOf(false) }
    val ingredients = remember { mutableStateListOf<IngredientDraft>() }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = screenPadding(padding), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        item {
            OutlinedTextField(value = name, onValueChange = { name = it.take(60); error = null }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item {
            Stepper("Porzioni totali", "$servings", onMinus = { servings = (servings - 1).coerceAtLeast(1) }, onPlus = { servings = (servings + 1).coerceAtMost(20) }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pasto salvato", style = MaterialTheme.typography.bodyLarge)
                    Text("Usalo per combinazioni che mangi spesso (es. la tua colazione abituale).", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = savedMeal, onCheckedChange = { savedMeal = it })
            }
        }
        item { Text("Ingredienti (quantità totali della ricetta)", style = MaterialTheme.typography.titleMedium) }
        if (ingredients.isEmpty()) item { Text("Nessun ingrediente aggiunto.", style = MaterialTheme.typography.bodyMedium) }
        items(ingredients.toList()) { ing ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(ing.food.nameIt, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                NumberField("Grammi", ing.grams, { ing.grams = it; error = null }, Modifier.width(120.dp), suffix = "g",
                    isError = ing.grams.toDoubleIt()?.let { it !in 1.0..5000.0 } ?: true)
                IconButton(onClick = { ingredients.remove(ing) }) { Icon(Icons.Filled.Delete, contentDescription = "Rimuovi ${ing.food.nameIt}") }
            }
            HorizontalDivider()
        }
        item {
            AddFoodButton("Aggiungi ingrediente") { picking = true }
        }
        item {
            val total = ingredients.fold(Macros.ZERO) { a, i -> a + NutritionEngine.portion(i.food, i.grams.toDoubleIt() ?: 0.0) }
            val s = servings.toDouble()
            SectionCard(title = "Per porzione (stima)") {
                Text(kcalText(total.kcal / s), style = MaterialTheme.typography.titleMedium)
                Text(macroLine(Macros(total.kcal / s, total.protein / s, total.carbs / s, total.fat / s)), style = MaterialTheme.typography.bodySmall)
            }
        }
        item { error?.let { InfoBanner(it, com.fitpilot.ai.ui.components.BannerTone.DANGER) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedButton(onClick = { onDone(false) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Annulla") }
                Button(enabled = !saving, onClick = {
                    val parsed = ingredients.map { it.food.id to (it.grams.toDoubleIt() ?: -1.0) }
                    error = when {
                        name.isBlank() -> "Inserisci un nome."
                        parsed.isEmpty() -> "Aggiungi almeno un ingrediente."
                        parsed.any { it.second !in 1.0..5000.0 } -> "Ogni ingrediente deve avere una quantità tra 1 e 5000 g."
                        else -> null
                    }
                    if (error != null) return@Button
                    saving = true
                    scope.launch {
                        val id = c.nutrition.saveRecipe(pid, name, servings, parsed, savedMeal)
                        saving = false
                        if (id != null) onDone(true) else error = "Impossibile salvare la ricetta: controlla nome e ingredienti."
                    }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Salva") }
            }
        }
    }

    if (picking) {
        FoodPickerSheet(
            title = "Aggiungi ingrediente",
            confirmLabel = "Aggiungi ingrediente",
            onDismiss = { picking = false },
            onPick = { food, grams -> ingredients.add(IngredientDraft(food, fmtNum(grams, 0))); picking = false; error = null },
        )
    }
}
