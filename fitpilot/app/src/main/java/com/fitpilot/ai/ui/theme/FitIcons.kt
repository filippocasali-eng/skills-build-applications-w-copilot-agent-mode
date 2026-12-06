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
    val Today = icon("Today") { roundRect(4f, 5f, 20f, 20f, 3f); moveTo(4f, 10f); lineTo(20f, 10f); moveTo(8f, 3f); lineTo(8f, 7f); moveTo(16f, 3f); lineTo(16f, 7f); moveTo(14.5f, 15f); lineTo(14.6f, 15f) }
    val Dumbbell = icon("Dumbbell") {
        moveTo(6.5f, 6.5f); lineTo(6.5f, 17.5f); moveTo(17.5f, 6.5f); lineTo(17.5f, 17.5f); moveTo(3.5f, 9f); lineTo(3.5f, 15f)
        moveTo(20.5f, 9f); lineTo(20.5f, 15f); moveTo(6.5f, 12f); lineTo(17.5f, 12f)
    }
    val Progress = icon("Progress") { moveTo(3f, 17f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(21f, 7f); moveTo(15f, 7f); lineTo(21f, 7f); lineTo(21f, 13f) }
    val Coach = icon("Coach") {
        moveTo(20f, 12f); arcTo(8f, 7.5f, 0f, false, false, 4f, 12f); arcTo(8f, 7.5f, 0f, false, false, 7f, 17.8f); lineTo(6f, 21f); lineTo(10.2f, 19.3f)
        arcTo(8f, 7.5f, 0f, false, false, 20f, 12f); close(); moveTo(12f, 8.5f); lineTo(12.9f, 11.1f); lineTo(15.5f, 12f); lineTo(12.9f, 12.9f); lineTo(12f, 15.5f)
        lineTo(11.1f, 12.9f); lineTo(8.5f, 12f); lineTo(11.1f, 11.1f); close()
    }
    val Profile = icon("Profile") { circle(12f, 8f, 4f); moveTo(4f, 21f); curveTo(4f, 16.5f, 7.6f, 14f, 12f, 14f); curveTo(16.4f, 14f, 20f, 16.5f, 20f, 21f) }
    val Play = icon("Play", filled = true) { moveTo(8f, 5.5f); lineTo(19f, 12f); lineTo(8f, 18.5f); close() }
    val Pause = icon("Pause", filled = true) { roundRect(6f, 5f, 10f, 19f, 1.5f); roundRect(14f, 5f, 18f, 19f, 1.5f) }
    val Check = icon("Check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19.5f, 7f) }
    val Plus = icon("Plus") { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }
    val Minus = icon("Minus") { moveTo(5f, 12f); lineTo(19f, 12f) }
    val Swap = icon("Swap") { moveTo(4f, 8f); lineTo(18f, 8f); moveTo(14f, 4f); lineTo(18f, 8f); lineTo(14f, 12f); moveTo(20f, 16f); lineTo(6f, 16f); moveTo(10f, 12f); lineTo(6f, 16f); lineTo(10f, 20f) }
    val Timer = icon("Timer") { circle(12f, 13.5f, 7.5f); moveTo(12f, 13.5f); lineTo(12f, 9.5f); moveTo(9.5f, 2.5f); lineTo(14.5f, 2.5f); moveTo(18.5f, 6f); lineTo(20f, 4.5f) }
    val History = icon("History") {
        moveTo(3.5f, 12f); arcTo(8.5f, 8.5f, 0f, true, false, 6f, 6f); moveTo(3f, 4f); lineTo(3f, 8f); lineTo(7f, 8f); moveTo(12f, 8f); lineTo(12f, 12f); lineTo(15f, 14f)
    }
    val Trophy = icon("Trophy") {
        moveTo(7f, 4f); lineTo(17f, 4f); lineTo(17f, 10f); arcTo(5f, 5f, 0f, false, true, 7f, 10f); close(); moveTo(7f, 6f); lineTo(4f, 6f); curveTo(4f, 9f, 5.5f, 10.5f, 7.3f, 11f)
        moveTo(17f, 6f); lineTo(20f, 6f); curveTo(20f, 9f, 18.5f, 10.5f, 16.7f, 11f); moveTo(12f, 15f); lineTo(12f, 18f); moveTo(8f, 20.5f); lineTo(16f, 20.5f)
    }
    val Flame = icon("Flame") {
        moveTo(12f, 21f); curveTo(8f, 21f, 5.5f, 18.5f, 5.5f, 15f); curveTo(5.5f, 11f, 9f, 9f, 9.5f, 4f); curveTo(12.5f, 6f, 14f, 8.5f, 13.8f, 11f)
        curveTo(15f, 10.5f, 15.8f, 9.5f, 16f, 8.5f); curveTo(17.6f, 10.2f, 18.5f, 12.6f, 18.5f, 15f); curveTo(18.5f, 18.5f, 16f, 21f, 12f, 21f); close()
    }
    val More = icon("More", filled = true) { circle(12f, 5.5f, 1.8f); circle(12f, 12f, 1.8f); circle(12f, 18.5f, 1.8f) }
    val Undo = icon("Undo") { moveTo(9f, 6f); lineTo(4f, 11f); lineTo(9f, 16f); moveTo(4f, 11f); lineTo(14f, 11f); curveTo(17.5f, 11f, 20f, 13.5f, 20f, 16.5f); lineTo(20f, 18f) }
    val Close = icon("Close") { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
    val Heart = icon("Heart") {
        moveTo(12f, 20f); curveTo(5f, 15.5f, 3f, 12f, 3f, 9f); curveTo(3f, 6.2f, 5.2f, 4f, 7.8f, 4f); curveTo(9.6f, 4f, 11f, 5f, 12f, 6.5f)
        curveTo(13f, 5f, 14.4f, 4f, 16.2f, 4f); curveTo(18.8f, 4f, 21f, 6.2f, 21f, 9f); curveTo(21f, 12f, 19f, 15.5f, 12f, 20f); close()
    }
    val Bolt = icon("Bolt") { moveTo(13f, 2.5f); lineTo(5f, 13.5f); lineTo(11.5f, 13.5f); lineTo(11f, 21.5f); lineTo(19f, 10.5f); lineTo(12.5f, 10.5f); close() }
    val ChevronRight = icon("ChevronRight", mirror = true) { moveTo(9.5f, 5.5f); lineTo(16f, 12f); lineTo(9.5f, 18.5f) }
    val Warning = icon("Warning") { moveTo(12f, 3.5f); lineTo(21.5f, 20f); lineTo(2.5f, 20f); close(); moveTo(12f, 9.5f); lineTo(12f, 14f); moveTo(12f, 17f); lineTo(12f, 17.1f) }
    val Info = icon("Info") { circle(12f, 12f, 9f); moveTo(12f, 11f); lineTo(12f, 16.5f); moveTo(12f, 7.6f); lineTo(12f, 7.7f) }

    val ChevronLeft = icon("ChevronLeft", mirror = true) { moveTo(14.5f, 5.5f); lineTo(8f, 12f); lineTo(14.5f, 18.5f) }
    val ChevronDown = icon("ChevronDown") { moveTo(5.5f, 9.5f); lineTo(12f, 16f); lineTo(18.5f, 9.5f) }
    val ChevronUp = icon("ChevronUp") { moveTo(5.5f, 14.5f); lineTo(12f, 8f); lineTo(18.5f, 14.5f) }
    val Back = icon("Back", mirror = true) { moveTo(20f, 12f); lineTo(4.5f, 12f); moveTo(10.5f, 5.5f); lineTo(4f, 12f); lineTo(10.5f, 18.5f) }
    val Trash = icon("Trash") {
        moveTo(4f, 6.5f); lineTo(20f, 6.5f); moveTo(9.5f, 6.5f); lineTo(9.5f, 4f); lineTo(14.5f, 4f); lineTo(14.5f, 6.5f)
        moveTo(6f, 6.5f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 6.5f); moveTo(10f, 10.5f); lineTo(10f, 16f); moveTo(14f, 10.5f); lineTo(14f, 16f)
    }
    val Search = icon("Search") { circle(10.5f, 10.5f, 6.5f); moveTo(15.5f, 15.5f); lineTo(20.5f, 20.5f) }
    val Edit = icon("Edit") { moveTo(4f, 20f); lineTo(4.5f, 16f); lineTo(15.5f, 5f); lineTo(19f, 8.5f); lineTo(8f, 19.5f); close(); moveTo(13f, 7.5f); lineTo(16.5f, 11f) }
    val Share = icon("Share") { moveTo(12f, 15f); lineTo(12f, 3.5f); moveTo(7.5f, 8f); lineTo(12f, 3.5f); lineTo(16.5f, 8f); moveTo(5f, 12.5f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 12.5f) }
    val Send = icon("Send", mirror = true) { moveTo(4f, 12f); lineTo(20f, 4f); lineTo(14f, 20f); lineTo(11f, 13f); close(); moveTo(11f, 13f); lineTo(20f, 4f) }
    val CheckCircle = icon("CheckCircle") { circle(12f, 12f, 9f); moveTo(8f, 12.5f); lineTo(11f, 15.5f); lineTo(16.5f, 9.5f) }
    val HeartFilled = icon("HeartFilled", filled = true) {
        moveTo(12f, 20f); curveTo(5f, 15.5f, 3f, 12f, 3f, 9f); curveTo(3f, 6.2f, 5.2f, 4f, 7.8f, 4f); curveTo(9.6f, 4f, 11f, 5f, 12f, 6.5f)
        curveTo(13f, 5f, 14.4f, 4f, 16.2f, 4f); curveTo(18.8f, 4f, 21f, 6.2f, 21f, 9f); curveTo(21f, 12f, 19f, 15.5f, 12f, 20f); close()
    }
    val Camera = icon("Camera") { moveTo(3.5f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5f); lineTo(15f, 5f); lineTo(16.5f, 8f); lineTo(20.5f, 8f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close(); circle(12f, 13f, 3.5f) }
    val Calendar = icon("Calendar") { roundRect(4f, 5f, 20f, 20f, 3f); moveTo(4f, 10f); lineTo(20f, 10f); moveTo(8f, 3f); lineTo(8f, 7f); moveTo(16f, 3f); lineTo(16f, 7f) }
    /** Body measurements: a scale. */
    val Scale = icon("Scale") { roundRect(3.5f, 3.5f, 20.5f, 20.5f, 4f); moveTo(8f, 10f); curveTo(10.5f, 7.5f, 13.5f, 7.5f, 16f, 10f); moveTo(12f, 10.5f); lineTo(13.5f, 8.5f) }
    /** Muscles: flexed arm. */
    val Muscle = icon("Muscle") {
        moveTo(4f, 19f); curveTo(4f, 12f, 6f, 7f, 8.5f, 4.5f); lineTo(11.5f, 5.5f); lineTo(10.5f, 8.5f); lineTo(9f, 8.5f); curveTo(8.5f, 11f, 9f, 12.5f, 10f, 13.5f)
        curveTo(12f, 10.5f, 17f, 10f, 19.5f, 13f); curveTo(20.5f, 16f, 18.5f, 19f, 15f, 19f); close()
    }
    val Book = icon("Book") { moveTo(12f, 6.5f); curveTo(10f, 5f, 6.5f, 4.5f, 3.5f, 5f); lineTo(3.5f, 18.5f); curveTo(6.5f, 18f, 10f, 18.5f, 12f, 20f); curveTo(14f, 18.5f, 17.5f, 18f, 20.5f, 18.5f); lineTo(20.5f, 5f); curveTo(17.5f, 4.5f, 14f, 5f, 12f, 6.5f); close(); moveTo(12f, 6.5f); lineTo(12f, 20f) }
    val Settings = icon("Settings") { circle(12f, 12f, 3f); moveTo(12f, 2.5f); lineTo(12f, 5f); moveTo(12f, 19f); lineTo(12f, 21.5f); moveTo(2.5f, 12f); lineTo(5f, 12f); moveTo(19f, 12f); lineTo(21.5f, 12f)
        moveTo(5.3f, 5.3f); lineTo(7f, 7f); moveTo(17f, 17f); lineTo(18.7f, 18.7f); moveTo(5.3f, 18.7f); lineTo(7f, 17f); moveTo(17f, 7f); lineTo(18.7f, 5.3f); circle(12f, 12f, 7f) }
    val Calculator = icon("Calculator") { roundRect(5f, 3f, 19f, 21f, 2.5f); moveTo(8.5f, 7f); lineTo(15.5f, 7f); moveTo(8.5f, 11.5f); lineTo(8.6f, 11.5f); moveTo(12f, 11.5f); lineTo(12.1f, 11.5f)
        moveTo(15.5f, 11.5f); lineTo(15.6f, 11.5f); moveTo(8.5f, 15f); lineTo(8.6f, 15f); moveTo(12f, 15f); lineTo(12.1f, 15f); moveTo(15.5f, 15f); lineTo(15.5f, 17.5f); moveTo(8.5f, 17.5f); lineTo(12.1f, 17.5f) }
    val Lock = icon("Lock") { roundRect(5f, 10.5f, 19f, 20.5f, 2.5f); moveTo(8f, 10.5f); lineTo(8f, 7.5f); curveTo(8f, 5f, 9.8f, 3.5f, 12f, 3.5f); curveTo(14.2f, 3.5f, 16f, 5f, 16f, 7.5f); lineTo(16f, 10.5f) }
    val Download = icon("Download") { moveTo(12f, 3.5f); lineTo(12f, 15f); moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f); moveTo(5f, 19.5f); lineTo(19f, 19.5f) }
}
