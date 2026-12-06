package com.fitpilot.ai.ui.progress

import com.fitpilot.ai.ui.go
import com.fitpilot.ai.ui.back
import com.fitpilot.ai.ui.backTo
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.fitpilot.ai.data.db.PhotoEntity
import com.fitpilot.ai.ui.components.AppTopBar
import com.fitpilot.ai.ui.components.ConfirmDialog
import com.fitpilot.ai.ui.components.EmptyState
import com.fitpilot.ai.ui.components.InfoBanner
import com.fitpilot.ai.ui.components.LoadingBox
import com.fitpilot.ai.ui.components.SectionCard
import com.fitpilot.ai.ui.components.SegmentedChoice
import com.fitpilot.ai.ui.components.fmtDay
import com.fitpilot.ai.ui.rememberActivePid
import com.fitpilot.ai.ui.rememberContainer
import com.fitpilot.ai.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class PhotoPose(val labelIt: String) { FRONTE("Fronte"), LATO("Lato"), RETRO("Retro") }

private fun poseLabel(pose: String): String = PhotoPose.entries.firstOrNull { it.name == pose }?.labelIt ?: pose

private fun photosDir(context: Context): File = File(context.filesDir, "photos").apply { mkdirs() }

private fun newPhotoFile(context: Context): File = File(photosDir(context), "progress_${System.currentTimeMillis()}.jpg")

/** Decodes a downsampled bitmap (power-of-two inSampleSize) and applies the EXIF rotation. Call off the main thread. */
private fun decodeSampled(file: File, reqPx: Int): ImageBitmap? {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= reqPx && bounds.outHeight / (sample * 2) >= reqPx) sample *= 2
    val bmp: Bitmap = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val orientation = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val out = if (degrees != 0f) Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true) else bmp
    return out.asImageBitmap()
}

