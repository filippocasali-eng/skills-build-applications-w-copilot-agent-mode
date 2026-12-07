package com.fitpilot.ai.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Credit line required by the RepDB licence wherever exercise frames are shown. */
const val REPDB_ATTRIBUTION = "Exercise data by RepDB (repdb.co)"

/** One frame of an exercise: phase "start" is shown as "Posizione A", "peak" (or any later phase) as "Posizione B". */
data class MediaFrame(val phase: String, val path: String) {
    val label: String get() = if (phase == "start") "Posizione A" else "Posizione B"
}

/**
 * Offline exercise frames bundled in assets/exercise_media (published at build time from the reviewed plan; only
 * releaseApproved records are present). Nothing is downloaded at runtime. When an exercise has no approved frames the
 * UI shows text instead of an empty image box.
 */
object ExerciseMediaRepo {
    @Volatile private var index: Map<String, List<MediaFrame>>? = null
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Parses the manifest once; an absent or unreadable manifest simply means "no images" (text fallback). */
    fun frames(context: Context, exerciseId: String): List<MediaFrame> = load(context)[exerciseId].orEmpty()

    fun hasMedia(context: Context, exerciseId: String): Boolean = load(context).containsKey(exerciseId)

    private fun load(context: Context): Map<String, List<MediaFrame>> {
        index?.let { return it }
        synchronized(this) {
            index?.let { return it }
            val parsed = runCatching {
                val json = context.assets.open("exercise_media/manifest.json").bufferedReader().use { it.readText() }
                val arr = JSONObject(json).getJSONArray("exercises")
                buildMap {
                    for (i in 0 until arr.length()) {
                        val e = arr.getJSONObject(i)
                        val fr = e.getJSONArray("frames")
                        val list = (0 until fr.length()).map { j -> fr.getJSONObject(j).let { MediaFrame(it.getString("phase"), it.getString("path")) } }
                        if (list.isNotEmpty()) put(e.getString("exerciseId"), list)
                    }
                }
            }.getOrDefault(emptyMap())
            index = parsed
            return parsed
        }
    }

    /** Decodes off the main thread, sampled down to roughly [targetPx], cached in memory. */
    suspend fun bitmap(context: Context, path: String, targetPx: Int): Bitmap? {
        val key = "$path@$targetPx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= targetPx && bounds.outHeight / (sample * 2) >= targetPx) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()?.also { cache.put(key, it) }
        }
    }
}

@Composable
fun rememberExerciseFrames(exerciseId: String): List<MediaFrame> {
    val ctx = LocalContext.current
    return remember(exerciseId) { ExerciseMediaRepo.frames(ctx.applicationContext, exerciseId) }
}

@Composable
private fun rememberFrameBitmap(path: String, targetPx: Int): ImageBitmap? {
    val ctx = LocalContext.current.applicationContext
    val bmp by produceState<ImageBitmap?>(null, path, targetPx) { value = ExerciseMediaRepo.bitmap(ctx, path, targetPx)?.asImageBitmap() }
    return bmp
}

/**
 * Small square thumbnail (first frame). Renders nothing when the exercise has no approved image, so callers never
 * show an empty box; pass [fallback] to draw something else (e.g. initials) in that case.
 */
@Composable
fun ExerciseThumb(exerciseId: String, size: Dp = 48.dp, fallback: (@Composable () -> Unit)? = null) {
    val frames = rememberExerciseFrames(exerciseId)
    if (frames.isEmpty()) { fallback?.invoke(); return }
    val bmp = rememberFrameBitmap(frames.first().path, 192)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

/**
 * The A/B frames with labels and the RepDB credit. With no approved frames it shows a short text note instead (no
 * empty image area): the written instructions on the same screen are then the guide.
 */
@Composable
fun ExerciseFramesPanel(exerciseId: String, exerciseName: String, modifier: Modifier = Modifier) {
    val frames = rememberExerciseFrames(exerciseId)
    if (frames.isEmpty()) {
        Text(
            "Immagine non disponibile per questo esercizio: segui la descrizione dei passaggi.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier,
        )
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            frames.take(2).forEach { f ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val bmp = rememberFrameBitmap(f.path, 512)
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .semantics { contentDescription = "$exerciseName, ${f.label}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                    }
                    Text(f.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Text(REPDB_ATTRIBUTION, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
