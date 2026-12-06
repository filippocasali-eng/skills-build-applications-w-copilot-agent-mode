package com.fitpilot.ai.ui.musclemap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fitpilot.engine.model.Muscle
import kotlin.math.min

/*
 * Original, stylised vector muscle map drawn with simple polygons and ellipses on a 200×420 grid.
 * It is intentionally schematic (not anatomical artwork). Every Muscle enum value appears in at least one view.
 */

private const val GRID_W = 200f
private const val GRID_H = 420f

private sealed interface MShape {
    fun contains(x: Float, y: Float): Boolean
    fun mirrored(): MShape
    fun bounds(): Rect
    fun toPath(map: (Float, Float) -> Offset, scale: Float): Path
}

private class Ell(val cx: Float, val cy: Float, val rx: Float, val ry: Float) : MShape {
    override fun contains(x: Float, y: Float): Boolean {
        val dx = (x - cx) / rx
        val dy = (y - cy) / ry
        return dx * dx + dy * dy <= 1f
    }
    override fun mirrored(): MShape = Ell(GRID_W - cx, cy, rx, ry)
    override fun bounds(): Rect = Rect(cx - rx, cy - ry, cx + rx, cy + ry)
    override fun toPath(map: (Float, Float) -> Offset, scale: Float): Path {
        val tl = map(cx - rx, cy - ry)
        val br = map(cx + rx, cy + ry)
        return Path().apply { addOval(Rect(tl.x, tl.y, br.x, br.y)) }
    }
}

