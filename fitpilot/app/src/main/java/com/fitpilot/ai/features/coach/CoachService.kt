package com.fitpilot.ai.features.coach

import com.fitpilot.ai.data.AppJson
import com.fitpilot.ai.data.CoachProvider
import com.fitpilot.ai.data.FitRepository
import com.fitpilot.ai.data.MeasureType
import com.fitpilot.ai.data.SettingsStore
import com.fitpilot.ai.data.TodayPlan
import com.fitpilot.ai.data.WorkoutManager
import com.fitpilot.ai.data.db.CoachMessageEntity
import com.fitpilot.ai.data.toEnumOr
import com.fitpilot.ai.features.nutrition.NutritionRepository
import com.fitpilot.ai.features.security.SecretStore
import com.fitpilot.engine.analytics.AnalyticsEngine
import com.fitpilot.engine.analytics.Point
import com.fitpilot.engine.coach.*
import com.fitpilot.engine.model.Muscle
import com.fitpilot.engine.progression.Recommendation
import com.fitpilot.engine.recovery.RecoveryResult
import com.fitpilot.engine.schedule.ScheduledSession
import com.fitpilot.engine.schedule.Scheduler
import com.fitpilot.engine.schedule.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Immutable snapshot of the user's data, read through the controlled [CoachData] functions. */
class CoachSnapshot(
    private val name: String,
    private val todayInfo: TodayInfo?,
    private val recs: Map<String, Recommendation>,
    private val progressInfo: ProgressInfo,
    private val neglected: List<Pair<Muscle, Double>>,
    private val recomp: RecompInfo,
    private val recoveryResult: RecoveryResult?,
    private val nutrition: String?,
    private val records: List<String>,
) : CoachData {
    override fun today() = todayInfo
    override fun recommendation(exerciseId: String) = recs[exerciseId]
    override fun progress() = progressInfo
    override fun neglectedMuscles() = neglected
    override fun recomposition() = recomp
    override fun recovery() = recoveryResult
    override fun nutritionToday() = nutrition
    override fun recentRecords() = records
    override fun userName() = name
    val knownExerciseIds: Set<String> get() = todayInfo?.items?.map { it.exercise.id }?.toSet().orEmpty()

    /** Minimized context for the optional generative provider: no name, age, photos, body measurements history or health records. */
    fun minimizedJson(goal: String, experience: String): String = buildJsonObject {
        put("obiettivo", goal)
        put("esperienza", experience)
        todayInfo?.let { t ->
            putJsonObject("allenamento_oggi") {
                put("nome", t.name); put("minuti_stimati", t.estimatedMinutes)
                putJsonArray("esercizi") {
                    t.items.forEach { i ->
                        addJsonObject {
                            put("id", i.exercise.id); put("nome", i.exercise.nameIt); put("serie", i.sets); put("ripetizioni", "${i.repMin}-${i.repMax}")
                            i.recommendation?.let { r -> r.weightKg?.let { put("carico_kg", it) }; put("indicazione", r.reason.take(200)) }
                        }
                    }
                }
            }
        }
        recoveryResult?.let { put("recupero", it.labelIt) }
        put("sedute_ultime_4_settimane", progressInfo.sessionsLast4Weeks)
        put("sedute_4_settimane_precedenti", progressInfo.sessionsPrev4Weeks)
        putJsonArray("miglioramenti") { progressInfo.improvements.take(5).forEach { add(it) } }
        putJsonArray("stalli") { progressInfo.stalls.take(5).forEach { add(it) } }
        putJsonArray("muscoli_trascurati") { neglected.take(5).forEach { add(it.first.labelIt) } }
        recomp.weightKgPerWeek?.let { put("variazione_peso_kg_settimana", (it * 100).roundToInt() / 100.0) }
        recomp.waistCmPerWeek?.let { put("variazione_vita_cm_settimana", (it * 100).roundToInt() / 100.0) }
        nutrition?.let { put("nutrizione_oggi", it) }
    }.toString()
}

data class CoachTurn(val reply: String, val actions: List<CoachAction>, val source: String, val warning: String? = null)

/**
 * Coach orchestration. The local, deterministic coach always works offline. The generative coach is used only when the
 * user selected a provider, stored a key and gave explicit consent; its output is validated by [GenerativeGuard] and
 * any proposed action still goes through the app engine and an explicit confirmation.
 */
