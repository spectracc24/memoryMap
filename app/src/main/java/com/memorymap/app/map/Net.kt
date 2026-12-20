package com.memorymap.app.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import kotlin.math.cos

object NetConfig {
    /**
     * The OpenStreetMap Foundation's Nominatim and the public Overpass servers require an identifying
     * User-Agent. EDIT THE URL BELOW to point at your own repository or a contact page.
     */
    const val USER_AGENT = "MemoryMap-Android/1.0 (+https://github.com/spectracc24/memoryMap)"
    val overpassEndpoints = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )
    const val NOMINATIM = "https://nominatim.openstreetmap.org"
}

class MapException(val kind: Kind, message: String? = null) : Exception(message) {
    enum class Kind { OFFLINE, TIMEOUT, BUSY, SERVER, PARSE, TOO_BIG, NOT_FOUND }
}

object Http {
    fun get(url: String): String = request(url, null, 25000)

    fun post(url: String, form: String): String = request(url, form, 90000)

    private fun request(url: String, body: String?, readTimeout: Int): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = readTimeout
            conn.setRequestProperty("User-Agent", NetConfig.USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            if (code == 429 || code == 503 || code == 504) throw MapException(MapException.Kind.BUSY, "HTTP $code")
            if (code !in 200..299) throw MapException(MapException.Kind.SERVER, "HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: UnknownHostException) {
            throw MapException(MapException.Kind.OFFLINE)
        } catch (e: ConnectException) {
            throw MapException(MapException.Kind.OFFLINE)
        } catch (e: SocketTimeoutException) {
            throw MapException(MapException.Kind.TIMEOUT)
        } catch (e: IOException) {
            throw MapException(MapException.Kind.SERVER, e.message)
        } finally {
            conn.disconnect()
        }
    }
}

object MapService {
    /** Downloads OpenStreetMap features around a point. Only the area bounds are sent to the server. */
    suspend fun fetch(lat: Double, lon: Double, radius: Double): MapData = withContext(Dispatchers.IO) {
        val half = (radius * 2.0).coerceIn(600.0, 30000.0)
        val query = buildQuery(lat, lon, half)
        var last: MapException? = null
        for (endpoint in NetConfig.overpassEndpoints) {
            try {
                val body = Http.post(endpoint, "data=" + URLEncoder.encode(query, "UTF-8"))
                return@withContext OverpassParser.parse(body, lat, lon, half.toFloat())
            } catch (e: MapException) {
                last = e
                if (e.kind == MapException.Kind.OFFLINE) break
            } catch (e: JSONException) {
                last = MapException(MapException.Kind.PARSE, e.message)
            } catch (e: OutOfMemoryError) {
                last = MapException(MapException.Kind.TOO_BIG)
                break
            }
        }
        throw last ?: MapException(MapException.Kind.SERVER)
    }

    internal fun buildQuery(lat: Double, lon: Double, half: Double): String {
        val dLat = half / GeoMath.M_PER_DEG_LAT
        val dLon = half / (111320.0 * cos(Math.toRadians(lat)))
        val bbox = String.format(java.util.Locale.US, "%.6f,%.6f,%.6f,%.6f", lat - dLat, lon - dLon, lat + dLat, lon + dLon)
        val roads = when {
            half <= 1500 -> "motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|pedestrian|service|footway|path|cycleway|track"
            half <= 5000 -> "motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|pedestrian"
            half <= 12000 -> "motorway|trunk|primary|secondary|tertiary"
            else -> "motorway|trunk|primary|secondary"
        }
        val waterways = if (half <= 3000) "river|canal|stream|riverbank" else "river|canal|riverbank"
        val natural = if (half <= 8000) "water|coastline|wood|scrub|beach|wetland|grassland" else "water|coastline|wood|beach"
        val landuse = if (half <= 8000) "forest|reservoir|basin|grass|meadow|recreation_ground|village_green|cemetery" else "forest|reservoir"
        val leisure = if (half <= 8000) "park|garden|nature_reserve|golf_course" else "park|nature_reserve"
        return """
            [out:json][timeout:60];
            (
              way["highway"~"^($roads)(_link)?$"]($bbox);
              way["waterway"~"^($waterways)$"]($bbox);
              way["natural"~"^($natural)$"]($bbox);
              way["landuse"~"^($landuse)$"]($bbox);
              way["leisure"~"^($leisure)$"]($bbox);
              relation["natural"~"^(water|wood)$"]($bbox);
              relation["landuse"~"^(forest|reservoir)$"]($bbox);
              relation["leisure"~"^(park|nature_reserve)$"]($bbox);
            );
            out geom;
        """.trimIndent()
    }
}

data class PlaceResult(val name: String, val display: String, val lat: Double, val lon: Double)

/** Place search via OSM Nominatim. Called only when the user explicitly searches (never while typing). */
object Geocoder {
    private var lastCall = 0L

    @Synchronized
    private fun throttle() {
        val wait = 1100L - (System.currentTimeMillis() - lastCall)
        if (wait > 0) Thread.sleep(wait)
        lastCall = System.currentTimeMillis()
    }

    suspend fun search(query: String, lang: String): List<PlaceResult> = withContext(Dispatchers.IO) {
        throttle()
        val url = NetConfig.NOMINATIM + "/search?format=jsonv2&limit=6&accept-language=" + lang +
            "&q=" + URLEncoder.encode(query, "UTF-8")
        val arr = try { JSONArray(Http.get(url)) } catch (e: JSONException) { throw MapException(MapException.Kind.PARSE) }
        val list = ArrayList<PlaceResult>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val display = o.optString("display_name")
            val name = o.optString("name").ifBlank { display.substringBefore(",") }
            val la = o.optString("lat").toDoubleOrNull() ?: continue
            val lo = o.optString("lon").toDoubleOrNull() ?: continue
            list.add(PlaceResult(name, display, la, lo))
        }
        list
    }

    suspend fun reverse(lat: Double, lon: Double, lang: String): String? = withContext(Dispatchers.IO) {
        try {
            throttle()
            val url = NetConfig.NOMINATIM + "/reverse?format=jsonv2&zoom=16&accept-language=" + lang + "&lat=" + lat + "&lon=" + lon
            val o = JSONObject(Http.get(url))
            val name = o.optString("name")
            if (name.isNotBlank()) name else o.optString("display_name").split(",").take(2).joinToString(",").trim().ifBlank { null }
        } catch (e: Exception) {
            null
        }
    }
}
