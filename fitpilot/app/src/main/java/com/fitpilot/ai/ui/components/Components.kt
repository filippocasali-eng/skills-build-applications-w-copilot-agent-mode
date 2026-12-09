package com.fitpilot.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.heading
import com.fitpilot.ai.ui.theme.FitIcons
import com.fitpilot.ai.ui.theme.FitTheme
import com.fitpilot.ai.ui.theme.GymTouch
import com.fitpilot.ai.ui.theme.Spacing
import com.fitpilot.ai.ui.theme.rememberHaptics
import com.fitpilot.engine.progression.ProgressionEngine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val ItLocale: Locale = Locale.ITALY
fun fmtKg(v: Double?): String = v?.let { ProgressionEngine.fmt(it) + " kg" } ?: "—"
fun fmtNum(v: Double, decimals: Int = 1): String = String.format(ItLocale, "%.${decimals}f", v)
/** Display-only whole number with Italian thousands separators ("37.868"). Never use it to seed an editable field. */
fun fmtThousands(v: Double): String = String.format(ItLocale, "%,.0f", v)
fun fmtDay(epochDay: Long, pattern: String = "EEE d MMM"): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern(pattern, ItLocale)).replaceFirstChar { it.uppercase() }
fun fmtDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) String.format(ItLocale, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60) else String.format(ItLocale, "%d:%02d", s / 60, s % 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, style = MaterialTheme.typography.titleLarge) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer),
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(FitIcons.Back, contentDescription = "Indietro") } },
        actions = actions,
    )
}

/** Top-bar entry to Profile and settings, shown on every tab (they are not tabs themselves). */
@Composable
fun ProfileAvatarButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(FitIcons.Profile, contentDescription = "Profilo e impostazioni", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, title: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val m = modifier.fillMaxWidth()
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val shape = RoundedCornerShape(20.dp)
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            if (title != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
                if (onClick != null) Icon(FitIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            content()
        }
    }
    if (onClick != null) Card(onClick = onClick, modifier = m, shape = shape, colors = colors) { inner() } else Card(modifier = m, shape = shape, colors = colors) { inner() }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, hint: String? = null) {
    Surface(modifier = modifier.semantics(mergeDescendants = true) {}, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            // Value first, label after in sentence case (no uppercase eyebrow above the number).
            Text(value, style = FitTheme.metrics.medium, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EmptyState(title: String, message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, icon: ImageVector? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.xxl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        // Only a meaningful, domain-specific icon is shown; no generic "info" placeholder.
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(Spacing.xs))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null && onAction != null) { Spacer(Modifier.height(Spacing.xs)); Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) } }
    }
}

@Composable
fun LoadingBox(text: String = "Caricamento…") {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}) {
            CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp, strokeCap = StrokeCap.Round)
            Spacer(Modifier.height(Spacing.m))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun InfoBanner(text: String, tone: BannerTone = BannerTone.INFO, modifier: Modifier = Modifier) {
    val (bg, fg) = when (tone) {
        BannerTone.INFO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        BannerTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        BannerTone.DANGER -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.medium, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
            Icon(if (tone == BannerTone.INFO) FitIcons.Info else FitIcons.Warning, contentDescription = null, modifier = Modifier.padding(top = 1.dp).size(20.dp))
            Spacer(Modifier.width(Spacing.m))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

enum class BannerTone { INFO, WARNING, DANGER }

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String = "Conferma", dismiss: String = "Annulla", destructive: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm, colors = if (destructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors()) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

/** Large +/- stepper, designed for one-handed use in the gym (48dp+ touch targets). */
@Composable
fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, onClickValue: (() -> Unit)? = null) {
    val haptics = rememberHaptics()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(ItLocale), style = FitTheme.metrics.overline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xs))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { haptics.tick(); onMinus() }, modifier = Modifier.size(GymTouch - 8.dp)) { Icon(FitIcons.Minus, contentDescription = "Diminuisci $label") }
            Text(value, style = FitTheme.metrics.medium, textAlign = TextAlign.Center, maxLines = 1,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 2.dp).let { if (onClickValue != null) it.clip(MaterialTheme.shapes.small).clickable(onClickLabel = "Inserisci valore esatto", onClick = onClickValue) else it }
                    .semantics { contentDescription = "$label: $value" })
            FilledTonalIconButton(onClick = { haptics.tick(); onPlus() }, modifier = Modifier.size(GymTouch - 8.dp)) { Icon(FitIcons.Plus, contentDescription = "Aumenta $label") }
        }
    }
}

