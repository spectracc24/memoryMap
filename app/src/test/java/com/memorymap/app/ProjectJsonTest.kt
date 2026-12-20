package com.memorymap.app

import com.memorymap.app.data.Decor
import com.memorymap.app.data.MarkerType
import com.memorymap.app.data.PhotoItem
import com.memorymap.app.data.Project
import com.memorymap.app.data.Shape
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectJsonTest {
    @Test
    fun roundTripKeepsEverything() {
        val p = Project(
            id = "abc", name = "Bali", createdAt = 1L, updatedAt = 2L, lat = -8.4095, lon = 115.1889, radiusM = 2500.0,
            placeName = "Ubud", templateId = "romantic", mapStyleId = "vintage", mapBg = 0xFF112233.toInt(),
            marker = MarkerType.HEART, title = "Where We First Met", story = "Line 1\nLine 2", dateStart = "2025-12-01",
            photos = listOf(PhotoItem(id = "p1", file = "a.jpg", caption = "Sunset", zoom = 1.5f, rotation = 10f, filter = "warm")),
            decor = Decor.STARS, mapShape = Shape.HEART, align = 2, presetId = "a4", exportFormat = "pdf"
        )
        val back = Project.fromJson(JSONObject(p.toJson().toString()))
        assertEquals(p, back)
    }

    @Test
    fun missingOverridesStayNull() {
        val p = Project(id = "x", name = "n", createdAt = 0, updatedAt = 0, lat = 1.0, lon = 2.0)
        val back = Project.fromJson(JSONObject(p.toJson().toString()))
        assertNull(back.frame)
        assertNull(back.bgColor)
        assertNull(back.mapStyleId)
    }

    @Test
    fun forTemplateClearsOverridesButKeepsContent() {
        val p = Project(id = "x", name = "n", createdAt = 0, updatedAt = 0, lat = 1.0, lon = 2.0, title = "Hi", bgColor = 5, decor = Decor.TAPE)
        val t = p.forTemplate("cinematic")
        assertEquals("cinematic", t.templateId)
        assertEquals("Hi", t.title)
        assertNull(t.bgColor)
        assertNull(t.decor)
    }
}
