package com.sqube.sthala.data.image

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import android.util.Size
import com.sqube.sthala.core.Settings
import com.sqube.sthala.core.Shot
import com.sqube.sthala.core.Stamp
import com.sqube.sthala.data.Store
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class Photo(val uri: Uri, val name: String, val time: Long, val shot: Shot?)

/** The photos of this app in Pictures/Sthala. Android lets an app read its own photos without a permission. */
class Photos(private val context: Context) {
    private val resolver = context.contentResolver
    private val details = File(context.filesDir, "photos").apply { mkdirs() }
    private val state = MutableStateFlow<List<Photo>>(emptyList())
    val all: StateFlow<List<Photo>> = state.asStateFlow()

    /** [begun] gets the address before anything is written, so that a half-saved photo can be removed later. */
    fun save(file: File, name: String, shot: Shot, original: Boolean, begun: (Uri) -> Unit) {
        val uri = put(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), name, "image/jpeg",
            Environment.DIRECTORY_PICTURES + if (original) "/$FOLDER/Originals" else "/$FOLDER", shot.time, begun) { out -> file.inputStream().use { it.copyTo(out) } }
        if (original) return
        File(details, "${ContentUris.parseId(uri)}.json").writeSafely(Store.JSON.encodeToString(Shot.serializer(), shot))
        state.value = read()
    }

    /** Writes a file that other apps only see when it is complete. */
    private fun put(where: Uri, name: String, type: String, folder: String, time: Long?, begun: (Uri) -> Unit = {}, write: (java.io.OutputStream) -> Unit): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, type)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            time?.let { put(MediaStore.MediaColumns.DATE_TAKEN, it) }
        }
        val uri = resolver.insert(where, values) ?: throw IOException("No space in the gallery")
        begun(uri)
        try {
            (resolver.openFileDescriptor(uri, "w") ?: throw IOException("Can't write")).use { file ->
                FileOutputStream(file.fileDescriptor).use {
                    write(it)
                    it.flush()
                    it.fd.sync() // really on the disk, also if the battery dies now
                }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    suspend fun refresh() = withContext(Dispatchers.IO) { state.value = read() }

    private fun read(): List<Photo> {
        val where = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val list = mutableListOf<Photo>()
        resolver.query(where, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_TAKEN, MediaStore.MediaColumns.DATE_MODIFIED),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?", arrayOf("${Environment.DIRECTORY_PICTURES}/$FOLDER/"), null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val shot = File(details, "$id.json").takeIf { it.exists() }?.let {
                    try {
                        Store.JSON.decodeFromString(Shot.serializer(), it.readText())
                    } catch (e: IllegalArgumentException) {
                        null
                    }
                }
                list += Photo(ContentUris.withAppendedId(where, id), c.getString(1), shot?.time ?: c.getLong(2).takeIf { it > 0 } ?: (c.getLong(3) * 1000), shot)
            }
        }
        return list.sortedByDescending { it.time }
    }

    fun remove(uri: Uri) {
        resolver.delete(uri, null, null)
        File(details, "${ContentUris.parseId(uri)}.json").delete()
    }

    suspend fun picture(photo: Photo, side: Int): Bitmap? = withContext(Dispatchers.IO) {
        try {
            resolver.loadThumbnail(photo.uri, Size(side, side), null)
        } catch (e: IOException) {
            null // deleted in another app
        }
    }

    suspend fun delete(photos: Collection<Photo>) = withContext(Dispatchers.IO) {
        for (p in photos) {
            try {
                resolver.delete(p.uri, null, null)
            } catch (e: SecurityException) {
                continue // it now belongs to another app
            }
            File(details, "${ContentUris.parseId(p.uri)}.json").delete()
        }
        state.value = read()
    }

    /** A PDF with four photos on each A4 page, for offices that want a report. */
    suspend fun report(photos: List<Photo>, s: Settings): Uri = withContext(Dispatchers.Default) {
        val now = LocalDateTime.now()
        val face = Typeface.Builder(context.assets, "outfit.ttf").setFontVariationSettings("'wght' 500").build() ?: Typeface.DEFAULT
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face }
        val pdf = PdfDocument()
        try {
            val pages = photos.sortedBy { it.time }.chunked(4)
            for ((i, four) in pages.withIndex()) {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
                val c = page.canvas
                fun line(words: String, x: Int, y: Int, size: Float, colour: Int, room: Float) {
                    text.textSize = size
                    text.color = colour
                    c.drawText(TextUtils.ellipsize(words, text, room, TextUtils.TruncateAt.END).toString(), x.toFloat(), y.toFloat(), text)
                }
                line(s.title.ifBlank { "Photo report" }, 36, 46, 16f, DARK, 523f)
                line("${photos.size} photos · ${DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH).format(now)} · page ${i + 1} of ${pages.size}", 36, 61, 9f, GREY, 523f)
                for ((k, photo) in four.withIndex()) {
                    val left = 36 + k % 2 * 268
                    val top = 76 + k / 2 * 374
                    val image = picture(photo, 1400) ?: continue
                    val scale = minOf(255f / image.width, 326f / image.height)
                    val w = (image.width * scale).toInt()
                    val h = (image.height * scale).toInt()
                    c.drawBitmap(image, null, Rect(left, top, left + w, top + h), Paint(Paint.FILTER_BITMAP_FLAG))
                    image.recycle()
                    val shot = photo.shot
                    line(listOfNotNull(shot?.number?.let { "No. $it" }, shot?.note?.ifBlank { null } ?: photo.name).joinToString(" · "), left, top + h + 14, 10f, DARK, 255f)
                    if (shot == null) continue
                    line(Stamp.time(shot, s.timeFormat), left, top + h + 26, 9f, GREY, 255f)
                    if (shot.lat != null && shot.lon != null) line(Stamp.place(shot.lat, shot.lon, s.placeFormat), left, top + h + 37, 9f, GREY, 255f)
                }
                pdf.finishPage(page)
            }
            val name = "Report_${DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US).format(now)}.pdf"
            put(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), name, "application/pdf", Environment.DIRECTORY_DOWNLOADS + "/$FOLDER", null, write = pdf::writeTo)
        } finally {
            pdf.close()
        }
    }

    private companion object {
        const val FOLDER = "Sthala"
        const val DARK = 0xFF15181D.toInt()
        const val GREY = 0xFF5B606A.toInt()
    }
}

/** Writes a small file completely or not at all. */
fun File.writeSafely(text: String) {
    val fresh = File(path + ".new")
    FileOutputStream(fresh).use {
        it.write(text.toByteArray())
        it.fd.sync()
    }
    if (!fresh.renameTo(this)) throw IOException("Can't write $name")
}
