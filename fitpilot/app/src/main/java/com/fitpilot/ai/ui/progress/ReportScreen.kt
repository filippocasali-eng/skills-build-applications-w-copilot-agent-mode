package com.fitpilot.ai.ui.progress

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.SegmentedChoice
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.PersonalRecord
import com.fitpilot.engine.analytics.RecordType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ReportRange(val title: String, val label: String, val from: Long, val to: Long, val prevFrom: Long, val prevTo: Long)

private fun rangeFor(monthly: Boolean, offset: Int, today: Long): ReportRange {
    return if (!monthly) {
        val start = AnalyticsEngine.weekStart(today) + offset * 7L
        val end = start + 6
        val label = "${fmtDay(start, "d MMM")} – ${fmtDay(end, "d MMM yyyy")}"
        ReportRange("Report settimanale $label", label, start, end, start - 7, start - 1)
    } else {
        val ym = YearMonth.from(LocalDate.ofEpochDay(today)).plusMonths(offset.toLong())
        val prev = ym.minusMonths(1)
        val label = ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALY)).replaceFirstChar { it.uppercase() }
        ReportRange("Report mensile $label", label, ym.atDay(1).toEpochDay(), ym.atEndOfMonth().toEpochDay(), prev.atDay(1).toEpochDay(), prev.atEndOfMonth().toEpochDay())
    }
}

@Composable
fun ReportScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val context = LocalContext.current
    val lib by c.repo.library.collectAsState()
    val sessions = rememberSessionSummaries(pid).value
    val measurements = rememberMeasurements(pid).value
    val schedule = rememberSchedule(pid).value
    val recordsFlow = remember(pid) { c.db.tracking().observeRecords(pid) }
    val records by recordsFlow.collectAsState(initial = emptyList())
    var kind by rememberSaveable { mutableStateOf(0) }
    var offset by rememberSaveable { mutableStateOf(0) }
    val today = c.repo.today()

    val ready = sessions != null && measurements != null && schedule != null
    val report: AnalyticsEngine.Report? = if (sessions != null && measurements != null && schedule != null) {
        val r = rangeFor(kind == 1, offset, today)
        val current = sessions.inRange(r.from, r.to)
        val previous = sessions.inRange(r.prevFrom, r.prevTo)
        val planned = plannedIn(schedule.sessions, r.from, minOf(r.to, today)).size.takeIf { it > 0 }
        val recs = records.filter { it.epochDay in r.from..r.to }.map {
            PersonalRecord(it.exerciseId, it.type.toEnumOr(RecordType.E1RM), it.value, it.epochDay, it.sessionId, it.gymId, it.detail)
        }
        val w = measurements.pointsOf(MeasureType.WEIGHT)
        val wCur = w.filter { it.epochDay in r.from..r.to }.map { it.value }.takeIf { it.isNotEmpty() }?.average()
        val wPrev = w.filter { it.epochDay in r.prevFrom..r.prevTo }.map { it.value }.takeIf { it.isNotEmpty() }?.average()
        AnalyticsEngine.periodReport(r.title, current, previous, planned, lib, recs, wCur, wPrev)
    } else null
    val range = rangeFor(kind == 1, offset, today)

    fun share(rep: AnalyticsEngine.Report) {
        val text = buildString {
            appendLine(rep.title)
            appendLine()
            rep.observations.forEach { appendLine("• $it") }
            appendLine()
            append("Calcolato da FitPilot AI solo con i dati registrati nell'app.")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, rep.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Condividi report"))
        } catch (e: ActivityNotFoundException) {
            // No app can handle text sharing: nothing to do.
        }
    }

    Scaffold(
        topBar = {
            AppTopBar("Report", onBack = { nav.back() }, actions = {
                val rep = report
                if (rep != null && rep.hasData) IconButton(onClick = { share(rep) }) { Icon(Icons.Filled.Share, contentDescription = "Condividi report") }
            })
        },
    ) { padding ->
        if (!ready || pid <= 0) {
            Box(Modifier.padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { SegmentedChoice(listOf("Settimanale", "Mensile"), kind, { kind = it; offset = 0 }) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { offset -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = if (kind == 1) "Mese precedente" else "Settimana precedente")
                    }
                    Text(range.label, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (offset < 0) offset += 1 }, enabled = offset < 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = if (kind == 1) "Mese successivo" else "Settimana successiva")
                    }
                }
            }
            val rep = report
            if (rep == null || !rep.hasData) {
                item {
                    EmptyState(
                        "Nessun dato nel periodo",
                        "In questo periodo non ci sono allenamenti completati né pesate. Il report si basa solo sui dati che registri.",
                    )
                }
            } else {
                item {
                    SectionCard(title = rep.title) {
                        rep.observations.forEach { o -> Text("• $o", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                item {
                    Text(
                        "Serie allenanti: RIR ≤ 4 o non indicato; volume = peso × ripetizioni; il riscaldamento è escluso. Le percentuali confrontano con il periodo precedente di uguale durata. " +
                            "Il peso medio usa tutte le pesate del periodo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Button(onClick = { share(rep) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Text("  Condividi come testo")
                    }
                }
            }
        }
    }
}
