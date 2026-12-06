package com.fitpilot.ai.ui.progress

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import com.fitpilot.ai.ui.components.Expandable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.db.PersonalRecordEntity
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.ui.Routes
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.RecordType

@Composable
fun RecordsScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val lib by c.repo.library.collectAsState()
    val flow = remember(pid) { c.db.tracking().observeRecords(pid) }
    val records by flow.collectAsState(initial = null)
    val gyms by produceState<Map<Long, String>>(initialValue = emptyMap(), pid) {
        value = c.db.profiles().gyms(pid).associate { it.id to it.name }
    }

    Scaffold(topBar = { AppTopBar("Record personali", onBack = { nav.back() }) }) { padding ->
        val list = records
        if (list == null || pid <= 0) {
            Box(Modifier.padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        // Grouped by exercise, most recent record first.
        val groups: List<Pair<String, List<PersonalRecordEntity>>> = list.groupBy { it.exerciseId }.entries
            .sortedByDescending { e -> e.value.maxOf { it.epochDay } }.map { it.key to it.value }

        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Expandable("Come vengono calcolati i record") { Text(
                    "Un record viene registrato quando superi i tuoi valori precedenti (la prima volta che esegui un esercizio fa da riferimento). " +
                        "1RM stimato con formula di Epley, solo serie con ripetizioni + RIR ≤ 12. Per macchine, cavi e multipower il confronto avviene solo nella stessa palestra.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                ) }
            }
            if (groups.isEmpty()) {
                item {
                    EmptyState(
                        "Nessun record ancora",
                        "Completa almeno due allenamenti con lo stesso esercizio: quando migliori carico, 1RM stimato, ripetizioni o volume comparirà qui.",
                        icon = com.fitpilot.ai.ui.theme.FitIcons.Trophy,
                    )
                }
            }
            items(groups, key = { it.first }) { (exId, recs) ->
                val ex = lib[exId]
                val machine = ex?.loadType?.isMachineSpecific == true
                SectionCard(title = ex?.nameIt ?: exId, onClick = { nav.go(Routes.exerciseDetail(exId)) }) {
                    // Machine loads are not comparable across gyms: one block per gym. Free weights: one block.
                    val sections: List<Pair<Long?, List<PersonalRecordEntity>>> =
                        if (machine) recs.groupBy { it.gymId }.entries.map { (g, l) -> Pair<Long?, List<PersonalRecordEntity>>(g, l) } else listOf(Pair<Long?, List<PersonalRecordEntity>>(null, recs))
                    sections.forEach { (gymId, sectionRecs) ->
                        if (gymId != null) {
                            Text(
                                "Carichi su macchina, palestra: " + (gyms[gymId] ?: if (gymId == 0L) "non indicata" else "non più presente"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RecordType.entries.forEach { t ->
                            val ofType = sectionRecs.filter { it.type.toEnumOr(RecordType.E1RM) == t }
                            val best = ofType.maxWithOrNull(compareBy<PersonalRecordEntity> { it.value }.thenBy { it.epochDay })
                            if (best != null) {
                                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(t.labelIt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(fmtDay(best.epochDay, "d MMM yyyy") + if (ofType.size > 1) " · ${ofType.size} miglioramenti" else "",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    // Gold is reserved for records.
                                    Text(best.detail.ifBlank { fmtNum(best.value) }, style = com.fitpilot.ai.ui.theme.FitTheme.metrics.small,
                                        color = MaterialTheme.colorScheme.tertiary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
