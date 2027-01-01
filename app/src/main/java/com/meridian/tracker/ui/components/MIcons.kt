package com.meridian.tracker.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Meridian's own line icons (24dp grid, 2dp strokes). Tinted by Icon(tint = ...). */
object MIcons {

    val Pause: ImageVector by lazy {
        fill("pause", "M7,5h3.6v14H7z", "M13.4,5H17v14h-3.6z")
    }
    val Play: ImageVector by lazy {
        fill("play", "M8,5.5v13a1,1 0 0,0 1.5,0.86l10.2,-6.5a1,1 0 0,0 0,-1.72L9.5,4.64A1,1 0 0,0 8,5.5z")
    }
    val Skip: ImageVector by lazy { fill("skip", "M6,5.5v13l9.5,-6.5z", "M17,5.5h2.4v13H17z") }
    val Sound: ImageVector by lazy { stroke("sound", "M4,10v4h3l5,4V6L7,10z", "M15.5,9a4,4 0 0,1 0,6", "M18,6.5a8,8 0 0,1 0,11") }
    val Muted: ImageVector by lazy { stroke("muted", "M4,10v4h3l5,4V6L7,10z", "M16,9.5l5,5", "M21,9.5l-5,5") }
    val Lock: ImageVector by lazy {
        stroke(
            "lock",
            "M7,11h10a2,2 0 0,1 2,2v6a2,2 0 0,1 -2,2H7a2,2 0 0,1 -2,-2v-6a2,2 0 0,1 2,-2z",
            "M8,11V8a4,4 0 0,1 8,0v3",
        )
    }
    val Unlock: ImageVector by lazy {
        stroke(
            "unlock",
            "M7,11h10a2,2 0 0,1 2,2v6a2,2 0 0,1 -2,2H7a2,2 0 0,1 -2,-2v-6a2,2 0 0,1 2,-2z",
            "M8,11V8a4,4 0 0,1 7.7,-1.5",
        )
    }
    val List: ImageVector by lazy { stroke("list", "M4,7h16", "M4,12h16", "M4,17h10") }
    val Back: ImageVector by lazy { stroke("back", "M15,5l-7,7 7,7") }
    val Close: ImageVector by lazy { stroke("close", "M6,6l12,12", "M18,6L6,18") }
    val Check: ImageVector by lazy { stroke("check", "M5,12.5l4.5,4.5L19,7.5") }
    val Trash: ImageVector by lazy {
        stroke(
            "trash",
            "M4,7h16",
            "M10,11v6",
            "M14,11v6",
            "M6,7l1,12a2,2 0 0,0 2,2h6a2,2 0 0,0 2,-2l1,-12",
            "M9,7V4h6v3",
        )
    }
    val Locate: ImageVector by lazy {
        stroke(
            "locate",
            "M12,5a7,7 0 1,1 0,14a7,7 0 1,1 0,-14z",
            "M12,2v3", "M12,19v3", "M2,12h3", "M19,12h3",
        )
    }
    val Flag: ImageVector by lazy { stroke("flag", "M5,21V4", "M5,4h12l-2,4 2,4H5") }
    val Record: ImageVector by lazy {
        stroke("record", "M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17z", "M12,9a3,3 0 1,1 0,6a3,3 0 1,1 0,-6z")
    }
    val Pulse: ImageVector by lazy { stroke("pulse", "M3,12h4l2.5,-6 5,12 2.5,-6h4") }
    val Chart: ImageVector by lazy { stroke("chart", "M5,20V13", "M12,20V5", "M19,20v-9") }
    val Trophy: ImageVector by lazy {
        stroke(
            "trophy",
            "M8,21h8", "M12,17v4",
            "M7,4h10v5a5,5 0 0,1 -10,0V4z",
            "M7,6H4.5a3,3 0 0,0 3,4.5", "M17,6h2.5a3,3 0 0,1 -3,4.5",
        )
    }
    val ChevronLeft: ImageVector by lazy { stroke("chevl", "M14.5,6l-6,6 6,6") }
    val ChevronRight: ImageVector by lazy { stroke("chevr", "M9.5,6l6,6 -6,6") }
    val Download: ImageVector by lazy {
        stroke("download", "M12,4v11", "M7,10.5l5,5 5,-5", "M5,20h14")
    }
    val Map: ImageVector by lazy {
        stroke("map", "M9,4L3,6.5v13.5l6,-2.5 6,2.5 6,-2.5V4l-6,2.5z", "M9,4v13.5", "M15,6.5V20")
    }
    val Share: ImageVector by lazy {
        stroke("share", "M12,3v12", "M8,7l4,-4 4,4", "M5,12v7a2,2 0 0,0 2,2h10a2,2 0 0,0 2,-2v-7")
    }
    val Settings: ImageVector by lazy {
        stroke(
            "settings",
            "M4,7h10", "M18,7h2", "M4,17h2", "M10,17h10",
            "M16,5a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z",
            "M8,15a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z",
        )
    }
    val More: ImageVector by lazy {
        fill("more", "M12,3.5a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z", "M12,10a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z", "M12,16.5a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z")
    }
    /** A half-filled circle, for light and dark. */
    val Contrast: ImageVector by lazy {
        fill("contrast", "M12,3a9,9 0 1,0 0,18a9,9 0 1,0 0,-18zM12,5v14a7,7 0 0,1 0,-14z")
    }
    val Calendar: ImageVector by lazy {
        stroke(
            "calendar",
            "M5,6h14a1,1 0 0,1 1,1v12a1,1 0 0,1 -1,1H5a1,1 0 0,1 -1,-1V7a1,1 0 0,1 1,-1z",
            "M4,10h16", "M8,4v4", "M16,4v4",
        )
    }
    val Heart: ImageVector by lazy {
        stroke("heart", HEART)
    }
    val HeartFilled: ImageVector by lazy { fill("heartFilled", HEART) }
    val Watch: ImageVector by lazy {
        stroke(
            "watch",
            "M8,7h8a2,2 0 0,1 2,2v6a2,2 0 0,1 -2,2H8a2,2 0 0,1 -2,-2V9a2,2 0 0,1 2,-2z",
            "M9,7l0.8,-4h4.4l0.8,4", "M9,17l0.8,4h4.4l0.8,-4", "M12,10v2l1.5,1",
        )
    }
    val Steps: ImageVector by lazy {
        stroke(
            "steps",
            "M8,3.5a2.3,3.6 0 1,1 0,7.2a2.3,3.6 0 1,1 0,-7.2z",
            "M8,13a1.6,1.6 0 1,1 0,3.2a1.6,1.6 0 1,1 0,-3.2z",
            "M16,7.5a2.3,3.6 0 1,1 0,7.2a2.3,3.6 0 1,1 0,-7.2z",
            "M16,17a1.6,1.6 0 1,1 0,3.2a1.6,1.6 0 1,1 0,-3.2z",
        )
    }
    val Bluetooth: ImageVector by lazy { stroke("bluetooth", "M7,7l10,10 -5,4V3l5,4L7,17") }
    val Sync: ImageVector by lazy {
        stroke("sync", "M4.5,12a7.5,7.5 0 0,1 13,-5", "M17.5,3v4h-4", "M19.5,12a7.5,7.5 0 0,1 -13,5", "M6.5,21v-4h4")
    }
    val Edit: ImageVector by lazy { stroke("edit", "M4,20h4L19,9l-4,-4L4,16z", "M13.5,6.5l4,4") }
    val Plus: ImageVector by lazy { stroke("plus", "M12,5v14", "M5,12h14") }
    val Minus: ImageVector by lazy { stroke("minus", "M5,12h14") }
    val Undo: ImageVector by lazy { stroke("undo", "M8,5L4,9l4,4", "M4,9h9a6,6 0 0,1 0,12H9") }
    val Pin: ImageVector by lazy {
        stroke("pin", "M12,21s7,-6.5 7,-11.5a7,7 0 0,0 -14,0C5,14.5 12,21 12,21z", "M12,7.2a2.3,2.3 0 1,1 0,4.6a2.3,2.3 0 1,1 0,-4.6z")
    }
    val Shuffle: ImageVector by lazy {
        stroke("shuffle", "M3,7h4l10,10h4", "M18,14l3,3 -3,3", "M3,17h4l3,-3", "M14,10l3,-3h4", "M18,4l3,3 -3,3")
    }
    val Camera: ImageVector by lazy {
        stroke(
            "camera",
            "M4,8h3l1.5,-2.5h7L17,8h3a1,1 0 0,1 1,1v9a1,1 0 0,1 -1,1H4a1,1 0 0,1 -1,-1V9a1,1 0 0,1 1,-1z",
            "M12,10a3.25,3.25 0 1,1 0,6.5a3.25,3.25 0 1,1 0,-6.5z",
        )
    }
    val Video: ImageVector by lazy {
        stroke("video", "M4,7h10a1,1 0 0,1 1,1v8a1,1 0 0,1 -1,1H4a1,1 0 0,1 -1,-1V8a1,1 0 0,1 1,-1z", "M15,10.5l6,-3.5v10l-6,-3.5")
    }
    val Gallery: ImageVector by lazy {
        stroke(
            "gallery",
            "M5,4h14a1,1 0 0,1 1,1v14a1,1 0 0,1 -1,1H5a1,1 0 0,1 -1,-1V5a1,1 0 0,1 1,-1z",
            "M4,16l4.5,-4.5 4,4 2.5,-2.5 5,5",
            "M15.5,8.5h0.01",
        )
    }
    /** A running shoe, for gear. */
    val Shoe: ImageVector by lazy {
        stroke("shoe", "M3,17v-6l4,-4 2,3h3l8,4a2,2 0 0,1 1,2v1H3z", "M3,17h18")
    }
    val Bike: ImageVector by lazy {
        stroke(
            "bike",
            "M6,13a3.5,3.5 0 1,1 0,7a3.5,3.5 0 1,1 0,-7z",
            "M18,13a3.5,3.5 0 1,1 0,7a3.5,3.5 0 1,1 0,-7z",
            "M6,16.5l4,-7h6l2,7", "M10,9.5l2.5,7h-6.5", "M14,6h3",
        )
    }
    val Runner: ImageVector by lazy {
        stroke("runner", "M15,2.7a1.8,1.8 0 1,1 0,3.6a1.8,1.8 0 1,1 0,-3.6z", "M6,9l4,-2 4,2 -2.5,5 3.5,3v4", "M11.5,14l-2,3H5", "M14,9l2,2.5h3")
    }
    val Walker: ImageVector by lazy {
        stroke("walker", "M13,2.7a1.8,1.8 0 1,1 0,3.6a1.8,1.8 0 1,1 0,-3.6z", "M13,8l-2,6 3,3 1,4", "M11,14l-3,7", "M13,8l-4,2v3", "M13,9l2,3h3")
    }
    val Mountain: ImageVector by lazy { stroke("mountain", "M3,19l6,-11 4,7 2,-3 6,7z") }
    val Route: ImageVector by lazy {
        stroke(
            "route",
            "M6,17a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z", "M18,3a2,2 0 1,1 0,4a2,2 0 1,1 0,-4z",
            "M8,19h7a3.5,3.5 0 0,0 0,-7H9a3.5,3.5 0 0,1 0,-7h7",
        )
    }
    val Flame: ImageVector by lazy {
        stroke("flame", "M12,3c1,4 5,5.5 5,10.5a5,5 0 0,1 -10,0c0,-2 1,-3.2 2,-4 0.3,1.5 1,2.2 1.7,2.5C10.5,9 11,5.5 12,3z")
    }
    val Warning: ImageVector by lazy { stroke("warning", "M12,4l9,16H3z", "M12,10v4", "M12,17h0.01") }

    val Sunrise: ImageVector by lazy { stroke("sunrise", "M4,18h16", "M7.5,14.5a4.5,4.5 0 0,1 9,0", "M12,4v3", "M4.5,8l1.8,1.8", "M19.5,8l-1.8,1.8") }
    val Moon: ImageVector by lazy { stroke("moon", "M19.5,14.5A8,8 0 1,1 9.5,4.5a6.5,6.5 0 0,0 10,10z") }

    private const val HEART =
        "M12,20C12,20 4.5,15.5 4.5,10A4.25,4.25 0 0,1 12,7.3A4.25,4.25 0 0,1 19.5,10C19.5,15.5 12,20 12,20z"

    private fun stroke(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun fill(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d -> addPath(pathData = addPathNodes(d), fill = SolidColor(Color.White)) }
        }.build()
}
