package com.memorymap.app.map

import org.json.JSONArray
import org.json.JSONObject

/** Turns an Overpass "out geom" JSON response into compact MapData. */
object OverpassParser {

    fun parse(json: String, lat: Double, lon: Double, half: Float): MapData {
        val root = JSONObject(json)
        val els = root.optJSONArray("elements") ?: JSONArray()
        val mLon = GeoMath.mPerDegLon(lat)
        val out = ArrayList<MapFeature>()
        for (i in 0 until els.length()) {
            val el = els.optJSONObject(i) ?: continue
            val tags = el.optJSONObject("tags") ?: continue
            val kind = classify(tags) ?: continue
            val minLen = if (K.isPolygon(kind)) 6 else 4
            when (el.optString("type")) {
                "way" -> {
                    val g = el.optJSONArray("geometry") ?: continue
                    val f = toPts(g, lat, lon, mLon)
                    if (f.size >= minLen) out.add(MapFeature(kind, f))
                }
                "relation" -> {
                    if (!K.isPolygon(kind)) continue
                    val members = el.optJSONArray("members") ?: continue
                    val segs = ArrayList<MutableList<DoubleArray>>()
                    for (m in 0 until members.length()) {
                        val mem = members.optJSONObject(m) ?: continue
                        if (mem.optString("role") != "outer" || mem.optString("type") != "way") continue
                        val g = mem.optJSONArray("geometry") ?: continue
                        val seg = ArrayList<DoubleArray>()
                        for (j in 0 until g.length()) {
                            val p = g.getJSONObject(j)
                            seg.add(doubleArrayOf(p.getDouble("lat"), p.getDouble("lon")))
                        }
                        if (seg.size >= 2) segs.add(seg)
                    }
                    for (ring in assemble(segs)) {
                        val f = FloatArray(ring.size * 2)
                        for ((idx, pt) in ring.withIndex()) {
                            f[idx * 2] = ((pt[1] - lon) * mLon).toFloat()
                            f[idx * 2 + 1] = ((pt[0] - lat) * GeoMath.M_PER_DEG_LAT).toFloat()
                        }
                        if (f.size >= minLen) out.add(MapFeature(kind, f))
                    }
                }
            }
        }
        return MapData(lat, lon, half, out)
    }

    private fun toPts(g: JSONArray, lat: Double, lon: Double, mLon: Double): FloatArray {
        val f = FloatArray(g.length() * 2)
        for (j in 0 until g.length()) {
            val p = g.getJSONObject(j)
            f[j * 2] = ((p.getDouble("lon") - lon) * mLon).toFloat()
            f[j * 2 + 1] = ((p.getDouble("lat") - lat) * GeoMath.M_PER_DEG_LAT).toFloat()
        }
        return f
    }

    private fun same(a: DoubleArray, b: DoubleArray) = a[0] == b[0] && a[1] == b[1]

    /** Joins open way segments end-to-end into rings. Segments that cannot be closed are kept as they are. */
    internal fun assemble(input: List<MutableList<DoubleArray>>): List<List<DoubleArray>> {
        val pool = ArrayList(input)
        val rings = ArrayList<List<DoubleArray>>()
        while (pool.isNotEmpty()) {
            val cur = pool.removeAt(0)
            var progress = true
            while (progress && !same(cur.first(), cur.last())) {
                progress = false
                for (i in pool.indices) {
                    val s = pool[i]
                    if (same(cur.last(), s.first())) {
                        cur.addAll(s.drop(1)); pool.removeAt(i); progress = true; break
                    } else if (same(cur.last(), s.last())) {
                        cur.addAll(s.reversed().drop(1)); pool.removeAt(i); progress = true; break
                    }
                }
            }
            rings.add(cur)
        }
        return rings
    }

    private fun classify(t: JSONObject): Int? {
        val hw = t.optString("highway")
        if (hw.isNotEmpty()) {
            return when (hw.removeSuffix("_link")) {
                "motorway", "trunk" -> K.ROAD_MAJOR
                "primary" -> K.ROAD_PRIMARY
                "secondary" -> K.ROAD_SECONDARY
                "tertiary" -> K.ROAD_TERTIARY
                "unclassified", "residential", "living_street", "pedestrian" -> K.ROAD_MINOR
                "service", "footway", "path", "cycleway", "track" -> K.ROAD_PATH
                else -> null
            }
        }
        val ww = t.optString("waterway")
        if (ww.isNotEmpty()) {
            return when (ww) {
                "riverbank" -> K.WATER
                "river", "canal", "stream" -> K.WATERWAY
                else -> null
            }
        }
        when (t.optString("natural")) {
            "water" -> return K.WATER
            "coastline" -> return K.COAST
            "wood", "scrub" -> return K.WOOD
            "beach" -> return K.SAND
            "wetland", "grassland", "heath" -> return K.PARK
        }
        when (t.optString("landuse")) {
            "forest" -> return K.WOOD
            "reservoir", "basin" -> return K.WATER
            "grass", "meadow", "recreation_ground", "village_green", "cemetery" -> return K.PARK
        }
        when (t.optString("leisure")) {
            "park", "garden", "nature_reserve", "golf_course" -> return K.PARK
        }
        return null
    }
}
