package com.bilanciafit.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bilanciafit.app.data.AppSettings
import com.bilanciafit.app.data.Backup
import com.bilanciafit.app.data.Measurement
import com.bilanciafit.app.data.Profile
import com.bilanciafit.app.data.backupJson
import com.bilanciafit.engine.BodyComposition
import com.bilanciafit.engine.BodyMetrics
import com.bilanciafit.engine.Packet
import com.bilanciafit.engine.ScaleDecoder
import com.bilanciafit.engine.StabilityDetector
import com.bilanciafit.engine.UserMatcher
import com.bilanciafit.engine.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class WeighPhase { IDLE, MEASURING, ANALYZING, DONE, BABY_STEP2 }

data class WeighState(
    val liveKg: Double = 0.0,
    val phase: WeighPhase = WeighPhase.IDLE,
    val packets: Int = 0,
    val needsCalibration: Boolean = false,
    val savedId: Long? = null,
    val savedFor: String? = null,
    val babyAdultKg: Double? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val a = app as BilanciaApp
    private val dao = a.db.dao()
    val ble = a.ble

    val settings: StateFlow<AppSettings> = a.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val profiles: StateFlow<List<Profile>?> = dao.profiles().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val active: StateFlow<Profile?> = combine(profiles, settings) { ps, s ->
        ps?.firstOrNull { it.id == s.activeProfile } ?: ps?.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val measurements: StateFlow<List<Measurement>> = active.flatMapLatest { p ->
        if (p == null) flowOf(emptyList()) else dao.measurements(p.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val weigh = MutableStateFlow(WeighState())
    val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    private val buffer = ArrayList<Packet>()
    private val stability = StabilityDetector()
    private var finishJob: Job? = null
    private var stableKg = 0.0
    private var stableZ: Int? = null
    private var stableFat: Double? = null

    init {
        viewModelScope.launch { ble.packets.collect { onPacket(it) } }
    }

    fun metrics(m: Measurement, p: Profile): BodyMetrics =
        BodyComposition.compute(m.weightKg, p.person(), LocalDate.now(), m.impedance, m.scaleFatPct, settings.value.useImpedance)

    /* ---------------- scale data ---------------- */

    private fun onPacket(p: Packet) {
        buffer += p
        if (buffer.size > 150) buffer.removeAt(0)
        val s = settings.value
        val demo = p.source == "sim"
        val r = if (demo) ScaleDecoder.decode(p, DEMO_WEIGHT, DEMO_Z) else ScaleDecoder.decode(p, s.weightMapping, s.impedanceMapping)
        if (r == null) {
            val std = p.source == ScaleDecoder.WEIGHT_MEASUREMENT || p.source == ScaleDecoder.BODY_COMPOSITION
            if (!std && !demo && s.weightMapping == null) weigh.value = weigh.value.copy(packets = weigh.value.packets + 1, needsCalibration = true,
                phase = if (weigh.value.phase == WeighPhase.IDLE) WeighPhase.MEASURING else weigh.value.phase)
            return
        }
        r.impedanceOhm?.let { stableZ = it }
        r.fatPct?.let { stableFat = it }
        when (val e = stability.feed(r.weightKg, p.timeMs)) {
            is StabilityDetector.Event.Live -> if (weigh.value.phase != WeighPhase.ANALYZING) {
                weigh.value = weigh.value.copy(liveKg = e.kg, packets = weigh.value.packets + 1, needsCalibration = false,
                    phase = if (e.kg < 3) (if (weigh.value.phase == WeighPhase.DONE || weigh.value.phase == WeighPhase.BABY_STEP2) weigh.value.phase else WeighPhase.IDLE) else WeighPhase.MEASURING)
            }
            is StabilityDetector.Event.Stable -> {
                stableKg = e.kg
                weigh.value = weigh.value.copy(liveKg = e.kg, phase = WeighPhase.ANALYZING)
                finishJob?.cancel()
                // Stay on the scale a few seconds: the impedance reading follows the weight.
                finishJob = viewModelScope.launch { delay(4500); finishWeighing() }
            }
            StabilityDetector.Event.Reset -> {
                if (weigh.value.phase == WeighPhase.ANALYZING) { finishJob?.cancel(); viewModelScope.launch { finishWeighing() } }
                stableZ = null; stableFat = null
            }
        }
    }

    private suspend fun finishWeighing() {
        val s = settings.value
        val wm = s.weightMapping
        if (wm != null && wm.source != "sim" && s.impedanceMapping == null && stableZ == null) {
            ScaleDecoder.detectImpedance(buffer, wm)?.let { zm ->
                a.settings.setImpedanceMapping(zm)
                stableZ = buffer.lastOrNull { it.source == wm.source }?.let { zm.read(it) }
                ble.log("impedenza trovata al byte ${zm.offset}: $stableZ Ω")
            }
        }
        saveReading(stableKg, stableZ, stableFat, "ble")
        stableZ = null; stableFat = null
    }

    private suspend fun saveReading(kg: Double, z: Int?, fat: Double?, source: String) {
        var p = active.value ?: return
        val all = profiles.value.orEmpty()
        // Baby weighing: first the adult alone, then adult + baby.
        if (p.baby) {
            val adult = weigh.value.babyAdultKg
            if (adult == null) {
                weigh.value = weigh.value.copy(phase = WeighPhase.BABY_STEP2, babyAdultKg = kg)
                events.tryEmit("Adulto: ${fmt(kg)}. Ora risali con ${p.name} in braccio.")
                return
            }
            val babyKg = kg - adult
            if (babyKg < 0.3) {
                weigh.value = weigh.value.copy(phase = WeighPhase.BABY_STEP2)
                events.tryEmit("Differenza troppo piccola: risali con il bimbo in braccio."); return
            }
            val id = dao.insert(Measurement(profileId = p.id, timeMs = System.currentTimeMillis(), weightKg = round2(babyKg), source = source))
            weigh.value = weigh.value.copy(phase = WeighPhase.DONE, savedId = id, savedFor = p.name, babyAdultKg = null, liveKg = babyKg)
            return
        }
        // Who stepped on? Pick the profile whose last weight is closest.
        if (s().autoUser && source == "ble") {
            val adults = all.filter { !it.baby }
            if (adults.size > 1) {
                val last = adults.mapNotNull { pr -> dao.last(pr.id)?.let { pr.id to it.weightKg } }.toMap()
                UserMatcher.match(kg, last)?.let { id -> adults.firstOrNull { it.id == id } }?.let {
                    if (it.id != p.id) { p = it; a.settings.setActive(it.id) }
                }
            }
        }
        val id = dao.insert(Measurement(profileId = p.id, timeMs = System.currentTimeMillis(), weightKg = round2(kg), impedance = z, scaleFatPct = fat, source = source))
        weigh.value = weigh.value.copy(phase = WeighPhase.DONE, savedId = id, savedFor = p.name, liveKg = kg)
    }

    private fun s() = settings.value

    companion object {
        /** The built-in demo scale uses a fixed layout, so trying it never touches the real scale's calibration. */
        val DEMO_WEIGHT = com.bilanciafit.engine.WeightMapping("sim", 3, false, 100, 11)
        val DEMO_Z = com.bilanciafit.engine.ImpedanceMapping(6, false)
    }
    private fun round2(v: Double) = Math.round(v * 100) / 100.0
    fun fmt(kg: Double) = com.bilanciafit.engine.Units.format(kg, s().unit) + " " + com.bilanciafit.engine.Units.label(s().unit)

    /** The user typed the number on the scale display: learn the protocol from it. */
    fun calibrate(displayed: Double): Boolean {
        val kg = com.bilanciafit.engine.Units.fromUnit(displayed, s().unit)
        val m = ScaleDecoder.calibrate(buffer, kg) ?: return false
        val z = ScaleDecoder.detectImpedance(buffer, m)
        viewModelScope.launch {
            a.settings.setWeightMapping(m)
            a.settings.setImpedanceMapping(z)
            ble.log("calibrata: ${m.source} byte ${m.offset} ÷${m.divisor} ${if (m.littleEndian) "LE" else "BE"}" + (z?.let { ", impedenza byte ${it.offset}" } ?: ""))
            val zv = z?.let { zm -> buffer.lastOrNull { it.source == m.source }?.let { zm.read(it) } }
            finishJob?.cancel()
            saveReading(kg, zv, null, "ble")
            stability.reset()
            events.tryEmit("Bilancia calibrata: d'ora in poi la lettura è automatica")
        }
        return true
    }

    fun resetWeigh() { weigh.value = WeighState(); stability.reset() }

    fun connect() {
        val s = settings.value
        weigh.value = weigh.value.copy(phase = if (weigh.value.phase == WeighPhase.DONE) WeighPhase.IDLE else weigh.value.phase)
        ble.start(s.deviceAddress, s.deviceName)
    }

    fun chooseDevice(address: String, name: String?) = viewModelScope.launch {
        val s = settings.value
        if (s.deviceAddress != address) { a.settings.setWeightMapping(null); a.settings.setImpedanceMapping(null) }
        a.settings.setDevice(address, name)
        ble.stop()
        ble.connect(address, name ?: "Bilancia")
        ble.start(address, name)
    }

    fun useDemoScale() {
        resetWeigh()
        ble.simulate()
    }

    fun forgetScale() = viewModelScope.launch {
        ble.stop()
        a.settings.setDevice(null, null); a.settings.setWeightMapping(null); a.settings.setImpedanceMapping(null)
        events.tryEmit("Bilancia dimenticata")
    }

    fun recalibrate() = viewModelScope.launch {
        a.settings.setWeightMapping(null); a.settings.setImpedanceMapping(null)
        events.tryEmit("Sali sulla bilancia e inserisci il numero del display")
    }

    /* ---------------- profiles & measurements ---------------- */

    fun saveProfile(p: Profile) = viewModelScope.launch {
        if (p.id == 0L) { val id = dao.insert(p); a.settings.setActive(id) } else dao.update(p)
    }

    fun deleteProfile(p: Profile) = viewModelScope.launch {
        dao.deleteMeasurementsOf(p.id); dao.delete(p)
        profiles.value?.firstOrNull { it.id != p.id }?.let { a.settings.setActive(it.id) }
    }

    fun setActive(id: Long) = viewModelScope.launch { a.settings.setActive(id); resetWeigh() }

    fun addManual(kg: Double, fat: Double?, whenMs: Long = System.currentTimeMillis()) = viewModelScope.launch {
        val p = active.value ?: return@launch
        dao.insert(Measurement(profileId = p.id, timeMs = whenMs, weightKg = round2(com.bilanciafit.engine.Units.fromUnit(kg, s().unit)), scaleFatPct = fat, source = "manual"))
        events.tryEmit("Misurazione salvata")
    }

    fun delete(m: Measurement) = viewModelScope.launch {
        dao.delete(m)
    }

    fun restore(m: Measurement) = viewModelScope.launch { dao.insert(m) }

    fun setUnit(u: WeightUnit) = viewModelScope.launch { a.settings.setUnit(u) }
    fun setUseImpedance(v: Boolean) = viewModelScope.launch { a.settings.setUseImpedance(v) }
    fun setAutoUser(v: Boolean) = viewModelScope.launch { a.settings.setAutoUser(v) }
    fun setTheme(v: Int) = viewModelScope.launch { a.settings.setTheme(v) }
    fun setReminders(r1: Int, r2: Int) = viewModelScope.launch {
        a.settings.setReminders(r1, r2); Reminders.schedule(getApplication(), r1, r2)
    }

    /* ---------------- export / backup ---------------- */

    fun exportCsv(uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            val ps = dao.allProfiles().associateBy { it.id }
            val f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ITALY)
            val sb = StringBuilder("﻿profilo;data;peso_kg;bmi;grasso_pct;muscoli_kg;acqua_pct;ossa_kg;grasso_viscerale;bmr_kcal;eta_metabolica;impedenza_ohm;origine\n")
            for (m in dao.allMeasurements()) {
                val p = ps[m.profileId] ?: continue
                val b = metrics(m, p)
                fun d(v: Double?, n: Int = 1) = v?.let { "%.${n}f".format(Locale.ITALY, it) } ?: ""
                sb.append(listOf(p.name.replace(";", ","), Instant.ofEpochMilli(m.timeMs).atZone(ZoneId.systemDefault()).format(f),
                    d(m.weightKg, 2), d(b.bmi), d(b.fatPct), d(b.muscleKg), d(b.waterPct), d(b.boneKg, 2), d(b.visceralFat, 0),
                    d(b.bmrKcal, 0), b.metabolicAge?.toString() ?: "", m.impedance?.toString() ?: "", m.source).joinToString(";")).append('\n')
            }
            write(uri, sb.toString())
        }.isSuccess
        events.tryEmit(if (ok) "CSV esportato" else "Esportazione non riuscita")
    }

    fun backup(uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            write(uri, backupJson.encodeToString(Backup.serializer(), Backup(profiles = dao.allProfiles(), measurements = dao.allMeasurements())))
        }.isSuccess
        events.tryEmit(if (ok) "Backup salvato" else "Backup non riuscito")
    }

    fun restoreBackup(uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            val text = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            }
            val b = backupJson.decodeFromString(Backup.serializer(), text)
            require(b.profiles.isNotEmpty())
            dao.replaceAll(b.profiles, b.measurements)
            a.settings.setActive(b.profiles.first().id)
        }.isSuccess
        events.tryEmit(if (ok) "Backup ripristinato" else "File di backup non valido")
    }

    private suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }

    fun shareText(m: Measurement, p: Profile): String {
        val b = metrics(m, p)
        val f = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ITALIAN)
        val sb = StringBuilder("${p.name} · ${Instant.ofEpochMilli(m.timeMs).atZone(ZoneId.systemDefault()).format(f)}\n")
        sb.append("Peso ${fmt(b.weightKg)} · BMI ${"%.1f".format(Locale.ITALY, b.bmi)}")
        if (b.fatPct != null) {
            sb.append("\nGrasso ${"%.1f".format(Locale.ITALY, b.fatPct)}% · Muscoli ${fmt(b.muscleKg!!)} · Acqua ${"%.1f".format(Locale.ITALY, b.waterPct)}%")
            sb.append("\nOssa ${fmt(b.boneKg!!)} · Metabolismo ${b.bmrKcal!!.toInt()} kcal")
        }
        sb.append("\n— Bilancia Fit")
        return sb.toString()
    }
}
