package com.memorymap.app.map

import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import com.memorymap.app.R
import com.memorymap.app.data.Project

data class MapStyle(
    val id: String,
    @StringRes val nameRes: Int,
    val bg: Int,
    val park: Int,
    val wood: Int,
    val sand: Int,
    val water: Int,
    val major: Int,
    val minor: Int,
    val casing: Int?,
    val coast: Int,
    val wash: Boolean = false,
    val widthScale: Float = 1f
)

private fun c(v: Long): Int = v.toInt()

object MapStyles {
    val all = listOf(
        MapStyle("minimal", R.string.style_minimal, c(0xFFFAF7F2), c(0xFFE5E8DF), c(0xFFD7DED2), c(0xFFF0E9DC), c(0xFFD8E5E9), c(0xFF24475A), c(0xFF87949A), null, c(0xFF6F8B98)),
        MapStyle("mono", R.string.style_mono, c(0xFFFFFFFF), c(0xFFF0F0F0), c(0xFFE6E6E6), c(0xFFF7F7F7), c(0xFFD9D9D9), c(0xFF000000), c(0xFF444444), null, c(0xFF000000)),
        MapStyle("vintage", R.string.style_vintage, c(0xFFEBDDBB), c(0xFFD4C896), c(0xFFC4B87F), c(0xFFE2CF9B), c(0xFFA8C0BC), c(0xFF8B5E3C), c(0xFFA3805C), null, c(0xFF6B4A2F)),
        MapStyle("watercolor", R.string.style_watercolor, c(0xFFFAF6EE), c(0xFFB9D8B0), c(0xFFA5CFA0), c(0xFFF2DDB5), c(0xFF9CC8E3), c(0xFFD98B7A), c(0xFFE9B7A8), null, c(0xFF7FB1D1), wash = true, widthScale = 1.15f),
        MapStyle("dark", R.string.style_dark, c(0xFF14171C), c(0xFF1D2A24), c(0xFF1A2620), c(0xFF262421), c(0xFF0E2740), c(0xFFD9DEE6), c(0xFF7D8896), null, c(0xFF3C6E9E)),
        MapStyle("nature", R.string.style_nature, c(0xFFEFF3E4), c(0xFFC6DDA5), c(0xFFA7CC85), c(0xFFEAE0B8), c(0xFF8FC3DA), c(0xFFFFFFFF), c(0xFFFFFFFF), c(0xFFB8B99F), c(0xFF6FA3BD)),
        MapStyle("elegant", R.string.style_elegant, c(0xFF10233F), c(0xFF16305A), c(0xFF143055), c(0xFF1B3860), c(0xFF0B1830), c(0xFFC9A66B), c(0xFF8F7647), null, c(0xFFC9A66B)),
        MapStyle("blush", R.string.style_blush, c(0xFFFCEFEF), c(0xFFE8D9D5), c(0xFFDCCFC8), c(0xFFF7E4D8), c(0xFFDCD3EC), c(0xFFD9677F), c(0xFFFFFFFF), c(0xFFF0C8CC), c(0xFFB9A9D6)),
        MapStyle("blueprint", R.string.style_blueprint, c(0xFF1B4F8F), c(0xFF2160A8), c(0xFF2160A8), c(0xFF1F5899), c(0xFF14407A), c(0xFFFFFFFF), c(0xFFB7D1F2), null, c(0xFFFFFFFF))
    )

    fun get(id: String?): MapStyle = all.firstOrNull { it.id == id } ?: all[0]
}

/** Applies the user's custom map colours on top of a base style. */
fun MapStyle.resolve(p: Project): MapStyle {
    val newBg = p.mapBg ?: bg
    return copy(
        bg = newBg,
        water = p.mapWater ?: water,
        park = p.mapPark ?: park,
        wood = p.mapPark?.let { ColorUtils.blendARGB(it, 0xFF000000.toInt(), 0.12f) } ?: wood,
        major = p.mapRoad ?: major,
        minor = p.mapRoad?.let { ColorUtils.blendARGB(it, newBg, 0.45f) } ?: minor
    )
}
