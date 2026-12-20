package com.memorymap.app.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import com.memorymap.app.data.Decor
import com.memorymap.app.data.Frame
import com.memorymap.app.data.PhotoItem
import com.memorymap.app.data.Project
import com.memorymap.app.data.Shape
import com.memorymap.app.map.GeoMath
import com.memorymap.app.map.MapData
import com.memorymap.app.map.MapStyle
import com.memorymap.app.map.MapStyles
import com.memorymap.app.map.resolve
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private fun Box.rf() = RectF(l, t, r, b)

/** Everything resolved for one render: template + the user's overrides + the computed layout. */
class Look(val p: Project, val w: Float, val h: Float, locale: Locale = Locale.getDefault()) {
    val t = Templates.get(p.templateId)
    val u = min(w, h) / 100f
    val bg = p.bgColor ?: t.bg
    val text = p.textColor ?: t.text
    val accent = p.accentColor ?: t.accent
    val paper = t.paper
    val muted = ColorUtils.blendARGB(text, bg, 0.45f)
    val frame = p.frame ?: t.frame
    val decor = p.decor ?: t.decor
    val align = p.align ?: t.align
    val titleFont = p.titleFont ?: t.titleFont
    val bodyFont = p.bodyFont ?: t.bodyFont
    val mapShape = p.mapShape ?: t.mapShape
    val photoShape = p.photoShape ?: t.photoShape
    val style: MapStyle = MapStyles.get(p.mapStyleId ?: t.mapStyle).resolve(p)
    val photoItems: List<PhotoItem> = p.photos.take(6)
    val title = p.title.trim().let { if (t.upperTitle) it.uppercase(locale) else it }
    val place = p.placeName.trim().let { if (t.upperTitle) it.uppercase(locale) else it }
    val story = p.story.trim()
    val quote = p.quote.trim()
    val extra = p.extra.trim()
    val dateText = formatDates(p.dateStart, p.dateEnd, locale)
    val coords = GeoMath.formatCoords(p.lat, p.lon)
    val showPlaceLine = p.showPlace && place.isNotEmpty()
    private val frameInset = when (frame) {
        Frame.NONE -> 0f
        Frame.THIN -> 2.6f * u * p.borderWidth
        Frame.DOUBLE -> 3.6f * u * p.borderWidth
        Frame.THICK -> 4.6f * u * p.borderWidth
    }
    val barH = if (decor == Decor.BARS) h * 0.055f else 0f
    val layout: ArtLayout

    init {
        val info = ContentInfo(
            photoCount = photoItems.size,
            hasCaptions = photoItems.any { it.caption.isNotBlank() },
            hasTitle = title.isNotEmpty(), hasPlace = showPlaceLine,
            hasDate = dateText.isNotEmpty(), hasStory = story.isNotEmpty(), hasQuote = quote.isNotEmpty(),
            hasExtra = extra.isNotEmpty(), hasCoords = p.showCoords
        )
        layout = LayoutEngine.compute(t.arrangement, mapShape, w, h, info, p.spacing, frameInset, frameInset + barH, t.tilt)
    }

    /** The side (in canvas units) of the square that spans 2*radius metres. Used for drag-to-pan. */
    val mapSide: Float
        get() {
            val f = layout.mapFocus
            val s = min(f.w, f.h)
            return if (mapShape == Shape.POLAROID && t.arrangement != Arrangement.OVERLAY) polaroidInner(layout.map.rf()).let { min(it.width(), it.height()) } else s
        }

    companion object {
        fun formatDates(start: String, end: String, locale: Locale): String {
            fun fmt(s: String): String = try {
                LocalDate.parse(s).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
            } catch (e: Exception) { s }
            val a = start.trim()
            val b = end.trim()
            return when {
                a.isEmpty() && b.isEmpty() -> ""
                b.isEmpty() || a == b -> fmt(a)
                a.isEmpty() -> fmt(b)
                else -> fmt(a) + " – " + fmt(b)
            }
        }
    }
}

internal fun polaroidInner(r: RectF): RectF {
    val b = r.width() * 0.06f
    return RectF(r.left + b, r.top + b, r.right - b, r.bottom - b - r.height() * 0.18f)
}

object ArtworkRenderer {

