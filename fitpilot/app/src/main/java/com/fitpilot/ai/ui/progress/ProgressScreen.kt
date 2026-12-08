package com.fitpilot.ai.ui.progress

import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.fitpilot.ai.ui.theme.FitIcons

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.BarList
import com.fitpilot.ai.ui.components.ChartPoint
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.LineChart
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.SegmentedChoice
import com.fitpilot.ai.ui.components.StatTile
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtKg
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.components.fmtThousands
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.ai.ui.components.SectionHeader
import com.fitpilot.ai.ui.components.ShortcutGrid
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.Point
import com.fitpilot.engine.analytics.RecordType
import com.fitpilot.engine.model.SessionSummary
import kotlin.math.roundToInt

private val PERIOD_WEEKS = listOf(4, 8, 12, 26)

private data class GymInfo(val id: Long, val name: String)

@Composable
fun ProgressScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val lib by c.repo.library.collectAsState()
    val sessions = rememberSessionSummaries(pid).value
    val measurements = rememberMeasurements(pid).value
    val schedule = rememberSchedule(pid).value
    val recordsFlow = remember(pid) { c.db.tracking().observeRecords(pid) }
    val records by recordsFlow.collectAsState(initial = emptyList())
    val gym by produceState<GymInfo?>(initialValue = null, pid) {
        value = c.repo.loadBundle(pid)?.let { GymInfo(it.gym.id, it.gym.name) }
    }
    var periodIdx by rememberSaveable { mutableStateOf(1) }
    var chartIdx by rememberSaveable { mutableStateOf(0) }
    var exerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var metricIdx by rememberSaveable { mutableStateOf(0) }
    var pickerOpen by remember { mutableStateOf(false) }

    Scaffold(topBar = { AppTopBar("Progressi", actions = { com.fitpilot.ai.ui.components.ProfileAvatarButton { nav.go(Routes.PROFILE) } }) }) { padding ->
        if (sessions == null || measurements == null) {
            Box(Modifier.padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        val today = c.repo.today()
        val weeks = PERIOD_WEEKS[periodIdx]
        val from = today - weeks * 7L + 1
        val period: List<SessionSummary> = sessions.inRange(from, today)

        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                ShortcutGrid(listOf<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>>(
                    Triple(FitIcons.Trophy, "Record personali") { nav.go(Routes.RECORDS) },
                    Triple(FitIcons.Muscle, "Mappa muscolare") { nav.go(Routes.MUSCLE_MAP) },
                    Triple(FitIcons.Scale, "Corpo e misure") { nav.go(Routes.BODY) },
                    Triple(FitIcons.Camera, "Foto progressi") { nav.go(Routes.PHOTOS) },
                    Triple(FitIcons.Share, "Report") { nav.go(Routes.REPORT) },
                    Triple(FitIcons.Flame, "Nutrizione") { nav.go(Routes.NUTRITION) },
                ))
            }
            if (sessions.isNotEmpty()) item {
                // This week compared with last week, in one card.
                val monday = AnalyticsEngine.weekStart(today)
                val thisW = sessions.inRange(monday, today)
                val lastW = sessions.inRange(monday - 7, monday - 1)
                val recW = records.count { it.epochDay >= monday }
                SectionCard(title = "La tua settimana") {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        StatTile("Allenamenti", "${thisW.size}", Modifier.weight(1f), hint = "settimana scorsa: ${lastW.size}")
                        StatTile("Serie allenanti", "${hardSets(thisW)}", Modifier.weight(1f), hint = "settimana scorsa: ${hardSets(lastW)}")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        StatTile("Volume", "${fmtThousands(volumeKg(thisW, lib))} kg", Modifier.weight(1f), hint = "settimana scorsa: ${fmtThousands(volumeKg(lastW, lib))} kg")
                        StatTile("Record", "$recW", Modifier.weight(1f), hint = "questa settimana")
                    }
                    Text(com.fitpilot.ai.data.Insights.weekLine(thisW.size, lastW.size, recW), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                val days = sessions.map { it.dateEpochDay }
                val list = com.fitpilot.ai.data.Insights.milestones(sessions.size, com.fitpilot.ai.data.Insights.bestWeekStreak(days), records.size, volumeKg(sessions, lib))
                SectionCard(title = "Traguardi · ${list.count { it.done }} di ${list.size}") {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        items(list.size) { i -> MilestoneBadge(list[i]) }
                    }
                    list.firstOrNull { !it.done }?.let { next ->
                        Text("Prossimo: ${next.title} (${fmtNum(next.current, 0)} di ${fmtNum(next.target, 0)})", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { SegmentedChoice(PERIOD_WEEKS.map { "$it settimane" }, periodIdx, { periodIdx = it }) }

            if (period.isEmpty()) {
                item {
                    SectionCard {
                        EmptyState(
                            title = if (sessions.isEmpty()) "Nessun allenamento registrato" else "Nessun allenamento nel periodo",
                            message = if (sessions.isEmpty()) "Completa e salva un allenamento: qui vedrai sedute, serie allenanti, volume e andamento dei carichi."
                            else "Nelle ultime $weeks settimane non ci sono allenamenti completati. Prova un periodo più lungo.",
                            actionLabel = if (sessions.isEmpty()) "Vai agli allenamenti" else null,
                            onAction = if (sessions.isEmpty()) ({ nav.go(Routes.WORKOUTS) { launchSingleTop = true } }) else null,
                            icon = com.fitpilot.ai.ui.theme.FitIcons.Progress,
                        )
                    }
                }
            } else {
                item {
                    val hard = hardSets(period)
                    val vol = volumeKg(period, lib)
                    val adh = schedule?.let { adherence(it.sessions, from, today, today) }
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            StatTile("Sedute", "${period.size}", Modifier.weight(1f), hint = "${fmtNum(period.size / weeks.toDouble())} a settimana")
                            StatTile("Serie allenanti", "$hard", Modifier.weight(1f), hint = "${fmtNum(hard / weeks.toDouble())} a settimana")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            StatTile("Volume", "${fmtThousands(vol)} kg", Modifier.weight(1f), hint = "peso × ripetizioni")
                            StatTile(
                                "Aderenza", adh?.let { "${(it.first * 100.0 / it.second).roundToInt()}%" } ?: "—", Modifier.weight(1f),
                                hint = adh?.let { "${it.first} su ${it.second} pianificate" } ?: "nessuna seduta prevista nel periodo",
                            )
                        }
                    }
                }
                item {
                    Text(
                        "Serie allenante = serie di lavoro con RIR ≤ 4 o RIR non indicato. Le serie di riscaldamento non contano né nelle serie né nel volume.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    SectionCard(title = "Andamento settimanale") {
                        SegmentedChoice(listOf("Volume (kg)", "Serie allenanti"), chartIdx, { chartIdx = it })
                        val stats = AnalyticsEngine.weekly(period, lib).associateBy { it.weekStartEpochDay }
                        val firstWeek = AnalyticsEngine.weekStart(from)
                        val lastWeek = AnalyticsEngine.weekStart(today)
                        val pts = generateSequence(firstWeek) { it + 7 }.takeWhile { it <= lastWeek }.map { ws ->
                            val st = stats[ws]
                            ChartPoint(ws, if (chartIdx == 0) st?.volumeKg ?: 0.0 else (st?.hardSets ?: 0).toDouble())
                        }.toList().let { all ->
                            // The current week is still in progress: drop it while it is empty, otherwise the line falls to
                            // zero at the end and suggests a collapse that did not happen.
                            if (all.size > 2 && all.last().y == 0.0) all.dropLast(1) else all
                        }
                        LineChart(pts, unit = if (chartIdx == 0) "kg" else "serie")
                        Text("Un punto per settimana. La settimana in corso compare dal primo allenamento.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    SectionCard(title = "Distribuzione per gruppo muscolare") {
                        val dist = AnalyticsEngine.groupDistribution(period, lib).entries.sortedByDescending { it.value }
                            .map { it.key.labelIt to it.value * 100 }
                        BarList(dist, unit = "%")
                        Text("Quota di serie allenanti per gruppo (muscolo secondario contato 0,5).", style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    val candidates = period.flatMap { it.sets }.filter { !it.isWarmup && it.completed && (it.weightKg != null || it.reps != null) }
                        .groupingBy { it.exerciseId }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
                    val exId = exerciseId?.takeIf { it in candidates } ?: candidates.firstOrNull()
                    SectionCard(title = "Andamento per esercizio") {
                        if (exId == null) {
                            Text("Nessun esercizio con carichi o ripetizioni nel periodo.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            val ex = lib[exId]
                            Box {
                                OutlinedButton(onClick = { pickerOpen = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text(ex?.nameIt ?: exId, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Icon(FitIcons.ChevronDown, contentDescription = "Scegli esercizio")
                                }
                                DropdownMenu(expanded = pickerOpen, onDismissRequest = { pickerOpen = false }) {
                                    candidates.forEach { id ->
                                        DropdownMenuItem(text = { Text(lib[id]?.nameIt ?: id) }, onClick = { exerciseId = id; pickerOpen = false })
                                    }
                                }
                            }
                            SegmentedChoice(listOf("1RM stimato", "Carico massimo", "Ripetizioni", "Volume"), metricIdx, { metricIdx = it })
                            val machine = ex?.loadType?.isMachineSpecific == true
                            val g = gym
                            val gymId: Long? = if (machine) g?.id else null
                            val scoped = if (gymId != null) period.filter { it.gymId == gymId } else period
                            val pts: List<Point> = when (metricIdx) {
                                0 -> AnalyticsEngine.e1rmTrend(period, exId, gymId)
                                1 -> AnalyticsEngine.topWeightTrend(period, exId, gymId)
                                2 -> AnalyticsEngine.repsTrend(scoped, exId)
                                else -> AnalyticsEngine.exerciseVolumeTrend(scoped, exId, lib)
                            }
                            val unit = when (metricIdx) { 2 -> "rip."; else -> "kg" }
                            LineChart(pts.map { ChartPoint(it.epochDay, it.value) }, unit = unit)
                            pts.lastOrNull()?.let { last ->
                                Text("Ultimo valore (${fmtDay(last.epochDay)}): ${if (metricIdx == 2) fmtNum(last.value, 0) + " ripetizioni" else fmtKg(last.value)}",
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                when (metricIdx) {
                                    0 -> "1RM stimato con formula di Epley (peso × (1 + ripetizioni/30)), aggiungendo le ripetizioni di riserva indicate: solo serie con ripetizioni + RIR ≤ 12. Miglior valore per seduta."
                                    1 -> "Carico più alto usato in una serie di lavoro per seduta."
                                    2 -> "Somma delle ripetizioni delle serie di lavoro per seduta."
                                    else -> "Volume dell'esercizio per seduta: somma di peso × ripetizioni, riscaldamento escluso."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (machine) {
                                Text(
                                    if (g != null) "Carichi su macchine, cavi o multipower: confronto solo con le sedute nella palestra attiva (${g.name}), perché i pesi non sono comparabili tra attrezzi diversi."
                                    else "Carichi su macchine non comparabili tra palestre diverse.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item {
                    val last2 = sessions.inRange(today - 13, today)
                    val neglected = AnalyticsEngine.neglectedMuscles(last2, lib)
                    SectionCard(title = "Muscoli trascurati (ultime 2 settimane)", onClick = { nav.go(Routes.MUSCLE_MAP) }) {
                        when {
                            last2.isEmpty() -> Text("Nessun allenamento nelle ultime 2 settimane.", style = MaterialTheme.typography.bodyMedium)
                            neglected.isEmpty() -> Text("Tutti i muscoli monitorati hanno almeno 4 serie allenanti a settimana.", style = MaterialTheme.typography.bodyMedium)
                            else -> neglected.forEach { (m, v) ->
                                Text("${m.labelIt}: ${fmtNum(v)} serie/settimana", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text("Soglia: 4 serie allenanti a settimana. Tocca per aprire la mappa muscolare.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            item {
                SectionCard(title = "Peso corporeo") {
                    val pts = measurements.pointsOf(MeasureType.WEIGHT).filter { it.epochDay in from..today }.dailyMeans()
                    if (pts.isEmpty()) {
                        Text("Nessuna pesata nel periodo.", style = MaterialTheme.typography.bodyMedium)
                        FilledTonalButton(onClick = { nav.go(Routes.BODY) }) { Text("Registra il peso") }
                    } else {
                        val ma = AnalyticsEngine.movingAverage(pts, 7)
                        LineChart(pts.map { ChartPoint(it.epochDay, it.value) }, secondary = ma.map { ChartPoint(it.epochDay, it.value) }, unit = "kg")
                        Text("Linea marcata: media mobile 7 giorni; linea chiara con punti: pesate.", style = MaterialTheme.typography.bodySmall)
                        Text("Ultima pesata: ${fmtKg(pts.last().value)} (${fmtDay(pts.last().epochDay)}) · media 7 giorni ${fmtKg(ma.last().value)}", style = MaterialTheme.typography.bodyMedium)
                        AnalyticsEngine.weeklySlope(pts)?.let { s ->
                            Text("Tendenza: ${if (s >= 0) "+" else ""}${fmtNum(s, 2)} kg a settimana (regressione lineare sul periodo).", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (records.isNotEmpty()) {
                item {
                    SectionCard(title = "Record recenti", onClick = { nav.go(Routes.RECORDS) }) {
                        records.take(5).forEach { r ->
                            val type = r.type.toEnumOr(RecordType.E1RM)
                            Text("${lib[r.exerciseId]?.nameIt ?: r.exerciseId} · ${type.labelIt}: ${r.detail.ifBlank { fmtNum(r.value) }} (${fmtDay(r.epochDay, "d MMM")})",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("Tocca per vedere tutti i record.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

        }
    }
}

/** A goal as a round badge: filled when reached, otherwise a ring showing how far along the user is. */
@Composable
private fun MilestoneBadge(m: com.fitpilot.ai.data.Insights.Milestone) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.width(88.dp).semantics(mergeDescendants = true) {
            contentDescription = m.title + if (m.done) ": raggiunto" else ": ${(m.progress * 100).roundToInt()} per cento"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            if (m.done) Box(Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape).background(cs.tertiaryContainer), contentAlignment = Alignment.Center) {
                Icon(FitIcons.Trophy, null, tint = cs.onTertiaryContainer, modifier = Modifier.size(28.dp))
            } else {
                CircularProgressIndicator(progress = { m.progress }, modifier = Modifier.fillMaxSize(), color = cs.primary, trackColor = cs.surfaceContainerHighest, strokeWidth = 4.dp)
                Icon(FitIcons.Trophy, null, tint = cs.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(m.title, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2,
            color = if (m.done) cs.onSurface else cs.onSurfaceVariant)
    }
}
