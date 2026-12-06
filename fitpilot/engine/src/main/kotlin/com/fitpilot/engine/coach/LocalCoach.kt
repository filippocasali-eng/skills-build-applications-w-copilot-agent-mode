package com.fitpilot.engine.coach

import com.fitpilot.engine.library.ExerciseLibrary
import com.fitpilot.engine.library.TextNormalizer
import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.progression.ProgressionAction
import com.fitpilot.engine.progression.ProgressionEngine.fmt
import com.fitpilot.engine.progression.Recommendation
import com.fitpilot.engine.recovery.RecoveryResult
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

enum class Intent {
    TODAY_WORKOUT, WHY_EXERCISES, HOW_MUCH_WEIGHT, PROGRESS, WHY_NO_INCREASE, SHORT_TIME, MISSED_SESSION,
    MACHINE_BUSY, NEGLECTED_MUSCLES, RECOMPOSITION, IMPROVE, PAIN, NUTRITION, RECOVERY, RECORDS, GREETING, HELP, UNKNOWN
}

data class ParsedQuery(val intent: Intent, val exercise: Exercise?, val minutes: Int?)

data class TodayItem(val exercise: Exercise, val sets: Int, val repMin: Int, val repMax: Int, val recommendation: Recommendation?, val rationale: String)
data class TodayInfo(val name: String, val estimatedMinutes: Int, val items: List<TodayItem>, val programRationale: List<String>, val isPlannedToday: Boolean)
data class ProgressInfo(val sessionsLast4Weeks: Int, val sessionsPrev4Weeks: Int, val recordsLast4Weeks: Int, val improvements: List<String>, val stalls: List<String>, val adherence: Double?)
data class RecompInfo(val weightKgPerWeek: Double?, val waistCmPerWeek: Double?, val strengthChangePct: Double?, val proteinAdherence: Double?, val dataDays: Int)

/** Controlled, read-only functions through which the coach accesses the app data. */
interface CoachData {
    fun today(): TodayInfo?
    fun recommendation(exerciseId: String): Recommendation?
    fun progress(): ProgressInfo
    fun neglectedMuscles(): List<Pair<Muscle, Double>>
    fun recomposition(): RecompInfo
    fun recovery(): RecoveryResult?
    fun nutritionToday(): String?
    fun recentRecords(): List<String>
    fun userName(): String
}

@Serializable
enum class CoachActionType { ADAPT_DURATION, RESCHEDULE_MISSED, SWAP_EXERCISE, START_WORKOUT, OPEN_CHECKIN, OPEN_NUTRITION }

@Serializable
data class CoachAction(val type: CoachActionType, val label: String, val minutes: Int? = null, val exerciseId: String? = null, val requiresConfirmation: Boolean = true)

data class CoachReply(val text: String, val actions: List<CoachAction> = emptyList(), val intent: Intent)

/**
 * Offline conversational coach: intent rules + entity extraction + real app data. Never invents data:
 * when data is missing it says so. Not a medical professional.
 */
class LocalCoach(private val library: ExerciseLibrary) {

    private val rules: List<Pair<Intent, List<String>>> = listOf(
        Intent.PAIN to listOf("dolore", "male a", "mi fa male", "fastidio", "infortun", "fitta", "ferito"),
        Intent.SHORT_TIME to listOf("solo \\d+ minut", "\\d+ minut", "poco tempo", "ho fretta", "mezz ora", "un ora"),
        Intent.MISSED_SESSION to listOf("saltato", "salto", "non sono andato", "perso l allenamento", "ho perso", "non ho potuto"),
        Intent.MACHINE_BUSY to listOf("occupat", "non c e", "manca", "non disponibile", "sostitu", "cambia esercizio", "alternativ"),
        Intent.WHY_NO_INCREASE to listOf("perche non aument", "non aumento", "non salgo", "bloccato", "stallo", "plateau", "non miglioro"),
        Intent.HOW_MUCH_WEIGHT to listOf("quanto peso", "che peso", "quanti kg", "quanto carico", "che carico"),
        Intent.WHY_EXERCISES to listOf("perche hai scelto", "perche questi", "perche quest", "come mai", "motivo"),
        Intent.NEGLECTED_MUSCLES to listOf("trascur", "muscoli dimentic", "cosa non alleno", "squilibri"),
        Intent.RECOMPOSITION to listOf("ricomposizione", "massa grassa", "dimagr", "sto perdendo", "girovita", "peso corporeo"),
        Intent.RECORDS to listOf("record", "pr ", "massimale"),
        Intent.PROGRESS to listOf("sto miglior", "progress", "come sto andando", "miglioramenti", "andamento"),
        Intent.IMPROVE to listOf("cosa posso miglior", "consigli", "migliorare", "cosa sbaglio"),
        Intent.NUTRITION to listOf("calorie", "proteine", "mangiare", "dieta", "nutrizion", "macro"),
        Intent.RECOVERY to listOf("recupero", "stanco", "affaticat", "riposo", "sonno"),
        Intent.TODAY_WORKOUT to listOf("oggi", "cosa devo allenare", "allenamento di oggi", "cosa faccio", "prossimo allenamento", "scheda"),
        Intent.GREETING to listOf("^ciao", "^buongiorno", "^buonasera", "^hey", "^salve"),
        Intent.HELP to listOf("aiuto", "cosa sai fare", "come funzioni", "help"),
    )

