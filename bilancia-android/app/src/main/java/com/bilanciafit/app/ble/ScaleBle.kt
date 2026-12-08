package com.bilanciafit.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.bilanciafit.engine.Packet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class FoundDevice(val address: String, val name: String?, val rssi: Int, val likelyScale: Boolean)

sealed interface BleState {
    data object Off : BleState
    data object Idle : BleState
    data object Searching : BleState
    data class Connecting(val name: String) : BleState
    data class Connected(val name: String) : BleState
    data class Listening(val name: String) : BleState   // scale that only broadcasts its data
    data class Error(val message: String) : BleState
}

/**
 * Talks to the scale. Connects over GATT and subscribes to every notifying characteristic; also
 * forwards the advertising data of the chosen scale, so scales that only broadcast work too.
 * Everything received goes out on [packets] for [com.bilanciafit.engine.ScaleDecoder].
 */
@SuppressLint("MissingPermission")
class ScaleBle(private val ctx: Context, private val scope: CoroutineScope) {
    private val main = Handler(Looper.getMainLooper())
    private val manager = ctx.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = manager?.adapter

    val state = MutableStateFlow<BleState>(BleState.Idle)
    val devices = MutableStateFlow<List<FoundDevice>>(emptyList())
    private val _packets = MutableSharedFlow<Packet>(extraBufferCapacity = 256)
    val packets: SharedFlow<Packet> = _packets
    val log = MutableStateFlow<List<String>>(emptyList())

    private var target: String? = null
    private var targetName: String = "Bilancia"
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var lastAdv: String? = null
    private val notifyQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var simJob: Job? = null
    private var retry = 0

    fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

    fun isEnabled() = adapter?.isEnabled == true

