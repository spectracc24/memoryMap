package com.memorymap.app.render

import com.memorymap.app.data.Shape
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Plain rectangle (no Android dependency, so the layout engine can be unit-tested on the JVM). */
class Box(val l: Float, val t: Float, val r: Float, val b: Float) {
    val w: Float get() = r - l
    val h: Float get() = b - t
    val cx: Float get() = (l + r) / 2f
    val cy: Float get() = (t + b) / 2f
    fun inset(dx: Float, dy: Float) = Box(l + dx, t + dy, max(l + dx, r - dx), max(t + dy, b - dy))
    fun centeredSquare(): Box { val s = min(w, h); return Box(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2) }
}

class ContentInfo(
    val photoCount: Int, val hasCaptions: Boolean, val hasTitle: Boolean, val hasPlace: Boolean,
    val hasDate: Boolean, val hasStory: Boolean, val hasQuote: Boolean, val hasExtra: Boolean, val hasCoords: Boolean
)

class PhotoSlot(val box: Box, val rotation: Float)

class ArtLayout(
    val map: Box,          // the shape's bounding box (for full-bleed layouts: the whole canvas)
    val mapFocus: Box,     // the visible part of the map; the map centre / marker sit in its middle
    val mapShape: Shape,
    val mapRotation: Float,
    val panel: Box?,
    val title: Box,
    val photos: List<PhotoSlot>,
    val body: Box
)

/**
 * Computes where everything goes for ANY canvas size. Tall canvases stack the elements vertically;
 * square and wide canvases switch to a side-by-side layout, so exports are re-composed, not stretched.
 */
object LayoutEngine {

    fun compute(
        arr: Arrangement, shape: Shape, w: Float, h: Float, c: ContentInfo,
        spacing: Float, hInset: Float, vInset: Float, tilt: Boolean
    ): ArtLayout {
        val u = min(w, h) / 100f
        val m = 5.5f * u * spacing
        val g = 2.2f * u * spacing
        val side = w / h >= 0.85f
        val inner = Box(m + hInset, m + vInset, max(m + hInset + 1f, w - m - hInset), max(m + vInset + 1f, h - m - vInset))

        val tw = if (c.hasTitle || c.hasPlace) 0.14f else 0f
        val pw = if (c.photoCount > 0) (0.19f + (c.photoCount - 1).coerceAtLeast(0) * 0.032f + (if (c.hasCaptions) 0.04f else 0f)).coerceAtMost(0.38f) else 0f
        val anyBody = c.hasDate || c.hasStory || c.hasQuote || c.hasExtra || c.hasCoords
        val bw = if (!anyBody) 0f else 0.07f + (if (c.hasStory) 0.13f else 0f) + (if (c.hasQuote) 0.06f else 0f) + (if (c.hasExtra) 0.02f else 0f)

        if (arr == Arrangement.OVERLAY) return overlay(w, h, inner, g, u, side, tw, pw, bw, c)

        val rotations = floatArrayOf(-3f, 2.5f, -2f, 3f, -2.5f, 2f)
        val focusSource: Box
        val titleBox: Box
        val photoRegion: Box
        val bodyBox: Box

        if (!side) {
            val mw = max(0.42f, 1f - tw - pw - bw)
            val parts = stackBoxes(inner, g, listOf(tw, mw, pw, bw))
            titleBox = parts[0]; focusSource = parts[1]; photoRegion = parts[2]; bodyBox = parts[3]
        } else {
            val hasText = tw > 0f || pw > 0f || bw > 0f
            val frac = if (!hasText) 1f else if (w / h > 1.6f) 0.5f else 0.55f
            val mapRaw = Box(inner.l, inner.t, inner.l + inner.w * frac - (if (hasText) g else 0f), inner.b)
            val col = Box(mapRaw.r + g * 1.5f, inner.t, max(mapRaw.r + g * 1.5f, inner.r), inner.b)
            val tw2 = if (tw > 0f) 0.2f else 0f
            val pw2 = if (pw > 0f) 0.42f else 0f
            val bw2 = if (bw > 0f) max(0.3f, 1f - tw2 - pw2) else 0f
            val parts = stackBoxes(col, g, listOf(tw2, pw2, bw2))
            titleBox = parts[0]; photoRegion = parts[1]; bodyBox = parts[2]
            focusSource = mapRaw
        }

        var box = fit(focusSource, shape)
        var rotation = 0f
        if (tilt) { box = box.inset(1.5f * u, 1.5f * u); rotation = -1.8f }
        val slots = gridSlots(photoRegion, c.photoCount, g).mapIndexed { i, b ->
            PhotoSlot(b, if (tilt) rotations[i % rotations.size] else 0f)
        }
        return ArtLayout(box, box, shape, rotation, null, titleBox, slots, bodyBox)
    }