    fun parse(text: String): ParsedQuery {
        val n = " " + TextNormalizer.normalize(text) + " "
        val minutes = Regex("(\\d{1,3}) ?min").find(n)?.groupValues?.get(1)?.toIntOrNull()
            ?: if (n.contains("mezz ora")) 30 else if (n.contains(" un ora")) 60 else null
        val exercise = findExercise(n)
        val intent = rules.firstOrNull { (_, patterns) -> patterns.any { Regex(it).containsMatchIn(n.trim()) } }?.first
            ?: if (exercise != null) Intent.HOW_MUCH_WEIGHT else Intent.UNKNOWN
        return ParsedQuery(intent, exercise, minutes)
    }

    private fun findExercise(normalized: String): Exercise? {
        // Longest matching name wins (e.g. "panca piana con manubri" over "panca piana").
        return library.all.flatMap { e -> (listOf(e.nameIt, e.nameEn) + e.synonyms).map { e to TextNormalizer.normalize(it) } }
            .filter { (_, name) -> name.length >= 4 && normalized.contains(" $name ") }
            .maxByOrNull { it.second.length }?.first
    }

    fun answer(text: String, data: CoachData): CoachReply {
        val q = parse(text)
        return when (q.intent) {
            Intent.PAIN -> CoachReply(
                "Mi dispiace. Non posso fare diagnosi, ma posso rendere l'allenamento più prudente: segnala la zona nel check-in di oggi " +
                    "e ometterò gli esercizi che la sollecitano, senza aumentare i carichi collegati. Se il dolore è forte, persistente, " +
                    "notturno o accompagnato da debolezza o formicolio, rivolgiti a un medico o a un professionista sanitario.",
                listOf(CoachAction(CoachActionType.OPEN_CHECKIN, "Apri il check-in", requiresConfirmation = false)), q.intent)
            Intent.TODAY_WORKOUT -> today(data, q)
            Intent.WHY_EXERCISES -> whyExercises(data, q)
            Intent.HOW_MUCH_WEIGHT, Intent.WHY_NO_INCREASE -> weight(data, q)
            Intent.SHORT_TIME -> shortTime(data, q)
            Intent.MISSED_SESSION -> CoachReply(
                "Nessun problema. Non sommo il volume perso: la prossima sessione riprende l'allenamento saltato e il resto della settimana scorre di conseguenza.",
                listOf(CoachAction(CoachActionType.RESCHEDULE_MISSED, "Riorganizza la settimana")), q.intent)
            Intent.MACHINE_BUSY -> {
                val ex = q.exercise ?: data.today()?.items?.firstOrNull()?.exercise
                if (ex == null) CoachReply("Dimmi quale esercizio vuoi sostituire (es. \"la leg press è occupata\").", intent = q.intent)
                else CoachReply("Ti propongo alternative per ${ex.nameIt} che allenano gli stessi muscoli con attrezzatura diversa.",
                    listOf(CoachAction(CoachActionType.SWAP_EXERCISE, "Scegli un'alternativa a ${ex.nameIt}", exerciseId = ex.id)), q.intent)
            }
            Intent.NEGLECTED_MUSCLES -> {
                val list = data.neglectedMuscles()
                if (list.isEmpty()) CoachReply("Non ho ancora abbastanza allenamenti registrati per valutarlo, oppure stai coprendo bene tutti i gruppi principali.", intent = q.intent)
                else CoachReply("Nelle ultime 2 settimane questi muscoli hanno ricevuto poche serie allenanti: " +
                    list.take(5).joinToString { "${it.first.labelIt.lowercase()} (${fmt((it.second * 10).roundToInt() / 10.0)} serie/sett.)" } +
                    ". Puoi aggiungerli come muscoli prioritari dal profilo: il programma ne terrà conto.", intent = q.intent)
            }
            Intent.RECOMPOSITION -> recomp(data, q)
            Intent.PROGRESS, Intent.RECORDS -> progress(data, q)
            Intent.IMPROVE -> improve(data, q)
            Intent.NUTRITION -> CoachReply(data.nutritionToday() ?: "Non hai ancora registrato pasti oggi. Apri il diario alimentare per vedere obiettivi e consumi.",
                listOf(CoachAction(CoachActionType.OPEN_NUTRITION, "Apri nutrizione", requiresConfirmation = false)), q.intent)
            Intent.RECOVERY -> {
                val r = data.recovery()
                if (r == null) CoachReply("Fai il check-in di oggi per una stima del recupero.", listOf(CoachAction(CoachActionType.OPEN_CHECKIN, "Check-in", requiresConfirmation = false)), q.intent)
                else CoachReply("${r.labelIt}. " + r.explanation.joinToString(" ") + " È una stima basata su dati e sensazioni, non una misura fisiologica.", intent = q.intent)
            }
            Intent.GREETING -> CoachReply("Ciao ${data.userName()}! Chiedimi cosa allenare oggi, quanto peso usare o come stanno andando i tuoi progressi.", intent = q.intent)
            Intent.HELP, Intent.UNKNOWN -> CoachReply(
                (if (q.intent == Intent.UNKNOWN) "Non sono sicuro di aver capito. " else "") +
                    "Posso aiutarti con: allenamento di oggi, scelta degli esercizi, carichi consigliati, progressi e record, " +
                    "muscoli trascurati, ricomposizione corporea, recupero, nutrizione, sessioni saltate, poco tempo e macchinari occupati.", intent = q.intent)
        }
    }