private class Poly(val pts: List<Offset>) : MShape {
    override fun contains(x: Float, y: Float): Boolean {
        var inside = false
        var j = pts.size - 1
        for (i in pts.indices) {
            val pi = pts[i]
            val pj = pts[j]
            if ((pi.y > y) != (pj.y > y)) {
                val xCross = (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x
                if (x < xCross) inside = !inside
            }
            j = i
        }
        return inside
    }
    override fun mirrored(): MShape = Poly(pts.map { Offset(GRID_W - it.x, it.y) })
    override fun bounds(): Rect = Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
    override fun toPath(map: (Float, Float) -> Offset, scale: Float): Path {
        val path = Path()
        pts.forEachIndexed { i, p ->
            val o = map(p.x, p.y)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        path.close()
        return path
    }
}

private fun poly(vararg c: Float): Poly = Poly((c.indices step 2).map { Offset(c[it], c[it + 1]) })
private fun sym(s: MShape): List<MShape> = listOf(s, s.mirrored())

private class Region(val muscle: Muscle, val shapes: List<MShape>)

private val SILHOUETTE: List<MShape> = buildList {
    add(Ell(100f, 28f, 17f, 22f))
    add(poly(90f, 46f, 110f, 46f, 112f, 64f, 88f, 64f))
    add(poly(72f, 62f, 128f, 62f, 146f, 74f, 148f, 92f, 140f, 150f, 134f, 205f, 66f, 205f, 60f, 150f, 52f, 92f, 54f, 74f))
    addAll(sym(poly(52f, 78f, 66f, 84f, 64f, 120f, 60f, 160f, 40f, 160f, 36f, 120f, 40f, 86f)))
    addAll(sym(poly(40f, 158f, 60f, 158f, 56f, 190f, 50f, 232f, 36f, 232f, 32f, 195f)))
    addAll(sym(Ell(43f, 244f, 8f, 13f)))
    addAll(sym(poly(66f, 200f, 100f, 206f, 100f, 240f, 96f, 300f, 94f, 330f, 92f, 398f, 74f, 398f, 70f, 330f, 64f, 280f, 62f, 236f)))
    addAll(sym(Ell(83f, 405f, 11f, 7f)))
}

private val FOREARM_SHAPE = poly(40f, 162f, 58f, 162f, 54f, 192f, 48f, 224f, 39f, 224f, 35f, 194f)

private val FRONT: List<Region> = listOf(
    Region(Muscle.TRAPS, sym(poly(90f, 50f, 91f, 64f, 74f, 66f))),
    Region(Muscle.CHEST, sym(poly(70f, 72f, 98f, 72f, 98f, 108f, 84f, 114f, 70f, 108f, 64f, 90f))),
    Region(Muscle.SIDE_DELTS, sym(Ell(50f, 90f, 6f, 12f))),
    Region(Muscle.FRONT_DELTS, sym(Ell(62f, 84f, 9f, 12f))),
    Region(Muscle.BICEPS, sym(Ell(50f, 124f, 8f, 22f))),
    Region(Muscle.FOREARMS, sym(FOREARM_SHAPE)),
    Region(Muscle.OBLIQUES, sym(poly(68f, 116f, 85f, 118f, 85f, 192f, 72f, 186f, 64f, 150f))),
    Region(Muscle.ABS, listOf(poly(88f, 114f, 112f, 114f, 113f, 196f, 100f, 202f, 87f, 196f))),
    Region(Muscle.HIP_FLEXORS, sym(poly(76f, 198f, 88f, 200f, 97f, 222f, 86f, 228f))),
    Region(Muscle.QUADRICEPS, sym(poly(68f, 230f, 86f, 232f, 92f, 250f, 90f, 300f, 86f, 322f, 76f, 322f, 70f, 292f, 66f, 256f))),
    Region(Muscle.ABDUCTORS, sym(Ell(67f, 226f, 5f, 14f))),
    Region(Muscle.ADDUCTORS, sym(poly(93f, 228f, 99f, 226f, 98f, 262f, 93f, 288f, 91f, 256f))),
    Region(Muscle.CALVES, sym(Ell(78f, 358f, 6f, 24f))),
)

private val BACK: List<Region> = listOf(
    Region(Muscle.TRAPS, listOf(poly(100f, 48f, 124f, 66f, 108f, 92f, 100f, 104f, 92f, 92f, 76f, 66f))),
    Region(Muscle.UPPER_BACK, sym(poly(76f, 72f, 90f, 88f, 98f, 106f, 98f, 124f, 84f, 120f, 70f, 98f))),
    Region(Muscle.LATS, sym(poly(64f, 100f, 84f, 124f, 98f, 130f, 96f, 160f, 84f, 182f, 70f, 170f, 62f, 132f))),
    Region(Muscle.LOWER_BACK, listOf(poly(88f, 164f, 112f, 164f, 118f, 202f, 82f, 202f))),
    Region(Muscle.SIDE_DELTS, sym(Ell(50f, 90f, 6f, 12f))),
    Region(Muscle.REAR_DELTS, sym(Ell(62f, 84f, 9f, 12f))),
    Region(Muscle.TRICEPS, sym(Ell(50f, 124f, 8f, 22f))),
    Region(Muscle.FOREARMS, sym(FOREARM_SHAPE)),
    Region(Muscle.GLUTES, sym(Ell(85f, 228f, 15f, 16f))),
    Region(Muscle.ABDUCTORS, sym(Ell(72f, 212f, 8f, 8f))),
    Region(Muscle.HAMSTRINGS, sym(poly(68f, 248f, 94f, 250f, 92f, 300f, 86f, 324f, 76f, 324f, 70f, 292f))),
    Region(Muscle.ADDUCTORS, sym(poly(95f, 248f, 99f, 246f, 98f, 282f, 94f, 292f))),
    Region(Muscle.CALVES, sym(poly(72f, 332f, 92f, 332f, 92f, 360f, 86f, 388f, 78f, 388f, 72f, 360f))),
)

/** Muscles drawn in the front (false) or back (true) view. */
fun musclesInView(back: Boolean): Set<Muscle> = (if (back) BACK else FRONT).map { it.muscle }.toSet()

/** Textual intensity level for a 0..1 value (used in descriptions and lists, so shading is never the only cue). */
fun intensityLabel(v: Float): String = when {
    v <= 0f -> "nessuna"
    v < 0.34f -> "bassa"
    v < 0.67f -> "media"
    else -> "alta"
}

private fun buildDescription(values: Map<Muscle, Float>, back: Boolean, selected: Muscle?, primary: Set<Muscle>, secondary: Set<Muscle>): String {
    val sb = StringBuilder("Mappa muscolare, vista ${if (back) "posteriore" else "frontale"}.")
    if (primary.isNotEmpty()) sb.append(" Muscoli principali: ").append(primary.joinToString { it.labelIt }).append('.')
    val sec = secondary - primary
    if (sec.isNotEmpty()) sb.append(" Muscoli secondari: ").append(sec.joinToString { it.labelIt }).append('.')
    val lit = values.filter { it.value > 0f }.entries.sortedByDescending { it.value }
    if (lit.isNotEmpty()) sb.append(" Evidenziati: ").append(lit.joinToString { "${it.key.labelIt} intensità ${intensityLabel(it.value)}" }).append('.')
    if (primary.isEmpty() && sec.isEmpty() && lit.isEmpty()) sb.append(" Nessun muscolo evidenziato.")
    if (selected != null) sb.append(" Selezionato: ").append(selected.labelIt).append('.')
    return sb.toString()
}

/**
 * Interactive muscle map.
 * @param values 0..1 intensity per muscle (fill opacity of the primary colour).
 * @param primary muscles drawn with solid fill and a continuous thick outline.
 * @param secondary muscles drawn with a lighter hatched fill and a dashed outline.
 */
@Composable
fun MuscleMapView(
    values: Map<Muscle, Float>,
    modifier: Modifier = Modifier,
    back: Boolean = false,
    selected: Muscle? = null,
    onMuscleClick: ((Muscle) -> Unit)? = null,
    primary: Set<Muscle> = emptySet(),
    secondary: Set<Muscle> = emptySet(),
) {
    val regions = if (back) BACK else FRONT
    val scheme = MaterialTheme.colorScheme
    val bodyFill = scheme.surfaceContainerHigh
    val bodyStroke = scheme.outline
    val muscleBase = scheme.outlineVariant.copy(alpha = 0.55f)
    val accent = scheme.primary
    val ink = scheme.onSurface
    val description = buildDescription(values, back, selected, primary, secondary)

    val click = onMuscleClick
    val tapModifier = if (click != null) {
        Modifier.pointerInput(back, click) {
            detectTapGestures { pos ->
                val s = min(size.width / GRID_W, size.height / GRID_H)
                if (s > 0f) {
                    val ox = (size.width - GRID_W * s) / 2f
                    val oy = (size.height - GRID_H * s) / 2f
                    val gx = (pos.x - ox) / s
                    val gy = (pos.y - oy) / s
                    val hit = regions.asReversed().firstOrNull { r -> r.shapes.any { it.contains(gx, gy) } }
                    if (hit != null) click(hit.muscle)
                }
            }
        }
    } else Modifier

    Canvas(
        modifier
            .aspectRatio(GRID_W / GRID_H)
            .semantics { contentDescription = description }
            .then(tapModifier),
    ) {
        val s = min(size.width / GRID_W, size.height / GRID_H)
        val ox = (size.width - GRID_W * s) / 2f
        val oy = (size.height - GRID_H * s) / 2f
        val map: (Float, Float) -> Offset = { x, y -> Offset(ox + x * s, oy + y * s) }

        SILHOUETTE.forEach { shape ->
            val p = shape.toPath(map, s)
            drawPath(p, bodyFill)
            drawPath(p, bodyStroke, style = Stroke(width = 1.dp.toPx()))
        }

        regions.forEach { region ->
            val m = region.muscle
            val v = (values[m] ?: 0f).coerceIn(0f, 1f)
            val isPrimary = m in primary
            val isSecondary = !isPrimary && m in secondary
            region.shapes.forEach { shape ->
                val path = shape.toPath(map, s)
                drawPath(path, muscleBase)
                when {
                    isPrimary -> {
                        drawPath(path, accent.copy(alpha = 0.85f))
                        drawPath(path, ink, style = Stroke(width = 2.dp.toPx()))
                    }
                    isSecondary -> {
                        drawPath(path, accent.copy(alpha = 0.30f))
                        drawHatch(path, shape.bounds(), map, accent, s)
                        drawPath(path, ink, style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)))
                    }
                    else -> {
                        if (v > 0f) drawPath(path, accent.copy(alpha = 0.15f + 0.8f * v))
                        drawPath(path, bodyStroke.copy(alpha = 0.7f), style = Stroke(width = 1.dp.toPx()))
                    }
                }
            }
        }

        if (selected != null) {
            regions.filter { it.muscle == selected }.forEach { r ->
                r.shapes.forEach { shape ->
                    val path = shape.toPath(map, s)
                    drawPath(path, scheme.surface, style = Stroke(width = 5.dp.toPx()))
                    drawPath(path, ink, style = Stroke(width = 3.dp.toPx()))
                }
            }
        }
    }
}

