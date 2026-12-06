package com.fitpilot.engine.library

import com.fitpilot.engine.model.BodyArea
import com.fitpilot.engine.model.Difficulty
import com.fitpilot.engine.model.Equipment
import com.fitpilot.engine.model.Exercise
import com.fitpilot.engine.model.ExerciseType
import com.fitpilot.engine.model.LoadType
import com.fitpilot.engine.model.LoggingMode
import com.fitpilot.engine.model.MovementPattern
import com.fitpilot.engine.model.Muscle
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** JSON representation of the exercise asset files (see docs-schema-exercise.md). */
@Serializable
data class ExerciseJson(
    val id: String,
    val nameIt: String,
    val nameEn: String,
    val synonyms: List<String> = emptyList(),
    val description: String = "",
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String> = emptyList(),
    val pattern: String,
    val equipment: List<String>,
    val difficulty: String,
    val type: String,
    val logging: String,
    val loadType: String,
    val unilateral: Boolean = false,
    val homeFriendly: Boolean = false,
    val instructions: List<String> = emptyList(),
    val commonMistakes: List<String> = emptyList(),
    val safety: String = "",
    val jointStress: Map<String, Int> = emptyMap(),
    val defaultRepRange: List<Int> = listOf(8, 12),
    val source: String = "",
)

class ExerciseParseException(message: String) : IllegalArgumentException(message)

object ExerciseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseArray(text: String): List<Exercise> =
        json.decodeFromString<List<ExerciseJson>>(text).map { toDomain(it) }

    fun toDomain(j: ExerciseJson): Exercise {
        fun <T : Enum<T>> parse(values: Array<T>, s: String, field: String): T =
            values.firstOrNull { it.name == s } ?: throw ExerciseParseException("${j.id}: invalid $field '$s'")
        require(j.id.matches(Regex("[a-z0-9_]+"))) { "invalid id ${j.id}" }
        if (j.primaryMuscles.isEmpty()) throw ExerciseParseException("${j.id}: no primary muscles")
        val range = j.defaultRepRange
        if (range.size != 2 || range[0] > range[1] || range[0] <= 0) throw ExerciseParseException("${j.id}: invalid rep range")
        return Exercise(
            id = j.id,
            nameIt = j.nameIt.trim(),
            nameEn = j.nameEn.trim(),
            synonyms = j.synonyms,
            description = j.description,
            primaryMuscles = j.primaryMuscles.map { parse(Muscle.entries.toTypedArray(), it, "muscle") }.toSet(),
            secondaryMuscles = j.secondaryMuscles.map { parse(Muscle.entries.toTypedArray(), it, "muscle") }.toSet(),
            pattern = parse(MovementPattern.entries.toTypedArray(), j.pattern, "pattern"),
            equipment = j.equipment.map { parse(Equipment.entries.toTypedArray(), it, "equipment") }.toSet(),
            difficulty = parse(Difficulty.entries.toTypedArray(), j.difficulty, "difficulty"),
            type = parse(ExerciseType.entries.toTypedArray(), j.type, "type"),
            logging = parse(LoggingMode.entries.toTypedArray(), j.logging, "logging"),
            loadType = parse(LoadType.entries.toTypedArray(), j.loadType, "loadType"),
            unilateral = j.unilateral,
            homeFriendly = j.homeFriendly,
            instructions = j.instructions,
            commonMistakes = j.commonMistakes,
            safety = j.safety,
            jointStress = j.jointStress.mapKeys { parse(BodyArea.entries.toTypedArray(), it.key, "jointStress") }
                .mapValues { it.value.coerceIn(0, 2) },
            defaultRepMin = range[0],
            defaultRepMax = range[1],
            source = j.source,
        )
    }

    fun toJson(e: Exercise): ExerciseJson = ExerciseJson(
        id = e.id, nameIt = e.nameIt, nameEn = e.nameEn, synonyms = e.synonyms, description = e.description,
        primaryMuscles = e.primaryMuscles.map { it.name }, secondaryMuscles = e.secondaryMuscles.map { it.name },
        pattern = e.pattern.name, equipment = e.equipment.map { it.name }, difficulty = e.difficulty.name,
        type = e.type.name, logging = e.logging.name, loadType = e.loadType.name, unilateral = e.unilateral,
        homeFriendly = e.homeFriendly, instructions = e.instructions, commonMistakes = e.commonMistakes,
        safety = e.safety, jointStress = e.jointStress.mapKeys { it.key.name },
        defaultRepRange = listOf(e.defaultRepMin, e.defaultRepMax), source = e.source,
    )
}

