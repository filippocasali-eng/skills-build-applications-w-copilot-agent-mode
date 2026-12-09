package com.fitpilot.ai.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/** Credit for the illustrations made for FitPilot (manifest provider "fitpilot_ai"); see Profilo › Informazioni. */
const val AI_ATTRIBUTION = "Illustrazione generata con IA per FitPilot"

/** One frame of an exercise: phase "start" is shown as "Posizione A", "peak" (or any later phase) as "Posizione B". */
data class MediaFrame(val phase: String, val path: String, val credit: String = REPDB_ATTRIBUTION) {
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

    /** Ids of all exercises with approved frames (the program generator prefers them when choices are equivalent). */
    fun ids(context: Context): Set<String> = load(context).keys

    @Volatile private var similarMap: Map<String, String>? = null

    /**
     * For an exercise without its own frames: a clearly equivalent exercise whose frames may be shown instead, from the
     * reviewed list in assets/exercise_media_similar.json (same movement with another implement, e.g. a cable fly shown
     * with the dumbbell fly). Always labelled "movimento simile" in the UI. Null for anything not in the list: those show
     * the movement pictogram, never a loosely related picture.
     */
    fun similar(context: Context, ex: com.fitpilot.engine.model.Exercise, lib: com.fitpilot.engine.library.ExerciseLibrary): com.fitpilot.engine.model.Exercise? {
        if (hasMedia(context, ex.id)) return null
        val map = similarMap ?: synchronized(this) {
            similarMap ?: runCatching {
                val o = JSONObject(context.assets.open("exercise_media_similar.json").bufferedReader().use { it.readText() }).getJSONObject("similar")
                o.keys().asSequence().associateWith { o.getString(it) }
            }.getOrDefault(emptyMap()).also { similarMap = it }
        }
        return map[ex.id]?.takeIf { hasMedia(context, it) }?.let { lib[it] }
    }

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
                        val credit = if (e.optString("provider") == "fitpilot_ai") AI_ATTRIBUTION else REPDB_ATTRIBUTION
                        val list = (0 until fr.length()).map { j -> fr.getJSONObject(j).let { MediaFrame(it.getString("phase"), it.getString("path"), credit) } }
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

/** Frames to show for an exercise: its own, or those of a similar exercise ([borrowedFrom] set), or none. */
class DisplayFrames(val frames: List<MediaFrame>, val borrowedFrom: com.fitpilot.engine.model.Exercise?)

@Composable
fun rememberDisplayFrames(exerciseId: String): DisplayFrames {
    val ctx = LocalContext.current.applicationContext
    val lib by com.fitpilot.ai.ui.rememberContainer().repo.library.collectAsState()
    // 1.6.0: the execution guide shows only the exercise's own frames. Each reviewed "similar" pair differed in
    // implement, position or decisive gesture, so a borrowed picture could teach the wrong movement; without own frames
    // the movement pictogram and the written steps are the guide. The related variant is offered only in the exercise
    // detail, named, in a secondary section ([RelatedVariantSection]).
    return remember(exerciseId, lib) { DisplayFrames(ExerciseMediaRepo.frames(ctx, exerciseId), null) }
}

@Composable
private fun rememberFrameBitmap(path: String, targetPx: Int): ImageBitmap? {
    val ctx = LocalContext.current.applicationContext
    val bmp by produceState<ImageBitmap?>(null, path, targetPx) { value = ExerciseMediaRepo.bitmap(ctx, path, targetPx)?.asImageBitmap() }
    return bmp
}

/**
 * Square image of an exercise that is never empty: the first approved frame when there is one, otherwise the schematic
 * pictogram of its movement pattern (when [pattern] is given) or [fallback].
 */
@Composable
fun ExerciseThumb(
    exerciseId: String, size: Dp = 48.dp,
    pattern: com.fitpilot.engine.model.MovementPattern? = null,
    fallback: (@Composable () -> Unit)? = null,
) {
    ExerciseTile(exerciseId, pattern, Modifier.size(size), corner = if (size >= 64.dp) 16.dp else 12.dp, fallback = fallback)
}

/** Like [ExerciseThumb] but sized by [modifier] (e.g. weight + aspectRatio in a row of tiles). */
@Composable
fun ExerciseTile(
    exerciseId: String, pattern: com.fitpilot.engine.model.MovementPattern?, modifier: Modifier,
    corner: Dp = 16.dp, fallback: (@Composable () -> Unit)? = null,
) {
    val display = rememberDisplayFrames(exerciseId)
    val frames = display.frames
    if (frames.isEmpty() && pattern == null) { fallback?.invoke(); return }
    Box(
        modifier.clip(RoundedCornerShape(corner)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (frames.isNotEmpty()) {
            val bmp = rememberFrameBitmap(frames.first().path, 256)
            bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            // Borrowed picture: a small "≈" badge says it shows a similar movement, not this exact exercise.
            if (display.borrowedFrom != null) Text("≈", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.tertiary).padding(horizontal = 5.dp)
                    .semantics { contentDescription = "immagine di un movimento simile" })
        } else if (pattern != null) {
            com.fitpilot.ai.ui.library.ExercisePictogram(pattern, Modifier.padding(6.dp))
        }
    }
}

/**
 * Large picture of the exercise for the workout screen: positions A and B side by side, each labelled, tap to open
 * the instructions. Without approved frames it shows the movement pictogram, labelled as a schematic drawing.
 */
@Composable
fun ExerciseHeroImage(
    exerciseId: String, exerciseName: String, pattern: com.fitpilot.engine.model.MovementPattern,
    onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val display = rememberDisplayFrames(exerciseId)
    val frames = display.frames
    val shape = RoundedCornerShape(20.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (frames.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable(onClickLabel = "Come si esegue", onClick = onClick),
                contentAlignment = Alignment.Center,
            ) { com.fitpilot.ai.ui.library.ExercisePictogram(pattern, Modifier.padding(10.dp)) }
            Text("Schema del movimento (non una foto) · tocca per le istruzioni", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Come si esegue", onClick = onClick), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            frames.take(2).forEach { f ->
                Box(
                    Modifier.weight(1f).aspectRatio(1f).clip(shape).background(Color.White)
                        .semantics { contentDescription = "$exerciseName, ${f.label}" },
                ) {
                    val bmp = rememberFrameBitmap(f.path, 512)
                    bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                    Text(
                        if (f.phase == "start") "A" else "B",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                            .clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text((display.borrowedFrom?.let { "Immagine di un movimento simile: ${it.nameIt} · " } ?: "A e B: le due posizioni del movimento · ") + frames.first().credit,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

/**
 * A/B picture that fills whatever size its [modifier] gives (the workout screen gives it the height left over), with the
 * two positions side by side and fitted, never cropped. Without approved frames: the movement pictogram, labelled.
 */
@Composable
fun ExerciseFramesFlexible(
    exerciseId: String, exerciseName: String, pattern: com.fitpilot.engine.model.MovementPattern,
    onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val display = rememberDisplayFrames(exerciseId)
    val frames = display.frames
    val shape = RoundedCornerShape(20.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            Modifier.fillMaxWidth().weight(1f).clickable(onClickLabel = "Come si esegue", onClick = onClick),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (frames.isEmpty()) {
                Box(Modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                    com.fitpilot.ai.ui.library.ExercisePictogram(pattern, Modifier.fillMaxHeight().padding(8.dp))
                }
            } else frames.take(2).forEach { f ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(shape).background(Color.White)
                        .semantics { contentDescription = "$exerciseName, ${f.label}" },
                ) {
                    val bmp = rememberFrameBitmap(f.path, 512)
                    bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                    Text(
                        if (f.phase == "start") "A" else "B",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                            .clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(
            when {
                frames.isEmpty() -> "Schema del movimento (non una foto) · tocca per le istruzioni"
                display.borrowedFrom != null -> "Immagine di un movimento simile: ${display.borrowedFrom.nameIt} · ${frames.first().credit}"
                else -> "Posizione A → B · tocca per le istruzioni · ${frames.first().credit}"
            },
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
        )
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
        Text(frames.first().credit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/**
 * Secondary, collapsed section of the exercise detail: pictures of a related variant (another exercise, named), for
 * exercises without their own frames. Never shown in the workout or as the execution guide.
 */
@Composable
fun RelatedVariantSection(exercise: com.fitpilot.engine.model.Exercise, lib: com.fitpilot.engine.library.ExerciseLibrary) {
    val ctx = LocalContext.current.applicationContext
    val variant = remember(exercise.id, lib) { ExerciseMediaRepo.similar(ctx, exercise, lib) } ?: return
    var open by androidx.compose.runtime.saveable.rememberSaveable(exercise.id) { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.material3.TextButton({ open = !open }, Modifier.heightIn(min = 48.dp)) {
            Text(if (open) "Nascondi la variante correlata" else "Vedi una variante correlata: ${variant.nameIt}")
        }
        if (open) {
            Text(
                "Queste immagini mostrano «${variant.nameIt}», non «${exercise.nameIt}»: cambiano attrezzo, posizione o gesto. " +
                    "Per eseguire «${exercise.nameIt}» segui i passaggi scritti.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExerciseFramesPanel(variant.id, variant.nameIt, Modifier.padding(top = 6.dp))
        }
    }
}