private fun DrawScope.drawHatch(path: Path, b: Rect, map: (Float, Float) -> Offset, color: Color, scale: Float) {
    val tl = map(b.left, b.top)
    val br = map(b.right, b.bottom)
    val step = 5.dp.toPx()
    val h = br.y - tl.y
    clipPath(path) {
        var x = tl.x - h
        while (x < br.x) {
            drawLine(color, Offset(x, br.y), Offset(x + h, tl.y), strokeWidth = 1.5.dp.toPx())
            x += step
        }
    }
}

/**
 * Text legend explaining the shading. [showRoles] adds primary/secondary explanation; [scaleNote] explains what
 * the intensity represents in the current mode (e.g. "Intensità piena = 10 o più serie allenanti").
 */
@Composable
fun MuscleLegend(modifier: Modifier = Modifier, showIntensity: Boolean = true, showRoles: Boolean = false, scaleNote: String? = null) {
    val accent = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val ink = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outline
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Legenda", style = MaterialTheme.typography.titleSmall)
        if (showIntensity) {
            listOf(0f to "Nessuno (zona grigia)", 0.2f to "Basso: tinta chiara", 0.5f to "Medio: tinta intermedia", 0.9f to "Alto: tinta piena").forEach { (v, label) ->
                LegendRow(label) {
                    Canvas(Modifier.size(22.dp)) {
                        drawRect(base)
                        if (v > 0f) drawRect(accent.copy(alpha = 0.15f + 0.8f * v))
                        drawRect(outline, style = Stroke(1.dp.toPx()))
                    }
                }
            }
        }
        if (showRoles) {
            LegendRow("Muscolo principale: riempimento pieno e bordo continuo spesso") {
                Canvas(Modifier.size(22.dp)) {
                    drawRect(base); drawRect(accent.copy(alpha = 0.85f)); drawRect(ink, style = Stroke(2.dp.toPx()))
                }
            }
            LegendRow("Muscolo secondario: tratteggio diagonale e bordo tratteggiato") {
                Canvas(Modifier.size(22.dp)) {
                    drawRect(base); drawRect(accent.copy(alpha = 0.3f))
                    val r = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
                    drawHatch(r, Rect(0f, 0f, size.width, size.height), { x, y -> Offset(x, y) }, accent, 1f)
                    drawRect(ink, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)))
                }
            }
        }
        Text("Il muscolo selezionato ha un bordo spesso a contrasto.", style = MaterialTheme.typography.bodySmall)
        if (scaleNote != null) Text(scaleNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LegendRow(label: String, swatch: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        swatch()
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
