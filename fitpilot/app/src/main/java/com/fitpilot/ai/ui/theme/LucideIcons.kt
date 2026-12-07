package com.fitpilot.ai.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lucide icons (ISC licence, see assets/third_party/LUCIDE_LICENSE.txt) from FitPilot_Upgrade_Kit/assets/icons/android,
 * generated from res/drawable/ic_fp_*.xml so they can be used as plain ImageVector values alongside [FitIcons].
 * Same grid (24), stroke (2) and round caps as the rest of the FitPilot icon set.
 */
internal object Lucide {
    private fun lucide(name: String, vararg d: String, mirror: Boolean = false): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            d.forEach { addPath(PathParser().parsePathString(it).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
        }.build()

    val ArrowLeft = lucide("ArrowLeft", "m12 19-7-7 7-7", "M19 12H5", mirror = true)
    val BookOpen = lucide("BookOpen", "M12 5v16", "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z")
    val CalendarDays = lucide("CalendarDays", "M8 2v3", "M16 2v3", "M 5.0,3.0 H 19.0 A 2.0,2.0 0 0,1 21.0,5.0 V 19.0 A 2.0,2.0 0 0,1 19.0,21.0 H 5.0 A 2.0,2.0 0 0,1 3.0,19.0 V 5.0 A 2.0,2.0 0 0,1 5.0,3.0 Z", "M3 9h18", "M8 13h.01", "M12 13h.01", "M16 13h.01", "M8 17h.01", "M12 17h.01", "M16 17h.01")
    val ChartNoAxesCombined = lucide("ChartNoAxesCombined", "M12 16v5", "M16 14.639V21", "M20 10.656V21", "m22 3-8.646 8.646a.5.5 0 0 1-.708 0L9.354 8.354a.5.5 0 0 0-.707 0L2 15", "M4 18.463V21", "M8 14.656V21")
    val Check = lucide("Check", "M20 6 9 17l-5-5")
    val ChevronDown = lucide("ChevronDown", "m6 9 6 6 6-6")
    val ChevronRight = lucide("ChevronRight", "m9 18 6-6-6-6", mirror = true)
    val CircleQuestionMark = lucide("CircleQuestionMark", "M 2.0,12.0 a 10.0,10.0 0 1,0 20.0,0 a 10.0,10.0 0 1,0 -20.0,0", "M9 9.5a3 2.5 0 0 1 6 0c0 2-2 2-3 3.5", "M12 17h.01")
    val Download = lucide("Download", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5")
    val Dumbbell = lucide("Dumbbell", "M17.596 12.768a2 2 0 1 0 2.829-2.829l-1.768-1.767a2 2 0 0 0 2.828-2.829l-2.828-2.828a2 2 0 0 0-2.829 2.828l-1.767-1.768a2 2 0 1 0-2.829 2.829z", "m2.5 21.5 1.4-1.4", "m20.1 3.9 1.4-1.4", "M5.343 21.485a2 2 0 1 0 2.829-2.828l1.767 1.768a2 2 0 1 0 2.829-2.829l-6.364-6.364a2 2 0 1 0-2.829 2.829l1.768 1.767a2 2 0 0 0-2.828 2.829z", "m9.6 14.4 4.8-4.8")
    val Footprints = lucide("Footprints", "M4 16v-2.38C4 11.5 2.97 10.5 3 8c.03-2.72 1.49-6 4.5-6C9.37 2 10 3.8 10 5.5c0 3.11-2 5.66-2 8.68V16a2 2 0 1 1-4 0", "M20 20v-2.38c0-2.12 1.03-3.12 1-5.62-.03-2.72-1.49-6-4.5-6C14.63 6 14 7.8 14 9.5c0 3.11 2 5.66 2 8.68V20a2 2 0 1 0 4 0", "M16 17h4", "M4 13h4")
    val Info = lucide("Info", "M 2.0,12.0 a 10.0,10.0 0 1,0 20.0,0 a 10.0,10.0 0 1,0 -20.0,0", "M12 16v-4", "M12 8h.01")
    val ListChecks = lucide("ListChecks", "M13 5h8", "M13 12h8", "M13 19h8", "m3 17 2 2 4-4", "m3 7 2 2 4-4")
    val Minus = lucide("Minus", "M5 12h14")
    val Pause = lucide("Pause", "M 15.0,3.0 H 18.0 A 1.0,1.0 0 0,1 19.0,4.0 V 20.0 A 1.0,1.0 0 0,1 18.0,21.0 H 15.0 A 1.0,1.0 0 0,1 14.0,20.0 V 4.0 A 1.0,1.0 0 0,1 15.0,3.0 Z", "M 6.0,3.0 H 9.0 A 1.0,1.0 0 0,1 10.0,4.0 V 20.0 A 1.0,1.0 0 0,1 9.0,21.0 H 6.0 A 1.0,1.0 0 0,1 5.0,20.0 V 4.0 A 1.0,1.0 0 0,1 6.0,3.0 Z")
    val Pencil = lucide("Pencil", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4")
    val Play = lucide("Play", "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z")
    val Plus = lucide("Plus", "M5 12h14", "M12 5v14")
    val Repeat2 = lucide("Repeat2", "m2 9 3-3 3 3", "M13 18H7a2 2 0 0 1-2-2V6", "m22 15-3 3-3-3", "M11 6h6a2 2 0 0 1 2 2v10")
    val RotateCcw = lucide("RotateCcw", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", mirror = true)
    val Search = lucide("Search", "m21 21-4.34-4.34", "M 3.0,11.0 a 8.0,8.0 0 1,0 16.0,0 a 8.0,8.0 0 1,0 -16.0,0")
    val Settings2 = lucide("Settings2", "M14 17H5", "M19 7h-9", "M 14.0,17.0 a 3.0,3.0 0 1,0 6.0,0 a 3.0,3.0 0 1,0 -6.0,0", "M 4.0,7.0 a 3.0,3.0 0 1,0 6.0,0 a 3.0,3.0 0 1,0 -6.0,0")
    val SlidersHorizontal = lucide("SlidersHorizontal", "M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3")
    val Timer = lucide("Timer", "M 10,2 L 14,2", "M 12,14 L 15,11", "M 4.0,14.0 a 8.0,8.0 0 1,0 16.0,0 a 8.0,8.0 0 1,0 -16.0,0")
    val Trash = lucide("Trash", "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
    val Trophy = lucide("Trophy", "M10 14.66V17a1 1 0 0 1-1 1 2 2 0 0 0-2 2v2", "M14 14.66V17a1 1 0 0 0 1 1 2 2 0 0 1 2 2v2", "M17.916 10H19.5A2.5 2.5 0 0 0 22 7.5V5a1 1 0 0 0-1-1h-3", "M4 22h16", "M6 9a6 6 0 0 0 12 0V3a1 1 0 0 0-1-1H7a1 1 0 0 0-1 1z", "M6.084 10H4.5A2.5 2.5 0 0 1 2 7.5V5a1 1 0 0 1 1-1h3")
    val Undo2 = lucide("Undo2", "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11", mirror = true)
    val Upload = lucide("Upload", "M12 3v12", "m17 8-5-5-5 5", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4")
    val UserRound = lucide("UserRound", "M 7.0,8.0 a 5.0,5.0 0 1,0 10.0,0 a 5.0,5.0 0 1,0 -10.0,0", "M20 21a8 8 0 0 0-16 0")
    val WifiOff = lucide("WifiOff", "M12 20h.01", "M8.5 16.429a5 5 0 0 1 7 0", "M5 12.859a10 10 0 0 1 5.17-2.69", "M19 12.859a10 10 0 0 0-2.007-1.523", "M2 8.82a15 15 0 0 1 4.177-2.643", "M22 8.82a15 15 0 0 0-11.288-3.764", "m2 2 20 20")
    val X = lucide("X", "M18 6 6 18", "m6 6 12 12")
}
