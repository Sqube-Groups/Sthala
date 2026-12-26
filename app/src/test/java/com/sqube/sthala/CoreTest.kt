package com.sqube.sthala

import com.sqube.sthala.core.*
import java.time.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    private val time = Instant.parse("2026-12-26T08:33:12Z").toEpochMilli()
    private val shot = Shot(time, "Asia/Kolkata", 12.9716, 77.5946, 4.4f, 918.4, time, note = "Site A - Pillar 3", heading = 248.2, address = "MG Road, Bengaluru 560001", number = 7)

    @Test fun decimalAndDms() {
        assertEquals("12.971600° N, 77.594600° E", Coordinates.decimal(12.9716, 77.5946))
        assertEquals("33.868820° S, 151.209290° W", Coordinates.decimal(-33.86882, -151.20929))
        assertEquals("12°58'17.8\" N, 77°35'40.6\" E", Coordinates.dms(12.9716, 77.5946))
        assertEquals("13°00'00.0\" N, 0°00'00.0\" E", Coordinates.dms(12.9999999, 0.0))
    }

    /** Dak Bhawan, the example that India Post publishes. */
    @Test fun digipinMatchesIndiaPost() {
        assertEquals("39J-49L-L8T4", Coordinates.digipin(28.622788, 77.213033))
        assertNull(Coordinates.digipin(51.5, 0.0))
        assertNull(Coordinates.digipin(2.4, 77.0))
        assertNotNull(Coordinates.digipin(2.5, 63.5))
    }

    /** From the test data of the Open Location Code project. */
    @Test fun plusCodesMatchGoogle() {
        assertEquals("7FG49QCJ+2V", Coordinates.plusCode(20.3700625, 2.7821875))
        assertEquals("8FVC2222+22", Coordinates.plusCode(47.0000625, 8.0000625))
        assertEquals("4VCPPQGP+Q9", Coordinates.plusCode(-41.2730625, 174.7859375))
        assertEquals("62G20000+".length + 2, Coordinates.plusCode(90.0, 180.0).length)
    }

    /** Values from pyproj 3 (EPSG:32643 and 32756). */
    @Test fun utmGrid() {
        assertEquals("43P 781481 E 1435426 N", Coordinates.utm(12.9716, 77.5946))
        assertEquals("56H 334368 E 6250946 N", Coordinates.utm(-33.86882, 151.20929))
        assertEquals("32V", Coordinates.utm(60.39, 5.32)!!.substringBefore(' '))
        assertNull(Coordinates.utm(85.0, 0.0))
    }

    @Test fun headingAndHeight() {
        assertEquals("248° W", Coordinates.heading(248.2))
        assertEquals("0° N", Coordinates.heading(359.7))
        assertEquals("23° NE", Coordinates.heading(23.0))
        assertEquals(545.4, Coordinates.seaLevel("\$GPGGA,123519,4807.038,N,01131.000,E,1,08,0.9,545.4,M,46.9,M,,*47")!!, 0.0)
        for (bad in listOf(null, "", "\$GPGGA,1,,,,,0,,,,M,,,,*47", "\$GPRMC,1,2")) assertNull(Coordinates.seaLevel(bad))
    }

    @Test fun defaultStampIsReadyToUse() {
        val t = Stamp.text(shot, Settings())
        assertEquals("Site A - Pillar 3", t.note)
        assertNull(t.title)
        assertNull("the address is only added when asked for", t.address)
        assertEquals(listOf("Location", "DIGIPIN", "Accuracy", "Date and time"), t.cells.map { it.label })
        assertEquals("26 Dec 2026, 02:03 PM", t.cells.last().value)
    }

    @Test fun everyFieldCanBeSwitched() {
        val all = Settings(altitude = true, heading = true, address = true, number = true, plusCode = true, title = "ABC Builders")
        assertEquals(8, Stamp.text(shot, all).cells.size)
        assertEquals("ABC Builders", Stamp.text(shot, all).title)
        val none = Settings(place = false, digipin = false, accuracy = false, time = false, note = false)
        assertEquals(StampText(null, null, null, emptyList()), Stamp.text(shot, none))
    }

    @Test fun worksWithoutLocation() {
        val t = Stamp.text(Shot(time, "Asia/Kolkata", note = "Shop"), Settings(address = true))
        assertEquals(listOf("Date and time"), t.cells.map { it.label })
        assertEquals("Shop", t.note)
    }

    @Test fun oldAndFalseLocationsAreNamed() {
        val none = Settings(place = false, digipin = false, accuracy = false, time = false)
        assertEquals("Not added: mock location is on", Stamp.text(shot.copy(mock = true), none).cells.single().value)
        val fake = Stamp.text(shot.copy(mock = true, address = "Somewhere"), Settings(address = true, plusCode = true, altitude = true))
        assertEquals(null, fake.address)
        assertEquals(listOf("Location", "Date and time"), fake.cells.map { it.label })
        assertEquals("5 min old", Stamp.text(shot.copy(fixTime = time - 300_000), Settings()).cells[1].value)
    }

    @Test fun fileNames() {
        assertEquals("Site-A-Pillar-3_0007_20261226_140312.jpg", Stamp.fileName(shot))
        assertEquals("Sthala_20261226_140312.jpg", Stamp.fileName(shot.copy(note = "../..", number = null)))
        assertTrue(Stamp.fileName(shot.copy(note = "ಮನೆ ಕೆಲಸ")).startsWith("ಮನೆ-ಕೆಲಸ_"))
    }

    @Test fun notesAndSettingsAreKept() {
        var s = Settings()
        for (i in 1..12) s = s.withNote("Note $i")
        s = s.withNote(" Note 8 ")
        assertEquals("Note 8", s.recentNotes.first())
        assertEquals(8, s.recentNotes.size)
        assertEquals(8, s.recentNotes.toSet().size)
        val json = Json { ignoreUnknownKeys = true }
        assertEquals(s, json.decodeFromString<Settings>(json.encodeToString(s)))
        assertEquals(Settings(), json.decodeFromString<Settings>("""{"later":1}"""))
    }
}