    private fun overlay(w: Float, h: Float, inner: Box, g: Float, u: Float, side: Boolean, tw: Float, pw: Float, bw: Float, c: ContentInfo): ArtLayout {
        val full = Box(0f, 0f, w, h)
        val s = tw + pw + bw
        val panel: Box
        val focus: Box
        if (s <= 0f) {
            panel = Box(inner.l, inner.b, inner.r, inner.b)
            focus = full
        } else if (!side) {
            val ph = inner.h * min(0.55f, 0.08f + s * 0.6f)
            panel = Box(inner.l, inner.b - ph, inner.r, inner.b)
            focus = Box(0f, 0f, w, max(1f, panel.t - g))
        } else {
            val pwid = inner.w * 0.42f
            panel = Box(inner.l, inner.t, inner.l + pwid, inner.b)
            focus = Box(panel.r + g, 0f, max(panel.r + g + 1f, w), h)
        }
        val content = panel.inset(2.4f * u, 2.4f * u)
        val parts = stackBoxes(content, g, listOf(tw, pw, bw))
        val slots = gridSlots(parts[1], c.photoCount, g).map { PhotoSlot(it, 0f) }
        return ArtLayout(full, focus, Shape.RECT, 0f, if (s <= 0f) null else panel, parts[0], slots, parts[2])
    }

    private fun fit(region: Box, shape: Shape): Box = when (shape) {
        Shape.CIRCLE, Shape.HEART -> region.centeredSquare()
        Shape.ARCH -> {
            val ww = min(region.w, region.h * 0.85f)
            Box(region.cx - ww / 2, region.t, region.cx + ww / 2, region.b)
        }
        else -> region
    }

    /** Splits a column into vertical bands by weight. A weight of 0 yields an empty band. */
    fun stackBoxes(r: Box, gap: Float, weights: List<Float>): List<Box> {
        val active = weights.count { it > 0f }
        val total = weights.sum()
        if (total <= 0f) return weights.map { Box(r.l, r.t, r.r, r.t) }
        val avail = max(0f, r.h - gap * max(0, active - 1))
        var y = r.t
        return weights.map { wt ->
            if (wt <= 0f) Box(r.l, y, r.r, y)
            else {
                val hh = avail * wt / total
                val b = Box(r.l, y, r.r, y + hh)
                y += hh + gap
                b
            }
        }
    }

    /** Arranges n photo cells inside a region using whichever row count gives the largest cells. */
    fun gridSlots(r: Box, n: Int, g: Float): List<Box> {
        if (n <= 0 || r.w <= 1f || r.h <= 1f) return emptyList()
        var best: List<Box> = emptyList()
        var bestScore = -1f
        for (rows in 1..min(3, n)) {
            val cols = ceil(n / rows.toFloat()).toInt()
            var cw = (r.w - g * (cols - 1)) / cols
            var ch = (r.h - g * (rows - 1)) / rows
            if (cw <= 0f || ch <= 0f) continue
            if (cw > ch * 1.45f) cw = ch * 1.45f else if (ch > cw * 1.45f) ch = cw * 1.45f
            val score = cw * ch
            if (score > bestScore) {
                bestScore = score
                val totalH = rows * ch + g * (rows - 1)
                val list = ArrayList<Box>()
                for (i in 0 until n) {
                    val row = i / cols
                    val col = i % cols
                    val inRow = min(cols, n - row * cols)
                    val rowW = inRow * cw + g * (inRow - 1)
                    val x0 = r.cx - rowW / 2f + col * (cw + g)
                    val y0 = r.cy - totalH / 2f + row * (ch + g)
                    list.add(Box(x0, y0, x0 + cw, y0 + ch))
                }
                best = list
            }
        }
        return best
    }
}
