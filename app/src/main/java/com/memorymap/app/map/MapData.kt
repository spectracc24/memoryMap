package com.memorymap.app.map

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.max

/** Feature kinds. Kinds <= WATER are filled polygons, the rest are lines. */
object K {
    const val PARK = 0
    const val WOOD = 1
    const val SAND = 2
    const val WATER = 3
    const val WATERWAY = 4
    const val COAST = 5
    const val ROAD_MAJOR = 6
    const val ROAD_PRIMARY = 7
    const val ROAD_SECONDARY = 8
    const val ROAD_TERTIARY = 9
    const val ROAD_MINOR = 10
    const val ROAD_PATH = 11
    const val COUNT = 12
    fun isPolygon(kind: Int) = kind <= WATER
}

/** pts = x0,y0,x1,y1,... in metres (east, north) relative to the MapData centre. */
class MapFeature(val kind: Int, val pts: FloatArray)

class MapData(val lat: Double, val lon: Double, val half: Float, val features: List<MapFeature>) {

    /**
     * True if this data covers a map centred on (clat, clon) with the given radius and is not
     * so much larger than needed that a closer, more detailed fetch would look better.
     */
    fun satisfies(clat: Double, clon: Double, radius: Double): Boolean {
        val (dx, dy) = GeoMath.offset(lat, lon, clat, clon)
        val covered = max(abs(dx), abs(dy)) + radius * 1.9 <= half * 1.001
        val detailOk = half <= radius * 3.6 || half <= 1300.0
        return covered && detailOk
    }

    fun write(out: DataOutputStream) {
        out.writeInt(MAGIC)
        out.writeInt(1)
        out.writeDouble(lat)
        out.writeDouble(lon)
        out.writeFloat(half)
        out.writeInt(features.size)
        for (f in features) {
            out.writeByte(f.kind)
            out.writeInt(f.pts.size)
            for (v in f.pts) out.writeFloat(v)
        }
    }

    companion object {
        private const val MAGIC = 0x4D4D4150

        fun read(inp: DataInputStream): MapData {
            require(inp.readInt() == MAGIC) { "bad map file" }
            inp.readInt() // version
            val lat = inp.readDouble()
            val lon = inp.readDouble()
            val half = inp.readFloat()
            val n = inp.readInt()
            val list = ArrayList<MapFeature>(n)
            for (i in 0 until n) {
                val kind = inp.readByte().toInt()
                val len = inp.readInt()
                val pts = FloatArray(len)
                for (j in 0 until len) pts[j] = inp.readFloat()
                list.add(MapFeature(kind, pts))
            }
            return MapData(lat, lon, half, list)
        }
    }
}
