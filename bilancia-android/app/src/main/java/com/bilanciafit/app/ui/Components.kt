package com.bilanciafit.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bilanciafit.engine.Level
import com.bilanciafit.engine.Point
import com.bilanciafit.engine.Range
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

fun f1(v: Double) = "%.1f".format(Locale.ITALY, v)
fun f0(v: Double) = "%.0f".format(Locale.ITALY, v)
private val dayFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)
private val fullFmt = DateTimeFormatter.ofPattern("EEEE d MMMM, HH:mm", Locale.ITALIAN)
fun shortDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(dayFmt)
fun fullDate(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(fullFmt).replaceFirstChar { it.uppercase() }

/** The scale's black glass face with its LCD, the app's signature picture. */
@Composable
fun ScaleFace(
    value: String,
    unit: String,
    status: String,
    connected: Boolean,
    blinking: Boolean,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    content: @Composable () -> Unit = {},
) {
    val blink = rememberInfiniteTransition(label = "blink")
    val alpha by blink.animateFloat(1f, 0.35f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "a")
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.radialGradient(listOf(GlassHi, Glass), center = Offset(220f, 0f), radius = 1100f))
    ) {
        Canvas(Modifier.matchParentSize()) {
            // electrode pads, like the real scale
            val pad = Color(0x22CFD6DF)
            val w = size.width; val h = size.height
            listOf(Offset(-30f, -60f), Offset(w - 90f, -60f), Offset(-30f, h - 70f), Offset(w - 90f, h - 70f)).forEach {
                drawRoundRect(pad, it, Size(120f, 130f), CornerRadius(60f))
            }
            if (progress != null) {
                drawArc(Color(0x33FFFFFF), 200f, 140f, false, Offset(w / 2 - 260f, 40f), Size(520f, 520f), style = Stroke(10f, cap = StrokeCap.Round))
                drawArc(Coral, 200f, 140f * progress, false, Offset(w / 2 - 260f, 40f), Size(520f, 520f), style = Stroke(10f, cap = StrokeCap.Round))
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics { contentDescription = "Peso $value $unit" }) {
                Text(
                    value, style = MaterialTheme.typography.displayLarge, color = Lcd.copy(alpha = if (blinking) alpha else 1f),
                    maxLines = 1,
                )
                Text(unit, color = Lcd.copy(alpha = .75f), fontSize = 22.sp, modifier = Modifier.padding(start = 6.dp, bottom = 14.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (connected) Color(0xFF4FC3FF) else Color(0xFF6A6F78)))
                Spacer(Modifier.width(8.dp))
                Text(status, color = Lcd.copy(alpha = .85f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

/** Ring showing a 0–100 score. */
@Composable
fun ScoreRing(score: Int, modifier: Modifier = Modifier, label: String = "Punteggio corpo") {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(score) { anim.animateTo(score / 100f, tween(900, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val color = when { score >= 80 -> NormalGreen; score >= 55 -> HighOrange; else -> Coral }
    Box(modifier.size(112.dp).semantics { contentDescription = "$label $score su 100" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val st = Stroke(12.dp.toPx(), cap = StrokeCap.Round)
            val inset = 8.dp.toPx()
            drawArc(track, 135f, 270f, false, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = st)
            drawArc(color, 135f, 270f * anim.value, false, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = st)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", style = MaterialTheme.typography.headlineMedium)
            Text("su 100", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Bar with low / normal / high bands and a marker for the value. */
@Composable
fun RangeBar(range: Range, value: Double, modifier: Modifier = Modifier) {
    val pos by animateFloatAsState(range.position(value).toFloat(), tween(700), label = "pos")
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val h = 8.dp.toPx(); val y = (size.height - h) / 2; val w = size.width / 3
        drawRoundRect(LowBlue, Offset(0f, y), Size(w + 6f, h), CornerRadius(h / 2))
        drawRect(NormalGreen, Offset(w, y), Size(w, h))
        drawRoundRect(HighOrange, Offset(2 * w - 6f, y), Size(w + 6f, h), CornerRadius(h / 2))
        val x = pos * size.width
        drawRoundRect(ink, Offset(x - 3f, 0f), Size(6f, size.height), CornerRadius(3f))
    }
}

@Composable
fun LevelChip(level: Level) {
    Surface(color = levelColor(level), shape = RoundedCornerShape(50)) {
        Text(levelText(level), color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/**
 * Line chart with gradient area, smoothed trend, optional goal line and touch read-out.
 * [values] are already in display units.
 */
@Composable
fun LineChart(
    points: List<Point>,
    trend: List<Point>,
    goal: Double?,
    decimals: Int,
    modifier: Modifier = Modifier,
    color: Color = Coral,
) {
    val tm = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    var touch by remember(points) { mutableStateOf<Int?>(null) }
    val grow = remember(points) { Animatable(0f) }
    LaunchedEffect(points) { grow.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(240.dp)
            .pointerInput(points) {
                detectTapGestures { o -> touch = nearest(points, o.x, size.width.toFloat()) }
            }
            .pointerInput(points) {
                detectDragGestures(onDragEnd = { }, onDrag = { ch, _ -> touch = nearest(points, ch.position.x, size.width.toFloat()) })
            }
    ) {
        if (points.isEmpty()) {
            val t = tm.measure("Nessun dato nel periodo", TextStyle(color = ink, fontSize = 14.sp))
            drawText(t, topLeft = Offset((size.width - t.size.width) / 2, (size.height - t.size.height) / 2))
            return@Canvas
        }
        val left = 44.dp.toPx(); val right = 10.dp.toPx(); val top = 14.dp.toPx(); val bottom = 26.dp.toPx()
        val vs = points.map { it.value } + listOfNotNull(goal) + trend.map { it.value }
        var lo = vs.min(); var hi = vs.max()
        val pad = max((hi - lo) * 0.15, 0.5); lo -= pad; hi += pad
        val t0 = points.first().timeMs; val t1 = max(points.last().timeMs, t0 + 1)
        fun x(t: Long) = if (points.size == 1) (left + size.width - right) / 2 else left + (t - t0).toFloat() / (t1 - t0) * (size.width - left - right)
        fun y(v: Double) = top + ((1 - (v - lo) / (hi - lo)) * (size.height - top - bottom)).toFloat()

        for (i in 0..3) {
            val v = lo + (hi - lo) * i / 3
            drawLine(grid, Offset(left, y(v)), Offset(size.width - right, y(v)), 1f)
            val t = tm.measure("%.${decimals}f".format(Locale.ITALY, v), TextStyle(color = ink, fontSize = 11.sp))
            drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y(v) - t.size.height / 2))
        }
        if (goal != null) {
            drawLine(NormalGreen, Offset(left, y(goal)), Offset(size.width - right, y(goal)), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            val t = tm.measure("obiettivo", TextStyle(color = NormalGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
            drawText(t, topLeft = Offset(size.width - right - t.size.width, y(goal) - t.size.height - 2))
        }
        val line = Path(); val area = Path()
        points.forEachIndexed { i, p ->
            val px = x(p.timeMs); val py = y(p.value)
            if (i == 0) { line.moveTo(px, py); area.moveTo(px, size.height - bottom); area.lineTo(px, py) } else { line.lineTo(px, py); area.lineTo(px, py) }
        }
        area.lineTo(x(points.last().timeMs), size.height - bottom); area.close()
        clipPath(Path().apply { addRect(androidx.compose.ui.geometry.Rect(0f, 0f, left + (size.width - left) * grow.value, size.height)) }) {
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = .28f), color.copy(alpha = 0f)), startY = top, endY = size.height - bottom))
            drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            if (trend.size > 1) {
                val tp = Path()
                trend.forEachIndexed { i, p -> if (i == 0) tp.moveTo(x(p.timeMs), y(p.value)) else tp.lineTo(x(p.timeMs), y(p.value)) }
                drawPath(tp, onSurface.copy(alpha = .55f), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f)), cap = StrokeCap.Round))
            }
            if (points.size <= 40) points.forEach { drawCircle(color, 4.dp.toPx(), Offset(x(it.timeMs), y(it.value))); drawCircle(surface, 2.dp.toPx(), Offset(x(it.timeMs), y(it.value))) }
        }
        drawDate(tm, shortDate(t0), Offset(left, size.height - bottom + 6.dp.toPx()), ink, false)
        if (points.size > 1) drawDate(tm, shortDate(t1), Offset(size.width - right, size.height - bottom + 6.dp.toPx()), ink, true)

        touch?.let { i ->
            val p = points[i]; val px = x(p.timeMs); val py = y(p.value)
            drawLine(onSurface.copy(alpha = .4f), Offset(px, top), Offset(px, size.height - bottom), 2f)
            drawCircle(color, 7.dp.toPx(), Offset(px, py))
            val label = tm.measure("%.${decimals}f".format(Locale.ITALY, p.value) + " · " + shortDate(p.timeMs), TextStyle(color = surface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
            val bw = label.size.width + 20.dp.toPx(); val bh = label.size.height + 10.dp.toPx()
            val bx = min(max(px - bw / 2, 0f), size.width - bw)
            drawRoundRect(onSurface, Offset(bx, 0f), Size(bw, bh), CornerRadius(10.dp.toPx()))
            drawText(label, topLeft = Offset(bx + 10.dp.toPx(), 5.dp.toPx()))
        }
    }
}

private fun nearest(points: List<Point>, x: Float, width: Float): Int? {
    if (points.isEmpty()) return null
    val t0 = points.first().timeMs; val t1 = max(points.last().timeMs, t0 + 1)
    val left = width * 0.1f
    val t = t0 + ((x - left) / (width - left)).coerceIn(0f, 1f) * (t1 - t0)
    return points.indices.minByOrNull { kotlin.math.abs(points[it].timeMs - t) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDate(tm: TextMeasurer, s: String, at: Offset, c: Color, alignEnd: Boolean) {
    val t = tm.measure(s, TextStyle(color = c, fontSize = 11.sp))
    drawText(t, topLeft = Offset(if (alignEnd) at.x - t.size.width else at.x, at.y))
}

/**
 * A human figure filled from the feet up: the lower part in the lean colour, the upper band
 * proportional to body fat. Gives the number a body.
 */
@Composable
fun BodyFigure(fatPct: Double?, female: Boolean, modifier: Modifier = Modifier) {
    val fill by animateFloatAsState(((fatPct ?: 0.0) / 50.0).toFloat().coerceIn(0f, 1f), tween(900), label = "fat")
    val base = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.size(width = 90.dp, height = 170.dp).semantics { contentDescription = "Figura con grasso corporeo ${fatPct?.let { f1(it) } ?: "non disponibile"} percento" }) {
        val w = size.width; val h = size.height
        val body = Path().apply {
            // head
            addOval(androidx.compose.ui.geometry.Rect(w * .38f, 0f, w * .62f, h * .14f))
            // torso + arms + legs as one rounded silhouette
            moveTo(w * .30f, h * .17f)
            lineTo(w * .70f, h * .17f)
            quadraticBezierTo(w * .86f, h * .18f, w * .90f, h * .30f)
            lineTo(w * .97f, h * .52f); lineTo(w * .89f, h * .54f); lineTo(w * .78f, h * .33f)
            lineTo(if (female) w * .80f else w * .74f, h * .56f)
            lineTo(w * .68f, h * .98f); lineTo(w * .54f, h * .98f); lineTo(w * .51f, h * .62f)
            lineTo(w * .49f, h * .62f); lineTo(w * .46f, h * .98f); lineTo(w * .32f, h * .98f)
            lineTo(if (female) w * .20f else w * .26f, h * .56f)
            lineTo(w * .22f, h * .33f); lineTo(w * .11f, h * .54f); lineTo(w * .03f, h * .52f)
            lineTo(w * .10f, h * .30f)
            quadraticBezierTo(w * .14f, h * .18f, w * .30f, h * .17f)
            close()
        }
        drawPath(body, base)
        clipPath(body) {
            // Body fat as a level rising from the feet: 0 % empty, 50 % full.
            val top = h * (1 - fill)
            drawRect(Brush.verticalGradient(listOf(Coral, Coral.copy(alpha = .7f)), startY = top, endY = h), Offset(0f, top), Size(w, h - top))
            drawLine(Coral, Offset(0f, top), Offset(w, top), 3f)
        }
    }
}

@Composable
fun Avatar(name: String, index: Int, size: Int = 40, onClick: (() -> Unit)? = null) {
    val colors = listOf(Coral, Color(0xFF4F7CFF), NormalGreen, Color(0xFF9B59D0), HighOrange, Color(0xFF00A3A3))
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(colors[index.mod(colors.size)])
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.42).sp)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier.padding(top = 22.dp, bottom = 8.dp, start = 4.dp))
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) { Box(Modifier.padding(16.dp)) { content() } }
}

@Composable
fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