@Composable
fun <T> ChoiceChips(options: List<T>, selected: Set<T>, label: (T) -> String, onToggle: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRowCompat(modifier) {
        options.forEach { o -> FilterChip(selected = o in selected, onClick = { onToggle(o) }, label = { Text(label(o)) }) }
    }
}

/** Wrapping row (chips). A small custom layout instead of foundation's FlowRow, whose 1.7 measure path can crash with
 *  "LayoutNode should be attached to an owner" when its content changes during a measure pass. */
@Composable
fun FlowRowCompat(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = content, modifier = modifier.fillMaxWidth()) { measurables, constraints ->
        val hGap = 8.dp.roundToPx(); val vGap = 4.dp.roundToPx()
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        var x = 0; var y = 0; var rowH = 0; var width = 0
        placeables.forEach { p ->
            if (x > 0 && x + p.width > maxW) { x = 0; y += rowH + vGap; rowH = 0 }
            positions += x to y
            x += p.width + hGap
            rowH = maxOf(rowH, p.height)
            width = maxOf(width, x - hGap)
        }
        val height = if (placeables.isEmpty()) 0 else y + rowH
        val w = if (constraints.hasBoundedWidth) constraints.maxWidth else width
        layout(w.coerceAtLeast(constraints.minWidth), height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeables.forEachIndexed { k, p -> p.placeRelative(positions[k].first, positions[k].second) }
        }
    }
}

@Composable
fun Expandable(title: String, initiallyExpanded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyExpanded) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open = !open }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(if (open) FitIcons.ChevronUp else FitIcons.ChevronDown, contentDescription = if (open) "Comprimi" else "Espandi")
        }
        AnimatedVisibility(open) { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { content() } }
    }
}

@Composable
fun RatingRow(label: String, value: Int?, onChange: (Int) -> Unit, lowLabel: String, highLabel: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (1..5).forEach { v ->
                FilterChip(selected = value == v, onClick = { onChange(v) }, label = { Text("$v") }, modifier = Modifier.semantics { contentDescription = "$label $v su 5" })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(lowLabel, style = MaterialTheme.typography.bodySmall); Text(highLabel, style = MaterialTheme.typography.bodySmall)
        }
    }
}

data class ChartPoint(val x: Long, val y: Double)

/**
 * Accessible line chart (Canvas). The content description summarises first/last/min/max values so that the
 * information is not conveyed by graphics alone.
 */
