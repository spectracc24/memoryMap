package com.memorymap.app.render

import androidx.annotation.StringRes
import com.memorymap.app.R
import com.memorymap.app.data.Decor
import com.memorymap.app.data.Frame
import com.memorymap.app.data.Shape

enum class Arrangement { STACK, OVERLAY, SCRAP }

data class Template(
    val id: String,
    @StringRes val nameRes: Int,
    val arrangement: Arrangement,
    val bg: Int,
    val paper: Int,
    val text: Int,
    val accent: Int,
    val mapStyle: String,
    val titleFont: String,
    val bodyFont: String,
    val mapShape: Shape,
    val photoShape: Shape,
    val frame: Frame = Frame.NONE,
    val decor: Decor = Decor.NONE,
    val align: Int = 1,
    val upperTitle: Boolean = false,
    val tracking: Float = 0f,
    val tilt: Boolean = false
)

private fun c(v: Long): Int = v.toInt()

object Templates {
    val all = listOf(
        Template("romantic", R.string.tpl_romantic, Arrangement.STACK, c(0xFFF9EDEA), c(0xFFFFFFFF), c(0xFF5B2333), c(0xFFD1566E),
            "blush", "script", "serif", Shape.HEART, Shape.CIRCLE, Frame.THIN, Decor.CORNERS),
        Template("travel", R.string.tpl_travel, Arrangement.STACK, c(0xFFF5EFE3), c(0xFFFFFFFF), c(0xFF23363B), c(0xFFD8663A),
            "minimal", "serif", "sans", Shape.ROUNDED, Shape.ROUNDED),
        Template("family", R.string.tpl_family, Arrangement.STACK, c(0xFFFFF4DD), c(0xFFFFFFFF), c(0xFF4A3425), c(0xFFE08A2E),
            "nature", "serif", "sans", Shape.CIRCLE, Shape.CIRCLE, Frame.THIN),
        Template("friendship", R.string.tpl_friendship, Arrangement.STACK, c(0xFFFFE3D9), c(0xFFFFFFFF), c(0xFF3A2B52), c(0xFFF0646A),
            "watercolor", "medium", "sans", Shape.ROUNDED, Shape.POLAROID, decor = Decor.TAPE),
        Template("adventure", R.string.tpl_adventure, Arrangement.OVERLAY, c(0xFF17261F), c(0xFF1F3329), c(0xFFF2EEDC), c(0xFFF2A33A),
            "nature", "condensed", "sans", Shape.RECT, Shape.ROUNDED, align = 0, upperTitle = true, tracking = 0.06f),
        Template("graduation", R.string.tpl_graduation, Arrangement.STACK, c(0xFF0F2347), c(0xFF163061), c(0xFFF4E9C9), c(0xFFD9B45A),
            "elegant", "serif", "serif", Shape.ARCH, Shape.ARCH, Frame.DOUBLE, Decor.CORNERS, upperTitle = true, tracking = 0.08f),
        Template("nature", R.string.tpl_nature, Arrangement.STACK, c(0xFFEEF2E3), c(0xFFFFFFFF), c(0xFF2F4A2F), c(0xFF5F8F4E),
            "nature", "serif_italic", "light", Shape.CIRCLE, Shape.ROUNDED, decor = Decor.LEAVES),
        Template("minimalist", R.string.tpl_minimalist, Arrangement.STACK, c(0xFFFFFFFF), c(0xFFFFFFFF), c(0xFF111111), c(0xFF111111),
            "mono", "light", "light", Shape.RECT, Shape.RECT, align = 0, upperTitle = true, tracking = 0.1f),
        Template("vintage_poster", R.string.tpl_vintage_poster, Arrangement.STACK, c(0xFFEFE2C0), c(0xFFF7EED6), c(0xFF4B2E1A), c(0xFF9B4A2A),
            "vintage", "black", "serif", Shape.RECT, Shape.RECT, Frame.THICK, upperTitle = true, tracking = 0.04f),
        Template("bw_elegant", R.string.tpl_bw_elegant, Arrangement.STACK, c(0xFFFFFFFF), c(0xFFFFFFFF), c(0xFF000000), c(0xFF000000),
            "mono", "serif", "serif", Shape.CIRCLE, Shape.CIRCLE, Frame.DOUBLE, upperTitle = true, tracking = 0.1f),
        Template("modern_type", R.string.tpl_modern_type, Arrangement.OVERLAY, c(0xFFF4F1EC), c(0xFFF4F1EC), c(0xFF111111), c(0xFFE4572E),
            "minimal", "black", "medium", Shape.RECT, Shape.RECT, align = 0, upperTitle = true),
        Template("cinematic", R.string.tpl_cinematic, Arrangement.OVERLAY, c(0xFF000000), c(0xFF0D1117), c(0xFFEDE6D6), c(0xFFE0B050),
            "dark", "condensed", "light", Shape.RECT, Shape.RECT, decor = Decor.BARS, upperTitle = true, tracking = 0.12f),
        Template("scrapbook", R.string.tpl_scrapbook, Arrangement.SCRAP, c(0xFFD9C3A0), c(0xFFFFF9EC), c(0xFF4A3426), c(0xFFB5533C),
            "vintage", "script", "serif", Shape.POLAROID, Shape.POLAROID, decor = Decor.TAPE, tilt = true),
        Template("postcard", R.string.tpl_postcard, Arrangement.STACK, c(0xFFF6EFE0), c(0xFFFFFFFF), c(0xFF2A3B55), c(0xFFC0392B),
            "minimal", "script", "serif_italic", Shape.RECT, Shape.RECT, Frame.THICK, Decor.STAMP, align = 0),
        Template("night_sky", R.string.tpl_night_sky, Arrangement.STACK, c(0xFF0A1128), c(0xFF111B3D), c(0xFFF3EFD9), c(0xFFF2D26B),
            "dark", "light", "light", Shape.CIRCLE, Shape.CIRCLE, Frame.THIN, Decor.STARS, upperTitle = true, tracking = 0.14f),
        Template("botanical", R.string.tpl_botanical, Arrangement.STACK, c(0xFFF7F3E8), c(0xFFFFFFFF), c(0xFF33442E), c(0xFF6E8F5A),
            "nature", "serif_italic", "serif", Shape.ARCH, Shape.ARCH, decor = Decor.LEAVES),
        Template("watercolor", R.string.tpl_watercolor, Arrangement.STACK, c(0xFFFBF6EE), c(0xFFFFFFFF), c(0xFF3B4A5A), c(0xFFE08D79),
            "watercolor", "script", "serif_italic", Shape.ROUNDED, Shape.ROUNDED),
        Template("premium_min", R.string.tpl_premium_min, Arrangement.STACK, c(0xFFF2EEE8), c(0xFFF2EEE8), c(0xFF1C1B1A), c(0xFFA88B5B),
            "minimal", "light", "light", Shape.RECT, Shape.RECT, Frame.THIN, upperTitle = true, tracking = 0.16f)
    )

    fun get(id: String): Template = all.firstOrNull { it.id == id } ?: all[1]
}
