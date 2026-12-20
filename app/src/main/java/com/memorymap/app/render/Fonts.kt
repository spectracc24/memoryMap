package com.memorymap.app.render

import android.graphics.Typeface
import androidx.annotation.StringRes
import com.memorymap.app.R

data class FontDef(val id: String, @StringRes val nameRes: Int, val family: String, val style: Int)

/**
 * Uses fonts that ship with Android, so nothing needs to be bundled or licensed.
 * (Bundling open-licence fonts such as OFL families is on the roadmap.)
 */
object Fonts {
    val all = listOf(
        FontDef("serif", R.string.font_serif, "serif", Typeface.NORMAL),
        FontDef("serif_italic", R.string.font_serif_italic, "serif", Typeface.ITALIC),
        FontDef("sans", R.string.font_sans, "sans-serif", Typeface.NORMAL),
        FontDef("light", R.string.font_light, "sans-serif-light", Typeface.NORMAL),
        FontDef("medium", R.string.font_medium, "sans-serif-medium", Typeface.NORMAL),
        FontDef("condensed", R.string.font_condensed, "sans-serif-condensed", Typeface.BOLD),
        FontDef("black", R.string.font_black, "sans-serif-black", Typeface.NORMAL),
        FontDef("script", R.string.font_script, "cursive", Typeface.NORMAL),
        FontDef("mono", R.string.font_mono, "monospace", Typeface.NORMAL)
    )

    private val cache = HashMap<String, Typeface>()

    @Synchronized
    fun typeface(id: String): Typeface = cache.getOrPut(id) {
        val d = all.firstOrNull { it.id == id } ?: all[0]
        Typeface.create(d.family, d.style)
    }
}