@Composable
fun LineChart(points: List<ChartPoint>, modifier: Modifier = Modifier, secondary: List<ChartPoint> = emptyList(), unit: String = "", height: Int = 160) {
    if (points.size < 2) {
        Text(if (points.isEmpty()) "Nessun dato" else "Serve almeno un secondo valore per il grafico", style = MaterialTheme.typography.bodySmall)
        return
    }
    val primary = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val all = points + secondary
    val minY = all.minOf { it.y }; val maxY = all.maxOf { it.y }
    val minX = all.minOf { it.x }; val maxX = all.maxOf { it.x }
    val desc = "Grafico: da ${fmtNum(points.first().y)} a ${fmtNum(points.last().y)} $unit; minimo ${fmtNum(minY)}, massimo ${fmtNum(maxY)}."
    Column(modifier.semantics { contentDescription = desc }) {
        Canvas(Modifier.fillMaxWidth().height(height.dp)) {
            val pad = 8.dp.toPx()
            val w = size.width - 2 * pad; val h = size.height - 2 * pad
            fun px(p: ChartPoint): Offset {
                val fx = if (maxX == minX) 0.5f else ((p.x - minX).toFloat() / (maxX - minX))
                val fy = if (maxY == minY) 0.5f else ((p.y - minY) / (maxY - minY)).toFloat()
                return Offset(pad + fx * w, pad + (1 - fy) * h)
            }
            (0..3).forEach { i -> val y = pad + h * i / 3f; drawLine(grid, Offset(pad, y), Offset(pad + w, y), strokeWidth = 1f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 8f))) }
            fun drawSeries(list: List<ChartPoint>, color: Color, width: Float) {
                if (list.size < 2) return
                val path = Path()
                list.sortedBy { it.x }.forEachIndexed { i, p -> val o = px(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
                drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round))
            }
            val sorted = points.sortedBy { it.x }
            if (secondary.isEmpty()) {
                val area = Path()
                sorted.forEachIndexed { i, p -> val o = px(p); if (i == 0) area.moveTo(o.x, o.y) else area.lineTo(o.x, o.y) }
                area.lineTo(px(sorted.last()).x, pad + h); area.lineTo(px(sorted.first()).x, pad + h); area.close()
                drawPath(area, Brush.verticalGradient(listOf(primary.copy(alpha = 0.22f), primary.copy(alpha = 0f)), startY = pad, endY = pad + h))
            }
            drawSeries(points, primary.copy(alpha = if (secondary.isEmpty()) 1f else 0.45f), 2.5.dp.toPx())
            drawSeries(secondary, second, 2.5.dp.toPx())
            val last = px(sorted.last())
            drawCircle(surface, 6.dp.toPx(), last); drawCircle(primary, 4.dp.toPx(), last)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtDay(minX, "d MMM"), style = MaterialTheme.typography.bodySmall)
            Text(fmtDay(maxX, "d MMM"), style = MaterialTheme.typography.bodySmall)
        }
        val f: (Double) -> String = { v -> if (kotlin.math.abs(v) >= 1000) fmtThousands(v) else fmtNum(v) }
        Text("Valori tra ${f(minY)} e ${f(maxY)} $unit".trimEnd(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Horizontal bars with value labels (readable without colours). */
@Composable
fun BarList(items: List<Pair<String, Double>>, unit: String = "", target: Double? = null) {
    if (items.isEmpty()) { Text("Nessun dato", style = MaterialTheme.typography.bodySmall); return }
    val max = maxOf(items.maxOf { it.second }, target ?: 0.0, 1.0)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (label, v) ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Row(Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text("${fmtNum(v)} $unit", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                val frac = (v / max).toFloat().coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        if (target != null) Text("Riferimento: ${fmtNum(target, 0)} $unit", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun SegmentedChoice(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.indices.toList()) { i -> FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(options[i]) }) }
    }
}

@Composable
fun NumberField(label: String, value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier, suffix: String? = null, isError: Boolean = false, decimal: Boolean = true) {
    // Italian decimal comma and dot both accepted; the keyboard's "Fatto" key ends the editing (closes the keyboard).
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    OutlinedTextField(
        value = value, onValueChange = { s -> onValue(s.filter { it.isDigit() || (decimal && (it == ',' || it == '.')) }.take(7)) },
        label = { Text(label) }, suffix = suffix?.let { { Text(it) } }, singleLine = true, isError = isError, modifier = modifier,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = if (decimal) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Number,
            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus() }),
    )
}

fun String.toDoubleIt(): Double? = replace(',', '.').toDoubleOrNull()

/** Section heading inside a screen (accessibility heading), with an optional trailing text action. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

/** Small uppercase label used above key numbers. */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(ItLocale), style = FitTheme.metrics.overline, color = color, modifier = modifier, maxLines = 1)
}

/** Compact status pill (e.g. "Scarico", "Record"). */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surfaceContainerHighest, content: Color = MaterialTheme.colorScheme.onSurface, icon: ImageVector? = null) {
    Surface(color = container, contentColor = content, shape = CircleShape, modifier = modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** Determinate ring (recovery score, rest timer). Draws the track and the arc; the caller puts content inside. */
@Composable
fun Ring(progress: Float, modifier: Modifier = Modifier, stroke: androidx.compose.ui.unit.Dp = 10.dp, color: Color = MaterialTheme.colorScheme.primary,
         track: Color = MaterialTheme.colorScheme.surfaceContainerHighest, content: @Composable BoxScope.() -> Unit = {}) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val sw = stroke.toPx(); val inset = sw / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Error state with retry, used where a load can fail. */
@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)? = null) =
    EmptyState("Qualcosa non ha funzionato", message, if (onRetry != null) "Riprova" else null, onRetry, FitIcons.Warning)

/** Square-ish shortcut: large icon above a short label. Used for grids of destinations so they read at a glance. */
@Composable
fun ShortcutTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.Surface(
        onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), modifier = modifier.heightIn(min = 88.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
        }
    }
}

/** Grid of [ShortcutTile]s, [columns] per row. */
@Composable
fun ShortcutGrid(items: List<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>>, columns: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (icon, label, action) -> ShortcutTile(icon, label, action, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
