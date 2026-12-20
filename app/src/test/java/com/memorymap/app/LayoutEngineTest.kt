package com.memorymap.app

import com.memorymap.app.data.Shape
import com.memorymap.app.render.Arrangement
import com.memorymap.app.render.Box
import com.memorymap.app.render.ContentInfo
import com.memorymap.app.render.LayoutEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutEngineTest {
    private val sizes = listOf(1080f to 1080f, 1080f to 1350f, 1080f to 1920f, 1200f to 630f, 1920f to 1080f, 3840f to 2160f, 2480f to 3508f)

    private fun inside(b: Box, w: Float, h: Float) {
        assertTrue("box $b out of canvas", b.l >= -1f && b.t >= -1f && b.r <= w + 1f && b.b <= h + 1f)
        assertTrue("negative size", b.w >= 0f && b.h >= 0f)
    }

    @Test
    fun everythingStaysInsideTheCanvasForEverySizeAndArrangement() {
        val full = ContentInfo(6, true, true, true, true, true, true, true, true)
        val bare = ContentInfo(0, false, false, false, false, false, false, false, false)
        for ((w, h) in sizes) for (arr in Arrangement.values()) for (c in listOf(full, bare)) for (shape in Shape.values()) {
            val l = LayoutEngine.compute(arr, shape, w, h, c, 1f, 20f, 20f, arr == Arrangement.SCRAP)
            inside(l.map, w, h); inside(l.mapFocus, w, h); inside(l.title, w, h); inside(l.body, w, h)
            l.photos.forEach { inside(it.box, w, h) }
            l.panel?.let { inside(it, w, h) }
            assertEquals(c.photoCount, l.photos.size)
        }
    }

    @Test
    fun squareAndWideCanvasesUseSideBySideLayout() {
        val c = ContentInfo(2, false, true, true, true, true, false, false, true)
        val wide = LayoutEngine.compute(Arrangement.STACK, Shape.RECT, 1920f, 1080f, c, 1f, 0f, 0f, false)
        assertTrue("map should be left of the text", wide.map.r <= wide.title.l + 1f)
        val tall = LayoutEngine.compute(Arrangement.STACK, Shape.RECT, 1080f, 1920f, c, 1f, 0f, 0f, false)
        assertTrue("map should be above the text", tall.map.b <= tall.body.t + 1f)
    }

    @Test
    fun photoGridKeepsCellsInsideRegion() {
        val region = Box(0f, 0f, 500f, 200f)
        for (n in 1..6) {
            val cells = LayoutEngine.gridSlots(region, n, 10f)
            assertEquals(n, cells.size)
            cells.forEach { assertTrue(it.l >= -0.5f && it.r <= 500.5f && it.t >= -0.5f && it.b <= 200.5f) }
        }
    }
}
