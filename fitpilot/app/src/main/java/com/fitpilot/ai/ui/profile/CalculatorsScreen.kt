package com.fitpilot.ai.ui.profile

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavHostController
import com.fitpilot.ai.ui.components.*
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.model.LoadIncrements
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.progression.LoadMath

private val WARMUP_TYPES = listOf(
    LoadType.BARBELL to "Bilanciere", LoadType.DUMBBELL to "Manubri", LoadType.MACHINE to "Macchinario",
    LoadType.CABLE to "Cavi", LoadType.SMITH to "Multipower",
)

@Composable
fun CalculatorsScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val gymData by produceState<Pair<String, LoadIncrements>?>(null, pid) {
        val g = c.repo.loadBundle(pid)?.gym
        value = (g?.name ?: "Valori predefiniti") to (g?.increments ?: LoadIncrements())
    }

    Scaffold(topBar = { AppTopBar("Calcolatori", onBack = { nav.back() }) }) { padding ->
        val data = gymData
        if (data == null) { Box(Modifier.padding(padding)) { LoadingBox() }; return@Scaffold }
        val inc = data.second
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.l, end = Spacing.l,
                top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item {
                Text(
                    "Calcoli basati sull'attrezzatura di \"${data.first}\": bilanciere da ${fmtKg(inc.barbellBarKg)}, " +
                        "dischi ${inc.plates.sortedDescending().joinToString(" · ") { fmtKg(it) }}. Puoi modificarli in Palestre.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            item { PlateCalculator(inc) }
            item { WarmupCalculator(inc) }
            item { OneRmCalculator(inc) }
        }
    }
}

@Composable
private fun PlateCalculator(inc: LoadIncrements) {
    var total by rememberSaveable { mutableStateOf("") }
    SectionCard(title = "Calcolatore dischi") {
        NumberField("Carico totale desiderato", total, { total = it }, Modifier.fillMaxWidth(), suffix = "kg")
        val t = total.toDoubleIt()
        when {
            t == null -> Text("Inserisci il carico totale, bilanciere compreso.", style = MaterialTheme.typography.bodySmall)
            t < inc.barbellBarKg -> Text("Il carico è inferiore al peso del bilanciere (${fmtKg(inc.barbellBarKg)}).", style = MaterialTheme.typography.bodyMedium)
            else -> {
                val r = LoadMath.plates(t, inc)
                Text(
                    if (r.perSide.isEmpty()) "Solo bilanciere." else "Per lato: " + r.perSide.joinToString(" + ") { fmtKg(it) },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                Text("Totale ottenuto: ${fmtKg(r.achievedTotal)}", style = MaterialTheme.typography.bodyMedium)
                if (!r.exact) InfoBanner(
                    "Con i dischi disponibili non si arriva esattamente a ${fmtKg(t)}: il carico più vicino per difetto è ${fmtKg(r.achievedTotal)}.",
                    BannerTone.WARNING,
                )
            }
        }
    }
}

@Composable
private fun WarmupCalculator(inc: LoadIncrements) {
    var working by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("8") }
    var typeIndex by rememberSaveable { mutableStateOf(0) }
    SectionCard(title = "Riscaldamento") {
        SegmentedChoice(WARMUP_TYPES.map { it.second }, typeIndex, { typeIndex = it })
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            NumberField("Carico di lavoro", working, { working = it }, Modifier.weight(1f), suffix = "kg")
            NumberField("Ripetizioni", reps, { reps = it }, Modifier.weight(1f), decimal = false)
        }
        val w = working.toDoubleIt()
        val r = reps.toIntOrNull()?.coerceIn(1, 30) ?: 8
        if (w == null || w <= 0.0) {
            Text("Inserisci il carico della prima serie allenante.", style = MaterialTheme.typography.bodySmall)
        } else {
            val sets = LoadMath.warmup(w, WARMUP_TYPES[typeIndex].first, inc, r)
            if (sets.isEmpty()) Text("Carico troppo basso: non serve una serie di riscaldamento con carico; fai qualche ripetizione a vuoto.", style = MaterialTheme.typography.bodyMedium)
            else sets.forEachIndexed { i, s ->
                Text("Serie ${i + 1}: ${fmtKg(s.weight)} × ${s.reps} (${s.label})", style = MaterialTheme.typography.bodyLarge)
            }
            Text("Poi: ${fmtKg(w)} × $r (serie di lavoro). Recupera 60–90 secondi tra le serie di riscaldamento.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun OneRmCalculator(inc: LoadIncrements) {
    var weight by rememberSaveable { mutableStateOf("") }
    var reps by rememberSaveable { mutableStateOf("") }
    SectionCard(title = "Massimale stimato (1RM)") {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            NumberField("Carico sollevato", weight, { weight = it }, Modifier.weight(1f), suffix = "kg")
            NumberField("Ripetizioni", reps, { reps = it }, Modifier.weight(1f), decimal = false)
        }
        Text(
            "Le formule sono affidabili solo fino a 12 ripetizioni portate vicino al cedimento; oltre, la stima non è attendibile e non viene calcolata.",
            style = MaterialTheme.typography.bodySmall,
        )
        val w = weight.toDoubleIt()
        val r = reps.toIntOrNull()
        if (w != null && w > 0.0 && r != null && r > 0) {
            val epley = LoadMath.estimate1RM(w, r)
            val brzycki = LoadMath.brzycki1RM(w, r)
            if (epley == null || brzycki == null) {
                InfoBanner("Con più di 12 ripetizioni la stima del massimale non è affidabile.", BannerTone.WARNING)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StatTile("Epley", fmtKg(epley), Modifier.weight(1f))
                    StatTile("Brzycki", fmtKg(brzycki), Modifier.weight(1f))
                }
                Text("Carichi per numero di ripetizioni (da Epley, arrotondati al bilanciere)", style = MaterialTheme.typography.titleSmall)
                (1..12).forEach { n ->
                    val raw = LoadMath.loadForReps(epley, n)
                    val rounded = LoadMath.roundDown(raw, LoadType.BARBELL, inc)
                    Row(Modifier.fillMaxWidth()) {
                        Text("$n rip.", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("${fmtNum(raw)} kg", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("→ ${fmtKg(rounded)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text("Valori indicativi al cedimento: per lasciare 1–3 ripetizioni in riserva usa un carico leggermente inferiore.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
