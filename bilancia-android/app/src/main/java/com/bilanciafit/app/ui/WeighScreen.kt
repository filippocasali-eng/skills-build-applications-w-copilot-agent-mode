@file:OptIn(ExperimentalMaterial3Api::class)

package com.bilanciafit.app.ui

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bilanciafit.app.MainViewModel
import com.bilanciafit.app.WeighPhase
import com.bilanciafit.app.ble.BleState
import com.bilanciafit.app.ble.ScaleBle
import com.bilanciafit.engine.Metric
import com.bilanciafit.engine.Ranges
import com.bilanciafit.engine.Units
import java.time.LocalDate

@Composable
fun WeighScreen(vm: MainViewModel, onDone: () -> Unit) {
    val st by vm.weigh.collectAsStateWithLifecycle()
    val ble by vm.ble.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profile by vm.active.collectAsStateWithLifecycle()
    val list by vm.measurements.collectAsStateWithLifecycle()
    val unit = settings.unit
    var picker by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    var permDenied by remember { mutableStateOf(false) }

    val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (vm.ble.isEnabled()) { if (settings.deviceAddress == null) picker = true else vm.connect() }
    }
    fun go() {
        if (!vm.ble.isEnabled()) { runCatching { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }; return }
        if (settings.deviceAddress == null) picker = true else vm.connect()
    }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) { permDenied = false; go() } else permDenied = true
    }
    fun start() { if (vm.ble.hasPermissions()) go() else perms.launch(ScaleBle.requiredPermissions().toTypedArray()) }

    val connected = ble is BleState.Connected || ble is BleState.Listening
    val status = when {
        st.phase == WeighPhase.ANALYZING -> "Peso stabile: resta fermo, analizzo la composizione…"
        st.phase == WeighPhase.DONE -> "Salvato${st.savedFor?.let { " per $it" } ?: ""}. Puoi scendere."
        st.phase == WeighPhase.BABY_STEP2 -> "Ora risali con il bimbo in braccio"
        st.phase == WeighPhase.MEASURING && st.needsCalibration -> "Ricevo dati dalla bilancia (${st.packets})"
        st.phase == WeighPhase.MEASURING -> "Sto pesando…"
        else -> when (val b = ble) {
            BleState.Off -> "Bluetooth spento"
            BleState.Idle -> if (settings.deviceAddress == null) "Nessuna bilancia associata" else "Tocca «Collega» e sali sulla bilancia"
            BleState.Searching -> "In attesa della bilancia: toccala col piede"
            is BleState.Connecting -> "Collegamento a ${b.name}…"
            is BleState.Connected -> "Collegata a ${b.name}: sali sulla bilancia"
            is BleState.Listening -> "Ricevo ${b.name}: sali sulla bilancia"
            is BleState.Error -> b.message
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 24.dp)
    ) {
        Text("Pesati", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
        val anim = st.phase == WeighPhase.ANALYZING
        ScaleFace(
            value = Units.format(st.liveKg, unit), unit = Units.label(unit), status = status,
            connected = connected, blinking = anim || st.phase == WeighPhase.DONE,
            progress = if (anim) 0.6f else if (st.phase == WeighPhase.DONE) 1f else null,
            modifier = Modifier.testTag("scale_face"),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!connected || ble is BleState.Searching) {
                    Button(onClick = { start() }, colors = ButtonDefaults.buttonColors(containerColor = Coral), modifier = Modifier.testTag("connect")) {
                        Icon(Icons.Outlined.Bluetooth, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(if (settings.deviceAddress == null) "Trova bilancia" else "Collega")
                    }
                }
                OutlinedButton(onClick = { manual = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Lcd), modifier = Modifier.testTag("manual")) {
                    Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("A mano")
                }
            }
        }

        if (permDenied) {
            Spacer(Modifier.height(12.dp))
            Card { Text("Senza il permesso «Dispositivi nelle vicinanze» l'app non può parlare con la bilancia. Puoi concederlo da Impostazioni Android › App › Bilancia Fit › Autorizzazioni, oppure inserire il peso a mano.") }
        }

        profile?.takeIf { it.baby && st.phase != WeighPhase.DONE }?.let { b ->
            Spacer(Modifier.height(12.dp))
            Card {
                Column {
                    Text("Pesata di ${b.name}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (st.babyAdultKg == null) "Passo 1 di 2: sali da solo. Poi scendi, aspetta che la bilancia si spenga e risali con il bimbo in braccio: l'app fa la differenza."
                        else "Passo 2 di 2: adulto ${vm.fmt(st.babyAdultKg!!)}. Risali con il bimbo in braccio.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (st.needsCalibration && settings.weightMapping == null) CalibrationCard(vm, unit)

        if (st.phase == WeighPhase.DONE) {
            val last = list.lastOrNull()
            val p = profile
            if (last != null && p != null && last.id == st.savedId) ResultCard(vm, p, last, unit, onDone)
        }

        SectionTitle("Consigli per una misura precisa")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Bilancia su pavimento duro e piano, mai sul tappeto.",
                    "Piedi nudi e asciutti sulle quattro placche metalliche.",
                    "Pesati ogni giorno alla stessa ora, meglio al mattino dopo il bagno.",
                    "Resta fermo finché il numero lampeggia e poi qualche secondo in più: serve per la composizione.",
                ).forEach { Row { Text("•  ", color = Coral); Text(it, style = MaterialTheme.typography.bodyMedium) } }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { if (vm.ble.hasPermissions()) picker = true else perms.launch(ScaleBle.requiredPermissions().toTypedArray()) }) {
                Icon(Icons.Outlined.BluetoothSearching, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Cambia bilancia")
            }
            TextButton(onClick = { vm.useDemoScale() }, modifier = Modifier.testTag("demo")) {
                Icon(Icons.Outlined.Science, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Bilancia demo")
            }
        }
        settings.deviceName?.let {
            Text("Bilancia associata: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
        }
    }

    if (picker) DevicePicker(vm, onClose = { picker = false })
    if (manual) ManualDialog(vm, unit, onClose = { manual = false })
}

@Composable
private fun CalibrationCard(vm: MainViewModel, unit: com.bilanciafit.engine.WeightUnit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Spacer(Modifier.height(12.dp))
    Card(Modifier.testTag("calibration")) {
        Column {
            Text("Primo collegamento: insegna all'app a leggere la tua bilancia", style = MaterialTheme.typography.titleMedium)
            Text("Quando il numero sul display lampeggia, scrivilo qui. Si fa una volta sola: poi la lettura è automatica.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    text, { text = it; error = null }, label = { Text("Peso sul display (${Units.label(unit)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                    modifier = Modifier.weight(1f).testTag("calib_input"), isError = error != null,
                )
                Spacer(Modifier.width(10.dp))
                Button(onClick = {
                    val v = text.replace(',', '.').toDoubleOrNull()
                    error = when {
                        v == null || v < 3 -> "Scrivi il numero del display"
                        !vm.calibrate(v) -> "Non trovo questo numero nei dati ricevuti: controlla il valore e riprova mentre sei sulla bilancia."
                        else -> null
                    }
                }, modifier = Modifier.testTag("calib_go")) { Text("Calibra") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
}

@Composable
private fun ResultCard(vm: MainViewModel, p: com.bilanciafit.app.data.Profile, m: com.bilanciafit.app.data.Measurement, unit: com.bilanciafit.engine.WeightUnit, onDone: () -> Unit) {
    val b = vm.metrics(m, p)
    Spacer(Modifier.height(12.dp))
    Card(Modifier.testTag("result")) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, null, tint = NormalGreen)
                Spacer(Modifier.width(8.dp))
                Text("Misurazione salvata", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            val shown = listOf(Metric.BMI, Metric.FAT, Metric.MUSCLE, Metric.WATER, Metric.BONE, Metric.BMR).map { info(it) }.filter { it.raw(b) != null }
            shown.chunked(3).forEach { row ->
                Row(Modifier.padding(vertical = 6.dp)) {
                    row.forEach { mi ->
                        val r = Ranges.forMetric(mi.metric, p.person(), LocalDate.now(), b.weightKg)
                        val c = Ranges.comparable(mi.metric, b)
                        Column(Modifier.weight(1f)) {
                            Text(mi.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(mi.text(b, unit), style = MaterialTheme.typography.titleMedium, color = if (r != null && c != null) levelColor(r.level(c)) else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { vm.resetWeigh(); onDone() }, modifier = Modifier.testTag("see_results")) { Text("Vedi tutti i valori") }
                OutlinedButton(onClick = { vm.resetWeigh() }) { Text("Nuova pesata") }
            }
        }
    }
}

@Composable
private fun DevicePicker(vm: MainViewModel, onClose: () -> Unit) {
    val devices by vm.ble.devices.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.ble.start(null, null) }
    ModalBottomSheet(onDismissRequest = { onClose() }) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Scegli la bilancia", style = MaterialTheme.typography.titleLarge)
            Text("Tocca la bilancia col piede per accenderla: comparirà qui. Di solito si chiama «DEIK», «Health Scale» o simile ed è in cima alla lista.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp), color = Coral)
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(devices, key = { it.address }) { d ->
                    ListItem(
                        headlineContent = { Text(d.name ?: "Dispositivo senza nome") },
                        supportingContent = { Text("${d.address} · segnale ${d.rssi} dBm") },
                        leadingContent = { Icon(Icons.Outlined.Bluetooth, null, tint = if (d.likelyScale) Coral else MaterialTheme.colorScheme.onSurfaceVariant) },
                        trailingContent = { if (d.likelyScale) AssistChip(onClick = {}, label = { Text("bilancia?") }) },
                        modifier = Modifier.clickable { vm.chooseDevice(d.address, d.name); onClose() }.testTag("device_${d.address}"),
                    )
                }
            }
            if (devices.isEmpty()) Text("Ancora nessun dispositivo… accendi la bilancia.", modifier = Modifier.padding(vertical = 16.dp))
        }
    }
}


@Composable
fun ManualDialog(vm: MainViewModel, unit: com.bilanciafit.engine.WeightUnit, onClose: () -> Unit) {
    var w by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    val baby = vm.active.collectAsStateWithLifecycle().value?.baby == true
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Inserisci a mano") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(w, { w = it }, label = { Text("Peso (${Units.label(unit)})") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.testTag("manual_weight"))
                if (!baby) OutlinedTextField(fat, { fat = it }, label = { Text("Grasso % (facoltativo)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = w.replace(',', '.').toDoubleOrNull()
                if (v != null && v > 0.5 && v < 600) { vm.addManual(v, fat.replace(',', '.').toDoubleOrNull()?.takeIf { it in 3.0..70.0 }); onClose() }
            }, modifier = Modifier.testTag("manual_save")) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Annulla") } },
    )
}