    private fun today(data: CoachData, q: ParsedQuery): CoachReply {
        val t = data.today() ?: return CoachReply("Non c'è ancora un programma attivo: completa il profilo per generarne uno.", intent = q.intent)
        val lines = t.items.joinToString("\n") { i ->
            val w = i.recommendation?.weightKg?.let { " · ${fmt(it)} kg" } ?: ""
            "• ${i.exercise.nameIt}: ${i.sets}×${i.repMin}-${i.repMax}$w"
        }
        val head = if (t.isPlannedToday) "Oggi è in programma ${t.name} (circa ${t.estimatedMinutes} min):" else "Il prossimo allenamento è ${t.name} (circa ${t.estimatedMinutes} min):"
        return CoachReply("$head\n$lines", listOf(CoachAction(CoachActionType.START_WORKOUT, "Inizia allenamento", requiresConfirmation = false)), q.intent)
    }

    private fun whyExercises(data: CoachData, q: ParsedQuery): CoachReply {
        val t = data.today() ?: return CoachReply("Non c'è un programma attivo.", intent = q.intent)
        val item = q.exercise?.let { ex -> t.items.firstOrNull { it.exercise.id == ex.id } }
        if (item != null) return CoachReply("${item.exercise.nameIt}: ${item.rationale}", intent = q.intent)
        return CoachReply((t.programRationale + t.items.take(4).map { "${it.exercise.nameIt}: ${it.rationale}" }).joinToString("\n"), intent = q.intent)
    }

    private fun weight(data: CoachData, q: ParsedQuery): CoachReply {
        val ex = q.exercise ?: return CoachReply("Per quale esercizio? Ad esempio: \"quanto peso per la panca piana?\"", intent = q.intent)
        val r = data.recommendation(ex.id)
            ?: return CoachReply("Non ho ancora dati su ${ex.nameIt}. La prima volta faremo una calibrazione: parti leggero e aumenta finché il range richiesto lascia 2-3 ripetizioni in riserva.", intent = q.intent)
        val w = r.weightKg?.let { "${fmt(it)} kg" } ?: "carico da calibrare"
        val prefix = when {
            q.intent == Intent.WHY_NO_INCREASE && r.action == ProgressionAction.INCREASE_LOAD -> "In realtà la prossima volta è previsto un aumento. "
            q.intent == Intent.WHY_NO_INCREASE -> "Ecco perché per ora non aumento: "
            else -> "Per ${ex.nameIt} ti consiglio $w per ${r.targetReps} ripetizioni (RIR ${r.targetRir}). "
        }
        return CoachReply(prefix + r.reason, intent = q.intent)
    }

    private fun shortTime(data: CoachData, q: ParsedQuery): CoachReply {
        val allowed = listOf(20, 30, 45, 60, 90)
        val m = q.minutes?.let { v -> allowed.minBy { kotlin.math.abs(it - v) } } ?: 30
        return CoachReply("Posso adattare la seduta a $m minuti: tengo gli esercizi principali, riduco le serie degli accessori e, se serve, li abbino in superserie. Vuoi applicare la modifica?",
            listOf(CoachAction(CoachActionType.ADAPT_DURATION, "Adatta a $m minuti", minutes = m)), q.intent)
    }

