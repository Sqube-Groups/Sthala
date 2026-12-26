package com.sqube.sthala.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import com.sqube.sthala.core.Ratio
import com.sqube.sthala.core.Settings
import com.sqube.sthala.core.Shot
import com.sqube.sthala.core.Stamp
import com.sqube.sthala.data.Store
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/**
 * Stamps photos one after the other in the background, so the next photo can be taken at once.
 * A photo waits on disk with its details. If the app is closed too early, it is finished the next time.
 */
class PhotoSaver(context: Context, private val photos: Photos, private val store: Store) {
    @Serializable
    private data class Task(val shot: Shot, val settings: Settings)

    private val folder = File(context.filesDir, "waiting").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queue = Channel<File>(Channel.UNLIMITED)
    private val count = MutableStateFlow(0)
    private val problem = MutableStateFlow<String?>(null)
    val painter = StampPainter(context.assets)
    val waiting: StateFlow<Int> = count.asStateFlow()
    val failed: StateFlow<String?> = problem.asStateFlow()

    fun start() {
        // The camera puts a picture in its place only when it is complete. Details without one belong to a photo that never happened.
        val (left, empty) = folder.listFiles { f -> f.name.endsWith(".json") }.orEmpty().sorted().partition { picture(it).exists() }
        empty.forEach { it.delete() }
        left.forEach(::add)
        scope.launch { for (task in queue) finish(task) }
    }

    private fun picture(details: File) = File(folder, details.nameWithoutExtension + ".jpg")

    /** Notes the details before the photo is taken, and says where the camera should put the picture. */
    fun prepare(shot: Shot, settings: Settings): File {
        val details = File(folder, "${shot.time}.json")
        details.writeSafely(Store.JSON.encodeToString(Task.serializer(), Task(shot, settings)))
        return picture(details)
    }

    fun ready(picture: File) = add(File(folder, picture.nameWithoutExtension + ".json"))

    fun forget(picture: File) {
        picture.delete()
        File(folder, picture.nameWithoutExtension + ".json").delete()
    }

    fun seen() {
        problem.value = null
    }

    private fun add(details: File) {
        count.update { it + 1 }
        queue.trySend(details)
    }

    private fun finish(details: File) {
        val picture = picture(details)
        try {
            val task = Store.JSON.decodeFromString(Task.serializer(), details.readText())
            val begun = File(folder, details.nameWithoutExtension + ".begun")
            // The app was closed while this photo was being saved: remove the first try.
            if (begun.exists()) begun.readLines().forEach { photos.remove(Uri.parse(it)) }
            begun.delete()
            stamp(picture, task.shot, task.settings) { begun.appendText("$it\n") }
            details.delete()
            begun.delete()
            picture.delete()
        } catch (e: IOException) {
            keep(e, "Not enough space? The photo is kept and saved the next time you open the app.")
        } catch (e: OutOfMemoryError) {
            keep(e, "The phone is low on memory. The photo is kept and saved the next time you open the app.")
        } catch (e: IllegalArgumentException) { // also damaged details
            keep(e, "A photo could not be saved.")
            details.delete()
        } finally {
            count.update { it - 1 }
        }
    }

    private fun keep(e: Throwable, message: String) {
        Log.w("Sthala", "Photo not saved", e)
        problem.value = message
    }

    private fun stamp(picture: File, shot: Shot, s: Settings, begun: (Uri) -> Unit) {
        val before = ExifInterface(picture)
        val name = Stamp.fileName(shot)
        if (s.keepOriginal) {
            val copy = File(folder, "original.tmp")
            picture.copyTo(copy, true)
            ExifInterface(copy).also { place(it, shot) }.saveAttributes()
            photos.save(copy, name, shot, true, begun)
            copy.delete()
        }
        val image = upright(picture, before, s.ratio)
        painter.draw(Canvas(image), image.width, image.height, Stamp.text(shot, s), s, store.logo(s.logo))
        val done = File(folder, "stamped.tmp")
        done.outputStream().use { if (!image.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("JPEG failed") }
        val size = image.width to image.height
        image.recycle()
        ExifInterface(done).apply {
            for (tag in KEPT) before.getAttribute(tag)?.let { setAttribute(tag, it) }
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, size.first.toString())
            setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, size.second.toString())
            setAttribute(ExifInterface.TAG_SOFTWARE, "Sthala")
            place(this, shot)
            saveAttributes()
        }
        photos.save(done, name, shot, false, begun)
        done.delete()
    }

    /** The full picture, turned the right way up and cut to the chosen shape. */
    private fun upright(picture: File, exif: ExifInterface, ratio: Ratio): Bitmap {
        val raw = BitmapFactory.decodeFile(picture.path, BitmapFactory.Options().apply { inMutable = true }) ?: throw IOException("No picture")
        val square = ratio == Ratio.R1_1 && raw.width != raw.height
        if (exif.rotationDegrees == 0 && !exif.isFlipped && !square) return raw
        val w = if (square) minOf(raw.width, raw.height) else raw.width
        val h = if (square) w else raw.height
        val turn = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        val turned = Bitmap.createBitmap(raw, (raw.width - w) / 2, (raw.height - h) / 2, w, h, turn, true)
        if (turned != raw) raw.recycle()
        return if (turned.isMutable) turned else turned.copy(Bitmap.Config.ARGB_8888, true).also { turned.recycle() }
    }

    companion object {
        /** Camera facts that other apps show. */
        private val KEPT = listOf(ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, ExifInterface.TAG_FLASH,
            ExifInterface.TAG_WHITE_BALANCE, ExifInterface.TAG_EXPOSURE_BIAS_VALUE, ExifInterface.TAG_METERING_MODE, ExifInterface.TAG_APERTURE_VALUE)

        /** Writes time and place in the standard way that map and gallery apps read. */
        fun place(exif: ExifInterface, shot: Shot) {
            val taken = Instant.ofEpochMilli(shot.time)
            val local = taken.atZone(ZoneId.of(shot.zone))
            val text = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US).format(local)
            val offset = DateTimeFormatter.ofPattern("xxx", Locale.US).format(local)
            for (tag in listOf(ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED)) exif.setAttribute(tag, text)
            for (tag in listOf(ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME_DIGITIZED)) exif.setAttribute(tag, offset)
            if (shot.mock || shot.lat == null || shot.lon == null) return
            exif.setLatLong(shot.lat, shot.lon)
            shot.altitude?.let(exif::setAltitude)
            val fix = Instant.ofEpochMilli(shot.fixTime).atZone(ZoneId.of("UTC"))
            exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, DateTimeFormatter.ofPattern("yyyy:MM:dd", Locale.US).format(fix))
            exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US).format(fix))
            shot.accuracy?.let { exif.setAttribute(ExifInterface.TAG_GPS_H_POSITIONING_ERROR, "${(it * 100).toLong()}/100") }
            shot.heading?.let {
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, "${(it * 100).toLong()}/100")
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, "T")
            }
        }
    }
}
