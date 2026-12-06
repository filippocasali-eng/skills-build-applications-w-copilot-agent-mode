package com.fitpilot.ai.ui.progress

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.db.MeasurementEntity
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.BannerTone
import com.fitpilot.ai.ui.components.ChartPoint
import com.fitpilot.ai.ui.components.ConfirmDialog
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.LineChart
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.NumberField
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.SegmentedChoice
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.components.toDoubleIt
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.rememberSettings
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.nutrition.NutritionEngine
import kotlinx.coroutines.launch

/** Plausible input ranges per measurement type (outside = input error). */
private fun rangeOf(t: MeasureType): ClosedFloatingPointRange<Double> = when (t) {
    MeasureType.WEIGHT -> 30.0..300.0
    MeasureType.WAIST -> 40.0..200.0
    MeasureType.CHEST -> 50.0..200.0
    MeasureType.HIPS -> 50.0..200.0
    MeasureType.ARM -> 15.0..80.0
    MeasureType.THIGH -> 25.0..120.0
    MeasureType.NECK -> 20.0..70.0
    MeasureType.BODY_FAT -> 3.0..70.0
}

private fun sourceLabel(source: String): String = when {
    source.startsWith("HC") -> "Health Connect"
    else -> "Inserita a mano"
}

@Composable
fun BodyScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val settings = rememberSettings()
    val measurements = rememberMeasurements(pid).value
    val profileFlow = remember(pid) { c.db.profiles().observe(pid) }
    val profile by profileFlow.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val today = c.repo.today()

    var typeIdx by rememberSaveable { mutableStateOf(0) }
    var valueText by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(today) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<MeasurementEntity?>(null) }
    val type = MeasureType.entries[typeIdx]

    Scaffold(
        topBar = { AppTopBar("Corpo e misure", onBack = { nav.back() }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (measurements == null || pid <= 0) {
            Box(Modifier.padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        val ofType = measurements.filter { it.type == type.name }.sortedWith(compareByDescending<MeasurementEntity> { it.epochDay }.thenByDescending { it.createdAt })
        val pts = measurements.pointsOf(type).dailyMeans()
        val weights = measurements.pointsOf(MeasureType.WEIGHT).dailyMeans()

        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { SegmentedChoice(MeasureType.entries.map { it.labelIt }, typeIdx, { typeIdx = it; error = null }) }

            item {
                SectionCard(title = "Nuova misura: ${type.labelIt.lowercase()}") {
                    val range = rangeOf(type)
                    NumberField(
                        label = "${type.labelIt} (${type.unit})", value = valueText, onValue = { valueText = it; error = null },
                        suffix = type.unit, isError = error != null, modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Text("Valori accettati: ${fmtNum(range.start, 0)}–${fmtNum(range.endInclusive, 0)} ${type.unit}", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { day -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Giorno precedente") }
                        Text(
                            fmtDay(day, "EEEE d MMMM yyyy"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f).semantics { contentDescription = "Data della misura: ${fmtDay(day, "EEEE d MMMM yyyy")}" },
                        )
                        IconButton(onClick = { if (day < today) day += 1 }, enabled = day < today) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Giorno successivo")
                        }
                    }
                    if (day != today) TextButton(onClick = { day = today }) { Text("Torna a oggi") }
                    if (type == MeasureType.BODY_FAT) {
                        InfoBanner("Inserisci la massa grassa solo se l'hai misurata (ad esempio plicometria o bioimpedenza). FitPilot non la stima da foto o da altri dati.")
                    }
                    Button(
                        enabled = !saving && valueText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        onClick = {
                            val v = valueText.toDoubleIt()
                            if (v == null || v !in range) {
                                error = "Valore non valido: inserisci un numero tra ${fmtNum(range.start, 0)} e ${fmtNum(range.endInclusive, 0)} ${type.unit}."
                            } else {
                            saving = true
                            val savedType = type
                            val savedDay = day
                            scope.launch {
                                val id = c.db.tracking().insertMeasurement(
                                    MeasurementEntity(profileId = pid, epochDay = savedDay, type = savedType.name, value = v, source = "MANUAL", externalId = null, createdAt = c.repo.now()),
                                )
                                var msg = "Misura salvata (${savedType.labelIt.lowercase()}: ${fmtNum(v)} ${savedType.unit})"
                                if (savedType == MeasureType.WEIGHT && id > 0) {
                                    // Keep the profile weight aligned with the most recent weigh-in (used by BMI and nutrition targets).
                                    val latest = c.db.tracking().measurements(pid).filter { it.type == MeasureType.WEIGHT.name }
                                        .maxWithOrNull(compareBy<MeasurementEntity> { it.epochDay }.thenBy { it.createdAt })
                                    if (latest?.id == id) {
                                        c.db.profiles().get(pid)?.let { p -> c.db.profiles().update(p.copy(weightKg = v.coerceIn(35.0, 250.0))) }
                                    }
                                    if (settings.healthConnectEnabled) {
                                        val ok = runCatching { c.health.writeWeight(id, savedDay, v) }.getOrDefault(false)
                                        msg += if (ok) ", esportata in Health Connect." else ". Esportazione in Health Connect non riuscita: verifica il permesso di scrittura del peso."
                                    }
                                }
                                valueText = ""
                                saving = false
                                snackbar.showSnackbar(msg)
                            }
                            }
                        },
                    ) { Text("Salva misura") }
                }
            }

            if (type == MeasureType.WEIGHT) {
                item {
                    val p = profile
                    SectionCard(title = "Indice di massa corporea (BMI)") {
                        val w = weights.lastOrNull()?.value ?: p?.weightKg
                        if (p == null || w == null) {
                            Text("Serve il profilo con l'altezza e almeno una pesata.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            val bmi = NutritionEngine.bmi(w, p.heightCm)
                            Text("BMI ${fmtNum(bmi)} con ${fmtNum(w)} kg e ${fmtNum(p.heightCm, 0)} cm", style = MaterialTheme.typography.titleMedium)
                            Text(NutritionEngine.bmiCategory(bmi), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Limite del BMI: considera solo peso e altezza, quindi non distingue massa grassa e massa muscolare e può sovrastimare chi ha molta massa muscolare. È un indice indicativo, non una valutazione di salute.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val target = p?.targetWeightKg
                        if (target != null && w != null) {
                            val diff = target - w
                            Text(
                                "Obiettivo di peso: ${fmtNum(target)} kg · " + when {
                                    kotlin.math.abs(diff) < 0.05 -> "raggiunto"
                                    diff < 0 -> "mancano ${fmtNum(-diff)} kg da perdere"
                                    else -> "mancano ${fmtNum(diff)} kg da aumentare"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else if (p != null) {
                            Text("Nessun obiettivo di peso impostato (modificabile dal profilo).", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Andamento: ${type.labelIt.lowercase()}") {
                    if (pts.isEmpty()) {
                        Text("Nessuna misura registrata. Aggiungine una qui sopra.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        val ma = AnalyticsEngine.movingAverage(pts, 7)
                        LineChart(pts.map { ChartPoint(it.epochDay, it.value) }, secondary = ma.map { ChartPoint(it.epochDay, it.value) }, unit = type.unit)
                        Text("Linea marcata: media mobile 7 giorni; linea chiara con punti: misure (media del giorno se più di una).", style = MaterialTheme.typography.bodySmall)
                        Text("Ultimo valore: ${fmtNum(pts.last().value)} ${type.unit} (${fmtDay(pts.last().epochDay)}) · media 7 giorni ${fmtNum(ma.last().value)} ${type.unit}",
                            style = MaterialTheme.typography.bodyMedium)
                        val recent = pts.filter { it.epochDay >= today - 27 }
                        val slope = AnalyticsEngine.weeklySlope(recent)
                        if (slope != null) {
                            Text("Variazione media: ${if (slope >= 0) "+" else ""}${fmtNum(slope, 2)} ${type.unit} a settimana (regressione lineare, ultimi 28 giorni).",
                                style = MaterialTheme.typography.bodyMedium)
                            if (type == MeasureType.WEIGHT && kotlin.math.abs(slope) > 1.0) {
                                InfoBanner("Il peso sta cambiando di oltre 1 kg a settimana: valuta con prudenza l'andamento e, se non è voluto, parlane con un professionista.", BannerTone.WARNING)
                            }
                        } else {
                            Text("Servono almeno 2 misure distanti 7 giorni o più (ultimi 28 giorni) per calcolare la variazione settimanale.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item { Text("Storico ${type.labelIt.lowercase()} (${ofType.size})", style = MaterialTheme.typography.titleMedium) }
            if (ofType.isEmpty()) {
                item { Text("Nessuna misura.", style = MaterialTheme.typography.bodyMedium) }
            }
            items(ofType, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${fmtNum(m.value)} ${type.unit}", style = MaterialTheme.typography.bodyLarge)
                        Text("${fmtDay(m.epochDay)} · ${sourceLabel(m.source)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { toDelete = m }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Elimina misura del ${fmtDay(m.epochDay)}")
                    }
                }
                HorizontalDivider()
            }
        }
    }

    toDelete?.let { m ->
        ConfirmDialog(
            title = "Eliminare la misura?",
            text = "${MeasureType.entries.firstOrNull { it.name == m.type }?.labelIt ?: m.type} di ${fmtDay(m.epochDay)}: ${fmtNum(m.value)}. L'operazione non si può annullare." +
                if (m.source.startsWith("HC")) " Nota: una misura importata da Health Connect può essere reimportata alla prossima sincronizzazione." else "",
            confirm = "Elimina", destructive = true,
            onConfirm = {
                toDelete = null
                scope.launch { c.db.tracking().deleteMeasurement(m.id); snackbar.showSnackbar("Misura eliminata") }
            },
            onDismiss = { toDelete = null },
        )
    }
}
