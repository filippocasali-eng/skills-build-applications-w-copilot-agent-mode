@file:OptIn(ExperimentalMaterial3Api::class)

package com.bilanciafit.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bilanciafit.app.MainViewModel
import com.bilanciafit.app.data.Measurement
import com.bilanciafit.app.data.Profile
import com.bilanciafit.engine.BodyScore
import com.bilanciafit.engine.Metric
import com.bilanciafit.engine.Point
import com.bilanciafit.engine.Ranges
import com.bilanciafit.engine.Trends
import com.bilanciafit.engine.Units
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(vm: MainViewModel, onWeigh: () -> Unit, onTrend: (Metric) -> Unit) {
    val profile by vm.active.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val list by vm.measurements.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val p = profile ?: return
    val unit = settings.unit
    val last = list.lastOrNull()
    val prev = list.getOrNull(list.size - 2)
    var detail by remember { mutableStateOf<Metric?>(null) }
    val ctx = LocalContext.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 24.dp)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        ProfileHeader(vm, p, profiles.orEmpty())

        if (last == null) {
            EmptyHome(onWeigh, vm)
            return@Column
        }
        val b = vm.metrics(last, p)
        val bp = prev?.let { vm.metrics(it, p) }
        val delta = bp?.let { b.weightKg - it.weightKg }

        ScaleFace(
            value = Units.format(b.weightKg, unit), unit = Units.label(unit),
            status = fullDate(last.timeMs) + (delta?.let { " · " + (if (it >= 0) "+" else "−") + Units.format(kotlin.math.abs(it), unit) } ?: ""),
            connected = false, blinking = false, modifier = Modifier.padding(top = 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onWeigh, colors = ButtonDefaults.buttonColors(containerColor = Coral), modifier = Modifier.testTag("weigh_now")) { Text("Pesati ora") }
                OutlinedButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.shareText(last, p))
                    ctx.startActivity(Intent.createChooser(send, "Condividi"))
                }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Lcd)) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Condividi")
                }
            }
        }

        // Body score + figure
        val fat = b.fatPct
        if (fat != null) {
            Spacer(Modifier.height(12.dp))
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScoreRing(BodyScore.of(b, p.person(), LocalDate.now()))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Composizione", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Grasso ${f1(fat)} % · Muscoli ${Units.format(b.muscleKg!!, unit)} ${Units.label(unit)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            when (b.source) {
                                com.bilanciafit.engine.CompositionSource.IMPEDANCE -> "Calcolata dall'impedenza misurata (${last.impedance} Ω)"
                                com.bilanciafit.engine.CompositionSource.SCALE -> "Valore di grasso inviato dalla bilancia"
                                else -> "Stima da peso, altezza, età e sesso"
                            }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BodyFigure(b.fatPct, p.sex == "F", Modifier.padding(start = 8.dp))
                }
            }
        }

        Insights(vm, p, list, unit)

        SectionTitle("I tuoi valori")
        val shown = METRICS.filter { it.raw(b) != null }
        shown.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                row.forEach { mi ->
                    val range = Ranges.forMetric(mi.metric, p.person(), LocalDate.now(), b.weightKg)
                    val cmp = Ranges.comparable(mi.metric, b)
                    val level = if (range != null && cmp != null && mi.metric != Metric.WEIGHT) range.level(cmp) else null
                    val d = bp?.let { o -> mi.raw(b)?.let { v -> mi.raw(o)?.let { v - it } } }
                    Card(Modifier.weight(1f).testTag("metric_${mi.metric.name}"), onClick = { detail = mi.metric }) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(mi.icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.weight(1f))
                                if (level != null) LevelChip(level)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(mi.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(mi.text(b, unit), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                            Text(
                                if (d != null && kotlin.math.abs(d) >= 0.05) (if (d > 0) "▲ " else "▼ ") + (if (mi.isMass) Units.format(kotlin.math.abs(d), unit) else "%.${mi.decimals}f".format(Locale.ITALY, kotlin.math.abs(d))) else " ",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text(
            "Stime da formule scientifiche pubblicate: non sostituiscono il parere di un medico.",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp),
        )
    }

    detail?.let { m ->
        MetricSheet(vm, p, list, m, onDismiss = { detail = null }, onTrend = { detail = null; onTrend(m) })
    }
}

@Composable
private fun ProfileHeader(vm: MainViewModel, p: Profile, profiles: List<Profile>) {
    var open by remember { mutableStateOf(false) }
    val hour = java.time.LocalTime.now().hour
    val hello = when (hour) { in 5..12 -> "Buongiorno"; in 13..17 -> "Buon pomeriggio"; else -> "Buonasera" }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$hello, ${p.name}", style = MaterialTheme.typography.headlineMedium, maxLines = 1)
        }
        Box {
            Avatar(p.name, p.avatar, 44) { open = true }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                profiles.forEach { o ->
                    DropdownMenuItem(
                        text = { Text(o.name + if (o.baby) " (bimbo)" else "", fontWeight = if (o.id == p.id) FontWeight.Bold else null) },
                        leadingIcon = { Avatar(o.name, o.avatar, 28) },
                        onClick = { vm.setActive(o.id); open = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHome(onWeigh: () -> Unit, vm: MainViewModel) {
    ScaleFace("0,0", "kg", "Nessuna pesata ancora", connected = false, blinking = true, modifier = Modifier.padding(top = 12.dp)) {
        Button(onClick = onWeigh, colors = ButtonDefaults.buttonColors(containerColor = Coral), modifier = Modifier.testTag("first_weigh")) { Text("Fai la prima pesata") }
    }
    SectionTitle("Come funziona")
    listOf(
        "1" to "Tocca «Pesati» e collega la bilancia Deik: basta farlo una volta.",
        "2" to "Sali a piedi nudi e asciutti: il peso arriva da solo sul telefono.",
        "3" to "La prima volta scrivi il numero del display: l'app impara a leggere la bilancia.",
        "4" to "Ogni giorno vedi grasso, muscoli, acqua, ossa, metabolismo e l'andamento.",
    ).forEach { (n, t) ->
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(30.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(n, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
            }
            Spacer(Modifier.width(12.dp))
            Text(t, style = MaterialTheme.typography.bodyLarge)
        }
    }
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = { onWeigh(); vm.useDemoScale() }) { Text("Non hai la bilancia a portata? Prova la bilancia demo") }
}

/** Plain-language read of the last weeks: pace, goal date, streak. */
@Composable
private fun Insights(vm: MainViewModel, p: Profile, list: List<Measurement>, unit: com.bilanciafit.engine.WeightUnit) {
    val now = System.currentTimeMillis()
    val pts = list.map { Point(it.timeMs, it.weightKg) }
    val rate = Trends.weeklyRate(pts, now)
    val smooth = Trends.smoothed(pts).lastOrNull()?.value ?: list.last().weightKg
    val goal = p.goalKg
    val goalDate = goal?.let { Trends.goalDate(smooth, it, rate, LocalDate.now()) }
    val streak = Trends.streak(list.map { it.timeMs }, LocalDate.now())
    val items = buildList {
        if (rate != null) add(Triple(
            if (rate < 0) Icons.AutoMirrored.Outlined.TrendingDown else Icons.AutoMirrored.Outlined.TrendingUp,
            "Ritmo: ${if (rate < 0) "−" else "+"}${Units.format(kotlin.math.abs(rate), unit)} ${Units.label(unit)} a settimana",
            when {
                kotlin.math.abs(rate) < 0.1 -> "Peso stabile nelle ultime 4 settimane."
                rate < -1.0 -> "Stai scendendo in fretta: oltre 1 kg a settimana può costare massa muscolare."
                rate < 0 -> "Un calo graduale e sostenibile. Continua così."
                else -> "Il peso sta salendo nelle ultime 4 settimane."
            },
        ))
        if (goal != null) {
            val left = list.last().weightKg - goal
            add(Triple(Icons.Outlined.EmojiEvents,
                when {
                    kotlin.math.abs(left) < 0.15 -> "Obiettivo raggiunto!"
                    left > 0 -> "Mancano ${Units.format(left, unit)} ${Units.label(unit)} all'obiettivo"
                    else -> "Sei ${Units.format(-left, unit)} ${Units.label(unit)} sotto l'obiettivo"
                },
                when {
                    kotlin.math.abs(left) < 0.15 -> "Sei a ${Units.format(goal, unit)} ${Units.label(unit)}: ora mantieni."
                    goalDate != null -> "Al ritmo attuale ci arrivi verso il ${goalDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ITALIAN))}."
                    else -> "Pesati qualche giorno in più per una previsione."
                }))
        }
        if (streak >= 2) add(Triple(Icons.Outlined.LocalFireDepartment, "$streak giorni di fila", "Pesarsi ogni giorno alla stessa ora rende la tendenza più affidabile."))
    }
    if (items.isEmpty()) return
    SectionTitle("In breve")
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items.forEach { (icon, title, body) ->
                Row {
                    Icon(icon, null, tint = Coral, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun MetricSheet(vm: MainViewModel, p: Profile, list: List<Measurement>, m: Metric, onDismiss: () -> Unit, onTrend: () -> Unit) {
    val unit = vm.settings.collectAsStateWithLifecycle().value.unit
    val mi = info(m)
    val last = list.last()
    val b = vm.metrics(last, p)
    val range = Ranges.forMetric(m, p.person(), LocalDate.now(), b.weightKg)
    val cmp = Ranges.comparable(m, b)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(mi.icon, null, tint = Coral)
                Spacer(Modifier.width(10.dp))
                Text(mi.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (range != null && cmp != null && m != Metric.WEIGHT) LevelChip(range.level(cmp))
            }
            Text(mi.text(b, unit), style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(vertical = 8.dp))
            if (range != null && cmp != null) {
                RangeBar(range, cmp)
                val fmtR = { v: Double -> if (m == Metric.WEIGHT) Units.format(v, unit) else "%.${if (m == Metric.BONE) 1 else 0}f".format(Locale.ITALY, v) }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text("Basso", style = MaterialTheme.typography.labelMedium, color = LowBlue)
                    Spacer(Modifier.weight(1f))
                    Text("Normale ${fmtR(range.low)}–${fmtR(range.high)}${if (m == Metric.MUSCLE || m == Metric.FAT || m == Metric.WATER) " %" else ""}",
                        style = MaterialTheme.typography.labelMedium, color = NormalGreen)
                    Spacer(Modifier.weight(1f))
                    Text("Alto", style = MaterialTheme.typography.labelMedium, color = HighOrange)
                }
            }
            Spacer(Modifier.height(16.dp))
            val pts = list.takeLast(30).mapNotNull { x -> info(m).display(vm.metrics(x, p), unit)?.let { Point(x.timeMs, it) } }
            if (pts.size > 1) LineChart(pts, emptyList(), null, mi.decimals.coerceAtMost(1))
            Text(mi.about, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onTrend) { Text("Vedi tutto l'andamento") }
        }
    }
}
