package com.memorymap.app.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import com.memorymap.app.R
import com.memorymap.app.data.Project
import com.memorymap.app.map.MapData
import com.memorymap.app.render.ArtworkRenderer
import com.memorymap.app.render.Look
import com.memorymap.app.render.PhotoSource
import java.io.File
import java.io.IOException
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class PresetGroup(@StringRes val nameRes: Int) {
    SOCIAL(R.string.group_social), MOBILE(R.string.group_mobile), DESKTOP(R.string.group_desktop),
    PRINT(R.string.group_print), CUSTOM(R.string.group_custom)
}

data class Preset(val id: String, @StringRes val nameRes: Int, val group: PresetGroup, val w: Int, val h: Int, val dpi: Int = 150)

object Presets {
    const val CUSTOM_ID = "custom"
    const val MAX_SIDE = 8000
    const val MAX_PIXELS = 36_000_000L

    val all = listOf(
        Preset("ig_square", R.string.preset_ig_square, PresetGroup.SOCIAL, 1080, 1080),
        Preset("ig_portrait", R.string.preset_ig_portrait, PresetGroup.SOCIAL, 1080, 1350),
        Preset("ig_story", R.string.preset_ig_story, PresetGroup.SOCIAL, 1080, 1920),
        Preset("fb_post", R.string.preset_fb_post, PresetGroup.SOCIAL, 1200, 630),
        Preset("pin", R.string.preset_pin, PresetGroup.SOCIAL, 1000, 1500),
        Preset("phone", R.string.preset_phone, PresetGroup.MOBILE, 1080, 2400),
        Preset("phone_hd", R.string.preset_phone_hd, PresetGroup.MOBILE, 2160, 3840),
        Preset("laptop", R.string.preset_laptop, PresetGroup.DESKTOP, 2560, 1600),
        Preset("hd", R.string.preset_hd, PresetGroup.DESKTOP, 1920, 1080),
        Preset("qhd", R.string.preset_qhd, PresetGroup.DESKTOP, 2560, 1440),
        Preset("uhd", R.string.preset_uhd, PresetGroup.DESKTOP, 3840, 2160),
        Preset("a5", R.string.preset_a5, PresetGroup.PRINT, 1748, 2480, 300),
        Preset("a4", R.string.preset_a4, PresetGroup.PRINT, 2480, 3508, 300),
        Preset("a3", R.string.preset_a3, PresetGroup.PRINT, 3508, 4961, 300)
        ,Preset("shirt_front", R.string.preset_shirt_front, PresetGroup.PRINT, 4500, 5400, 300)
        ,Preset("sweater_front", R.string.preset_sweater_front, PresetGroup.PRINT, 4500, 5400, 300)
        ,Preset("mug_wrap", R.string.preset_mug_wrap, PresetGroup.PRINT, 2700, 900, 300)
        ,Preset("tumbler_wrap", R.string.preset_tumbler_wrap, PresetGroup.PRINT, 2700, 900, 300)
    )

    fun get(id: String, customW: Int, customH: Int): Preset {
        if (id == CUSTOM_ID) return Preset(CUSTOM_ID, R.string.preset_custom, PresetGroup.CUSTOM, customW.coerceIn(100, MAX_SIDE), customH.coerceIn(100, MAX_SIDE))
        return all.firstOrNull { it.id == id } ?: all[1]
    }

    fun isValidSize(w: Int, h: Int) = w in 100..MAX_SIDE && h in 100..MAX_SIDE && w.toLong() * h <= MAX_PIXELS
}

enum class ExportFormat(val id: String, val ext: String, val mime: String) {
    PNG("png", "png", "image/png"), JPEG("jpeg", "jpg", "image/jpeg"), PDF("pdf", "pdf", "application/pdf");

    companion object {
        fun fromId(id: String) = values().firstOrNull { it.id == id } ?: PNG
    }
}

object Exporter {

    fun renderBitmap(p: Project, map: MapData?, photos: PhotoSource, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        ArtworkRenderer.render(Canvas(bmp), Look(p, w.toFloat(), h.toFloat()), map, photos, vector = false, photoMax = max(w, h))
        return bmp
    }

    /** Returns a function that writes the finished artwork in the requested format to any OutputStream. */
    fun writer(p: Project, map: MapData?, photos: PhotoSource, preset: Preset, format: ExportFormat): (OutputStream) -> Unit = { out ->
        when (format) {
            ExportFormat.PNG, ExportFormat.JPEG -> {
                val bmp = renderBitmap(p, map, photos, preset.w, preset.h)
                try {
                    val ok = if (format == ExportFormat.PNG) bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    else bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    if (!ok) throw IOException("compress failed")
                } finally {
                    bmp.recycle()
                }
            }
            ExportFormat.PDF -> {
                // Vector PDF: the map and text stay sharp at any print size. The page is laid out for its own
                // aspect ratio, exactly like the image exports.
                val wPt = (preset.w * 72f / preset.dpi).roundToInt().coerceAtLeast(72)
                val hPt = (preset.h * 72f / preset.dpi).roundToInt().coerceAtLeast(72)
                val doc = PdfDocument()
                try {
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(wPt, hPt, 1).create())
                    ArtworkRenderer.render(page.canvas, Look(p, wPt.toFloat(), hPt.toFloat()), map, photos, vector = true, photoMax = 2400)
                    doc.finishPage(page)
                    doc.writeTo(out)
                } finally {
                    doc.close()
                }
            }
        }
    }

    fun fileName(p: Project, format: ExportFormat): String {
        val base = p.name.ifBlank { "memory" }.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').take(40).ifEmpty { "memory" }
        return base + "_" + System.currentTimeMillis() / 1000 + "." + format.ext
    }

    /** Android 10+: saves into Pictures/MemoryMap or Download/MemoryMap without any storage permission. */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun saveToMediaStore(ctx: Context, name: String, format: ExportFormat, write: (OutputStream) -> Unit): Uri {
        val resolver = ctx.contentResolver
        val pdf = format == ExportFormat.PDF
        val collection = if (pdf) MediaStore.Downloads.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, if (pdf) "Download/MemoryMap" else "Pictures/MemoryMap")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("insert failed")
        try {
            resolver.openOutputStream(uri)?.use { write(it) } ?: throw IOException("no stream")
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Android 8-9: the caller lets the user pick a location with the system file picker instead. */
    fun writeToUri(ctx: Context, uri: Uri, write: (OutputStream) -> Unit) {
        ctx.contentResolver.openOutputStream(uri)?.use { write(it) } ?: throw IOException("no stream")
    }

    /** Writes a temporary copy into the app cache and returns a content:// URI (via FileProvider) for sharing. */
    fun cacheUri(ctx: Context, name: String, write: (OutputStream) -> Unit): Uri {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 24L * 3600 * 1000) it.delete() }
        val f = File(dir, name)
        f.outputStream().use { write(it) }
        return FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
    }

    fun shareUri(ctx: Context, uri: Uri, mime: String, chooserTitle: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, chooserTitle))
    }

    /** Opens the system "set as wallpaper" flow. No wallpaper permission is needed. */
    fun wallpaperUri(ctx: Context, uri: Uri, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(uri, "image/*")
            putExtra("mimeType", "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun open(ctx: Context, uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(intent)
    }
}
