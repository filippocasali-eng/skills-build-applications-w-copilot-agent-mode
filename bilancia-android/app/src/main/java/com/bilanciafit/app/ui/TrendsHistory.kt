@file:OptIn(ExperimentalMaterial3Api::class)

package com.bilanciafit.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bilanciafit.app.MainViewModel
import com.bilanciafit.engine.Metric
import com.bilanciafit.engine.Point
import com.bilanciafit.engine.TrendPeriod
import com.bilanciafit.engine.Trends
import com.bilanciafit.engine.Units
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TrendsScreen(vm: MainViewModel, metric: Metric, onMetric: (Metric) -> Unit) {
    val p = vm.active.collectAsStateWithLifecycle().value ?: return
    val list by vm.measurements.collectAsStateWithLifecycle()
    val unit = vm.settings.collectAsStateWithLifecycle().value.unit
    var period by rememberSaveable { mutableStateOf(TrendPeriod.MONTH) }
    val available = METRICS.filter { mi -> !p.baby || mi.metric == Metric.WEIGHT || mi.metric == Metric.BMI }
    val m = if (available.any { it.metric == metric }) metric else Metric.WEIGHT
    val mi = info(m)
    val now = System.currentTimeMillis()
    val all = remember(list, m, unit) { list.mapNotNull { x -> mi.display(vm.metrics(x, p), unit)?.let { Point(x.timeMs, it) } } }
    val pts = remember(all, period) { Trends.series(all, period, now) }
    val trend = remember(pts, m) { if (m == Metric.WEIGHT && pts.size > 2) Trends.smoothed(pts) else emptyList() }
    val goal = if (m == Metric.WEIGHT) p.goalKg?.let { Units.toUnit(it, unit) } else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 24.dp)) {
        Text("Andamento", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            available.forEach { x -> FilterChip(selected = x.metric == m, onClick = { onMetric(x.metric) }, label = { Text(x.name) },
                leadingIcon = { Icon(x.icon, null, Modifier.size(18.dp)) }) }
        }
        Spacer(Modifier.height(8.dp))
        val labels = mapOf(TrendPeriod.WEEK to "7 g", TrendPeriod.MONTH to "30 g", TrendPeriod.QUARTER to "3 mesi", TrendPeriod.YEAR to "1 anno", TrendPeriod.ALL to "Tutto")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            TrendPeriod.entries.forEachIndexed { i, tp ->
                SegmentedButton(selected = period == tp, onClick = { period = tp }, shape = SegmentedButtonDefaults.itemShape(i, TrendPeriod.entries.size),
                    label = { Text(labels.getValue(tp), maxLines = 1) }, icon = {})
            }
        }
        Spacer(Modifier.height(12.dp))
        Card {
            Column {
                Text(mi.name + if (mi.isMass) " (${Units.label(unit)})" else mi.suffix.trim().let { if (it.isEmpty()) "" else " ($it)" },
                    style = MaterialTheme.typography.titleMedium)
                Text("Tocca o trascina sul grafico per leggere i valori" + if (trend.isNotEmpty()) ". Tratteggio: tendenza" else "",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                LineChart(pts, trend, goal, if (mi.decimals == 0) 0 else 1, Modifier.testTag("chart"))
            }
        }
        if (pts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            val first = pts.first().value; val last = pts.last().value
            val fmt = { v: Double -> "%.${mi.decimals.coerceAtMost(1)}f".format(Locale.ITALY, v) }
            Card {
                Row {
                    StatPill("Variazione", (if (last - first >= 0) "+" else "−") + fmt(kotlin.math.abs(last - first)), Modifier.weight(1f))
                    StatPill("Media", fmt(pts.map { it.value }.average()), Modifier.weight(1f))
                    StatPill("Min", fmt(pts.minOf { it.value }), Modifier.weight(1f))
                    StatPill("Max", fmt(pts.maxOf { it.value }), Modifier.weight(1f))
                }
            }
            if (m == Metric.WEIGHT) {
                Trends.weeklyRate(list.map { Point(it.timeMs, it.weightKg) }, now)?.let { r ->
                    Spacer(Modifier.height(12.dp))
                    Card {
                        Text("Ritmo delle ultime 4 settimane: ${if (r < 0) "−" else "+"}${Units.format(kotlin.math.abs(r), unit)} ${Units.label(unit)} a settimana " +
                            "(${if (r < 0) "−" else "+"}${Units.format(kotlin.math.abs(r * 4.345), unit)} al mese).", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        Text("Con molti dati, l'anno mostra la media di ogni mese e i 3 mesi la media di ogni settimana.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
    }
}

@Composable
fun HistoryScreen(vm: MainViewModel, snack: SnackbarHostState) {
    val p = vm.active.collectAsStateWithLifecycle().value ?: return
    val list by vm.measurements.collectAsStateWithLifecycle()
    val unit = vm.settings.collectAsStateWithLifecycle().value.unit
    val scope = rememberCoroutineScope()
    var manual by remember { mutableStateOf(false) }
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN)
    val timeFmt = DateTimeFormatter.ofPattern("EEE d, HH:mm", Locale.ITALIAN)
    val rows = list.asReversed()
    val groups = rows.groupBy { Instant.ofEpochMilli(it.timeMs).atZone(ZoneId.systemDefault()).format(monthFmt).replaceFirstChar { c -> c.uppercase() } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp)) {
            item { Text("Storico di ${p.name}", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) }
            if (rows.isEmpty()) item {
                Text("Nessuna misurazione. Pesati o inseriscine una a mano con il pulsante +.", style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp, 16.dp))
            }
            groups.forEach { (month, ms) ->
                item(key = month) { SectionTitle(month) }
                items(ms, key = { it.id }) { m ->
                    val b = vm.metrics(m, p)
                    val idx = list.indexOf(m)
                    val prev = list.getOrNull(idx - 1)
                    val d = prev?.let { m.weightKg - it.weightKg }
                    ListItem(
                        headlineContent = { Text("${Units.format(m.weightKg, unit)} ${Units.label(unit)}", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = {
                            Text(Instant.ofEpochMilli(m.timeMs).atZone(ZoneId.systemDefault()).format(timeFmt) +
                                (b.fatPct?.let { " · grasso ${f1(it)} %" } ?: "") + (b.muscleKg?.let { " · muscoli ${Units.format(it, unit)}" } ?: ""))
                        },
                        leadingContent = {
                            Icon(when (m.source) { "manual" -> Icons.Outlined.EditNote; "ble" -> Icons.Outlined.Bluetooth; else -> Icons.Outlined.Science }, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (d != null && kotlin.math.abs(d) >= 0.05) Text((if (d > 0) "+" else "−") + Units.format(kotlin.math.abs(d), unit),
                                    color = if (d > 0) HighOrange else NormalGreen, style = MaterialTheme.typography.labelLarge)
                                IconButton(onClick = {
                                    vm.delete(m)
                                    scope.launch {
                                        if (snack.showSnackbar("Misurazione eliminata", "Annulla", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.restore(m)
                                    }
                                }) { Icon(Icons.Outlined.DeleteOutline, "Elimina misurazione") }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                }
            }
        }
        FloatingActionButton(onClick = { manual = true }, containerColor = Coral, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).testTag("add_manual")) {
            Text("+", style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White)
        }
    }
    if (manual) ManualDialog(vm, unit) { manual = false }
}
