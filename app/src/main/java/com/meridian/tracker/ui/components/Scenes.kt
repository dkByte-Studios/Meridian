package com.meridian.tracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType

/** A path drawn on a grid of [w] by [h], stretched to fill [size]. */
private fun shape(d: String, w: Float, h: Float, size: Size): Path =
    PathParser().parsePathString(d).toPath().apply { transform(Matrix().apply { scale(size.width / w, size.height / h) }) }

private fun DrawScope.trail(path: Path, from: Offset, to: Offset, alpha: Float = 1f) {
    drawPath(path, MColors.Dark.ember, alpha, Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(MColors.Sun, 8.dp.toPx(), from, alpha)
    drawCircle(Color.White, 13.dp.toPx(), to, alpha)
    drawCircle(Color(0xFFCF4F17), 9.dp.toPx(), to, alpha)
}

/** Hills at dusk with a trail up them, behind the review pages. */
@Composable
fun Modifier.storyHills(trail: Boolean): Modifier {
    val shown by animateFloatAsState(if (trail) 1f else 0f, tween(300), label = "trail")
    return this
        .drawBehind { drawRect(MColors.Pine) }
        .drawWithCache {
            val w = 412f
            val h = 892f
            val lines = contourPath(size.width / density, size.height / density, density, seed = 3)
            val hills = listOf(
                "M0 640C70 590 120 634 190 604S320 540 412 580V892H0Z",
                "M0 730C80 690 150 742 230 700S350 650 412 670V892H0Z",
                "M0 820C90 790 170 826 260 794S370 760 412 764V892H0Z",
            ).map { shape(it, w, h, size) }
            val path = shape("M28 806C90 776 120 760 170 742S236 690 262 668 320 590 350 560", w, h, size)
            val from = Offset(28f / w * size.width, 806f / h * size.height)
            val to = Offset(350f / w * size.width, 560f / h * size.height)
            onDrawBehind {
                drawPath(lines, MColors.Contour, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
                hills.forEach { drawPath(it, Color.Black.copy(alpha = 0.22f)) }
                if (shown > 0f) trail(path, from, to, shown)
            }
        }
}

/** A sunrise over the pine hill, for the first time Meridian opens. */
fun Modifier.sunriseHill(): Modifier = drawWithCache {
    val w = 412f
    val h = 470f
    val far = shape("M0 190C50 150 120 186 190 150S330 96 412 120V300H0Z", w, h, size)
    val hill = shape("M0 214C60 176 110 214 176 184S300 110 412 158V432C372 408 336 452 274 448S176 410 112 434S34 462 0 440Z", w, h, size)
    val lines = contourPath(size.width / density, size.height / density, density, seed = 6)
    val path = shape("M34 398C90 390 96 340 150 332S214 300 226 262 280 214 318 186", w, h, size)
    fun at(x: Float, y: Float) = Offset(x / w * size.width, y / h * size.height)
    onDrawBehind {
        val dark = MColors.palette.dark
        drawRect(if (dark) Color(0xFF0D1613) else Color(0xFFDCEBDD), size = Size(size.width, size.height * 300f / h))
        drawCircle(MColors.Sun, 58.dp.toPx(), at(276f, 140f))
        drawPath(far, if (dark) Color(0xFF12332A) else Color(0xFF9CCDB9))
        clipPath(hill) {
            drawRect(MColors.Pine)
            drawPath(lines, MColors.Contour, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
        }
        trail(path, at(34f, 398f), at(318f, 186f))
    }
}

/** A made-up evening photo, to judge a see-through sticker against. */
fun Modifier.eveningPhoto(): Modifier = drawWithCache {
    val w = 240f
    val h = 414f
    val sky = Brush.verticalGradient(0f to Color(0xFFF6C77A), 0.55f to Color(0xFFE58F5B))
    val hills = listOf(
        "M0 214C44 180 74 196 120 176S204 150 240 176V414H0Z" to Color(0xFF8A5A4E),
        "M0 262C54 226 104 262 154 236S214 220 240 232V414H0Z" to Color(0xFF3E4A42),
        "M0 330C64 296 124 330 240 292V414H0Z" to Color(0xFF17302A),
    ).map { (d, c) -> shape(d, w, h, size) to c }
    onDrawBehind {
        drawRect(sky)
        drawCircle(Color(0xFFFFE9A8), 26.dp.toPx(), Offset(210f / w * size.width, 172f / h * size.height))
        hills.forEach { (p, c) -> drawPath(p, c) }
    }
}

/** A round badge with a number or a picture on it. One you haven't earned yet is only an outline. */
@Composable
fun Medal(text: String?, icon: ImageVector, earned: Boolean, modifier: Modifier = Modifier) {
    val ink = if (earned) MColors.Sun else MColors.Muted
    Box(
        modifier
            .size(88.dp)
            .drawWithCache {
                val ridge = shape("M0 66C18 54 30 66 48 58S74 50 88 56V88H0Z", 88f, 88f, size)
                val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(size.width * 4f / 88f, size.height * 4f / 88f, size.width * 84f / 88f, size.height * 84f / 88f)) }
                val dots = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 7.dp.toPx())))
                onDrawBehind {
                    if (earned) {
                        drawCircle(MColors.Sun, 43.dp.toPx())
                        clipPath(disc) {
                            drawRect(MColors.Pine)
                            drawPath(ridge, Color.Black.copy(alpha = 0.25f))
                        }
                    } else drawCircle(MColors.Muted, 41.dp.toPx(), style = dots)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Sized to the medal, not to the phone's text size: the badge's name is written underneath.
        if (text != null) Text(text, style = MType.Figure.copy(color = ink, fontSize = with(LocalDensity.current) { (if (text.length > 3) 19.dp else 25.dp).toSp() }), maxLines = 1)
        else Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(34.dp))
    }
}