class CoachService(
    private val repo: FitRepository,
    private val workouts: WorkoutManager,
    private val nutrition: NutritionRepository,
    private val secrets: SecretStore,
    private val settings: SettingsStore,
    /** Reads the stored API key of a provider; replaceable in tests (the Android Keystore is not available there). */
    private val apiKey: (CoachProvider) -> String? = { p -> secrets.get(SecretStore.apiKeyName(p.name)) },
) {
    private val local get() = LocalCoach(repo.library.value)

    suspend fun snapshot(pid: Long, plan: TodayPlan? = null): CoachSnapshot? {
        val bundle = repo.loadBundle(pid) ?: return null
        val lib = repo.library.value
        val today = repo.today()
        val todayPlan = plan ?: runCatching { repo.todayPlan(pid) }.getOrNull()
        val sessions = repo.sessionSummaries(pid)
        val todayInfo = todayPlan?.let { p ->
            TodayInfo(
                name = p.template.name,
                estimatedMinutes = p.template.copy(exercises = p.exercises).estimatedMinutes(),
                items = p.exercises.mapNotNull { pe -> lib[pe.exerciseId]?.let { TodayItem(it, pe.sets, pe.repMin, pe.repMax, p.recommendations[pe.exerciseId], pe.rationale) } },
                programRationale = repo.db.programs().active(pid)?.let { repo.rationale(it) }.orEmpty(),
                isPlannedToday = p.isToday,
            )
        }
        // Progress
        val last4 = sessions.count { it.dateEpochDay > today - 28 }
        val prev4 = sessions.count { it.dateEpochDay in (today - 56)..(today - 28) }
        val records = repo.db.tracking().records(pid)
        val improvements = mutableListOf<String>()
        val stalls = mutableListOf<String>()
        sessions.flatMap { s -> s.sets.map { it.exerciseId } }.distinct().forEach { id ->
            val trend = AnalyticsEngine.e1rmTrend(sessions.filter { it.dateEpochDay > today - 56 }, id)
            if (trend.size >= 3) {
                val first = trend.first().value; val last = trend.last().value
                val name = lib[id]?.nameIt ?: id
                val pct = (last - first) / first * 100
                if (pct >= 2.0) improvements += "$name: 1RM stimato +${pct.roundToInt()}%"
                else if (trend.takeLast(3).maxOf { it.value } <= trend.dropLast(3).maxOfOrNull { it.value } ?: Double.MAX_VALUE) stalls += "$name: nessun miglioramento nelle ultime 3 sedute"
            }
        }
        val program = repo.db.programs().active(pid)
        val adherence = program?.let { pr ->
            val sch = repo.db.programs().scheduled(pr.id).map { ScheduledSession(it.id, it.epochDay, it.templateIndex, it.week, it.status.toEnumOr(SessionStatus.PLANNED)) }
            Scheduler.adherence(sch, today)
        }
        val progress = ProgressInfo(last4, prev4, records.count { it.epochDay > today - 28 }, improvements.take(6), stalls.take(6), adherence)
        // Recomposition
        val measures = repo.db.tracking().measurements(pid)
        val weights = measures.filter { it.type == MeasureType.WEIGHT.name && it.epochDay > today - 42 }.map { Point(it.epochDay, it.value) }
        val waist = measures.filter { it.type == MeasureType.WAIST.name && it.epochDay > today - 56 }.map { Point(it.epochDay, it.value) }
        val strength = sessions.flatMap { s -> s.sets.map { it.exerciseId } }.distinct().mapNotNull { id ->
            val t = AnalyticsEngine.e1rmTrend(sessions.filter { it.dateEpochDay > today - 56 }, id)
            if (t.size >= 2) (t.last().value - t.first().value) / t.first().value * 100 else null
        }
        val targets = nutrition.targets(pid)
        val logs = repo.db.nutrition().logs(pid).filter { it.epochDay > today - 28 }
        val foods = repo.db.nutrition().foods().associateBy { it.id }
        val proteinByDay = logs.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { lg -> foods[lg.foodId]?.let { it.protein * lg.grams / 100 } ?: 0.0 } }
        val proteinAdherence = if (targets != null && proteinByDay.size >= 3) proteinByDay.values.count { it >= targets.proteinG * 0.9 }.toDouble() / proteinByDay.size else null
        val dataDays = (weights.map { it.epochDay } + proteinByDay.keys).distinct().size
        val recomp = RecompInfo(AnalyticsEngine.weeklySlope(weights), AnalyticsEngine.weeklySlope(waist), strength.takeIf { it.isNotEmpty() }?.average(), proteinAdherence, dataDays)
        // Nutrition today
        val todayLogs = logs.filter { it.epochDay == today }
        val nutritionText = if (todayLogs.isEmpty()) null else {
            val kcal = todayLogs.sumOf { lg -> foods[lg.foodId]?.let { it.kcal * lg.grams / 100 } ?: 0.0 }
            val prot = proteinByDay[today] ?: 0.0
            "Oggi hai registrato ${kcal.roundToInt()} kcal e ${prot.roundToInt()} g di proteine" +
                (targets?.let { " (obiettivi indicativi: ${it.kcal} kcal, ${it.proteinG} g di proteine)" } ?: "") + "."
        }
        val recordTexts = records.take(5).map { r -> "${lib[r.exerciseId]?.nameIt ?: r.exerciseId}: ${r.detail.ifBlank { r.value.toString() }}" }
        return CoachSnapshot(
            name = bundle.entity.name, todayInfo = todayInfo, recs = todayPlan?.recommendations.orEmpty(), progressInfo = progress,
            neglected = AnalyticsEngine.neglectedMuscles(sessions, lib), recomp = recomp, recoveryResult = todayPlan?.recovery ?: repo.recovery(pid),
            nutrition = nutritionText, records = recordTexts,
        )
    }

    suspend fun ask(pid: Long, text: String, useGenerative: Boolean): CoachTurn {
        val question = text.trim().take(1000)
        val dao = repo.db.coach()
        dao.insert(CoachMessageEntity(profileId = pid, fromUser = true, text = question, actionsJson = "[]", source = "USER", createdAt = repo.now()))
        val snap = snapshot(pid)
        val turn = if (snap == null) {
            CoachTurn("Completa prima la configurazione del profilo.", emptyList(), "LOCAL")
        } else {
            val localReply = local.answer(question, snap)
            val s = settings.current()
            // Pain and safety questions are always answered by the deterministic local rules.
            val canGenerate = useGenerative && s.coachProvider != CoachProvider.NONE && s.coachConsent && localReply.intent != Intent.PAIN
            if (!canGenerate) CoachTurn(localReply.text, localReply.actions, "LOCAL")
            else {
                val key = apiKey(s.coachProvider)
                if (key.isNullOrBlank()) CoachTurn(localReply.text, localReply.actions, "LOCAL", "Nessuna chiave API salvata: ha risposto il coach locale.")
                else {
                    val b = repo.loadBundle(pid)
                    val ctx = snap.minimizedJson(b?.profile?.primaryGoal?.labelIt ?: "", b?.profile?.experience?.labelIt ?: "")
                    val model = s.coachModel.ifBlank { s.coachProvider.defaultModel }
                    when (val r = GenerativeClient.call(s.coachProvider, model, key, GenerativeGuard.SYSTEM_PROMPT, GenerativeGuard.buildUserMessage(ctx, question))) {
                        is GenerativeClient.Result.Ok -> {
                            val parsed = GenerativeGuard.parse(r.text, snap.knownExerciseIds)
                            CoachTurn(parsed.reply, listOfNotNull(parsed.action), s.coachProvider.name,
                                parsed.rejectedAction?.let { "Un'azione proposta dal modello è stata scartata ($it)." })
                        }
                        is GenerativeClient.Result.Fail -> CoachTurn(localReply.text, localReply.actions, "LOCAL", r.message + " Ha risposto il coach locale.")
                    }
                }
            }
        }
        dao.insert(CoachMessageEntity(profileId = pid, fromUser = false, text = turn.reply, source = turn.source, createdAt = repo.now(),
            actionsJson = AppJson.encodeToString(ListSerializer(CoachAction.serializer()), turn.actions)))
        return turn
    }

    fun actionsOf(m: CoachMessageEntity): List<CoachAction> =
        runCatching { AppJson.decodeFromString(ListSerializer(CoachAction.serializer()), m.actionsJson) }.getOrDefault(emptyList())

    suspend fun clear(pid: Long) = repo.db.coach().clear(pid)
}

