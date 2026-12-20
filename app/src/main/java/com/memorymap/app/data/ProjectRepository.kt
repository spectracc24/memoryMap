package com.memorymap.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.memorymap.app.map.MapData
import com.memorymap.app.render.PhotoCache
import com.memorymap.app.render.PhotoSource
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/** All data lives in the app's private storage: filesDir/projects/<id>/{project.json, map.bin, thumb.jpg, photos/}. */
class ProjectRepository(private val ctx: Context) {
    private val root = File(ctx.filesDir, "projects").apply { mkdirs() }

    fun dir(id: String) = File(root, id)
    fun photosDir(id: String) = File(dir(id), "photos")
    fun thumbFile(id: String) = File(dir(id), "thumb.jpg")
    private fun mapFile(id: String) = File(dir(id), "map.bin")

    fun photoSource(id: String) = PhotoSource { file, maxDim -> PhotoCache.get(File(photosDir(id), file), maxDim) }

    fun list(): List<Project> =
        (root.listFiles() ?: emptyArray()).mapNotNull { load(it.name) }.sortedByDescending { it.updatedAt }

    fun load(id: String): Project? {
        val f = File(dir(id), "project.json")
        if (!f.exists()) return null
        return runCatching { Project.fromJson(JSONObject(f.readText())) }.getOrNull()
    }

    fun save(p: Project) {
        val d = dir(p.id)
        d.mkdirs()
        val tmp = File(d, "project.json.tmp")
        tmp.writeText(p.toJson().toString())
        val dst = File(d, "project.json")
        if (!tmp.renameTo(dst)) {
            dst.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun create(lat: Double, lon: Double, radius: Double, placeName: String, name: String, title: String): Project {
        val now = System.currentTimeMillis()
        val p = Project(
            id = UUID.randomUUID().toString(), name = name, createdAt = now, updatedAt = now,
            lat = lat, lon = lon, radiusM = radius, placeName = placeName, title = title
        )
        save(p)
        return p
    }

    fun duplicate(id: String, nameSuffix: String): Project? {
        val src = load(id) ?: return null
        val newId = UUID.randomUUID().toString()
        dir(id).copyRecursively(dir(newId), overwrite = true)
        val now = System.currentTimeMillis()
        val copy = src.copy(id = newId, name = (src.name + " " + nameSuffix).trim(), createdAt = now, updatedAt = now)
        save(copy)
        return copy
    }

    fun delete(id: String) {
        dir(id).deleteRecursively()
    }

    fun deleteAll() {
        root.deleteRecursively()
        root.mkdirs()
        File(ctx.cacheDir, "shared").deleteRecursively()
        PhotoCache.clear()
    }

    fun saveMap(id: String, data: MapData) {
        dir(id).mkdirs()
        DataOutputStream(BufferedOutputStream(FileOutputStream(mapFile(id)))).use { data.write(it) }
    }

    fun loadMap(id: String): MapData? {
        val f = mapFile(id)
        if (!f.exists()) return null
        return runCatching { DataInputStream(BufferedInputStream(FileInputStream(f))).use { MapData.read(it) } }.getOrNull()
    }

    fun saveThumb(id: String, bmp: Bitmap) {
        dir(id).mkdirs()
        FileOutputStream(thumbFile(id)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    /**
     * Copies a picked photo into the project's private folder (max 3000 px, EXIF rotation applied).
     * The original is never modified and nothing is uploaded.
     */
    fun importPhoto(projectId: String, uri: Uri, harmonize: Boolean = false): PhotoItem? {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val rotation = runCatching { cr.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0 }.getOrDefault(0)
        val out = if (rotation != 0) {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        } else bmp
        val dir = photosDir(projectId).apply { mkdirs() }
        val name = UUID.randomUUID().toString() + ".jpg"
        FileOutputStream(File(dir, name)).use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return PhotoItem(file = name, harmonize = harmonize)
    }

    fun deletePhoto(projectId: String, fileName: String) {
        val safeName = File(fileName).name
        File(photosDir(projectId), safeName).delete()
        PhotoCache.clear()
    }
}
