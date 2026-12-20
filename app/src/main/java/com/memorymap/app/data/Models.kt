package com.memorymap.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class Shape { RECT, ROUNDED, CIRCLE, ARCH, HEART, POLAROID }
enum class MarkerType { PIN, HEART, DOT, STAR }
enum class Frame { NONE, THIN, DOUBLE, THICK }
enum class Decor { NONE, CORNERS, STARS, LEAVES, TAPE, STAMP, BARS }

data class PhotoItem(
    val id: String = UUID.randomUUID().toString(),
    val file: String,
    val caption: String = "",
    val zoom: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotation: Float = 0f,
    val brightness: Float = 0f,
    val filter: String = "none",
    val harmonize: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("file", file); put("caption", caption)
        put("zoom", zoom.toDouble()); put("offsetX", offsetX.toDouble()); put("offsetY", offsetY.toDouble())
        put("rotation", rotation.toDouble()); put("brightness", brightness.toDouble()); put("filter", filter); put("harmonize", harmonize)
    }

    companion object {
        fun fromJson(o: JSONObject) = PhotoItem(
            id = o.optString("id", UUID.randomUUID().toString()),
            file = o.getString("file"),
            caption = o.optString("caption", ""),
            zoom = o.optDouble("zoom", 1.0).toFloat(),
            offsetX = o.optDouble("offsetX", 0.0).toFloat(),
            offsetY = o.optDouble("offsetY", 0.0).toFloat(),
            rotation = o.optDouble("rotation", 0.0).toFloat(),
            brightness = o.optDouble("brightness", 0.0).toFloat(),
            filter = o.optString("filter", "none"),
            harmonize = o.optBoolean("harmonize", false)
        )
    }
}

/**
 * A saved memory. Properties that are nullable are "overrides": null means "use the template's value".
 */
