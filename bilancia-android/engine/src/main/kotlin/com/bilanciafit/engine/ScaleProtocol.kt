package com.bilanciafit.engine

import kotlin.math.abs

/** Raw data from the scale: a GATT notification ([source] = short characteristic UUID) or advertising data ("adv"). */
class Packet(val source: String, val bytes: ByteArray, val timeMs: Long) {
    fun u16(off: Int, littleEndian: Boolean): Int {
        val a = bytes[off].toInt() and 0xFF
        val b = bytes[off + 1].toInt() and 0xFF
        return if (littleEndian) a or (b shl 8) else (a shl 8) or b
    }
    fun hex(): String = bytes.joinToString(" ") { "%02x".format(it) }
}

/** Where a vendor protocol keeps the weight, learned once from the number shown on the display. */
data class WeightMapping(
    val source: String,
    val offset: Int,
    val littleEndian: Boolean,
    val divisor: Int,
    val length: Int,
) {
    fun read(p: Packet): Double? {
        if (p.source != source || p.bytes.size != length || offset + 1 >= p.bytes.size) return null
        return p.u16(offset, littleEndian) / divisor.toDouble()
    }
}

data class ImpedanceMapping(val offset: Int, val littleEndian: Boolean) {
    fun read(p: Packet): Int? {
        if (offset + 1 >= p.bytes.size) return null
        return p.u16(offset, littleEndian).takeIf { it in 200..1500 }
    }
}

/** A reading decoded from one packet. */
data class Reading(val weightKg: Double, val impedanceOhm: Int? = null, val fatPct: Double? = null)

/**
 * Decodes scale packets.
 * 1. Bluetooth SIG standard Weight Scale (0x2A9D) and Body Composition (0x2A9C) characteristics.
 * 2. Otherwise a [WeightMapping] learned by [calibrate], plus an optional [ImpedanceMapping].
 */
object ScaleDecoder {
    const val WEIGHT_MEASUREMENT = "2a9d"
    const val BODY_COMPOSITION = "2a9c"

    fun decode(p: Packet, weight: WeightMapping?, impedance: ImpedanceMapping?): Reading? {
        val b = p.bytes
        when (p.source) {
            WEIGHT_MEASUREMENT -> {
                if (b.size < 3) return null
                val imperial = b[0].toInt() and 1 == 1
                val raw = p.u16(1, true)
                return Reading(if (imperial) raw * 0.01 / 2.20462 else raw * 0.005)
            }
            BODY_COMPOSITION -> return decodeBodyComposition(p)
        }
        val w = weight?.read(p) ?: return null
        if (w > 250) return null
        return Reading(w, impedance?.read(p))
    }

    private fun decodeBodyComposition(p: Packet): Reading? {
        val b = p.bytes
        if (b.size < 4) return null
        val flags = p.u16(0, true)
        var i = 2
        val fat = p.u16(i, true) * 0.1; i += 2
        if (flags and 0x02 != 0) i += 7          // time stamp
        if (flags and 0x04 != 0) i += 1          // user id
        for (bit in listOf(0x08, 0x10, 0x20, 0x40, 0x80, 0x100)) if (flags and bit != 0) i += 2
        var z: Int? = null
        if (flags and 0x200 != 0 && i + 1 < b.size) { z = (p.u16(i, true) * 0.1).toInt(); i += 2 }
        var w: Double? = null
        if (flags and 0x400 != 0 && i + 1 < b.size) w = p.u16(i, true) * 0.005
        return w?.let { Reading(it, z, fat.takeIf { f -> f > 0 }) }
    }

    /**
     * Finds the bytes that hold [displayedKg] in the recent [packets], newest first.
     * Tries every offset, both byte orders and the common resolutions (0.1, 0.01, 0.005, 0.05 kg).
     */
    fun calibrate(packets: List<Packet>, displayedKg: Double, tolerance: Double = 0.11): WeightMapping? {
        val divisors = listOf(10, 100, 200, 20)
        for (p in packets.asReversed()) {
            if (p.source == WEIGHT_MEASUREMENT || p.source == BODY_COMPOSITION) continue
            for (div in divisors) for (off in 0 until p.bytes.size - 1) for (le in listOf(false, true)) {
                val v = p.u16(off, le) / div.toDouble()
                if (abs(v - displayedKg) <= tolerance) {
                    val m = WeightMapping(p.source, off, le, div, p.bytes.size)
                    // Reject a mapping that reads nonsense from sibling packets of the same shape.
                    val siblings = packets.filter { it.source == p.source && it.bytes.size == p.bytes.size }
                    if (siblings.all { (m.read(it) ?: 0.0) < 260 }) return m
                }
            }
        }
        return null
    }

    /**
     * Looks for a 16-bit field holding a plausible foot-to-foot impedance (300–1000 Ω) that stays
     * steady over the last packets of a measurement. Fields overlapping the weight are skipped.
     */
    fun detectImpedance(packets: List<Packet>, weight: WeightMapping): ImpedanceMapping? {
        val recent = packets.filter { it.source == weight.source && it.bytes.size == weight.length }.takeLast(8)
        if (recent.size < 2) return null
        val score = HashMap<Pair<Int, Boolean>, Double>()
        for (p in recent) for (off in 0 until p.bytes.size - 1) for (le in listOf(false, true)) {
            if (off + 1 >= weight.offset && off <= weight.offset + 1) continue
            val v = p.u16(off, le)
            if (v in 300..1000) {
                val bonus = (if (off > weight.offset) 0.1 else 0.0) + (if (le == weight.littleEndian) 0.05 else 0.0)
                score.merge(off to le, 1.0 + bonus, Double::plus)
            }
        }
        val best = score.maxByOrNull { it.value } ?: return null
        return if (best.value >= 2) ImpedanceMapping(best.key.first, best.key.second) else null
    }
}

/**
 * Decides when the weight has settled. Emits [Event.Stable] once per weighing, after the value
 * holds within 60 g for [holdMs]; [Event.Reset] when the person steps off.
 */
class StabilityDetector(private val holdMs: Long = 1200, private val minSamples: Int = 3) {
    sealed interface Event {
        data class Live(val kg: Double) : Event
        data class Stable(val kg: Double) : Event
        data object Reset : Event
    }

    private var value: Double? = null
    private var count = 0
    private var since = 0L
    private var done = false

    fun feed(kg: Double, timeMs: Long): Event {
        if (kg < 3.0) {
            val wasActive = value != null
            value = null; count = 0; done = false
            return if (wasActive) Event.Reset else Event.Live(kg)
        }
        val v = value
        if (v != null && abs(kg - v) < 0.06) count++ else { value = kg; count = 1; since = timeMs }
        if (!done && count >= minSamples && timeMs - since >= holdMs) {
            done = true
            return Event.Stable(value!!)
        }
        return Event.Live(kg)
    }

    fun reset() { value = null; count = 0; done = false }
}