/** Minimal HTTPS clients (no SDK) for the optional providers. The key is sent only to the provider's own host. */
object GenerativeClient {
    sealed interface Result { data class Ok(val text: String) : Result; data class Fail(val message: String) : Result }

    private val json = Json { ignoreUnknownKeys = true }
    private val FALLBACK_MODELS = setOf("claude-opus-5-5", "claude-sonnet-5-5", "claude-fable-5-2", "claude-fable-5-1", "claude-opus-5")

    suspend fun call(provider: CoachProvider, model: String, key: String, system: String, user: String): Result = withContext(Dispatchers.IO) {
        runCatching {
            when (provider) {
                CoachProvider.ANTHROPIC -> anthropic(model, key, system, user)
                CoachProvider.OPENAI -> openai(model, key, system, user)
                CoachProvider.GEMINI -> gemini(model, key, system, user)
                CoachProvider.NONE -> Result.Fail("Nessun fornitore configurato.")
            }
        }.getOrElse { Result.Fail("Connessione al servizio non riuscita.") }
    }

    /**
     * The only way the coach reaches the network. Tests replace it with a fake provider to count requests; the real
     * one is [httpPost]. Nothing here is ever logged (the body contains the question and the key is in a header).
     */
    @Volatile internal var transport: (url: String, headers: Map<String, String>, body: String) -> Pair<Int, String> = ::httpPost

