package com.meridian.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.meridian.tracker.ui.theme.MColors
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** The pine hill: a deep green surface with the contour lines of a made-up hill. */
fun Modifier.pineHill(shape: Shape, seed: Int = 1): Modifier = this
    .clip(shape)
    .drawBehind { drawRect(MColors.Pine) }
    .drawWithCache {
        val lines = contourPath(size.width / density, size.height / density, density, seed)
        onDrawBehind { drawPath(lines, MColors.Contour, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round)) }
    }

/** A ridge line along the bottom edge, about 70 dp deep. */
val HillShape: Shape = GenericShape { size, _ ->
    val k = size.width / 412f
    val drop = (size.height - 72f * k).coerceAtLeast(0f)
    fun y(v: Float) = drop + (v - 300f) * k
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, y(330f))
    cubicTo(372f * k, y(304f), 336f * k, y(352f), 274f * k, y(348f))
    cubicTo(212f * k, y(344f), 176f * k, y(306f), 112f * k, y(332f))
    cubicTo(48f * k, y(358f), 34f * k, y(364f), 0f, y(340f))
    close()
}

/** Contour lines by marching squares over a few soft hills. [w] and [h] are in dp. */
internal fun contourPath(w: Float, h: Float, density: Float, seed: Int): Path {
    val path = Path()
    val grid = 5f
    val nx = (w / grid).toInt() + 1
    val ny = (h / grid).toInt() + 1
    if (nx < 2 || ny < 2) return path
    val shift = seed * 9f
    // x, y, radius, height
    val hills = arrayOf(
        floatArrayOf(0.82f * w - shift, 0.10f * h, 150f, 1f),
        floatArrayOf(0.20f * w + shift, 0.75f * h, 120f, 0.8f),
        floatArrayOf(1.00f * w - shift, 0.90f * h, 130f, 0.7f),
        floatArrayOf(0.45f * w + shift, 0.30f * h, 90f, 0.35f),
    )
    val heights = Array(ny + 1) { j ->
        FloatArray(nx + 1) { i ->
            val x = i * grid
            val y = j * grid
            var v = 0.03f * sin(x / 31f + seed) * cos(y / 27f)
            for (c in hills) v += c[3] * exp(-((x - c[0]) * (x - c[0]) + (y - c[1]) * (y - c[1])) / (2 * c[2] * c[2]))
            v
        }
    }
    val corner = FloatArray(4)
    val px = FloatArray(4)
    val py = FloatArray(4)
    var level = 0.16f
    while (level < 1.5f) {
        for (j in 0 until ny) for (i in 0 until nx) {
            corner[0] = heights[j][i]; corner[1] = heights[j][i + 1]; corner[2] = heights[j + 1][i + 1]; corner[3] = heights[j + 1][i]
            px[0] = i * grid; px[1] = px[0] + grid; px[2] = px[1]; px[3] = px[0]
            py[0] = j * grid; py[1] = py[0]; py[2] = py[0] + grid; py[3] = py[2]
            var open = false
            for (a in 0..3) {
                val b = (a + 1) % 4
                if ((corner[a] < level) == (corner[b] < level)) continue
                val t = (level - corner[a]) / (corner[b] - corner[a])
                val x = (px[a] + t * (px[b] - px[a])) * density
                val y = (py[a] + t * (py[b] - py[a])) * density
                if (open) path.lineTo(x, y) else path.moveTo(x, y)
                open = !open
            }
        }
        level += 0.085f
    }
    return path
}

/** A progress ring. [ghost] is a second, quieter arc behind it, for where you're heading. */
@Composable
fun Ring(fraction: Float, color: Color, track: Color, modifier: Modifier = Modifier, ghost: Float = 0f, ghostColor: Color = Color.Transparent, width: Float = 0.1f) {
    Canvas(modifier) {
        val w = size.minDimension * width
        val box = Size(size.width - w, size.height - w)
        fun arc(c: Color, f: Float, cap: StrokeCap) =
            drawArc(c, -90f, 360f * f.coerceIn(0f, 1f), false, Offset(w / 2, w / 2), box, style = Stroke(w, cap = cap))
        arc(track, 1f, StrokeCap.Butt)
        if (ghost > fraction) arc(ghostColor, ghost, StrokeCap.Round)
        // Round ends would close the gap of a nearly full ring and make it look finished.
        if (fraction > 0f) arc(color, fraction, if (fraction in 0.9f..0.999f) StrokeCap.Butt else StrokeCap.Round)
    }
}