    fun log(s: String) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.ITALY).format(Date())
        log.value = (log.value + "$t $s").takeLast(400)
    }

    /** Scan for nearby devices. With [address] set, connect as soon as that scale wakes up. */
    fun start(address: String?, name: String?) {
        target = address
        if (name != null) targetName = name
        if (!hasPermissions()) { state.value = BleState.Error("Permesso Bluetooth mancante"); return }
        if (!isEnabled()) { state.value = BleState.Off; return }
        if (gatt != null) return
        startScan()
    }

    fun stop() {
        target = null
        stopScan()
        gatt?.let { runCatching { it.disconnect(); it.close() } }
        gatt = null
        simJob?.cancel()
        state.value = BleState.Idle
    }

    private fun startScan() {
        if (scanning) return
        val scanner = adapter?.bluetoothLeScanner ?: run { state.value = BleState.Off; return }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching { scanner.startScan(null, settings, scanCb); scanning = true }
            .onFailure { state.value = BleState.Error("Ricerca non avviata: ${it.message}") }
        if (state.value !is BleState.Listening) state.value = BleState.Searching
        log("ricerca avviata" + (target?.let { " (attendo $it)" } ?: ""))
    }

    private fun stopScan() {
        if (!scanning) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCb) }
        scanning = false
    }

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, r: ScanResult) {
            val addr = r.device.address
            val name = r.scanRecord?.deviceName ?: runCatching { r.device.name }.getOrNull()
            val services = r.scanRecord?.serviceUuids?.map { it.uuid.toString().substring(4, 8) } ?: emptyList()
            val likely = name?.let { n -> SCALE_NAMES.any { n.contains(it, ignoreCase = true) } } == true ||
                services.any { it in setOf("181d", "181b", "ffe0", "fff0", "ffb0") }
            val d = FoundDevice(addr, name, r.rssi, likely)
            devices.value = (devices.value.filter { it.address != addr } + d)
                .sortedWith(compareByDescending<FoundDevice> { it.likelyScale }.thenByDescending { it.rssi })

            if (addr == target) {
                // Broadcast scales: the weight travels in manufacturer data.
                val md = r.scanRecord?.manufacturerSpecificData
                if (md != null && md.size() > 0) {
                    val bytes = ArrayList<Byte>()
                    for (i in 0 until md.size()) {
                        val id = md.keyAt(i)
                        bytes += id.toByte(); bytes += (id shr 8).toByte()
                        md.valueAt(i)?.let { bytes.addAll(it.toList()) }
                    }
                    val arr = bytes.toByteArray()
                    val hex = arr.joinToString("") { "%02x".format(it) }
                    if (hex != lastAdv) {
                        lastAdv = hex
                        emit(Packet("adv", arr, System.currentTimeMillis()))
                        if (gatt == null && state.value !is BleState.Connecting) state.value = BleState.Listening(name ?: targetName)
                    }
                }
                if (r.isConnectable && gatt == null) connect(addr, name ?: targetName)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            state.value = BleState.Error("Ricerca Bluetooth non riuscita (codice $errorCode)")
        }
    }

    fun connect(address: String, name: String) {
        if (!hasPermissions()) return
        target = address; targetName = name
        state.value = BleState.Connecting(name)
        log("collegamento a $name ($address)")
        val dev: BluetoothDevice = adapter?.getRemoteDevice(address) ?: return
        gatt = dev.connectGatt(ctx, false, gattCb, BluetoothDevice.TRANSPORT_LE)
    }

    private val gattCb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                retry = 0
                log("collegata, cerco i servizi")
                main.post { g.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                log("scollegata (stato $status)")
                runCatching { g.close() }
                if (gatt == g) gatt = null
                notifyQueue.clear()
                if (target != null) {
                    // The scale sleeps after each weighing: keep watching so the next weighing reconnects.
                    state.value = BleState.Searching
                    main.postDelayed({ if (target != null && gatt == null) { stopScan(); startScan() } }, if (retry++ < 3) 400L else 2000L)
                } else state.value = BleState.Idle
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            notifyQueue.clear()
            for (s in g.services) for (c in s.characteristics) {
                val p = c.properties
                val props = buildList {
                    if (p and BluetoothGattCharacteristic.PROPERTY_READ != 0) add("read")
                    if (p and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) add("write")
                    if (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) add("writeNR")
                    if (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) add("notify")
                    if (p and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) add("indicate")
                }
                log("svc ${short(s.uuid)} chr ${short(c.uuid)} $props")
                if (p and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) notifyQueue.add(c)
            }
            state.value = BleState.Connected(targetName)
            nextNotify(g)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            log("notifiche ${short(d.characteristic.uuid)}: ${if (status == 0) "attive" else "errore $status"}")
            nextNotify(g)
        }

        @Deprecated("Android 12 and lower")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION") c.value?.let { emit(Packet(short(c.uuid), it.copyOf(), System.currentTimeMillis())) }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            emit(Packet(short(c.uuid), value.copyOf(), System.currentTimeMillis()))
        }
    }

    private fun nextNotify(g: BluetoothGatt) {
        val c = notifyQueue.removeFirstOrNull() ?: return
        g.setCharacteristicNotification(c, true)
        val d = c.getDescriptor(CCCD) ?: return nextNotify(g)
        val v = if (c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        val ok = if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, v) == BluetoothGatt.GATT_SUCCESS
        else { @Suppress("DEPRECATION") run { d.value = v; g.writeDescriptor(d) } }
        if (!ok) main.postDelayed({ nextNotify(g) }, 100)
    }

    private fun emit(p: Packet) {
        log("${p.source} ← ${p.hex()}")
        _packets.tryEmit(p)
    }

    /** A pretend scale for trying the app without one: a weighing that settles, with impedance. */
    fun simulate(kg: Double = 72.4 + Math.random() * 2) {
        simJob?.cancel()
        simJob = scope.launch {
            state.value = BleState.Connected("Bilancia demo")
            val steps = listOf(15.0, 48.0, kg - 0.9, kg - 0.2, kg, kg, kg, kg, kg)
            for (w in steps) { emit(sim(w, 0)); delay(450) }
            repeat(5) { emit(sim(kg, 488 + (Math.random() * 6).toInt())); delay(450) }
            delay(5500)
            emit(sim(0.0, 0))
            state.value = BleState.Idle
        }
    }

    private fun sim(kg: Double, z: Int): Packet {
        val w = Math.round(kg * 100).toInt()
        return Packet("sim", byteArrayOf(0x10, 0x0b, 0x15, (w shr 8).toByte(), w.toByte(), if (z > 0) 1 else 0, (z shr 8).toByte(), z.toByte(), 0, 0, 0x3a), System.currentTimeMillis())
    }

    companion object {
        private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val SCALE_NAMES = listOf("deik", "scale", "fit", "body", "health", "qn-", "chipsea", "yolanda", "icomon", "senssun", "weigh", "bilancia", "electronic", "etekcity", "okok", "ble")

        fun short(u: UUID): String {
            val s = u.toString()
            return if (s.endsWith("-0000-1000-8000-00805f9b34fb") && s.startsWith("0000")) s.substring(4, 8) else s
        }

        fun requiredPermissions(): List<String> =
            if (Build.VERSION.SDK_INT >= 31) listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            else listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}
