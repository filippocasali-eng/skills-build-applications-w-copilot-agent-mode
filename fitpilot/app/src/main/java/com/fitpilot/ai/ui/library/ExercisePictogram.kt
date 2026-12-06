package com.fitpilot.ai.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fitpilot.engine.model.MovementPattern
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Original, generic stick-figure pose in a 100×100 space. Not a technique illustration. */
private class Pose(
    val head: Pair<Float, Float>,
    val body: List<FloatArray>,      // x1, y1, x2, y2 segments
    val props: List<FloatArray> = emptyList(),
    val arrow: FloatArray? = null,
)

private fun s(x1: Number, y1: Number, x2: Number, y2: Number) = floatArrayOf(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat())

private val STAND_LEGS = listOf(s(50, 52, 42, 92), s(50, 52, 58, 92))

private val BENCH = Pose(
    head = 22f to 60f,
    body = listOf(s(29, 64, 62, 64), s(62, 64, 74, 64), s(74, 64, 76, 90), s(34, 64, 34, 38)),
    props = listOf(s(20, 70, 80, 70), s(25, 70, 25, 86), s(75, 70, 75, 86), s(22, 38, 46, 38)),
    arrow = s(12, 54, 12, 36),
)
private val OVERHEAD = Pose(
    head = 50f to 14f,
    body = listOf(s(50, 21, 50, 52), s(50, 26, 42, 6), s(50, 26, 58, 6)) + STAND_LEGS,
    props = listOf(s(32, 6, 68, 6), s(20, 94, 80, 94)),
    arrow = s(80, 34, 80, 12),
)
private val ROW = Pose(
    head = 80f to 35f,
    body = listOf(s(40, 56, 72, 40), s(40, 56, 44, 74), s(44, 74, 40, 92), s(40, 56, 50, 74), s(50, 74, 48, 92), s(70, 41, 70, 64)),
    props = listOf(s(60, 64, 82, 64), s(20, 94, 90, 94)),
    arrow = s(90, 66, 90, 46),
)
private val PULLUP = Pose(
    head = 50f to 18f,
    body = listOf(s(50, 25, 50, 58), s(50, 28, 40, 6), s(50, 28, 60, 6), s(50, 58, 46, 78), s(46, 78, 46, 96), s(50, 58, 54, 78), s(54, 78, 54, 96)),
    props = listOf(s(22, 6, 78, 6)),
    arrow = s(82, 52, 82, 30),
)
private val SQUAT = Pose(
    head = 54f to 24f,
    body = listOf(s(36, 64, 51, 32), s(36, 64, 58, 66), s(58, 66, 52, 92), s(50, 34, 40, 34)),
    props = listOf(s(34, 32, 66, 32), s(20, 94, 80, 94)),
    arrow = s(82, 74, 82, 48),
)
private val HINGE = Pose(
    head = 82f to 36f,
    body = listOf(s(44, 56, 74, 41), s(44, 56, 48, 74), s(48, 74, 48, 92), s(72, 42, 72, 66)),
    props = listOf(s(60, 68, 84, 68), s(20, 94, 90, 94)),
    arrow = s(92, 72, 92, 50),
)
private val LUNGE = Pose(
    head = 50f to 14f,
    body = listOf(s(50, 21, 50, 54), s(50, 54, 66, 56), s(66, 56, 66, 92), s(50, 54, 38, 86), s(38, 86, 22, 90), s(50, 28, 46, 52), s(50, 28, 54, 52)),
    props = listOf(s(14, 94, 86, 94)),
    arrow = s(84, 74, 84, 50),
)
private val ARMS = Pose(
    head = 50f to 14f,
    body = listOf(s(50, 21, 50, 52), s(46, 27, 44, 46), s(44, 46, 44, 60), s(54, 27, 56, 46), s(56, 46, 66, 32)) + STAND_LEGS,
    props = listOf(s(62, 32, 70, 32), s(40, 60, 48, 60), s(20, 94, 80, 94)),
    arrow = s(80, 50, 78, 28),
)
private val CALF = Pose(
    head = 50f to 12f,
    body = listOf(s(50, 19, 50, 50), s(50, 26, 44, 48), s(50, 26, 56, 48), s(50, 50, 46, 86), s(50, 50, 54, 86)),
    props = listOf(s(36, 88, 64, 88), s(64, 88, 64, 96), s(36, 88, 36, 96)),
    arrow = s(80, 92, 80, 72),
)
private val PLANK = Pose(
    head = 18f to 56f,
    body = listOf(s(26, 60, 84, 77), s(26, 60, 26, 78), s(26, 78, 38, 78)),
    props = listOf(s(10, 80, 92, 80)),
)
private val CARRY = Pose(
    head = 50f to 14f,
    body = listOf(s(50, 21, 50, 52), s(48, 27, 40, 56), s(52, 27, 60, 56)) + STAND_LEGS,
    props = listOf(s(34, 58, 46, 58), s(54, 58, 66, 58), s(20, 94, 80, 94)),
    arrow = s(62, 99, 92, 99),
)
private val RUN = Pose(
    head = 56f to 14f,
    body = listOf(s(55, 21, 48, 50), s(48, 50, 62, 64), s(62, 64, 58, 84), s(48, 50, 40, 68), s(40, 68, 26, 72),
        s(53, 28, 62, 38), s(62, 38, 70, 30), s(53, 28, 42, 36), s(42, 36, 38, 46)),
    props = listOf(s(10, 92, 90, 92)),
    arrow = s(66, 97, 92, 97),
)
private val STRETCH = Pose(
    head = 50f to 14f,
    body = listOf(s(50, 21, 50, 52), s(50, 28, 22, 28), s(50, 28, 78, 28)) + STAND_LEGS,
    props = listOf(s(20, 94, 80, 94)),
)

