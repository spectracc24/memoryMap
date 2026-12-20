package com.memorymap.app

import com.memorymap.app.map.GeoMath
import com.memorymap.app.map.K
import com.memorymap.app.map.MapData
import com.memorymap.app.map.MapFeature
import com.memorymap.app.map.MapService
import com.memorymap.app.map.OverpassParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

class MapDataTest {
    @Test
    fun binaryRoundTrip() {
        val data = MapData(-6.2, 106.8, 3000f, listOf(MapFeature(K.WATER, floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f)), MapFeature(K.ROAD_MINOR, floatArrayOf(1f, 2f, 3f, 4f))))
        val bos = ByteArrayOutputStream()
        DataOutputStream(bos).use { data.write(it) }
        val back = MapData.read(DataInputStream(ByteArrayInputStream(bos.toByteArray())))
        assertEquals(2, back.features.size)
        assertEquals(K.WATER, back.features[0].kind)
        assertEquals(3000f, back.half, 0f)
        assertEquals(-6.2, back.lat, 0.0)
    }

    @Test
    fun satisfiesChecksCoverageAndDetail() {
        val d = MapData(0.0, 0.0, 3000f, emptyList())
        assertTrue(d.satisfies(0.0, 0.0, 1500.0))
        assertFalse("too zoomed out for this data", d.satisfies(0.0, 0.0, 3000.0))
        assertFalse("moved outside the fetched area", d.satisfies(0.05, 0.0, 1500.0))
        assertFalse("much more detail wanted", d.satisfies(0.0, 0.0, 300.0))
    }

    @Test
    fun geoOffsetAndMoveAreInverse() {
        val (la, lo) = GeoMath.move(-6.2, 106.8, 500.0, -300.0)
        val (e, n) = GeoMath.offset(-6.2, 106.8, la, lo)
        assertEquals(500.0, e, 0.5)
        assertEquals(-300.0, n, 0.5)
    }

    @Test
    fun parsesWaysAndJoinsRelationRings() {
        val json = """
        {"elements":[
          {"type":"way","tags":{"highway":"residential"},"geometry":[{"lat":0.0,"lon":0.0},{"lat":0.001,"lon":0.001}]},
          {"type":"way","tags":{"shop":"bakery"},"geometry":[{"lat":0.0,"lon":0.0},{"lat":0.001,"lon":0.001}]},
          {"type":"relation","tags":{"natural":"water"},"members":[
            {"type":"way","role":"outer","geometry":[{"lat":0.0,"lon":0.0},{"lat":0.0,"lon":0.001},{"lat":0.001,"lon":0.001}]},
            {"type":"way","role":"outer","geometry":[{"lat":0.001,"lon":0.001},{"lat":0.001,"lon":0.0},{"lat":0.0,"lon":0.0}]}
          ]}
        ]}
        """.trimIndent()
        val d = OverpassParser.parse(json, 0.0, 0.0, 1000f)
        assertEquals(2, d.features.size) // untagged-for-us shop ignored; relation joined into one ring
        assertEquals(K.ROAD_MINOR, d.features[0].kind)
        assertEquals(K.WATER, d.features[1].kind)
        assertEquals(5 * 2, d.features[1].pts.size) // 4 corners + the closing point
    }

    @Test
    fun queryContainsBoundingBoxWithoutScientificNotation() {
        val q = MapService.buildQuery(0.0001, 0.0001, 600.0)
        assertFalse(q.contains("E-"))
        assertTrue(q.contains("out geom;"))
    }
}