    private fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String> = transport(url, headers, body)

    private fun httpPost(url: String, headers: Map<String, String>, body: String): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 60_000
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally { c.disconnect() }
    }

    private fun httpError(code: Int): Result.Fail = Result.Fail(when (code) {
        401, 403 -> "Chiave API non valida o senza permessi."
        404 -> "Modello non disponibile per questa chiave."
        429 -> "Limite di richieste del fornitore raggiunto, riprova più tardi."
        in 500..599 -> "Il servizio del fornitore è temporaneamente non disponibile."
        else -> "Richiesta rifiutata dal fornitore (HTTP $code)."
    })

    private fun anthropic(model: String, key: String, system: String, user: String): Result {
        val body = buildJsonObject {
            put("model", model); put("max_tokens", 2000); put("system", system)
            putJsonObject("output_config") { put("effort", "low") }
            if (model in FALLBACK_MODELS) put("fallbacks", "default")
            putJsonArray("messages") { addJsonObject { put("role", "user"); put("content", user) } }
        }.toString()
        val headers = buildMap {
            put("x-api-key", key); put("anthropic-version", "2026-10-21")
            if (model in FALLBACK_MODELS) put("anthropic-beta", "server-side-fallback-2026-07-01")
        }
        val (code, text) = post("https://api.anthropic.com/v1/messages", headers, body)
        if (code !in 200..299) return httpError(code)
        val root = json.parseToJsonElement(text).jsonObject
        if (root["stop_reason"]?.jsonPrimitive?.contentOrNull == "refusal") return Result.Fail("Il modello ha declinato la richiesta.")
        val out = root["content"]?.jsonArray?.mapNotNull { b ->
            val o = b.jsonObject
            if (o["type"]?.jsonPrimitive?.contentOrNull == "text") o["text"]?.jsonPrimitive?.contentOrNull else null
        }?.joinToString("\n").orEmpty()
        return if (out.isBlank()) Result.Fail("Risposta vuota dal modello.") else Result.Ok(out)
    }

    private fun openai(model: String, key: String, system: String, user: String): Result {
        val body = buildJsonObject {
            put("model", model)
            putJsonObject("response_format") { put("type", "json_object") }
            putJsonArray("messages") {
                addJsonObject { put("role", "system"); put("content", system) }
                addJsonObject { put("role", "user"); put("content", user) }
            }
        }.toString()
        val (code, text) = post("https://api.openai.com/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body)
        if (code !in 200..299) return httpError(code)
        val out = json.parseToJsonElement(text).jsonObject["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        return if (out.isBlank()) Result.Fail("Risposta vuota dal modello.") else Result.Ok(out)
    }

    private fun gemini(model: String, key: String, system: String, user: String): Result {
        val safeModel = model.filter { it.isLetterOrDigit() || it in "-._" }
        val body = buildJsonObject {
            putJsonObject("systemInstruction") { putJsonArray("parts") { addJsonObject { put("text", system) } } }
            putJsonArray("contents") { addJsonObject { put("role", "user"); putJsonArray("parts") { addJsonObject { put("text", user) } } } }
            putJsonObject("generationConfig") { put("responseMimeType", "application/json") }
        }.toString()
        val (code, text) = post("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent", mapOf("x-goog-api-key" to key), body)
        if (code !in 200..299) return httpError(code)
        val out = json.parseToJsonElement(text).jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }?.joinToString("\n").orEmpty()
        return if (out.isBlank()) Result.Fail("Risposta vuota dal modello.") else Result.Ok(out)
    }
}
