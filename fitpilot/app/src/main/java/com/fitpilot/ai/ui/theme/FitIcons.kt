package com.fitpilot.ai.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * FitPilot icon set: one consistent outlined style (24 grid, 2 stroke, round caps), drawn in code so the app needs no
 * icon library (material-icons-extended would add megabytes to a non-minified release). Tinted by Icon/LocalContentColor.
 */
object FitIcons {
    private fun icon(name: String, filled: Boolean = false, mirror: Boolean = false, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            if (filled) path(fill = SolidColor(Color.Black), pathBuilder = block)
            else path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy); arcTo(r, r, 0f, true, true, cx + r, cy); arcTo(r, r, 0f, true, true, cx - r, cy); close()
    }

    private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        moveTo(l + rad, t); lineTo(r - rad, t); arcTo(rad, rad, 0f, false, true, r, t + rad); lineTo(r, b - rad)
        arcTo(rad, rad, 0f, false, true, r - rad, b); lineTo(l + rad, b); arcTo(rad, rad, 0f, false, true, l, b - rad)
        lineTo(l, t + rad); arcTo(rad, rad, 0f, false, true, l + rad, t); close()
    }

    /** Today: a day tile with the current-day marker. */
    val Today: ImageVector = Lucide.CalendarDays
    val Dumbbell: ImageVector = Lucide.Dumbbell
    val Progress: ImageVector = Lucide.ChartNoAxesCombined
    val Coach = icon("Coach") {
        moveTo(20f, 12f); arcTo(8f, 7.5f, 0f, false, false, 4f, 12f); arcTo(8f, 7.5f, 0f, false, false, 7f, 17.8f); lineTo(6f, 21f); lineTo(10.2f, 19.3f)
        arcTo(8f, 7.5f, 0f, false, false, 20f, 12f); close(); moveTo(12f, 8.5f); lineTo(12.9f, 11.1f); lineTo(15.5f, 12f); lineTo(12.9f, 12.9f); lineTo(12f, 15.5f)
        lineTo(11.1f, 12.9f); lineTo(8.5f, 12f); lineTo(11.1f, 11.1f); close()
    }
    val Profile: ImageVector = Lucide.UserRound
    val Play: ImageVector = Lucide.Play
    val Pause: ImageVector = Lucide.Pause
    val Check: ImageVector = Lucide.Check
    val Plus: ImageVector = Lucide.Plus
    val Minus: ImageVector = Lucide.Minus
    val Swap: ImageVector = Lucide.Repeat2
    val Timer: ImageVector = Lucide.Timer
    val History: ImageVector = Lucide.RotateCcw
    val Trophy: ImageVector = Lucide.Trophy
    val Flame = icon("Flame") {
        moveTo(12f, 21f); curveTo(8f, 21f, 5.5f, 18.5f, 5.5f, 15f); curveTo(5.5f, 11f, 9f, 9f, 9.5f, 4f); curveTo(12.5f, 6f, 14f, 8.5f, 13.8f, 11f)
        curveTo(15f, 10.5f, 15.8f, 9.5f, 16f, 8.5f); curveTo(17.6f, 10.2f, 18.5f, 12.6f, 18.5f, 15f); curveTo(18.5f, 18.5f, 16f, 21f, 12f, 21f); close()
    }
    val More = icon("More", filled = true) { circle(12f, 5.5f, 1.8f); circle(12f, 12f, 1.8f); circle(12f, 18.5f, 1.8f) }
    val Undo: ImageVector = Lucide.Undo2
    val Close: ImageVector = Lucide.X
    val Heart = icon("Heart") {
        moveTo(12f, 20f); curveTo(5f, 15.5f, 3f, 12f, 3f, 9f); curveTo(3f, 6.2f, 5.2f, 4f, 7.8f, 4f); curveTo(9.6f, 4f, 11f, 5f, 12f, 6.5f)
        curveTo(13f, 5f, 14.4f, 4f, 16.2f, 4f); curveTo(18.8f, 4f, 21f, 6.2f, 21f, 9f); curveTo(21f, 12f, 19f, 15.5f, 12f, 20f); close()
    }
    val Bolt = icon("Bolt") { moveTo(13f, 2.5f); lineTo(5f, 13.5f); lineTo(11.5f, 13.5f); lineTo(11f, 21.5f); lineTo(19f, 10.5f); lineTo(12.5f, 10.5f); close() }
    val ChevronRight: ImageVector = Lucide.ChevronRight
    val Warning = icon("Warning") { moveTo(12f, 3.5f); lineTo(21.5f, 20f); lineTo(2.5f, 20f); close(); moveTo(12f, 9.5f); lineTo(12f, 14f); moveTo(12f, 17f); lineTo(12f, 17.1f) }
    val Info: ImageVector = Lucide.Info

    val ChevronLeft = icon("ChevronLeft", mirror = true) { moveTo(14.5f, 5.5f); lineTo(8f, 12f); lineTo(14.5f, 18.5f) }
    val ChevronDown: ImageVector = Lucide.ChevronDown
    val ChevronUp = icon("ChevronUp") { moveTo(5.5f, 14.5f); lineTo(12f, 8f); lineTo(18.5f, 14.5f) }
    val Back: ImageVector = Lucide.ArrowLeft
    val Trash: ImageVector = Lucide.Trash
    val Search: ImageVector = Lucide.Search
    val Edit: ImageVector = Lucide.Pencil
    val Share = icon("Share") { moveTo(12f, 15f); lineTo(12f, 3.5f); moveTo(7.5f, 8f); lineTo(12f, 3.5f); lineTo(16.5f, 8f); moveTo(5f, 12.5f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 12.5f) }
    val Send = icon("Send", mirror = true) { moveTo(4f, 12f); lineTo(20f, 4f); lineTo(14f, 20f); lineTo(11f, 13f); close(); moveTo(11f, 13f); lineTo(20f, 4f) }
    val CheckCircle = icon("CheckCircle") { circle(12f, 12f, 9f); moveTo(8f, 12.5f); lineTo(11f, 15.5f); lineTo(16.5f, 9.5f) }
    val HeartFilled = icon("HeartFilled", filled = true) {
        moveTo(12f, 20f); curveTo(5f, 15.5f, 3f, 12f, 3f, 9f); curveTo(3f, 6.2f, 5.2f, 4f, 7.8f, 4f); curveTo(9.6f, 4f, 11f, 5f, 12f, 6.5f)
        curveTo(13f, 5f, 14.4f, 4f, 16.2f, 4f); curveTo(18.8f, 4f, 21f, 6.2f, 21f, 9f); curveTo(21f, 12f, 19f, 15.5f, 12f, 20f); close()
    }
    val Camera = icon("Camera") { moveTo(3.5f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5f); lineTo(15f, 5f); lineTo(16.5f, 8f); lineTo(20.5f, 8f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close(); circle(12f, 13f, 3.5f) }
    val Calendar: ImageVector = Lucide.CalendarDays
    /** Body measurements: a scale. */
    val Scale = icon("Scale") { roundRect(3.5f, 3.5f, 20.5f, 20.5f, 4f); moveTo(8f, 10f); curveTo(10.5f, 7.5f, 13.5f, 7.5f, 16f, 10f); moveTo(12f, 10.5f); lineTo(13.5f, 8.5f) }
    /** Muscles: flexed arm. */
    val Muscle = icon("Muscle") {
        moveTo(4f, 19f); curveTo(4f, 12f, 6f, 7f, 8.5f, 4.5f); lineTo(11.5f, 5.5f); lineTo(10.5f, 8.5f); lineTo(9f, 8.5f); curveTo(8.5f, 11f, 9f, 12.5f, 10f, 13.5f)
        curveTo(12f, 10.5f, 17f, 10f, 19.5f, 13f); curveTo(20.5f, 16f, 18.5f, 19f, 15f, 19f); close()
    }
    val Book: ImageVector = Lucide.BookOpen
    val Settings: ImageVector = Lucide.Settings2
    val Calculator = icon("Calculator") { roundRect(5f, 3f, 19f, 21f, 2.5f); moveTo(8.5f, 7f); lineTo(15.5f, 7f); moveTo(8.5f, 11.5f); lineTo(8.6f, 11.5f); moveTo(12f, 11.5f); lineTo(12.1f, 11.5f)
        moveTo(15.5f, 11.5f); lineTo(15.6f, 11.5f); moveTo(8.5f, 15f); lineTo(8.6f, 15f); moveTo(12f, 15f); lineTo(12.1f, 15f); moveTo(15.5f, 15f); lineTo(15.5f, 17.5f); moveTo(8.5f, 17.5f); lineTo(12.1f, 17.5f) }
    val Lock = icon("Lock") { roundRect(5f, 10.5f, 19f, 20.5f, 2.5f); moveTo(8f, 10.5f); lineTo(8f, 7.5f); curveTo(8f, 5f, 9.8f, 3.5f, 12f, 3.5f); curveTo(14.2f, 3.5f, 16f, 5f, 16f, 7.5f); lineTo(16f, 10.5f) }
    val Download: ImageVector = Lucide.Download
}
