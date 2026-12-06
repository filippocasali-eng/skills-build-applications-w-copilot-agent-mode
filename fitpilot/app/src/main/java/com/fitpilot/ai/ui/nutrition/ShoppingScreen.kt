package com.fitpilot.ai.ui.nutrition

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.features.nutrition.RecipeView
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.nutrition.NutritionEngine.ShoppingItem
import kotlinx.coroutines.launch

private const val COST_LABEL = "stima indicativa per fascia di prezzo, non prezzi reali"

@Composable
fun ShoppingScreen(nav: NavHostController) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val today = remember { c.repo.today() }
    val to = today + 6
    val checked = remember { mutableStateMapOf<String, Boolean>() }

    val plan by remember(pid) { c.db.nutrition().observePlan(pid, today, to) }.collectAsState(initial = null)
    val recipes by produceState<Map<Long, RecipeView>?>(null, pid, plan) {
        value = if (pid > 0) c.nutrition.recipes(pid).associateBy { it.recipe.id } else emptyMap()
    }
    val shopping by produceState<List<ShoppingItem>?>(null, pid, plan) {
        value = if (pid > 0 && plan != null) c.nutrition.shoppingList(pid, today, to) else null
    }

    fun shareText(items: List<ShoppingItem>): String {
        val sb = StringBuilder("Lista della spesa (${fmtDay(today, "d MMM")} – ${fmtDay(to, "d MMM")})\n")
        items.groupBy { it.food.category }.toSortedMap().forEach { (cat, list) ->
            sb.append("\n").append(categoryLabel(cat)).append(":\n")
            list.forEach { i -> sb.append(if (checked[i.food.id] == true) "[x] " else "[ ] ").append(i.food.nameIt).append(" – ").append(gramsQty(i.grams)).append("\n") }
        }
        val total = items.mapNotNull { it.estimatedCostEur }.sum()
        if (total > 0) sb.append("\nCosto stimato: circa ").append(eurText(total)).append(" ($COST_LABEL)\n")
        return sb.toString()
    }

    Scaffold(topBar = {
        AppTopBar("Piano pasti e spesa", onBack = { nav.back() }, actions = {
            val items = shopping
            if (!items.isNullOrEmpty()) {
                IconButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Lista della spesa")
                        putExtra(Intent.EXTRA_TEXT, shareText(items))
                    }
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Condividi lista della spesa")) }
                }) { Icon(Icons.Filled.Share, contentDescription = "Condividi lista della spesa") }
            }
        })
    }) { padding ->
        LazyColumn(contentPadding = screenPadding(padding), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            if (pid <= 0L) {
                item { if (pid < 0L) LoadingBox() else EmptyState("Nessun profilo attivo", "Crea o seleziona un profilo per pianificare i pasti.") }
                return@LazyColumn
            }
            val p = plan
            val rmap = recipes
            if (p == null || rmap == null) {
                item { LoadingBox() }
                return@LazyColumn
            }
            item { Text("Piano dei prossimi 7 giorni", style = MaterialTheme.typography.titleLarge) }
            if (p.isEmpty()) {
                item {
                    EmptyState(
                        "Nessun pasto pianificato",
                        "Dalle ricette usa \"Pianifica\" per inserire un pasto in uno dei prossimi 7 giorni: la lista della spesa si crea in automatico.",
                        actionLabel = "Vai alle ricette", onAction = { nav.go(Routes.RECIPES) },
                    )
                }
            } else {
                (today..to).forEach { d ->
                    val entries = p.filter { it.epochDay == d }
                    item(key = "day_$d") {
                        SectionCard(title = if (d == today) "Oggi · ${fmtDay(d)}" else fmtDay(d, "EEEE d MMMM")) {
                            if (entries.isEmpty()) Text("Niente in programma.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            entries.sortedBy { e -> Meal.entries.indexOfFirst { it.name == e.meal } }.forEach { e ->
                                val r = rmap[e.recipeId]
                                val mealLabel = Meal.entries.firstOrNull { it.name == e.meal }?.labelIt ?: e.meal
                                val name = r?.recipe?.name ?: "Ricetta eliminata"
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("$mealLabel: $name", style = MaterialTheme.typography.bodyLarge)
                                        val kcal = r?.perServing?.kcal?.let { " · ${kcalText(it * e.servings)}" } ?: ""
                                        Text("${fmtNum(e.servings, if (e.servings % 1.0 == 0.0) 0 else 2)} porz.$kcal", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { scope.launch { c.nutrition.deletePlan(e.id) } }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Rimuovi $name dal piano")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Text("Lista della spesa", style = MaterialTheme.typography.titleLarge) }
            val list = shopping
            when {
                list == null -> item { LoadingBox() }
                list.isEmpty() -> item { Text("La lista si compone dai pasti pianificati nei prossimi 7 giorni.", style = MaterialTheme.typography.bodyMedium) }
                else -> {
                    item { InfoBanner("I costi sono una $COST_LABEL: dipendono da negozio, marca e stagione.") }
                    list.groupBy { it.food.category }.toSortedMap().forEach { (cat, items) ->
                        item(key = "cat_$cat") {
                            SectionCard(title = categoryLabel(cat)) {
                                items.forEach { i ->
                                    val isChecked = checked[i.food.id] == true
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                            .toggleable(value = isChecked, role = Role.Checkbox, onValueChange = { v -> checked[i.food.id] = v }),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = isChecked, onCheckedChange = null)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                i.food.nameIt, style = MaterialTheme.typography.bodyLarge,
                                                textDecoration = if (isChecked) TextDecoration.LineThrough else null,
                                            )
                                            Text(
                                                gramsQty(i.grams) + (i.estimatedCostEur?.let { " · circa ${eurText(it)}" } ?: " · costo non stimato") +
                                                    if (isChecked) " · preso" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        val total = list.mapNotNull { it.estimatedCostEur }.sum()
                        val done = list.count { checked[it.food.id] == true }
                        SectionCard {
                            Text("Costo totale stimato: circa ${eurText(total)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("($COST_LABEL)", style = MaterialTheme.typography.bodySmall)
                            Text("Presi: $done su ${list.size}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