private fun poseFor(p: MovementPattern): Pose = when (p) {
    MovementPattern.HORIZONTAL_PUSH, MovementPattern.CHEST_FLY -> BENCH
    MovementPattern.VERTICAL_PUSH, MovementPattern.SHOULDER_ABDUCTION, MovementPattern.SHOULDER_FLEXION -> OVERHEAD
    MovementPattern.HORIZONTAL_PULL, MovementPattern.SHOULDER_HORIZONTAL_ABDUCTION -> ROW
    MovementPattern.VERTICAL_PULL -> PULLUP
    MovementPattern.SQUAT, MovementPattern.KNEE_EXTENSION -> SQUAT
    MovementPattern.HINGE, MovementPattern.HIP_EXTENSION, MovementPattern.KNEE_FLEXION -> HINGE
    MovementPattern.LUNGE, MovementPattern.HIP_ABDUCTION, MovementPattern.HIP_ADDUCTION -> LUNGE
    MovementPattern.ELBOW_FLEXION, MovementPattern.ELBOW_EXTENSION, MovementPattern.WRIST, MovementPattern.SHRUG -> ARMS
    MovementPattern.CALF_RAISE -> CALF
    MovementPattern.CORE_ANTI_EXTENSION, MovementPattern.CORE_FLEXION, MovementPattern.CORE_ROTATION, MovementPattern.CORE_LATERAL -> PLANK
    MovementPattern.CARRY -> CARRY
    MovementPattern.CARDIO, MovementPattern.PLYOMETRIC -> RUN
    MovementPattern.MOBILITY -> STRETCH
}

/** Generic schematic pictogram for a movement pattern (figure, implement and direction of movement). */
@Composable
fun ExercisePictogram(pattern: MovementPattern, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val prop = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val pose = poseFor(pattern)
    Canvas(
        modifier.widthIn(max = 220.dp).fillMaxWidth().aspectRatio(1f)
            .semantics { contentDescription = "Pittogramma schematico: ${pattern.labelIt}" },
    ) {
        val k = size.minDimension / 100f
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        val w = 4.dp.toPx()
        pose.props.forEach { drawLine(prop, o(it[0], it[1]), o(it[2], it[3]), strokeWidth = w, cap = StrokeCap.Round) }
        pose.body.forEach { drawLine(ink, o(it[0], it[1]), o(it[2], it[3]), strokeWidth = w, cap = StrokeCap.Round) }
        drawCircle(ink, radius = 7f * k, center = o(pose.head.first, pose.head.second), style = Stroke(width = w))
        pose.arrow?.let { a -> arrow(accent, o(a[0], a[1]), o(a[2], a[3]), 2.5.dp.toPx(), 5f * k) }
    }
}

private fun DrawScope.arrow(color: Color, from: Offset, to: Offset, width: Float, head: Float) {
    drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
    val ang = atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())
    listOf(ang + Math.PI * 0.8, ang - Math.PI * 0.8).forEach { a ->
        drawLine(color, to, Offset(to.x + (head * cos(a)).toFloat(), to.y + (head * sin(a)).toFloat()), strokeWidth = width, cap = StrokeCap.Round)
    }
}
