package com.sqube.sthala.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

enum class Template(val label: String) { CARD("Report"), PILL("Bar"), CORNER("Text only") }
enum class PlaceFormat(val label: String) { DECIMAL("12.971600°"), DMS("12°58'17.8\""), UTM("UTM grid") }
enum class Ratio(val label: String, val tall: Float) { R4_3("4:3", 4 / 3f), R16_9("16:9", 16 / 9f), R1_1("1:1", 1f) }
enum class Flash(val label: String) { AUTO("Auto"), ON("On"), OFF("Off") }
enum class Size(val label: String, val scale: Float) { SMALL("Small", 0.82f), MEDIUM("Medium", 1f), LARGE("Large", 1.25f) }

enum class TimeFormat(val label: String, val pattern: String) {
    INDIA("26 Dec 2026, 02:03 PM", "dd MMM yyyy, hh:mm a"),
    SECONDS("26 Dec 2026, 02:03:12 PM", "dd MMM yyyy, hh:mm:ss a"),
    SLASHES("26/12/2026 14:03", "dd/MM/yyyy HH:mm"),
    ISO("2026-12-26 14:03:12", "yyyy-MM-dd HH:mm:ss"),
    DAY("Sat, 26 Dec 2026, 02:03 PM", "EEE, dd MMM yyyy, hh:mm a"),
}

/** Everything the user can choose. The defaults are ready to use for site, survey and scheme photos in India. */
@Serializable
data class Settings(
    val template: Template = Template.CARD,
    val place: Boolean = true,
    val digipin: Boolean = true,
    val plusCode: Boolean = false,
    val accuracy: Boolean = true,
    val altitude: Boolean = false,
    val time: Boolean = true,
    val note: Boolean = true,
    val heading: Boolean = false,
    // Existing Android Geocoder users must opt in to the new recipient.
    @kotlinx.serialization.SerialName("photonAddress") val address: Boolean = false,
    val number: Boolean = false,
    val placeFormat: PlaceFormat = PlaceFormat.DECIMAL,
    val timeFormat: TimeFormat = TimeFormat.INDIA,
    val size: Size = Size.MEDIUM,
    val top: Boolean = false,
    val colour: Long = 0xFFFFC83D,
    val dark: Float = 0.62f,
    val title: String = "",
    val logo: Int = 0,
    val noteText: String = "",
    val recentNotes: List<String> = emptyList(),
    val nextNumber: Int = 1,
    val keepOriginal: Boolean = false,
    val ratio: Ratio = Ratio.R4_3,
    val flash: Flash = Flash.OFF,
    val grid: Boolean = false,
    val started: Boolean = false,
) {
    fun withNote(text: String): Settings {
        val clean = text.trim()
        return copy(noteText = clean, recentNotes = if (clean.isEmpty()) recentNotes else (listOf(clean) + (recentNotes - clean)).take(8))
    }
}

/** What was true at the moment of the photo. */
@Serializable
data class Shot(
    val time: Long,
    val zone: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracy: Float? = null,
    val altitude: Double? = null,
    val fixTime: Long = 0,
    val mock: Boolean = false,
    val heading: Double? = null,
    val address: String? = null,
    val note: String = "",
    val number: Int? = null,
)

/** The words of a stamp, before they are drawn. */
data class StampText(val title: String?, val note: String?, val address: String?, val cells: List<Cell>) {
    data class Cell(val label: String, val value: String, val wide: Boolean = false)
}

object Stamp {
    fun time(shot: Shot, format: TimeFormat): String =
        DateTimeFormatter.ofPattern(format.pattern, Locale.ENGLISH).withZone(ZoneId.of(shot.zone)).format(Instant.ofEpochMilli(shot.time))

    fun place(lat: Double, lon: Double, format: PlaceFormat): String = when (format) {
        PlaceFormat.DECIMAL -> Coordinates.decimal(lat, lon)
        PlaceFormat.DMS -> Coordinates.dms(lat, lon)
        PlaceFormat.UTM -> Coordinates.utm(lat, lon) ?: Coordinates.decimal(lat, lon)
    }

    fun text(shot: Shot, s: Settings): StampText {
        val cells = mutableListOf<StampText.Cell>()
        // A mock location is never written, and the photo says why the place is missing, whatever is switched off.
        val lat = shot.lat.takeUnless { shot.mock }
        val lon = shot.lon.takeUnless { shot.mock }
        if (shot.mock) cells += StampText.Cell("Location", "Not added: mock location is on", true)
        if (lat != null && lon != null) {
            if (s.place) cells += StampText.Cell("Location", place(lat, lon, s.placeFormat), true)
            val old = (shot.time - shot.fixTime) / 1000
            if (s.place && old > 60) cells += StampText.Cell("Location age", if (old < 7200) "${old / 60} min old" else "${old / 3600} h old")
            if (s.digipin) Coordinates.digipin(lat, lon)?.let { cells += StampText.Cell("DIGIPIN", it) }
            if (s.plusCode) cells += StampText.Cell("Plus Code", Coordinates.plusCode(lat, lon))
            if (s.accuracy && shot.accuracy != null) cells += StampText.Cell("Accuracy", "±${maxOf(1, shot.accuracy.roundToInt())} m")
            if (s.altitude && shot.altitude != null) cells += StampText.Cell("Height", "${shot.altitude.roundToInt()} m above sea")
        }
        if (s.heading && shot.heading != null) cells += StampText.Cell("Facing", Coordinates.heading(shot.heading))
        if (s.time) cells += StampText.Cell("Date and time", time(shot, s.timeFormat))
        if (s.number && shot.number != null) cells += StampText.Cell("Photo", "No. ${shot.number}")
        return StampText(s.title.trim().ifEmpty { null }, if (s.note) shot.note.trim().ifEmpty { null } else null,
            if (s.address && lat != null) shot.address else null, cells)
    }

    /** Pillar-3_20261226_140312.jpg: easy to find again on a computer. */
    fun fileName(shot: Shot): String {
        val note = shot.note.map { if (it.isLetterOrDigit() || Character.getType(it) in MARKS) it else '-' }.joinToString("").replace(Regex("-+"), "-").trim('-').take(40).trim('-')
        val at = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US).withZone(ZoneId.of(shot.zone)).format(Instant.ofEpochMilli(shot.time))
        return listOfNotNull(note.ifEmpty { "Sthala" }, shot.number?.let { String.format(Locale.US, "%04d", it) }, at).joinToString("_") + ".jpg"
    }

    /** Vowel signs in Indian scripts are marks, not letters. */
    private val MARKS = setOf(Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt())
}