/** In-memory, immutable index over the exercise catalogue with search helpers. */
class ExerciseLibrary(exercises: List<Exercise>) {
    val all: List<Exercise> = exercises.distinctBy { it.id }.sortedBy { it.nameIt.lowercase() }
    private val byId: Map<String, Exercise> = all.associateBy { it.id }

    operator fun get(id: String): Exercise? = byId[id]
    fun require(id: String): Exercise = byId[id] ?: throw NoSuchElementException("Unknown exercise $id")
    val size: Int get() = all.size

    fun byMuscle(m: Muscle): List<Exercise> = all.filter { m in it.primaryMuscles }
    fun byEquipment(e: Equipment): List<Exercise> = all.filter { e in it.equipment }
    fun byPattern(p: MovementPattern): List<Exercise> = all.filter { it.pattern == p }

    /**
     * Accent/case-insensitive search across Italian name, English name and synonyms.
     * Results are ranked: exact prefix > word prefix > substring.
     */
    fun search(query: String, limit: Int = 50): List<Exercise> {
        val q = TextNormalizer.normalize(query)
        if (q.isBlank()) return all.take(limit)
        val tokens = q.split(' ').filter { it.isNotBlank() }
        return all.mapNotNull { e ->
            val names = (listOf(e.nameIt, e.nameEn) + e.synonyms).map { TextNormalizer.normalize(it) }
            val score = names.maxOf { n ->
                when {
                    n == q -> 100
                    n.startsWith(q) -> 80
                    tokens.all { t -> n.split(' ').any { w -> w.startsWith(t) } } -> 60
                    tokens.all { t -> n.contains(t) } -> 40
                    else -> 0
                }
            }
            if (score > 0) e to score else null
        }.sortedWith(compareByDescending<Pair<Exercise, Int>> { it.second }.thenBy { it.first.nameIt })
            .take(limit).map { it.first }
    }

    /** Best match of a free-text exercise name (used by CSV import and the local coach). */
    fun bestMatch(name: String): Exercise? {
        val n = TextNormalizer.normalize(name)
        if (n.isBlank()) return null
        all.firstOrNull { e -> (listOf(e.nameIt, e.nameEn) + e.synonyms).any { TextNormalizer.normalize(it) == n } }?.let { return it }
        val tokens = n.split(' ').filter { it.length > 1 }.toSet()
        if (tokens.isEmpty()) return null
        return all.map { e ->
            val best = (listOf(e.nameIt, e.nameEn) + e.synonyms).maxOf { cand ->
                val ct = TextNormalizer.normalize(cand).split(' ').filter { it.length > 1 }.toSet()
                if (ct.isEmpty()) 0.0 else (tokens intersect ct).size.toDouble() / (tokens union ct).size
            }
            e to best
        }.filter { it.second >= 0.5 }.maxByOrNull { it.second }?.first
    }
}

object TextNormalizer {
    private val accents = mapOf('à' to 'a', 'á' to 'a', 'è' to 'e', 'é' to 'e', 'ì' to 'i', 'í' to 'i', 'ò' to 'o', 'ó' to 'o', 'ù' to 'u', 'ú' to 'u')
    fun normalize(s: String): String = s.lowercase()
        .map { accents[it] ?: it }
        .joinToString("")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
