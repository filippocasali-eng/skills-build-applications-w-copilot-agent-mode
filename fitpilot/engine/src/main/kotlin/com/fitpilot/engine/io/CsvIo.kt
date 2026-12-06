package com.fitpilot.engine.io

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** RFC 4180 CSV reader/writer with auto-detected delimiter (comma or semicolon). */
object Csv {
    fun parse(text: String): List<List<String>> {
        val clean = text.removePrefix("﻿")
        val firstLine = clean.lineSequence().firstOrNull().orEmpty()
        val delim = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < clean.length) {
            val c = clean[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < clean.length && clean[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                delim -> { row += field.toString(); field.clear() }
                '\r' -> {}
                '\n' -> { row += field.toString(); field.clear(); if (row.any { it.isNotEmpty() }) rows += row; row = mutableListOf() }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row += field.toString(); if (row.any { it.isNotEmpty() }) rows += row }
        return rows
    }

    fun escape(v: String): String = if (v.any { it == ',' || it == '"' || it == '\n' || it == ';' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    fun write(header: List<String>, rows: List<List<String>>): String =
        (listOf(header) + rows).joinToString("\r\n") { r -> r.joinToString(",") { escape(it) } } + "\r\n"
}

data class ImportedSet(
    val workoutKey: String,
    val workoutName: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val exerciseName: String,
    val setIndex: Int,
    val weightKg: Double?,
    val reps: Int?,
    val durationSec: Int?,
    val distanceM: Double?,
    val rpe: Double?,
    val isWarmup: Boolean,
    val notes: String,
)

enum class CsvFormat { STRONG, HEVY, FITPILOT, UNKNOWN }

data class ImportResult(val format: CsvFormat, val sets: List<ImportedSet>, val errors: List<String>)

/** Imports workout history exported by compatible trackers. Invalid rows are reported, never silently invented. */
object WorkoutCsvImporter {
    val FITPILOT_HEADER = listOf("date", "start_time", "end_time", "workout", "exercise_id", "exercise", "set_index", "warmup", "weight_kg", "reps", "duration_s", "distance_m", "rir", "rpe", "pain", "notes")

    fun detect(header: List<String>): CsvFormat {
        val h = header.map { it.trim().lowercase() }
        return when {
            "exercise_title" in h && "set_index" in h -> CsvFormat.HEVY
            "exercise name" in h && "set order" in h -> CsvFormat.STRONG
            "exercise_id" in h && "set_index" in h -> CsvFormat.FITPILOT
            else -> CsvFormat.UNKNOWN
        }
    }

    private fun num(s: String?): Double? = s?.trim()?.replace(',', '.')?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    private val dateFormats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "d MMM yyyy, HH:mm", "dd MMM yyyy, HH:mm", "yyyy-MM-dd'T'HH:mm:ss")
        .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    fun parseDateTime(s: String, zone: ZoneId): Long? {
        val t = s.trim()
        dateFormats.forEach { f -> runCatching { return LocalDateTime.parse(t, f).atZone(zone).toInstant().toEpochMilli() } }
        runCatching { return LocalDate.parse(t).atStartOfDay(zone).toInstant().toEpochMilli() }
        return null
    }

    fun import(text: String, zone: ZoneId = ZoneId.of("Europe/Rome")): ImportResult {
        val rows = Csv.parse(text)
        if (rows.isEmpty()) return ImportResult(CsvFormat.UNKNOWN, emptyList(), listOf("File vuoto"))
        val header = rows.first().map { it.trim().lowercase() }
        val format = detect(header)
        if (format == CsvFormat.UNKNOWN) return ImportResult(format, emptyList(), listOf("Formato non riconosciuto: sono supportati CSV di Strong, Hevy e FitPilot."))
        fun col(r: List<String>, name: String) = header.indexOf(name).takeIf { it >= 0 }?.let { r.getOrNull(it) }
        val errors = mutableListOf<String>()
        val sets = rows.drop(1).mapIndexedNotNull { idx, r ->
            val line = idx + 2
            try {
                when (format) {
                    CsvFormat.STRONG -> {
                        val start = parseDateTime(col(r, "date") ?: "", zone) ?: error("data non valida")
                        val durationMin = col(r, "duration")?.let { d -> Regex("(\\d+)h").find(d)?.groupValues?.get(1)?.toInt()?.times(60) ?: 0 } ?: 0
                        val durMinutes = durationMin + (col(r, "duration")?.let { d -> Regex("(\\d+)m").find(d)?.groupValues?.get(1)?.toInt() } ?: 0)
                        val setOrder = col(r, "set order") ?: ""
                        ImportedSet("strong-$start-${col(r, "workout name")}", col(r, "workout name") ?: "Allenamento importato", start,
                            start + durMinutes * 60_000L, col(r, "exercise name")?.trim() ?: error("esercizio mancante"),
                            setOrder.toIntOrNull() ?: 0, num(col(r, "weight")), num(col(r, "reps"))?.toInt(), num(col(r, "seconds"))?.toInt(),
                            num(col(r, "distance")), num(col(r, "rpe")), setOrder.equals("W", true), col(r, "notes").orEmpty())
                    }
                    CsvFormat.HEVY -> {
                        val start = parseDateTime(col(r, "start_time") ?: "", zone) ?: error("data non valida")
                        val end = parseDateTime(col(r, "end_time") ?: "", zone) ?: start
                        ImportedSet("hevy-$start-${col(r, "title")}", col(r, "title") ?: "Allenamento importato", start, end,
                            col(r, "exercise_title")?.trim() ?: error("esercizio mancante"), col(r, "set_index")?.toIntOrNull() ?: 0,
                            num(col(r, "weight_kg")), num(col(r, "reps"))?.toInt(), num(col(r, "duration_seconds"))?.toInt(),
                            num(col(r, "distance_km"))?.times(1000), num(col(r, "rpe")), col(r, "set_type").equals("warmup", true),
                            col(r, "exercise_notes").orEmpty())
                    }
                    CsvFormat.FITPILOT -> {
                        val start = parseDateTime(col(r, "start_time") ?: col(r, "date") ?: "", zone) ?: error("data non valida")
                        val end = parseDateTime(col(r, "end_time") ?: "", zone) ?: start
                        ImportedSet("fp-$start", col(r, "workout") ?: "Allenamento", start, end, col(r, "exercise_id")?.ifBlank { null } ?: col(r, "exercise") ?: error("esercizio mancante"),
                            col(r, "set_index")?.toIntOrNull() ?: 0, num(col(r, "weight_kg")), num(col(r, "reps"))?.toInt(), num(col(r, "duration_s"))?.toInt(),
                            num(col(r, "distance_m")), num(col(r, "rpe")), col(r, "warmup") == "1" || col(r, "warmup").equals("true", true), col(r, "notes").orEmpty())
                    }
                    CsvFormat.UNKNOWN -> null
                }?.also { s ->
                    if ((s.weightKg ?: 0.0) < 0 || (s.weightKg ?: 0.0) > 1000 || (s.reps ?: 0) < 0 || (s.reps ?: 0) > 1000) error("valori fuori intervallo")
                }
            } catch (e: Exception) {
                errors += "Riga $line: ${e.message}"; null
            }
        }
        return ImportResult(format, sets, errors)
    }
}