data class Project(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lat: Double,
    val lon: Double,
    val radiusM: Double = 1500.0,
    val placeName: String = "",
    val templateId: String = "travel",
    // map
    val mapStyleId: String? = null,
    val mapBg: Int? = null,
    val mapWater: Int? = null,
    val mapPark: Int? = null,
    val mapRoad: Int? = null,
    val showMarker: Boolean = true,
    val marker: MarkerType = MarkerType.PIN,
    val showCredit: Boolean = true,
    // content
    val title: String = "",
    val story: String = "",
    val quote: String = "",
    val extra: String = "",
    val dateStart: String = "",
    val dateEnd: String = "",
    val showPlace: Boolean = true,
    val showCoords: Boolean = true,
    val photos: List<PhotoItem> = emptyList(),
    // design overrides
    val bgColor: Int? = null,
    val textColor: Int? = null,
    val accentColor: Int? = null,
    val titleFont: String? = null,
    val bodyFont: String? = null,
    val align: Int? = null,
    val frame: Frame? = null,
    val decor: Decor? = null,
    val photoShape: Shape? = null,
    val mapShape: Shape? = null,
    val borderWidth: Float = 1f,
    val spacing: Float = 1f,
    // export preferences
    val presetId: String = "ig_portrait",
    val exportFormat: String = "png",
    val customW: Int = 2000,
    val customH: Int = 3000
) {
    /** Same content, but with every design override cleared so the template's own look shows. */
    fun forTemplate(tid: String): Project = copy(
        templateId = tid, mapStyleId = null, mapBg = null, mapWater = null, mapPark = null, mapRoad = null,
        bgColor = null, textColor = null, accentColor = null, titleFont = null, bodyFont = null,
        align = null, frame = null, decor = null, photoShape = null, mapShape = null
    )

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("version", 1)
        o.put("id", id); o.put("name", name); o.put("createdAt", createdAt); o.put("updatedAt", updatedAt)
        o.put("lat", lat); o.put("lon", lon); o.put("radiusM", radiusM); o.put("placeName", placeName)
        o.put("templateId", templateId)
        mapStyleId?.let { o.put("mapStyleId", it) }
        mapBg?.let { o.put("mapBg", it) }
        mapWater?.let { o.put("mapWater", it) }
        mapPark?.let { o.put("mapPark", it) }
        mapRoad?.let { o.put("mapRoad", it) }
        o.put("showMarker", showMarker); o.put("marker", marker.name); o.put("showCredit", showCredit)
        o.put("title", title); o.put("story", story); o.put("quote", quote); o.put("extra", extra)
        o.put("dateStart", dateStart); o.put("dateEnd", dateEnd)
        o.put("showPlace", showPlace); o.put("showCoords", showCoords)
        val arr = JSONArray()
        photos.forEach { arr.put(it.toJson()) }
        o.put("photos", arr)
        bgColor?.let { o.put("bgColor", it) }
        textColor?.let { o.put("textColor", it) }
        accentColor?.let { o.put("accentColor", it) }
        titleFont?.let { o.put("titleFont", it) }
        bodyFont?.let { o.put("bodyFont", it) }
        align?.let { o.put("align", it) }
        frame?.let { o.put("frame", it.name) }
        decor?.let { o.put("decor", it.name) }
        photoShape?.let { o.put("photoShape", it.name) }
        mapShape?.let { o.put("mapShape", it.name) }
        o.put("borderWidth", borderWidth.toDouble()); o.put("spacing", spacing.toDouble())
        o.put("presetId", presetId); o.put("exportFormat", exportFormat)
        o.put("customW", customW); o.put("customH", customH)
        return o
    }

    companion object {
        private fun JSONObject.intOrNull(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null
        private fun JSONObject.strOrNull(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null
        private inline fun <reified E : Enum<E>> JSONObject.enumOrNull(k: String): E? =
            strOrNull(k)?.let { n -> runCatching { enumValueOf<E>(n) }.getOrNull() }

        fun fromJson(o: JSONObject): Project {
            val photoArr = o.optJSONArray("photos")
            val photos = if (photoArr == null) emptyList() else (0 until photoArr.length()).map { PhotoItem.fromJson(photoArr.getJSONObject(it)) }
            return Project(
                id = o.getString("id"),
                name = o.optString("name", ""),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt"),
                lat = o.getDouble("lat"),
                lon = o.getDouble("lon"),
                radiusM = o.optDouble("radiusM", 1500.0),
                placeName = o.optString("placeName", ""),
                templateId = o.optString("templateId", "travel"),
                mapStyleId = o.strOrNull("mapStyleId"),
                mapBg = o.intOrNull("mapBg"), mapWater = o.intOrNull("mapWater"),
                mapPark = o.intOrNull("mapPark"), mapRoad = o.intOrNull("mapRoad"),
                showMarker = o.optBoolean("showMarker", true),
                marker = o.enumOrNull<MarkerType>("marker") ?: MarkerType.PIN,
                showCredit = o.optBoolean("showCredit", true),
                title = o.optString("title", ""), story = o.optString("story", ""),
                quote = o.optString("quote", ""), extra = o.optString("extra", ""),
                dateStart = o.optString("dateStart", ""), dateEnd = o.optString("dateEnd", ""),
                showPlace = o.optBoolean("showPlace", true), showCoords = o.optBoolean("showCoords", true),
                photos = photos,
                bgColor = o.intOrNull("bgColor"), textColor = o.intOrNull("textColor"), accentColor = o.intOrNull("accentColor"),
                titleFont = o.strOrNull("titleFont"), bodyFont = o.strOrNull("bodyFont"),
                align = o.intOrNull("align"),
                frame = o.enumOrNull<Frame>("frame"), decor = o.enumOrNull<Decor>("decor"),
                photoShape = o.enumOrNull<Shape>("photoShape"), mapShape = o.enumOrNull<Shape>("mapShape"),
                borderWidth = o.optDouble("borderWidth", 1.0).toFloat(),
                spacing = o.optDouble("spacing", 1.0).toFloat(),
                presetId = o.optString("presetId", "ig_portrait"),
                exportFormat = o.optString("exportFormat", "png"),
                customW = o.optInt("customW", 2000), customH = o.optInt("customH", 3000)
            )
        }
    }
}
