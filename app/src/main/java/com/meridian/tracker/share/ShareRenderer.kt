package com.meridian.tracker.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.asAndroidPath
import androidx.core.content.res.ResourcesCompat
import com.meridian.tracker.R
import com.meridian.tracker.data.ActivityMedia
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.Period
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.data.PrivacyZones
import com.meridian.tracker.data.Review
import com.meridian.tracker.tracking.TrackPoint
import com.meridian.tracker.ui.Format
import com.meridian.tracker.ui.components.contourPath
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

enum class ShareLayout(val label: String, val transparent: Boolean) {
    STATS("Stats", true),
    ROUTE("Route", true),
    MINIMAL("Minimal", true),
    CARD("Card", false),
}

enum class Ink(val label: String, val argb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    YELLOW("Yellow", 0xFFFFE566.toInt()),
    BLACK("Black", 0xFF0B0C0E.toInt()),
}

data class ShareOptions(
    val layout: ShareLayout = ShareLayout.STATS,
    val ink: Ink = Ink.WHITE,
    val showRoute: Boolean = true,
    val shadow: Boolean = true,
    /** One of the activity's photos as the background, or null for a see-through sticker. */
    val photoPath: String? = null,
) {
    /** True when the saved PNG keeps a see-through background. */
    val transparent: Boolean get() = layout.transparent && photoPath == null
}

/**
 * Draws share images with the plain Android canvas at 1080 px wide, so what you see in the
 * preview is exactly the file that gets saved or posted.
 */
object ShareRenderer {

    private const val W = 1080
    private const val PAD = 72f

    // The morning pine, whatever the app's theme is, so a picture looks the same for everyone.
    private const val BG = 0xFF17503E.toInt()
    private const val DEEP = 0xFF0D3225.toInt()
    private const val CONTOUR = 0xFF2E6F59.toInt()
    private const val INK = 0xFFF3F8EF.toInt()
    private const val MUTED = 0xFFCFE2D7.toInt()
    private const val ACCENT = 0xFFFFD23F.toInt()

    private class Fonts(context: Context) {
        val bold: Typeface = ResourcesCompat.getFont(context, R.font.instrument_sans_bold) ?: Typeface.DEFAULT_BOLD
        val regular: Typeface = ResourcesCompat.getFont(context, R.font.instrument_sans_regular) ?: Typeface.DEFAULT
        val figure: Typeface = ResourcesCompat.getFont(context, R.font.geist_mono_bold) ?: Typeface.MONOSPACE
    }

    // ---- Activity images ---------------------------------------------------------------------

    fun render(context: Context, source: ActivityRecord, options: ShareOptions): Bitmap {
        // Privacy zones hide the start and end of the route before anything is drawn.
        val record = PrivacyZones.apply(source, Prefs.zones.value)
        val fonts = Fonts(context)
        val photo = options.photoPath?.let { loadPhoto(it) }
        if (options.layout == ShareLayout.CARD) return card(fonts, record, options, photo)
        val sticker = when (options.layout) {
            ShareLayout.STATS -> stats(fonts, record, options)
            ShareLayout.ROUTE -> route(fonts, record, options)
            else -> minimal(fonts, record, options)
        }
        return if (photo != null) onPhoto(sticker, photo, options) else sticker
    }

    // ---- Photo backgrounds --------------------------------------------------------------------

    private const val STORY_H = 1920

    /** The last decoded background, so changing ink or layout doesn't decode the photo again. */
    private var photoCache: Pair<String, Bitmap>? = null

    @Synchronized
    private fun loadPhoto(path: String): Bitmap? {
        photoCache?.let { (p, b) -> if (p == path && !b.isRecycled) return b }
        val bmp = ActivityMedia.decodeFile(File(path), STORY_H) ?: return null
        photoCache = path to bmp
        return bmp
    }

