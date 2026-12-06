package com.fitpilot.engine.safety

import com.fitpilot.engine.model.BodyArea
import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.Limitation
import com.fitpilot.engine.model.LimitationSeverity
import kotlinx.serialization.Serializable

/** A pain report collected in the daily check-in or during a workout. */
@Serializable
data class PainReport(
    val area: BodyArea,
    val intensity: Int,               // 0-10 numeric rating
    val persistentDays: Int = 0,      // how many days the pain has been present
    val nightPain: Boolean = false,
    val weaknessOrNumbness: Boolean = false,
    val swellingOrTrauma: Boolean = false,
)

/** General (non-area) warning signs that stop all training recommendations. */
@Serializable
data class SystemicSymptoms(
    val chestPain: Boolean = false,
    val faintingOrDizziness: Boolean = false,
    val unusualBreathlessness: Boolean = false,
    val feverOrIllness: Boolean = false,
)

enum class AreaRestriction { NONE, AVOID_HIGH_STRESS, AVOID_ANY_STRESS, BLOCKED_SEEK_CARE }

data class SafetyAssessment(
    val blockAllTraining: Boolean,
    val areaRestrictions: Map<BodyArea, AreaRestriction>,
    val messages: List<String>,
    val seekCare: Boolean,
) {
    fun restrictionFor(area: BodyArea): AreaRestriction = areaRestrictions[area] ?: AreaRestriction.NONE

    /** Whether an exercise is allowed under the current restrictions. */
    fun allows(e: Exercise): Boolean {
        if (blockAllTraining) return false
        return e.jointStress.all { (area, stress) ->
            when (restrictionFor(area)) {
                AreaRestriction.NONE -> true
                AreaRestriction.AVOID_HIGH_STRESS -> stress < 2
                AreaRestriction.AVOID_ANY_STRESS, AreaRestriction.BLOCKED_SEEK_CARE -> stress < 1
            }
        }
    }

    /** Loads must not be increased on exercises that touch a restricted area. */
    fun freezesProgression(e: Exercise): Boolean =
        blockAllTraining || e.jointStress.any { (area, s) -> s > 0 && restrictionFor(area) != AreaRestriction.NONE }

    companion object {
        val CLEAR = SafetyAssessment(false, emptyMap(), emptyList(), false)
    }
}

/**
 * Conservative safety rules (see docs/SAFETY_RULES.md). The engine never diagnoses: it only restricts
 * recommendations and suggests a professional evaluation when warning signs are present.
 */
object SafetyEngine {
    const val RED_FLAG_INTENSITY = 7
    const val PERSISTENT_PAIN_DAYS = 14
    const val MODERATE_PAIN_INTENSITY = 4

    const val SEEK_CARE_MESSAGE =
        "Questi segnali meritano una valutazione da parte di un medico o di un professionista sanitario qualificato. " +
            "FitPilot non fornisce diagnosi né programmi di riabilitazione."
    const val EMERGENCY_MESSAGE =
        "Interrompi l'attività. Dolore al petto, svenimento o affanno insolito richiedono una valutazione medica immediata: " +
            "in caso di emergenza chiama il 112."

    fun assess(
        limitations: List<Limitation>,
        painReports: List<PainReport> = emptyList(),
        systemic: SystemicSymptoms = SystemicSymptoms(),
    ): SafetyAssessment {
        val messages = mutableListOf<String>()
        if (systemic.chestPain || systemic.faintingOrDizziness || systemic.unusualBreathlessness) {
            return SafetyAssessment(true, emptyMap(), listOf(EMERGENCY_MESSAGE), seekCare = true)
        }
        if (systemic.feverOrIllness) {
            return SafetyAssessment(
                true, emptyMap(),
                listOf("Con febbre o malessere generale oggi è meglio riposare. Riprendi quando ti senti bene."),
                seekCare = false,
            )
        }
        val restrictions = mutableMapOf<BodyArea, AreaRestriction>()
        fun tighten(area: BodyArea, r: AreaRestriction) {
            val cur = restrictions[area] ?: AreaRestriction.NONE
            if (r.ordinal > cur.ordinal) restrictions[area] = r
        }
        limitations.filter { it.active }.forEach { l ->
            tighten(
                l.area,
                when (l.severity) {
                    LimitationSeverity.MILD -> AreaRestriction.AVOID_HIGH_STRESS
                    LimitationSeverity.MODERATE -> AreaRestriction.AVOID_ANY_STRESS
                    LimitationSeverity.SEVERE -> AreaRestriction.AVOID_ANY_STRESS
                },
            )
        }
        var seekCare = false
        painReports.filter { it.intensity > 0 }.forEach { p ->
            val redFlag = p.intensity >= RED_FLAG_INTENSITY || p.nightPain || p.weaknessOrNumbness ||
                p.swellingOrTrauma || p.persistentDays >= PERSISTENT_PAIN_DAYS
            when {
                redFlag -> {
                    tighten(p.area, AreaRestriction.BLOCKED_SEEK_CARE)
                    seekCare = true
                    messages += "${p.area.labelIt}: segnali da non sottovalutare. Gli esercizi che sollecitano questa zona sono stati esclusi."
                }
                p.intensity >= MODERATE_PAIN_INTENSITY -> {
                    tighten(p.area, AreaRestriction.AVOID_ANY_STRESS)
                    messages += "${p.area.labelIt}: dolore moderato. Escludo gli esercizi che caricano la zona e non aumento i carichi collegati."
                }
                else -> {
                    tighten(p.area, AreaRestriction.AVOID_HIGH_STRESS)
                    messages += "${p.area.labelIt}: fastidio lieve. Evito gli esercizi più impegnativi per la zona; interrompi se il dolore aumenta."
                }
            }
        }
        if (seekCare) messages += SEEK_CARE_MESSAGE
        return SafetyAssessment(false, restrictions, messages, seekCare)
    }
}