    private fun progress(data: CoachData, q: ParsedQuery): CoachReply {
        val p = data.progress()
        if (p.sessionsLast4Weeks == 0) return CoachReply("Non ci sono ancora allenamenti registrati nelle ultime 4 settimane: dopo qualche seduta potrò mostrarti i progressi reali.", intent = q.intent)
        val parts = mutableListOf("Ultime 4 settimane: ${p.sessionsLast4Weeks} allenamenti" + if (p.sessionsPrev4Weeks > 0) " (prima ${p.sessionsPrev4Weeks})." else ".")
        p.adherence?.let { parts += "Aderenza al programma: ${(it * 100).roundToInt()}%." }
        if (p.recordsLast4Weeks > 0) parts += "Nuovi record: ${p.recordsLast4Weeks}."
        if (p.improvements.isNotEmpty()) parts += "Miglioramenti: " + p.improvements.take(4).joinToString("; ") + "."
        if (p.stalls.isNotEmpty()) parts += "In stallo: " + p.stalls.take(3).joinToString("; ") + "."
        if (q.intent == Intent.RECORDS) data.recentRecords().takeIf { it.isNotEmpty() }?.let { parts += "Record recenti: " + it.take(5).joinToString("; ") + "." }
        return CoachReply(parts.joinToString(" "), intent = q.intent)
    }

    private fun recomp(data: CoachData, q: ParsedQuery): CoachReply {
        val r = data.recomposition()
        if (r.dataDays < 14 || (r.weightKgPerWeek == null && r.strengthChangePct == null)) return CoachReply(
            "Per valutare la ricomposizione servono almeno 2 settimane di pesate (meglio 3-4 a settimana), qualche misura del girovita e allenamenti registrati. Al momento i dati non bastano.", intent = q.intent)
        val parts = mutableListOf<String>()
        r.weightKgPerWeek?.let { parts += "Peso: ${String.format(java.util.Locale.ITALY, "%+.2f", it)} kg/settimana." }
        r.waistCmPerWeek?.let { parts += "Girovita: ${String.format(java.util.Locale.ITALY, "%+.2f", it)} cm/settimana." }
        r.strengthChangePct?.let { parts += "Forza stimata sugli esercizi principali: ${String.format(java.util.Locale.ITALY, "%+.1f", it)}%." }
        r.proteinAdherence?.let { parts += "Giorni con proteine a target: ${(it * 100).roundToInt()}%." }
        val verdict = when {
            (r.strengthChangePct ?: 0.0) > 0 && (r.waistCmPerWeek ?: 0.0) <= 0 && kotlin.math.abs(r.weightKgPerWeek ?: 0.0) < 0.3 ->
                "Andamento coerente con una ricomposizione: forza in aumento e girovita stabile o in calo."
            (r.weightKgPerWeek ?: 0.0) < -1.0 -> "Stai perdendo peso molto rapidamente: valuta di aumentare un po' le calorie per proteggere la massa muscolare."
            (r.strengthChangePct ?: 0.0) < 0 -> "La forza è in calo: controlla recupero, sonno e apporto proteico."
            else -> "Andamento stabile: continua a raccogliere dati per una valutazione più affidabile."
        }
        return CoachReply((parts + verdict).joinToString(" "), intent = q.intent)
    }

    private fun improve(data: CoachData, q: ParsedQuery): CoachReply {
        val tips = mutableListOf<String>()
        val p = data.progress()
        p.adherence?.let { if (it < 0.75) tips += "La costanza è la leva principale: hai completato il ${(it * 100).roundToInt()}% delle sedute; valuta meno giorni ma più regolari." }
        data.neglectedMuscles().take(2).forEach { tips += "Aggiungi qualche serie per ${it.first.labelIt.lowercase()}." }
        if (p.stalls.isNotEmpty()) tips += "Stallo su ${p.stalls.first()}: valuta una variante o una settimana di scarico."
        val r = data.recomposition()
        r.proteinAdherence?.let { if (it < 0.6) tips += "Raggiungi il target proteico più spesso (ora ${(it * 100).roundToInt()}% dei giorni)." }
        if (tips.isEmpty()) tips += "Non vedo criticità nei dati attuali: continua così e registra RIR e sensazioni per affinare le raccomandazioni."
        return CoachReply(tips.joinToString("\n• ", prefix = "• "), intent = q.intent)
    }
}
