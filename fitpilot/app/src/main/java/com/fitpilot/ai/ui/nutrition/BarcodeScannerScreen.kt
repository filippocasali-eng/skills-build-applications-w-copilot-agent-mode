package com.fitpilot.ai.ui.nutrition

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.Meal
import com.fitpilot.ai.features.nutrition.BarcodeResult
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.BannerTone
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.components.fmtNum
import com.fitpilot.ai.ui.components.toDoubleIt
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.engine.nutrition.Food
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private sealed interface ScanState {
    data object Idle : ScanState
    data class Loading(val code: String) : ScanState
    data class Done(val code: String, val result: BarcodeResult) : ScanState
}

@Composable
fun BarcodeScannerScreen(nav: NavHostController, presetDay: Long? = null, presetMeal: Meal? = null) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val pid = rememberActivePid()
    val scope = rememberCoroutineScope()
    val day = remember { presetDay?.takeIf { it >= 0 } ?: c.repo.today() }

    var hasCamera by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted: Boolean ->
        hasCamera = granted; askedOnce = true
    }
    val scanActive = remember { AtomicBoolean(true) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var state by remember { mutableStateOf<ScanState>(ScanState.Idle) }
    var manual by rememberSaveable { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }
    var showConsent by remember { mutableStateOf(false) }
    var customBarcode by remember { mutableStateOf<String?>(null) }

    fun lookup(code: String) {
        scanActive.set(false)
        state = ScanState.Loading(code)
        scope.launch {
            val r = c.nutrition.lookupBarcode(code)
            state = ScanState.Done(code, r)
            showConsent = r is BarcodeResult.NeedsConsent
        }
    }

    fun reset() {
        state = ScanState.Idle; showConsent = false; manual = ""; manualError = null
        scanActive.set(true)
    }

    Scaffold(topBar = { AppTopBar("Scansiona codice a barre", onBack = { nav.back() }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            // Camera section
            if (hasCamera) {
                val err = cameraError
                if (err != null) {
                    InfoBanner(err, BannerTone.WARNING)
                } else {
                    Box(Modifier.fillMaxWidth().height(260.dp).semantics { contentDescription = "Anteprima della fotocamera per leggere il codice a barre" }) {
                        CameraScanner(
                            active = scanActive,
                            onCode = { code -> lookup(code) },
                            onError = { msg -> cameraError = msg },
                        )
                    }
                    Text(
                        if (state is ScanState.Idle) "Inquadra il codice a barre (EAN-13, EAN-8, UPC) tenendolo orizzontale e ben illuminato."
                        else "Scansione in pausa.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                SectionCard(title = "Fotocamera") {
                    Text(
                        "La fotocamera serve solo a leggere il codice a barre: le immagini vengono analizzate sul dispositivo e non vengono salvate né inviate.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (askedOnce) {
                        Text("Permesso non concesso. Puoi abilitarlo dalle impostazioni di sistema oppure inserire il codice a mano qui sotto.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = {
                            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                            runCatching { ctx.startActivity(i) }
                        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Apri impostazioni app") }
                    }
                    Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Consenti fotocamera") }
                }
            }

            // Manual entry: always available
            SectionCard(title = "Inserimento manuale") {
                OutlinedTextField(
                    value = manual, onValueChange = { s -> manual = s.filter { it.isDigit() }.take(14); manualError = null },
                    label = { Text("Codice a barre (8–14 cifre)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = manualError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (manual.length in 8..14) lookup(manual) else manualError = "Il codice deve avere da 8 a 14 cifre."
                    }),
                )
                manualError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(onClick = {
                    if (manual.length in 8..14) lookup(manual) else manualError = "Il codice deve avere da 8 a 14 cifre."
                }, enabled = state !is ScanState.Loading, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cerca") }
            }

            // Result
            when (val s = state) {
                ScanState.Idle -> {}
                is ScanState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    CircularProgressIndicator(); Text("Cerco il codice ${s.code}…")
                }
                is ScanState.Done -> {
                    when (val r = s.result) {
                        is BarcodeResult.Found -> FoundProduct(
                            food = r.food, fromCache = r.fromCache, day = day, initialMeal = presetMeal ?: defaultMealNow(), pid = pid,
                            onAdded = { nav.back() },
                        )
                        BarcodeResult.NeedsConsent -> SectionCard(title = "Codice ${s.code}") {
                            Text("Il prodotto non è nell'archivio sul dispositivo e la ricerca online non è autorizzata.", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { showConsent = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cerca su Open Food Facts") }
                            OutlinedButton(onClick = { customBarcode = s.code }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Inserisco a mano") }
                        }
                        BarcodeResult.NotFound -> SectionCard(title = "Prodotto non trovato") {
                            Text("Il codice ${s.code} non è presente in Open Food Facts o mancano i valori nutrizionali. Puoi creare l'alimento copiando i valori dall'etichetta: verrà associato a questo codice.", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { customBarcode = s.code }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Crea alimento con questo codice") }
                        }
                        is BarcodeResult.Error -> SectionCard(title = "Ricerca non riuscita") {
                            InfoBanner(r.message, BannerTone.WARNING)
                            Text("Puoi controllare il codice e riprovare, oppure creare l'alimento a mano.", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                OutlinedButton(onClick = { lookup(s.code) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Riprova") }
                                Button(onClick = { customBarcode = s.code.filter { it.isDigit() }.takeIf { it.length in 8..14 } ?: "" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Crea alimento") }
                            }
                        }
                    }
                    TextButton(onClick = { reset() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Scansiona un altro codice") }
                }
            }

            Text(
                "Il codice viene cercato prima nell'archivio sul dispositivo; online solo con il tuo consenso. $OFF_NOTE",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val st = state
    if (showConsent && st is ScanState.Done) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text("Cercare il prodotto online?") },
            text = {
                Text(
                    "Per trovare il prodotto, FitPilot invia SOLO il codice a barre (${st.code}) al database pubblico Open Food Facts (openfoodfacts.org). " +
                        "Nessun altro dato, personale o di salute, viene inviato.\n\n" +
                        "I dati ricevuti sono distribuiti con licenza Open Database License (ODbL) – © Open Food Facts contributors – e vengono salvati sul dispositivo " +
                        "per le ricerche successive. Il consenso vale anche per le prossime scansioni.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsent = false
                    scope.launch {
                        c.settings.update { it.copy(offConsent = true) }
                        lookup(st.code)
                    }
                }) { Text("Consenti") }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false; customBarcode = st.code }) { Text("No, inserisco a mano") }
            },
        )
    }

    val cb = customBarcode
    if (cb != null) {
        CustomFoodDialog(
            initialBarcode = cb.takeIf { it.isNotEmpty() },
            onDismiss = { customBarcode = null },
            onSaved = { f: Food ->
                customBarcode = null
                state = ScanState.Done(f.barcode ?: "", BarcodeResult.Found(f, true))
            },
        )
    }
}

@Composable
private fun FoundProduct(food: Food, fromCache: Boolean, day: Long, initialMeal: Meal, pid: Long, onAdded: () -> Unit) {
    val c = rememberContainer()
    val scope = rememberCoroutineScope()
    var grams by remember(food.id) { mutableStateOf(fmtNum(food.defaultPortionG, 0)) }
    var meal by remember { mutableStateOf(initialMeal) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    SectionCard(title = "Prodotto trovato") {
        PortionEditor(food, grams) { grams = it; error = null }
        Text(if (fromCache) "Salvato nell'archivio sul dispositivo." else "Scaricato ora e salvato sul dispositivo.", style = MaterialTheme.typography.bodySmall)
        if (food.source.contains("Open Food Facts")) Text(OFF_NOTE, style = MaterialTheme.typography.bodySmall)
        Text("Pasto", style = MaterialTheme.typography.titleSmall)
        MealChips(meal) { meal = it }
        Text("Giorno: ${fmtDay(day)}", style = MaterialTheme.typography.bodyMedium)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            enabled = !saving && pid > 0,
            onClick = {
                val g = grams.toDoubleIt()
                if (g == null || g !in 1.0..3000.0) { error = "Inserisci una quantità tra 1 e 3000 g."; return@Button }
                saving = true
                scope.launch {
                    val id = c.nutrition.log(pid, day, meal, food.id, g)
                    saving = false
                    if (id != null) onAdded() else error = "Impossibile aggiungere l'alimento al diario."
                }
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Aggiungi al diario") }
    }
}

/** CameraX preview + ZXing analysis. Unbinds the camera and stops the analyzer thread when leaving composition. */
@Composable
private fun CameraScanner(active: AtomicBoolean, onCode: (String) -> Unit, onError: (String) -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCode by rememberUpdatedState(onCode)
    val currentOnError by rememberUpdatedState(onError)
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(lifecycleOwner) {
        val executor: ExecutorService = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(ctx)
        val future = ProcessCameraProvider.getInstance(ctx)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener({
            if (disposed) return@addListener
            try {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor, BarcodeAnalyzer(active) { code ->
                    mainExecutor.execute { if (!disposed) currentOnCode(code) }
                })
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (e: Exception) {
                currentOnError("Fotocamera non disponibile su questo dispositivo. Inserisci il codice a mano.")
            }
        }, mainExecutor)
        onDispose {
            disposed = true
            provider?.unbindAll()
            executor.shutdown()
        }
    }
    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), modifier = Modifier.padding(Spacing.s)) {
        Text("Linea di lettura al centro", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(Spacing.xs))
    }
}

/** Decodes EAN/UPC barcodes from the luminance (Y) plane, trying upright, sensor orientation and inverted images. */
private class BarcodeAnalyzer(private val active: AtomicBoolean, private val onCode: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E),
                DecodeHintType.TRY_HARDER to true,
            ),
        )
    }

    override fun analyze(image: ImageProxy) {
        try {
            if (!active.get()) return
            val w = image.width
            val h = image.height
            val plane = image.planes[0]
            val buf = plane.buffer
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val y = ByteArray(w * h)
            for (row in 0 until h) {
                if (pixelStride == 1) {
                    buf.position(row * rowStride)
                    buf.get(y, row * w, w)
                } else {
                    for (col in 0 until w) y[row * w + col] = buf.get(row * rowStride + col * pixelStride)
                }
            }
            val rotation = image.imageInfo.rotationDegrees
            val result = if (rotation == 90 || rotation == 270) {
                decode(rotate90(y, w, h), h, w) ?: decode(y, w, h)
            } else {
                decode(y, w, h) ?: decode(rotate90(y, w, h), h, w)
            }
            if (result != null && result.length in 8..14 && result.all { it.isDigit() } && active.compareAndSet(true, false)) {
                onCode(result)
            }
        } catch (e: Exception) {
            // Frame skipped: decoding errors are expected while the code is not in view.
        } finally {
            image.close()
        }
    }

    private fun decode(data: ByteArray, w: Int, h: Int): String? {
        val source = PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false)
        val candidates: List<LuminanceSource> = listOf(source, source.invert())
        for (s in candidates) {
            try {
                return reader.decodeWithState(BinaryBitmap(HybridBinarizer(s))).text
            } catch (e: ReaderException) {
                // try next
            } finally {
                reader.reset()
            }
        }
        return null
    }

    /** Rotates a w×h luminance array 90° clockwise (result is h×w). */
    private fun rotate90(src: ByteArray, w: Int, h: Int): ByteArray {
        val out = ByteArray(src.size)
        for (yy in 0 until h) {
            for (xx in 0 until w) out[xx * h + (h - 1 - yy)] = src[yy * w + xx]
        }
        return out
    }
}