@Composable
private fun PhotoImage(file: File, reqPx: Int, description: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, file.absolutePath, reqPx) {
        value = withContext(Dispatchers.IO) { runCatching { decodeSampled(file, reqPx) }.getOrNull() }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) Image(b, contentDescription = description, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text("Anteprima…", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun PhotosScreen(nav: NavHostController) {
    val c = rememberContainer()
    val pid = rememberActivePid()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val photosFlow = remember(pid) { c.db.tracking().observePhotos(pid) }
    val photos by photosFlow.collectAsState(initial = null)
    val today = c.repo.today()

    var poseIdx by rememberSaveable { mutableStateOf(0) }
    var note by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(today) }
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(listOf<Long>()) }
    var toDelete by remember { mutableStateOf<PhotoEntity?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun saveRow(file: File) {
        val pose = PhotoPose.entries[poseIdx].name
        val n = note.trim().take(200)
        val d = day
        scope.launch {
            c.db.tracking().insertPhoto(PhotoEntity(profileId = pid, epochDay = d, fileName = file.name, pose = pose, note = n))
            note = ""
            snackbar.showSnackbar("Foto salvata")
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success: Boolean ->
        val path = pendingPath
        pendingPath = null
        if (path != null) {
            val file = File(path)
            if (success && file.exists() && file.length() > 0) saveRow(file) else file.delete()
        }
    }

    fun launchCamera() {
        val file = newPhotoFile(context)
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        pendingPath = file.absolutePath
        runCatching { takePicture.launch(uri) }.onFailure {
            pendingPath = null
            file.delete()
            scope.launch { snackbar.showSnackbar("Nessuna app fotocamera disponibile.") }
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted: Boolean ->
        if (granted) launchCamera() else scope.launch { snackbar.showSnackbar("Permesso fotocamera negato: puoi scegliere una foto dalla galleria.") }
    }

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            busy = true
            scope.launch {
                val file = newPhotoFile(context)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { out -> input.copyTo(out) } } != null
                    }.getOrDefault(false)
                }
                busy = false
                if (ok && file.length() > 0) saveRow(file) else {
                    file.delete()
                    snackbar.showSnackbar("Impossibile importare la foto selezionata.")
                }
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar("Foto progressi", onBack = { nav.back() }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val list = photos
        if (list == null || pid <= 0) {
            Box(Modifier.padding(padding)) { LoadingBox() }
            return@Scaffold
        }
        val dir = photosDir(context)
        val chosen = selected.mapNotNull { id -> list.firstOrNull { it.id == id } }.sortedBy { it.epochDay }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + Spacing.l, bottom = padding.calculateBottomPadding() + Spacing.l),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                InfoBanner(
                    "Le foto restano solo su questo dispositivo, nella memoria privata dell'app. Sono escluse dal backup automatico di Android " +
                        "e vengono incluse nel backup di FitPilot solo se scegli di includerle. FitPilot non analizza le foto e non stima la massa grassa da esse.",
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionCard(title = "Nuova foto") {
                    Text("Posa", style = MaterialTheme.typography.labelLarge)
                    SegmentedChoice(PhotoPose.entries.map { it.labelIt }, poseIdx, { poseIdx = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { day -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Giorno precedente") }
                        Text("Data: ${fmtDay(day, "EEE d MMMM yyyy")}", textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (day < today) day += 1 }, enabled = day < today) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Giorno successivo")
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it.take(200) }, label = { Text("Nota (facoltativa)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Button(
                            enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchCamera()
                                else cameraPermission.launch(Manifest.permission.CAMERA)
                            },
                        ) { Text("Scatta foto") }
                        OutlinedButton(
                            enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            onClick = { pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        ) { Text("Dalla galleria") }
                    }
                    Text("Consiglio: stessa luce, stessa distanza e stessa posa per confronti affidabili.", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (chosen.size == 2) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionCard(title = "Confronto") {
                        val a = chosen[0]
                        val b = chosen[1]
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            listOf(a, b).forEach { p ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    PhotoImage(File(dir, p.fileName), 720, "Foto ${poseLabel(p.pose)} del ${fmtDay(p.epochDay, "d MMMM yyyy")}",
                                        Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                                    Text(fmtDay(p.epochDay, "d MMM yyyy"), style = MaterialTheme.typography.titleSmall)
                                    Text(poseLabel(p.pose), style = MaterialTheme.typography.bodySmall)
                                    if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Text("Distanza tra le foto: ${b.epochDay - a.epochDay} giorni.", style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { selected = emptyList() }) { Text("Chiudi confronto") }
                    }
                }
            } else if (list.size >= 2) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        if (chosen.isEmpty()) "Tocca due foto per confrontarle affiancate." else "Seleziona un'altra foto per il confronto.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (list.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState("Nessuna foto", "Scatta o importa la prima foto: potrai confrontare i progressi nel tempo.", icon = Icons.Filled.Face)
                }
            }

            items(list, key = { it.id }) { p ->
                val isSel = p.id in selected
                ElevatedCard(
                    Modifier.fillMaxWidth()
                        .clickable(role = Role.Checkbox, onClickLabel = if (isSel) "Deseleziona" else "Seleziona per confronto") {
                            selected = if (isSel) selected - p.id else (selected + p.id).takeLast(2)
                        }
                        .semantics { stateDescription = if (isSel) "Selezionata per il confronto" else "Non selezionata" },
                ) {
                    Box {
                        PhotoImage(File(dir, p.fileName), 360, "Foto ${poseLabel(p.pose)} del ${fmtDay(p.epochDay, "d MMMM yyyy")}",
                            Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                        if (isSel) {
                            Icon(
                                Icons.Filled.CheckCircle, contentDescription = "Selezionata", tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small),
                            )
                        }
                    }
                    Row(Modifier.padding(start = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(fmtDay(p.epochDay, "d MMM yyyy"), style = MaterialTheme.typography.titleSmall)
                            Text(poseLabel(p.pose) + if (isSel) " · selezionata" else "", style = MaterialTheme.typography.bodySmall)
                            if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                        IconButton(onClick = { toDelete = p }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Elimina foto del ${fmtDay(p.epochDay, "d MMMM yyyy")}")
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { p ->
        ConfirmDialog(
            title = "Eliminare la foto?",
            text = "La foto del ${fmtDay(p.epochDay, "d MMMM yyyy")} verrà cancellata definitivamente da questo dispositivo.",
            confirm = "Elimina", destructive = true,
            onConfirm = {
                toDelete = null
                selected = selected - p.id
                scope.launch {
                    withContext(Dispatchers.IO) { File(photosDir(context), p.fileName).delete() }
                    c.db.tracking().deletePhoto(p.id)
                    snackbar.showSnackbar("Foto eliminata")
                }
            },
            onDismiss = { toDelete = null },
        )
    }
}