    /** Draws [photo] to fill [dst], cropping the overflow from the centre. */
    private fun drawCover(c: Canvas, photo: Bitmap, dst: RectF) {
        val scale = max(dst.width() / photo.width, dst.height() / photo.height)
        val srcW = dst.width() / scale
        val srcH = dst.height() / scale
        val left = (photo.width - srcW) / 2f
        val top = (photo.height - srcH) / 2f
        val src = Rect(left.toInt(), top.toInt(), (left + srcW).toInt(), (top + srcH).toInt())
        c.drawBitmap(photo, src, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    /** A story-sized image: the photo, a soft fade for legibility, and the sticker at the bottom. */
    private fun onPhoto(sticker: Bitmap, photo: Bitmap, o: ShareOptions): Bitmap {
        val bmp = Bitmap.createBitmap(W, STORY_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        drawCover(c, photo, RectF(0f, 0f, W.toFloat(), STORY_H.toFloat()))

        // Dark fade behind light ink, light fade behind black ink.
        val fade = if (o.ink == Ink.BLACK) 0x8CFFFFFF.toInt() else 0xA6000000.toInt()
        val fadeTop = STORY_H * 0.38f
        c.drawRect(
            0f, fadeTop, W.toFloat(), STORY_H.toFloat(),
            Paint().apply { shader = LinearGradient(0f, fadeTop, 0f, STORY_H.toFloat(), fade and 0x00FFFFFF, fade, Shader.TileMode.CLAMP) },
        )

        val maxH = STORY_H * 0.62f
        val k = min(1f, maxH / sticker.height)
        val w = sticker.width * k
        val h = sticker.height * k
        val bottom = STORY_H - 96f
        c.drawBitmap(
            sticker,
            null,
            RectF((W - w) / 2f, bottom - h, (W + w) / 2f, bottom),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        sticker.recycle()
        return bmp
    }

    /** Distance, pace, time and the route, stacked down the middle. */
    private fun stats(f: Fonts, r: ActivityRecord, o: ShareOptions): Bitmap {
        val bmp = Bitmap.createBitmap(W, 1800, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val ink = o.ink.argb
        val cx = W / 2f
        var y = PAD
        val label = paint(f.bold, 54f, ink, o).apply { textAlign = Paint.Align.CENTER }

        fun line(name: String, value: String, unitText: String, size: Float, unitSize: Float) {
            y += 50f
            c.drawText(name, cx, y, label)
            val big = paint(f.figure, size, ink, o, spacing = -0.06f)
            val unit = paint(f.regular, unitSize, ink, o)
            fitHero(big, unit, value, W - 2 * PAD, unitText)
            y += size * 0.92f
            val left = cx - (figureWidth(value, big) + unit.measureText(unitText)) / 2f
            c.drawText(unitText, left + drawFigure(c, value, left, y, big), y, unit)
            y += 62f
        }
        line("Distance", Format.km(r.distanceM), " ${Format.distUnit}", 230f, 92f)
        if (r.sport.showsSpeed) line("Speed", Format.speedKmh(r.avgSpeed), " ${Format.speedUnit}", 126f, 66f)
        else line("Pace", Format.pace(r.avgPaceSecPerKm), " ${Format.paceUnit}", 126f, 66f)
        line("Time", Format.duration(r.movingMs), "", 126f, 66f)

        if (o.showRoute && r.points.size >= 2) {
            val box = RectF(PAD, y, W - PAD, y + 440f)
            drawRoute(c, r.points, box, routeColor(o), 18f, o.shadow)
            y = box.bottom + 24f
        }
        y += 50f
        c.drawText("Meridian", cx, y, label)
        return crop(bmp, (y + PAD).toInt())
    }

    private fun route(f: Fonts, r: ActivityRecord, o: ShareOptions): Bitmap {
        val bmp = Bitmap.createBitmap(W, 1700, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val ink = o.ink.argb
        var y = PAD

        y += 44f
        c.drawText("Meridian", PAD, y, paint(f.bold, 54f, ink, o))
        y += 40f

        if (r.points.size >= 2) {
            val box = RectF(PAD, y, W - PAD, y + (W - 2 * PAD))
            drawRoute(c, r.points, box, routeColor(o), 16f, o.shadow)
            y = box.bottom + 40f
        }

        val big = paint(f.figure, 160f, ink, o, spacing = -0.06f)
        val km = Format.km(r.distanceM)
        val unit = paint(f.regular, 64f, ink, o, alpha = 0.85f)
        fitHero(big, unit, km, W - 2 * PAD)
        y += -big.fontMetrics.ascent * 0.92f
        c.drawText(" ${Format.distUnit}", PAD + drawFigure(c, km, PAD, y, big), y, unit)
        y += 64f
        val line = paint(f.bold, 50f, ink, o)
        val text = "${r.sport.label} in ${Format.duration(r.movingMs)}, ${paceOrSpeed(r)}"
        fitLine(line, text, W - 2 * PAD, minSize = 30f)
        y += 36f
        c.drawText(text, PAD, y, line)
        return crop(bmp, (y + PAD).toInt())
    }

    private fun minimal(f: Fonts, r: ActivityRecord, o: ShareOptions): Bitmap {
        val bmp = Bitmap.createBitmap(W, 1000, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val ink = o.ink.argb
        val cx = W / 2f
        var y = PAD

        val top = paint(f.bold, 54f, ink, o).apply { textAlign = Paint.Align.CENTER }
        y += 44f
        c.drawText("${r.sport.label}, ${dateShort(r.startTimeMs)}", cx, y, top)
        y += 20f

        val big = paint(f.figure, 300f, ink, o, spacing = -0.07f)
        fitLine(big, Format.km(r.distanceM), W - 2 * PAD, minSize = 160f)
        y += -big.fontMetrics.ascent * 0.9f
        drawFigure(c, Format.km(r.distanceM), cx - figureWidth(Format.km(r.distanceM), big) / 2f, y, big)
        y += 60f

        val kms = paint(f.regular, 60f, ink, o).apply { textAlign = Paint.Align.CENTER }
        y += 48f
        c.drawText(Format.distWord, cx, y, kms)
        y += 40f

        val sub = paint(f.bold, 54f, ink, o).apply { textAlign = Paint.Align.CENTER }
        val subText = "${Format.duration(r.movingMs)}, ${paceOrSpeed(r)}"
        fitLine(sub, subText, W - 2 * PAD, minSize = 36f)
        y += 54f
        c.drawText(subText, cx, y, sub)
        return crop(bmp, (y + PAD).toInt())
    }

    private fun card(f: Fonts, r: ActivityRecord, o: ShareOptions, photo: Bitmap? = null): Bitmap {
        val h = 1350
        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val plain = o.copy(shadow = false)
        c.drawColor(DEEP)

        // Route panel: your photo, or the pine hill
        val panel = RectF(0f, 0f, W.toFloat(), 600f)
        if (photo != null) {
            drawCover(c, photo, panel)
            c.drawRect(
                0f, panel.bottom - 220f, W.toFloat(), panel.bottom,
                Paint().apply { shader = LinearGradient(0f, panel.bottom - 220f, 0f, panel.bottom, DEEP and 0x00FFFFFF, DEEP, Shader.TileMode.CLAMP) },
            )
        } else {
            drawHill(c, panel, seed = 2)
        }
        if (r.points.size >= 2 && (photo == null || o.showRoute)) {
            drawRoute(c, r.points, RectF(PAD + 40f, 64f, W - PAD - 40f, panel.bottom - 64f), ACCENT, 14f, glow = true)
        }

        var y = panel.bottom + 64f
        y += 32f
        val dateLine = "${r.sport.label}, ${dateLong(r.startTimeMs)}"
        val datePaint = paint(f.regular, 42f, MUTED, plain)
        fitLine(datePaint, dateLine, W - 2 * PAD, minSize = 24f)
        c.drawText(dateLine, PAD, y, datePaint)
        y += 18f
        val title = paint(f.bold, 64f, INK, plain)
        y += 64f
        c.drawText(ellipsize(r.title, title, W - 2 * PAD), PAD, y, title)

        val big = paint(f.figure, 190f, if (o.ink == Ink.YELLOW) ACCENT else INK, plain, spacing = -0.07f)
        val km = Format.km(r.distanceM)
        val unit = paint(f.regular, 70f, MUTED, plain)
        fitHero(big, unit, km, W - 2 * PAD)
        y += 30f + -big.fontMetrics.ascent * 0.9f
        c.drawText(" ${Format.distUnit}", PAD + drawFigure(c, km, PAD, y, big), y, unit)
        y += 56f

        statRow(c, f, plain.copy(ink = Ink.WHITE), r, y, labelColor = MUTED, valueColor = INK)

        // Footer
        val footY = h - PAD
        c.drawText("Meridian", PAD, footY, paint(f.bold, 46f, ACCENT, plain))
        return bmp
    }

    /** Time, pace or speed, and climb in three columns starting at [top]. */
    private fun statRow(
        c: Canvas,
        f: Fonts,
        o: ShareOptions,
        r: ActivityRecord,
        top: Float,
        labelColor: Int = o.ink.argb,
        valueColor: Int = o.ink.argb,
    ) {
        val col = (W - 2 * PAD) / 3f
        val items = listOf(
            "Time" to Format.duration(r.movingMs),
            (if (r.sport.showsSpeed) "Speed, ${Format.speedUnit}" else "Pace ${Format.paceUnit}") to
                (if (r.sport.showsSpeed) Format.speedKmh(r.avgSpeed) else Format.pace(r.avgPaceSecPerKm)),
            "Climb, m" to Format.meters(r.elevationGainM),
        )
        val label = paint(f.regular, 40f, labelColor, o)
        val value = paint(f.figure, 100f, valueColor, o, spacing = -0.06f)
        // Long times such as 3:27:52 used to run into the pace column; columns now make room.
        val layout = StatLayout.columns(PAD, col * 3, baseSize = 100f, minSize = 60f, minGap = 44f) { size ->
            value.textSize = size
            items.map { (l, v) -> max(label.measureText(l), value.measureText(v)) }
        }
        value.textSize = layout.size
        items.forEachIndexed { i, (l, v) ->
            val x = layout.xs[i]
            c.drawText(l, x, top + 32f, label)
            c.drawText(v, x, top + 32f + 18f + 96f * (layout.size / 100f), value)
        }
    }

    // ---- Review image (1080 x 1920, story-sized) ----------------------------------------------

    fun renderReview(context: Context, review: Review): Bitmap {
        val f = Fonts(context)
        val h = 1920
        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val plain = ShareOptions(shadow = false)
        val s = review.summary
        c.drawColor(DEEP)

        // The pine hill, with the name in sun yellow
        drawHill(c, RectF(0f, 0f, W.toFloat(), 820f), seed = 3)
        c.drawText("Meridian", PAD, PAD + 60f, paint(f.bold, 54f, INK, plain))
        val year = review.period == Period.YEAR
        val name = if (year) "${review.start.year}" else review.start.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val namePaint = paint(f.bold, if (year) 330f else 190f, ACCENT, plain, spacing = -0.05f)
        fitLine(namePaint, name, W - 2 * PAD, minSize = 100f)
        c.drawText(name, PAD - 8f, 610f, namePaint)
        c.drawText(if (year) "My year in motion" else "My month in motion, ${review.start.year}", PAD, 710f, paint(f.bold, 58f, INK, plain))

        // Stats grid
        val label = paint(f.regular, 46f, MUTED, plain)
        val value = paint(f.figure, 108f, INK, plain, spacing = -0.06f)
        val unit = paint(f.regular, 48f, MUTED, plain)
        val colW = (W - 2 * PAD) / 2f
        val cells = listOf(
            Triple("Distance", Format.dist1(s.distanceM), Format.distUnit),
            Triple("Time", hoursMinutes(s.movingMs), "h"),
            Triple("Activities", "${s.count}", null),
            Triple("Climb", String.format(Locale.US, "%,d", s.elevationM.toInt()), "m"),
        )
        cells.forEachIndexed { i, (l, v, u) ->
            val x = PAD + (i % 2) * colW
            val top = 920f + (i / 2) * 250f
            c.drawText(l, x, top, label)
            value.textSize = 108f
            unit.textSize = 48f
            fitHero(value, unit, v, colW - 32f, u?.let { " $it" } ?: "")
            val wide = drawFigure(c, v, x, top + 130f, value)
            if (u != null) c.drawText(" $u", x + wide, top + 130f, unit)
        }

        // Bars
        val chartTop = 1440f
        val chartBottom = 1700f
        val buckets = s.buckets
        val maxV = max(buckets.maxOfOrNull { it.distanceM } ?: 0.0, 1.0)
        val slot = (W - 2 * PAD) / buckets.size
        val barW = min(slot * 0.62f, 44f)
        val peak = review.peakBucket
        buckets.forEachIndexed { i, b ->
            val cx = PAD + slot * i + slot / 2
            val bh = if (b.distanceM > 0) max((b.distanceM / maxV * (chartBottom - chartTop)).toFloat(), barW) else barW * 0.5f
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    b == peak -> ACCENT
                    b.distanceM > 0 -> MUTED
                    else -> CONTOUR
                }
            }
            c.drawRoundRect(RectF(cx - barW / 2, chartBottom - bh, cx + barW / 2, chartBottom), barW / 2, barW / 2, p)
        }
        if (peak != null) {
            c.drawText(
                "Biggest ${if (year) "month" else "day"}: ${peak.fullLabel}",
                PAD, chartBottom + 80f, paint(f.regular, 46f, MUTED, plain),
            )
        }

        return bmp
    }

    // ---- Helpers ------------------------------------------------------------------------------

    private fun paint(
        tf: Typeface,
        size: Float,
        color: Int,
        o: ShareOptions,
        spacing: Float = 0f,
        alpha: Float = 1f,
        tnum: Boolean = false,
    ) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = tf
        textSize = size
        this.color = color
        this.alpha = (alpha * 255).toInt()
        letterSpacing = spacing
        if (tnum) fontFeatureSettings = "tnum"
        if (o.shadow && o.layout.transparent) {
            val shadowColor = if (o.ink == Ink.BLACK) 0x66FFFFFF else 0x8C000000.toInt()
            setShadowLayer(size * 0.06f + 6f, 0f, size * 0.015f + 2f, shadowColor)
        }
    }

    /** Shrinks a big number and its unit together until both fit in [maxWidth]. */
    private fun fitHero(big: Paint, unit: Paint, text: String, maxWidth: Float, unitText: String = " ${Format.distUnit}") {
        val base = big.textSize
        val ratio = unit.textSize / base
        val size = StatLayout.fit(base, base * 0.45f, maxWidth) { s ->
            big.textSize = s
            unit.textSize = s * ratio
            big.measureText(text) + unit.measureText(unitText)
        }
        big.textSize = size
        unit.textSize = size * ratio
    }

    /** Shrinks one line of text until it fits in [maxWidth]. */
    private fun fitLine(p: Paint, text: String, maxWidth: Float, minSize: Float) {
        p.textSize = StatLayout.fit(p.textSize, minSize, maxWidth) { s ->
            p.textSize = s
            p.measureText(text)
        }
    }

    private fun routeColor(o: ShareOptions) = if (o.ink == Ink.WHITE) ACCENT else o.ink.argb

    private fun drawRoute(c: Canvas, points: List<TrackPoint>, box: RectF, color: Int, width: Float, glow: Boolean) {
        val midLat = points.map { it.lat }.average()
        val kx = cos(midLat * PI / 180.0)
        val xs = points.map { it.lon * kx }
        val ys = points.map { it.lat }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val spanX = max(maxX - minX, 1e-6)
        val spanY = max(maxY - minY, 1e-6)
        val scale = min((box.width() - width * 2) / spanX, (box.height() - width * 2) / spanY)
        val offX = box.left + (box.width() - spanX * scale) / 2
        val offY = box.top + (box.height() - spanY * scale) / 2
        fun px(i: Int) = (offX + (xs[i] - minX) * scale).toFloat()
        fun py(i: Int) = (offY + (maxY - ys[i]) * scale).toFloat()

        val path = Path()
        var seg = -1
        points.forEachIndexed { i, p ->
            if (p.segment != seg) path.moveTo(px(i), py(i)) else path.lineTo(px(i), py(i))
            seg = p.segment
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            this.color = color
            strokeWidth = width
            if (glow) setShadowLayer(width * 1.6f, 0f, width * 0.3f, 0x73000000)
        }
        c.drawPath(path, stroke)

        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        dot.style = Paint.Style.FILL
        dot.color = color
        c.drawCircle(px(points.lastIndex), py(points.lastIndex), width * 1.25f, dot)
        dot.style = Paint.Style.STROKE
        dot.strokeWidth = width * 0.55f
        c.drawCircle(px(0), py(0), width * 1.1f, dot)
    }

    /** A panel of pine with contour lines, like the hills in the app. */
    private fun drawHill(c: Canvas, box: RectF, seed: Int) {
        val k = 2.7f
        c.save()
        c.clipRect(box)
        c.translate(box.left, box.top)
        c.drawColor(BG)
        val lines = contourPath(box.width() / k, box.height() / k, k, seed).asAndroidPath()
        c.drawPath(lines, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f * k; strokeCap = Paint.Cap.ROUND; color = CONTOUR })
        c.restore()
    }

    // The number font gives "." a full digit's width, which looks like a gap at these sizes.
    private const val POINT_TUCK = 0.17f

    private fun figureWidth(text: String, p: Paint): Float = p.measureText(text) - if ('.' in text) (2 * POINT_TUCK - 0.05f) * p.textSize else 0f

    /** Draws a number from [x] with its decimal point tucked in, and returns its width. */
    private fun drawFigure(c: Canvas, text: String, x: Float, y: Float, p: Paint): Float {
        val at = text.indexOf('.')
        if (at < 0) c.drawText(text, x, y, p)
        else {
            val tuck = POINT_TUCK * p.textSize
            val point = x + p.measureText(text, 0, at) - tuck
            c.drawText(text, 0, at, x, y, p)
            c.drawText(".", point, y, p)
            c.drawText(text, at + 1, text.length, point + p.measureText(".") - tuck, y, p)
        }
        return figureWidth(text, p)
    }

    private fun crop(bmp: Bitmap, height: Int): Bitmap {
        val h = height.coerceIn(1, bmp.height)
        return if (h == bmp.height) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, h)
    }

    private fun ellipsize(text: String, p: Paint, maxWidth: Float): String {
        if (p.measureText(text) <= maxWidth) return text
        var t = text
        while (t.isNotEmpty() && p.measureText("$t…") > maxWidth) t = t.dropLast(1)
        return "$t…"
    }

    private fun paceOrSpeed(r: ActivityRecord) =
        if (r.sport.showsSpeed) "${Format.speedKmh(r.avgSpeed)} ${Format.speedUnit}" else "${Format.pace(r.avgPaceSecPerKm)} ${Format.paceUnit}"

    private fun hoursMinutes(ms: Long): String {
        val mins = ms / 60_000
        return String.format(Locale.US, "%d:%02d", mins / 60, mins % 60)
    }

    private val shortFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val longFmt = DateTimeFormatter.ofPattern("EEE, MMM d, h:mm a", Locale.getDefault())
    private fun dateShort(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(shortFmt)
    private fun dateLong(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(longFmt)
}