    fun render(canvas: Canvas, k: Look, map: MapData?, photos: PhotoSource, vector: Boolean, photoMax: Int) {
        val lay = k.layout
        val u = k.u
        canvas.drawColor(k.bg)
        if (k.decor == Decor.STARS) drawStars(canvas, k)

        drawMap(canvas, k, map, vector)

        lay.panel?.let { pnl ->
            val r = pnl.rf()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(k.paper, 238) }
            if (!vector) paint.setShadowLayer(2f * u, 0f, 0.6f * u, 0x44000000)
            canvas.drawRoundRect(r, 2f * u, 2f * u, paint)
        }

        drawPhotos(canvas, k, photos, vector, photoMax)
        drawTitle(canvas, k)
        drawBody(canvas, k)
        drawDecorOverlay(canvas, k)
        drawFrame(canvas, k)
        if (k.decor == Decor.BARS) {
            val bar = Paint().apply { color = 0xFF000000.toInt() }
            canvas.drawRect(0f, 0f, k.w, k.barH, bar)
            canvas.drawRect(0f, k.h - k.barH, k.w, k.h, bar)
        }
    }

    // ---------------------------------------------------------------- shapes

    private fun arch(r: RectF): Path {
        val rad = min(r.width() / 2f, r.height() * 0.6f)
        return Path().apply {
            moveTo(r.left, r.bottom)
            lineTo(r.left, r.top + rad)
            arcTo(RectF(r.left, r.top, r.right, r.top + 2 * rad), 180f, 180f)
            lineTo(r.right, r.bottom)
            close()
        }
    }

    fun shapePath(shape: Shape, r: RectF): Path = when (shape) {
        Shape.RECT, Shape.POLAROID -> Path().apply { addRect(r, Path.Direction.CW) }
        Shape.ROUNDED -> Path().apply { val rad = min(r.width(), r.height()) * 0.08f; addRoundRect(r, rad, rad, Path.Direction.CW) }
        Shape.CIRCLE -> Path().apply { addCircle(r.centerX(), r.centerY(), min(r.width(), r.height()) / 2f, Path.Direction.CW) }
        Shape.ARCH -> arch(r)
        Shape.HEART -> {
            val s = min(r.width(), r.height())
            MarkerRenderer.heartPath(r.centerX() - s / 2, r.centerY() - s / 2, r.centerX() + s / 2, r.centerY() + s / 2)
        }
    }

    /** Runs [draw] clipped to [path]. Raster canvases get anti-aliased edges through a mask layer; PDF uses a vector clip. */
    private fun clipped(canvas: Canvas, path: Path, bounds: RectF, isRect: Boolean, vector: Boolean, draw: () -> Unit) {
        if (isRect || vector) {
            canvas.save()
            if (isRect) canvas.clipRect(bounds) else canvas.clipPath(path)
            draw()
            canvas.restore()
        } else {
            val layer = canvas.saveLayer(RectF(bounds.left - 2, bounds.top - 2, bounds.right + 2, bounds.bottom + 2), null)
            draw()
            val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
            canvas.drawPath(path, mask)
            canvas.restoreToCount(layer)
        }
    }

    // ---------------------------------------------------------------- map

    private fun drawMap(canvas: Canvas, k: Look, data: MapData?, vector: Boolean) {
        val lay = k.layout
        val u = k.u
        val r = lay.map.rf()
        val overlay = k.t.arrangement == Arrangement.OVERLAY
        canvas.save()
        if (lay.mapRotation != 0f) canvas.rotate(lay.mapRotation, r.centerX(), r.centerY())

        var content = RectF(r)
        var focus = lay.mapFocus.rf()
        val polaroid = lay.mapShape == Shape.POLAROID && !overlay
        if (polaroid) {
            val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = k.paper }
            if (!vector) card.setShadowLayer(1.6f * u, 0f, 0.5f * u, 0x55000000)
            canvas.drawRect(r, card)
            content = polaroidInner(r)
            focus = RectF(content)
        }
        val shape = if (polaroid) Shape.RECT else lay.mapShape
        val path = shapePath(shape, content)
        clipped(canvas, path, content, shape == Shape.RECT, vector) {
            MapRenderer.draw(canvas, content, focus, data, k.style, k.p.lat, k.p.lon, k.p.radiusM)
            if (k.p.showMarker) {
                val ms = min(focus.width(), focus.height()) * 0.075f
                MarkerRenderer.draw(canvas, k.p.marker, focus.centerX(), focus.centerY(), ms, 0xFFC85A32.toInt(), 0xFFFFFFFF.toInt())
            }
        }
        if (polaroid && k.showPlaceLine) {
            val strip = RectF(r.left + r.width() * 0.06f, content.bottom, r.right - r.width() * 0.06f, r.bottom - r.width() * 0.02f)
            drawFit(canvas, k.place, strip, paint(k.bodyFont, 0xFF3A3A3A.toInt(), 0.04f), strip.height() * 0.5f, 1.2f * u, 1, 1, 1)
        }
        if (k.p.showCredit) {
            val lum = ColorUtils.calculateLuminance(k.style.bg)
            val col = ColorUtils.setAlphaComponent(if (lum < 0.4) 0xFFFFFFFF.toInt() else 0xFF222222.toInt(), 190)
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = col; textSize = max(1.5f * u, 4f); typeface = Fonts.typeface("sans") }
            val txt = "© OpenStreetMap contributors"
            val tw = tp.measureText(txt)
            val x: Float
            val y: Float
            if (overlay) { x = focus.right - tw - 2f * u; y = focus.top + max(k.barH, 0f) + 3.4f * u }
            else { x = content.right - tw - 1.4f * u; y = content.bottom - 1.2f * u }
            canvas.drawText(txt, x, y, tp)
        }
        canvas.restore()
    }

    // ---------------------------------------------------------------- photos

    private fun colorFilterFor(item: PhotoItem): ColorFilter? {
        if (!item.harmonize && item.filter == "none" && item.brightness == 0f) return null
        val cm = ColorMatrix()
        when (item.filter) {
            "mono" -> cm.setSaturation(0f)
            "vivid" -> cm.setSaturation(1.4f)
            "warm" -> cm.set(floatArrayOf(1.08f, 0f, 0f, 0f, 6f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 0.9f, 0f, -6f, 0f, 0f, 0f, 1f, 0f))
            "fade" -> {
                cm.setSaturation(0.75f)
                cm.postConcat(ColorMatrix(floatArrayOf(0.88f, 0f, 0f, 0f, 24f, 0f, 0.88f, 0f, 0f, 24f, 0f, 0f, 0.88f, 0f, 24f, 0f, 0f, 0f, 1f, 0f)))
            }
        }
        if (item.harmonize) {
            cm.setSaturation(0.86f)
            cm.postConcat(ColorMatrix(floatArrayOf(
                1.02f, 0f, 0f, 0f, 3f,
                0f, 1f, 0f, 0f, 1f,
                0f, 0f, 0.97f, 0f, -2f,
                0f, 0f, 0f, 1f, 0f
            )))
        }
        if (item.brightness != 0f) {
            val b = item.brightness * 80f
            cm.postConcat(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, b, 0f, 1f, 0f, 0f, b, 0f, 0f, 1f, 0f, b, 0f, 0f, 0f, 1f, 0f)))
        }
        return ColorMatrixColorFilter(cm)
    }

    private fun drawCover(canvas: Canvas, bmp: Bitmap, rect: RectF, item: PhotoItem) {
        val rad = Math.toRadians(item.rotation.toDouble())
        val ac = abs(cos(rad)).toFloat()
        val asn = abs(sin(rad)).toFloat()
        val bbW = rect.width() * ac + rect.height() * asn
        val bbH = rect.width() * asn + rect.height() * ac
        val s = max(bbW / bmp.width, bbH / bmp.height) * item.zoom
        val slackX = max(0f, (bmp.width * s - rect.width()) / 2f)
        val slackY = max(0f, (bmp.height * s - rect.height()) / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = colorFilterFor(item) }
        canvas.save()
        canvas.translate(rect.centerX() + item.offsetX * max(slackX, rect.width() * 0.18f), rect.centerY() + item.offsetY * max(slackY, rect.height() * 0.18f))
        canvas.rotate(item.rotation)
        canvas.scale(s, s)
        canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, paint)
        canvas.restore()
    }

    private fun drawPhotos(canvas: Canvas, k: Look, source: PhotoSource, vector: Boolean, photoMax: Int) {
        val u = k.u
        val polaroid = k.photoShape == Shape.POLAROID
        val captions = k.photoItems.any { it.caption.isNotBlank() }
        for ((i, slot) in k.layout.photos.withIndex()) {
            val item = k.photoItems.getOrNull(i) ?: continue
            val r = slot.box.rf()
            canvas.save()
            if (slot.rotation != 0f) canvas.rotate(slot.rotation, r.centerX(), r.centerY())
            var img = RectF(r)
            var cap: RectF? = null
            var capColor = k.text
            if (polaroid) {
                val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
                if (!vector) card.setShadowLayer(1.4f * u, 0f, 0.4f * u, 0x55000000)
                canvas.drawRect(r, card)
                img = polaroidInner(r)
                cap = RectF(img.left, img.bottom, img.right, r.bottom - r.width() * 0.02f)
                capColor = 0xFF3A3A3A.toInt()
            } else if (captions) {
                val ch = r.height() * 0.18f
                img = RectF(r.left, r.top, r.right, r.bottom - ch)
                cap = RectF(r.left, img.bottom + ch * 0.1f, r.right, r.bottom)
            }
            val shape = if (polaroid) Shape.RECT else k.photoShape
            val path = shapePath(shape, img)
            val bmp = source.load(item.file, photoMax)
            clipped(canvas, path, img, shape == Shape.RECT, vector) {
                if (bmp != null) drawCover(canvas, bmp, img, item)
                else canvas.drawRect(img, Paint().apply { color = ColorUtils.setAlphaComponent(k.muted, 90) })
            }
            if (cap != null && item.caption.isNotBlank()) {
                drawFit(canvas, item.caption, cap, paint(k.bodyFont, capColor, 0f), cap.height() * 0.62f, 1.1f * u, 1, 2, 1)
            }
            if (k.decor == Decor.TAPE) drawTape(canvas, r.centerX(), r.top, k, if (i % 2 == 0) -8f else 7f)
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------- text

    private fun paint(font: String, color: Int, tracking: Float, alpha: Int = 255): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Fonts.typeface(font)
            this.color = ColorUtils.setAlphaComponent(color, alpha)
            letterSpacing = tracking
        }

    /**
     * Draws text that shrinks to fit [r]. align: 0 left, 1 centre, 2 right. vAlign: 0 top, 1 centre, 2 bottom.
     */
    private fun drawFit(c: Canvas, text: String, r: RectF, tp: TextPaint, maxSize: Float, minSize: Float, align: Int, maxLines: Int, vAlign: Int) {
        if (text.isBlank() || r.width() < 2f || r.height() < 2f) return
        val alignment = when (align) {
            0 -> Layout.Alignment.ALIGN_NORMAL
            2 -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }
        val width = max(1, r.width().toInt())
        fun build(size: Float, lines: Int = Int.MAX_VALUE): StaticLayout {
            tp.textSize = size
            val b = StaticLayout.Builder.obtain(text, 0, text.length, tp, width)
                .setAlignment(alignment)
                .setLineSpacing(0f, 1.12f)
            if (lines != Int.MAX_VALUE) b.setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            return b.build()
        }
        var size = max(maxSize, minSize)
        var lay = build(size)
        var fits = lay.lineCount <= maxLines && lay.height <= r.height()
        while (!fits && size > minSize) {
            size = max(minSize, size * 0.93f)
            lay = build(size)
            fits = lay.lineCount <= maxLines && lay.height <= r.height()
        }
        if (!fits) {
            val lineH = lay.height / max(1, lay.lineCount).toFloat()
            val allowed = max(1, min(maxLines, (r.height() / lineH).toInt()))
            lay = build(size, allowed)
        }
        val y = when (vAlign) {
            0 -> r.top
            2 -> r.bottom - lay.height
            else -> r.top + (r.height() - lay.height) / 2f
        }
        c.save()
        c.translate(r.left, y)
        lay.draw(c)
        c.restore()
    }

    private fun drawTitle(c: Canvas, k: Look) {
        val r = k.layout.title.rf()
        if (r.height() < 4f) return
        val u = k.u
        val gap = u * 0.8f
        if (k.title.isNotEmpty() && k.showPlaceLine) {
            val th = (r.height() - gap) * 0.72f
            val tr = RectF(r.left, r.top, r.right, r.top + th)
            val pr = RectF(r.left, tr.bottom + gap, r.right, r.bottom)
            drawFit(c, k.title, tr, paint(k.titleFont, k.text, k.t.tracking), min(th * 0.62f, k.w * 0.12f), u * 2.2f, k.align, 3, 1)
            drawFit(c, k.place, pr, paint(k.bodyFont, k.accent, 0.1f), min(pr.height() * 0.8f, 3.4f * u), u * 1.4f, k.align, 1, 0)
        } else if (k.title.isNotEmpty()) {
            drawFit(c, k.title, r, paint(k.titleFont, k.text, k.t.tracking), min(r.height() * 0.62f, k.w * 0.12f), u * 2.2f, k.align, 3, 1)
        } else if (k.showPlaceLine) {
            drawFit(c, k.place, r, paint(k.bodyFont, k.accent, 0.1f), min(r.height() * 0.5f, 5f * u), u * 1.4f, k.align, 2, 1)
        }
    }

    private class Part(val text: String, val kind: Int, val weight: Float)

    private fun drawBody(c: Canvas, k: Look) {
        val r = k.layout.body
        if (r.h < 4f) return
        val u = k.u
        val parts = ArrayList<Part>()
        if (k.dateText.isNotEmpty()) parts.add(Part(k.dateText, 0, 0.14f))
        if (k.story.isNotEmpty()) parts.add(Part(k.story, 1, 0.5f))
        if (k.quote.isNotEmpty()) parts.add(Part("“" + k.quote + "”", 2, 0.28f))
        if (k.extra.isNotEmpty()) parts.add(Part(k.extra, 3, 0.12f))
        if (k.p.showCoords) parts.add(Part(k.coords, 4, 0.12f))
        if (parts.isEmpty()) return
        val boxes = LayoutEngine.stackBoxes(r, u * 1.1f, parts.map { it.weight })
        for ((i, part) in parts.withIndex()) {
            val b = boxes[i].rf()
            when (part.kind) {
                0 -> drawFit(c, part.text, b, paint(k.bodyFont, k.accent, 0.06f), 3.4f * u, 1.4f * u, k.align, 1, 0)
                1 -> drawFit(c, part.text, b, paint(k.bodyFont, k.text, 0f), 3.5f * u, 1.5f * u, k.align, 12, 0)
                2 -> drawFit(c, part.text, b, paint("serif_italic", k.text, 0f), 3.9f * u, 1.5f * u, k.align, 4, 1)
                3 -> drawFit(c, part.text, b, paint(k.bodyFont, k.muted, 0.03f), 3f * u, 1.4f * u, k.align, 2, 0)
                else -> drawFit(c, part.text, b, paint(k.bodyFont, k.muted, 0.05f), 2.5f * u, 1.2f * u, k.align, 1, 0)
            }
        }
    }

    // ---------------------------------------------------------------- frame and decoration

    private fun drawFrame(c: Canvas, k: Look) {
        val u = k.u
        val f = when (k.frame) {
            Frame.NONE -> 0f
            Frame.THIN -> 2.6f * u * k.p.borderWidth
            Frame.DOUBLE -> 3.6f * u * k.p.borderWidth
            Frame.THICK -> 4.6f * u * k.p.borderWidth
        }
        if (f <= 0f) return
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.accent }
        val w = k.w
        val h = k.h
        when (k.frame) {
            Frame.THIN -> {
                line.strokeWidth = 0.35f * u
                c.drawRect(f * 0.5f, f * 0.5f, w - f * 0.5f, h - f * 0.5f, line)
            }
            Frame.DOUBLE -> {
                line.strokeWidth = 0.4f * u
                c.drawRect(f * 0.32f, f * 0.32f, w - f * 0.32f, h - f * 0.32f, line)
                line.strokeWidth = 0.2f * u
                c.drawRect(f * 0.62f, f * 0.62f, w - f * 0.62f, h - f * 0.62f, line)
            }
            Frame.THICK -> {
                val band = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRect(0f, 0f, w, h, Path.Direction.CW)
                    addRect(f, f, w - f, h - f, Path.Direction.CW)
                }
                c.drawPath(band, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = k.accent })
                line.color = k.bg
                line.strokeWidth = 0.3f * u
                c.drawRect(f * 0.8f, f * 0.8f, w - f * 0.8f, h - f * 0.8f, line)
            }
            Frame.NONE -> {}
        }
    }

    private fun drawStars(c: Canvas, k: Look) {
        val rnd = java.util.Random(7)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 90) {
            val x = rnd.nextFloat() * k.w
            val y = rnd.nextFloat() * k.h
            val rad = (0.12f + rnd.nextFloat() * 0.28f) * k.u
            p.color = ColorUtils.setAlphaComponent(k.text, 90 + rnd.nextInt(165))
            c.drawCircle(x, y, rad, p)
        }
    }

    private fun drawTape(c: Canvas, x: Float, y: Float, k: Look, angle: Float) {
        val u = k.u
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB0F2E6B8.toInt() }
        c.save()
        c.rotate(angle, x, y)
        c.drawRect(x - 7f * u, y - 2.2f * u, x + 7f * u, y + 2.2f * u, p)
        c.restore()
    }

    private fun leaf(c: Canvas, x: Float, y: Float, len: Float, deg: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        c.save()
        c.translate(x, y)
        c.rotate(deg)
        val path = Path().apply {
            moveTo(0f, 0f)
            quadTo(len * 0.5f, -len * 0.38f, len, 0f)
            quadTo(len * 0.5f, len * 0.38f, 0f, 0f)
        }
        c.drawPath(path, p)
        c.restore()
    }

    private fun branch(c: Canvas, x: Float, y: Float, deg: Float, len: Float, color: Int, color2: Int) {
        val rad = Math.toRadians(deg.toDouble())
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = len * 0.014f; this.color = color; strokeCap = Paint.Cap.ROUND }
        c.drawLine(x, y, x + dx * len, y + dy * len, stem)
        for (i in 1..6) {
            val t = i / 7f
            val px = x + dx * len * t
            val py = y + dy * len * t
            val ll = len * 0.2f * (1f - t * 0.4f)
            leaf(c, px, py, ll, deg - 55f, if (i % 2 == 0) color else color2)
            leaf(c, px, py, ll, deg + 55f, if (i % 2 == 0) color2 else color)
        }
        leaf(c, x + dx * len, y + dy * len, len * 0.17f, deg, color)
    }

    private fun drawDecorOverlay(c: Canvas, k: Look) {
        val u = k.u
        val w = k.w
        val h = k.h
        when (k.decor) {
            Decor.CORNERS -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.accent; strokeWidth = 0.4f * u; strokeCap = Paint.Cap.SQUARE }
                val o = 2.2f * u + (if (k.frame == Frame.NONE) 0f else 3f * u * k.p.borderWidth)
                val len = 8f * u
                c.drawLines(floatArrayOf(o, o, o + len, o, o, o, o, o + len), p)
                c.drawLines(floatArrayOf(w - o, o, w - o - len, o, w - o, o, w - o, o + len), p)
                c.drawLines(floatArrayOf(o, h - o, o + len, h - o, o, h - o, o, h - o - len), p)
                c.drawLines(floatArrayOf(w - o, h - o, w - o - len, h - o, w - o, h - o, w - o, h - o - len), p)
            }
            Decor.LEAVES -> {
                val c1 = ColorUtils.setAlphaComponent(k.accent, 230)
                val c2 = ColorUtils.blendARGB(k.accent, k.bg, 0.4f)
                val len = min(w, h) * 0.2f
                branch(c, 0f, 0f, 45f, len, c1, c2)
                branch(c, w, h, 225f, len, c1, c2)
            }
            Decor.STAMP -> {
                val r = k.layout.map
                val sw = 11f * u
                val sh = 13.5f * u
                val x1 = r.r - 2f * u
                val y0 = r.t + 2f * u
                val box = RectF(x1 - sw, y0, x1, y0 + sh)
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = k.paper }
                c.drawRect(box, fill)
                val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; color = k.accent; strokeWidth = 0.35f * u
                    pathEffect = DashPathEffect(floatArrayOf(0.8f * u, 0.8f * u), 0f)
                }
                c.drawRect(box, dash)
                val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = k.accent; strokeWidth = 0.3f * u }
                c.drawRect(RectF(box.left + 1.5f * u, box.top + 1.5f * u, box.right - 1.5f * u, box.bottom - 1.5f * u), inner)
                c.drawCircle(box.centerX(), box.centerY(), 2.2f * u, inner)
                c.drawCircle(box.left - 3.5f * u, box.centerY(), 3f * u, inner)
                c.drawLine(box.left - 8f * u, box.centerY() - 1f * u, box.left - 0.5f * u, box.centerY() - 1f * u, inner)
                c.drawLine(box.left - 8f * u, box.centerY() + 1f * u, box.left - 0.5f * u, box.centerY() + 1f * u, inner)
            }
            Decor.TAPE -> {
                if (k.t.arrangement != Arrangement.OVERLAY) {
                    val r = k.layout.map
                    drawTape(c, r.l + 3f * u, r.t + 1f * u, k, -35f)
                    drawTape(c, r.r - 3f * u, r.t + 1f * u, k, 35f)
                }
            }
            else -> {}
        }
    }
}

/** Renders a project at an exact pixel size. */
fun renderToBitmap(p: Project, map: MapData?, photos: PhotoSource, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    ArtworkRenderer.render(Canvas(bmp), Look(p, w.toFloat(), h.toFloat()), map, photos, vector = false, photoMax = max(w, h))
    return bmp
}
