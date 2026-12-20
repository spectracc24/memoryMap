package com.memorymap.app.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.memorymap.app.data.MarkerType
import com.memorymap.app.map.GeoMath
import com.memorymap.app.map.K
import com.memorymap.app.map.MapData
import com.memorymap.app.map.MapStyle
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Draws OpenStreetMap features as stylised vector art. Resolution independent. */
object MapRenderer {

    /**
     * @param area  the rectangle to fill (the caller has already clipped to the desired shape)
     * @param focus the rectangle whose centre is the map centre and whose short side spans 2*radius metres
     */
    fun draw(
        canvas: Canvas, area: RectF, focus: RectF, data: MapData?, style: MapStyle,
        centerLat: Double, centerLon: Double, radiusM: Double
    ) {
        val bgPaint = Paint()
        bgPaint.color = style.bg
        canvas.drawRect(area, bgPaint)
        if (data == null) return

        val side = min(focus.width(), focus.height())
        val scale = (side / (2.0 * radiusM)).toFloat()
        val (offE, offN) = GeoMath.offset(data.lat, data.lon, centerLat, centerLon)
        val cx = focus.centerX()
        val cy = focus.centerY()
        val ox = offE.toFloat()
        val oy = offN.toFloat()

        val paths = arrayOfNulls<Path>(K.COUNT)
        for (f in data.features) {
            val path = paths[f.kind] ?: Path().also { paths[f.kind] = it }
            val p = f.pts
            if (p.size < 4) continue
            path.moveTo(cx + (p[0] - ox) * scale, cy - (p[1] - oy) * scale)
            var i = 2
            while (i < p.size) {
                path.lineTo(cx + (p[i] - ox) * scale, cy - (p[i + 1] - oy) * scale)
                i += 2
            }
            if (K.isPolygon(f.kind)) path.close()
        }

        val u = side / 1000f
        val zoom = ((3000.0 / radiusM).pow(0.3)).coerceIn(0.75, 2.4).toFloat()
        val base = u * zoom * style.widthScale

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.FILL }
        fun polygon(kind: Int, color: Int) {
            val path = paths[kind] ?: return
            fill.color = color
            if (style.wash) {
                fill.alpha = 215
                canvas.drawPath(path, fill)
                canvas.save()
                canvas.translate(side * 0.004f, side * 0.003f)
                fill.color = ColorUtils.setAlphaComponent(color, 70)
                canvas.drawPath(path, fill)
                canvas.restore()
            } else {
                canvas.drawPath(path, fill)
            }
        }
        polygon(K.PARK, style.park)
        polygon(K.WOOD, style.wood)
        polygon(K.SAND, style.sand)
        polygon(K.WATER, style.water)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        fun line(kind: Int, color: Int, width: Float) {
            val path = paths[kind] ?: return
            stroke.color = color
            stroke.strokeWidth = width
            canvas.drawPath(path, stroke)
        }
        line(K.WATERWAY, style.water, 2.2f * base)
        line(K.COAST, style.coast, 1.4f * base)

        val widths = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 4.6f, 4.0f, 3.2f, 2.5f, 1.8f, 0.9f)
        val colors = IntArray(K.COUNT)
        colors[K.ROAD_MAJOR] = style.major
        colors[K.ROAD_PRIMARY] = style.major
        colors[K.ROAD_SECONDARY] = ColorUtils.blendARGB(style.major, style.minor, 0.3f)
        colors[K.ROAD_TERTIARY] = ColorUtils.blendARGB(style.major, style.minor, 0.6f)
        colors[K.ROAD_MINOR] = style.minor
        colors[K.ROAD_PATH] = ColorUtils.blendARGB(style.minor, style.bg, 0.35f)
        val order = intArrayOf(K.ROAD_PATH, K.ROAD_MINOR, K.ROAD_TERTIARY, K.ROAD_SECONDARY, K.ROAD_PRIMARY, K.ROAD_MAJOR)
        style.casing?.let { casing ->
            for (k in order) line(k, casing, widths[k] * base + 1.6f * base)
        }
        for (k in order) line(k, colors[k], widths[k] * base)
    }
}

object MarkerRenderer {

    fun heartPath(l: Float, t: Float, r: Float, b: Float): Path {
        val w = r - l
        val h = b - t
        return Path().apply {
            moveTo(l + w * 0.5f, t + h * 0.95f)
            cubicTo(l - w * 0.15f, t + h * 0.55f, l + w * 0.05f, t - h * 0.05f, l + w * 0.5f, t + h * 0.28f)
            cubicTo(l + w * 0.95f, t - h * 0.05f, r + w * 0.15f, t + h * 0.55f, l + w * 0.5f, t + h * 0.95f)
            close()
        }
    }

    /** The marker's anchor (pin tip / centre of the dot) is at (cx, cy). */
    fun draw(c: Canvas, type: MarkerType, cx: Float, cy: Float, size: Float, color: Int, ring: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = ring }
        when (type) {
            MarkerType.PIN -> {
                val r = size * 0.34f
                val hy = cy - size * 0.62f
                val tri = Path().apply {
                    moveTo(cx - r * 0.86f, hy + r * 0.5f)
                    lineTo(cx + r * 0.86f, hy + r * 0.5f)
                    lineTo(cx, cy)
                    close()
                }
                c.drawPath(tri, fill)
                c.drawCircle(cx, hy, r, fill)
                c.drawCircle(cx, hy, r * 0.4f, white)
            }
            MarkerType.HEART -> {
                val p = heartPath(cx - size * 0.45f, cy - size * 0.85f, cx + size * 0.45f, cy)
                c.drawPath(p, fill)
            }
            MarkerType.DOT -> {
                fill.alpha = 70
                c.drawCircle(cx, cy, size * 0.55f, fill)
                fill.alpha = 255
                c.drawCircle(cx, cy, size * 0.3f, white)
                c.drawCircle(cx, cy, size * 0.22f, fill)
            }
            MarkerType.STAR -> {
                val path = Path()
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) size * 0.55f else size * 0.24f
                    val ang = Math.toRadians(-90.0 + i * 36.0)
                    val x = cx + (rad * cos(ang)).toFloat()
                    val y = cy + (rad * sin(ang)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                c.drawPath(path, fill)
            }
        }
    }
}
