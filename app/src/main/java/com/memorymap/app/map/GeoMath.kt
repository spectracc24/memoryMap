package com.memorymap.app.map

import kotlin.math.cos

object GeoMath {
    const val M_PER_DEG_LAT = 110540.0

    fun mPerDegLon(lat: Double): Double = 111320.0 * cos(Math.toRadians(lat))

    /** (east, north) offset in metres of (lat, lon) from (lat0, lon0). Accurate enough at city scale. */
    fun offset(lat0: Double, lon0: Double, lat: Double, lon: Double): Pair<Double, Double> =
        Pair((lon - lon0) * mPerDegLon(lat0), (lat - lat0) * M_PER_DEG_LAT)

    fun move(lat: Double, lon: Double, east: Double, north: Double): Pair<Double, Double> {
        val newLat = (lat + north / M_PER_DEG_LAT).coerceIn(-85.0, 85.0)
        var newLon = lon + east / mPerDegLon(lat)
        if (newLon > 180.0) newLon -= 360.0
        if (newLon < -180.0) newLon += 360.0
        return Pair(newLat, newLon)
    }

    fun formatCoords(lat: Double, lon: Double): String {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lon >= 0) "E" else "W"
        return String.format(java.util.Locale.US, "%.4f° %s, %.4f° %s", kotlin.math.abs(lat), ns, kotlin.math.abs(lon), ew)
    }
}
