package com.bilanciafit.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import com.bilanciafit.engine.BodyMetrics
import com.bilanciafit.engine.Metric
import com.bilanciafit.engine.Units
import com.bilanciafit.engine.WeightUnit

data class MetricInfo(
    val metric: Metric,
    val name: String,
    val icon: ImageVector,
    val about: String,
    val isMass: Boolean = false,
    val decimals: Int = 1,
    val suffix: String = "",
) {
    fun raw(b: BodyMetrics): Double? = when (metric) {
        Metric.WEIGHT -> b.weightKg
        Metric.BMI -> b.bmi
        Metric.FAT -> b.fatPct
        Metric.MUSCLE -> b.muscleKg
        Metric.WATER -> b.waterPct
        Metric.BONE -> b.boneKg
        Metric.VISCERAL -> b.visceralFat
        Metric.BMR -> b.bmrKcal
        Metric.METABOLIC_AGE -> b.metabolicAge?.toDouble()
    }

    /** Value in display units (mass converted to lb when chosen). */
    fun display(b: BodyMetrics, unit: WeightUnit): Double? = raw(b)?.let { if (isMass) Units.toUnit(it, unit) else it }

    fun text(b: BodyMetrics, unit: WeightUnit): String {
        val v = raw(b) ?: return "—"
        return if (isMass) Units.format(v, unit) + " " + Units.label(unit)
        else "%.${decimals}f".format(java.util.Locale.ITALY, v) + suffix
    }
}

val METRICS = listOf(
    MetricInfo(Metric.WEIGHT, "Peso", Icons.Outlined.MonitorWeight, "Il peso corporeo totale. La linea tratteggiata nel grafico è la tendenza: ignora le oscillazioni di acqua da un giorno all'altro e mostra dove stai andando davvero.", isMass = true),
    MetricInfo(Metric.BMI, "BMI", Icons.Outlined.Straighten, "Indice di massa corporea: peso (kg) diviso altezza (m) al quadrato. Normale tra 18,5 e 25. Non distingue muscoli e grasso: guardalo insieme alla percentuale di grasso."),
    MetricInfo(Metric.FAT, "Grasso corporeo", Icons.Outlined.Opacity, "Percentuale del peso fatta di grasso. Con l'impedenza misurata dalle placche della bilancia è calcolata con l'equazione di Sun (2003); senza, è stimata da BMI, età e sesso (Deurenberg 1991). Pesati sempre alla stessa ora, a piedi asciutti.", suffix = " %"),
    MetricInfo(Metric.MUSCLE, "Massa muscolare", Icons.Outlined.FitnessCenter, "Massa magra esclusa l'ossatura: muscoli, organi e acqua in essi contenuta. Salire mentre il grasso scende è il segno di un buon dimagrimento.", isMass = true),
    MetricInfo(Metric.WATER, "Acqua corporea", Icons.Outlined.WaterDrop, "Percentuale di acqua nel corpo: circa il 73 % della massa magra. Varia durante la giornata con ciò che bevi e mangi.", suffix = " %"),
    MetricInfo(Metric.BONE, "Massa ossea", Icons.Outlined.Accessibility, "Stima del contenuto minerale delle ossa. Cambia molto lentamente: non aspettarti variazioni settimanali.", isMass = true, decimals = 2),
    MetricInfo(Metric.VISCERAL, "Grasso viscerale", Icons.Outlined.Spa, "Indice stimato del grasso intorno agli organi addominali, su scala 1–59. Fino a 9 è nella norma; da 10 in su conviene ridurlo con attività fisica e alimentazione.", decimals = 0),
    MetricInfo(Metric.BMR, "Metabolismo basale", Icons.Outlined.LocalFireDepartment, "Calorie che il corpo consuma a riposo in un giorno (formula Katch-McArdle sulla massa magra). Il fabbisogno totale è circa 1,4–1,8 volte questo valore, secondo quanto ti muovi.", decimals = 0, suffix = " kcal"),
    MetricInfo(Metric.METABOLIC_AGE, "Età metabolica", Icons.Outlined.Cake, "L'età per cui il tuo metabolismo basale sarebbe nella media. Inferiore all'età reale è un buon segno.", decimals = 0, suffix = " anni"),
)

fun info(m: Metric) = METRICS.first { it.metric == m }
