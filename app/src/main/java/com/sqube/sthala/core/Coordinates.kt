package com.sqube.sthala.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Ways to write a place. All of them are worked out on the phone. */
object Coordinates {
    fun decimal(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.6f° %s, %.6f° %s", abs(lat), if (lat < 0) "S" else "N", abs(lon), if (lon < 0) "W" else "E")

    fun dms(lat: Double, lon: Double): String = "${dms(lat)} ${if (lat < 0) "S" else "N"}, ${dms(lon)} ${if (lon < 0) "W" else "E"}"

    private fun dms(value: Double): String {
        val tenths = (abs(value) * 36000).roundToLong()
        return String.format(Locale.US, "%d°%02d'%04.1f\"", tenths / 36000, tenths / 600 % 60, tenths % 600 / 10.0)
    }

    /** For other apps: 12.971600,77.594600. */
    fun plain(lat: Double, lon: Double): String = String.format(Locale.US, "%.6f,%.6f", lat, lon)

    /** The grid that surveyors use. Null near the poles, where it does not exist. */
    fun utm(lat: Double, lon: Double): String? {
        if (lat < -80 || lat > 84) return null
        val east = if (lon >= 180) lon - 360 else lon
        var zone = floor((east + 180) / 6).toInt() + 1
        if (lat >= 56 && lat < 64 && east >= 3 && east < 12) zone = 32
        if (lat >= 72 && east >= 0 && east < 42) zone = if (east < 9) 31 else if (east < 21) 33 else if (east < 33) 35 else 37
        val a = 6378137.0
        val f = 1 / 298.257223563
        val e2 = f * (2 - f)
        val ep = e2 / (1 - e2)
        val phi = Math.toRadians(lat)
        val n = a / sqrt(1 - e2 * sin(phi).pow(2))
        val t = tan(phi).pow(2)
        val c = ep * cos(phi).pow(2)
        val w = Math.toRadians(east - (zone * 6 - 183)) * cos(phi)
        val m = a * ((1 - e2 / 4 - 3 * e2.pow(2) / 64 - 5 * e2.pow(3) / 256) * phi -
            (3 * e2 / 8 + 3 * e2.pow(2) / 32 + 45 * e2.pow(3) / 1024) * sin(2 * phi) +
            (15 * e2.pow(2) / 256 + 45 * e2.pow(3) / 1024) * sin(4 * phi) - 35 * e2.pow(3) / 3072 * sin(6 * phi))
        val x = 500000 + 0.9996 * n * (w + (1 - t + c) * w.pow(3) / 6 + (5 - 18 * t + t * t + 72 * c - 58 * ep) * w.pow(5) / 120)
        var y = 0.9996 * (m + n * tan(phi) * (w * w / 2 + (5 - t + 9 * c + 4 * c * c) * w.pow(4) / 24 + (61 - 58 * t + t * t + 600 * c - 330 * ep) * w.pow(6) / 720))
        if (lat < 0) y += 10000000
        val band = "CDEFGHJKLMNPQRSTUVWX"[minOf(19, floor((lat + 80) / 8).toInt())]
        return String.format(Locale.US, "%d%s %d E %d N", zone, band, x.roundToLong(), y.roundToLong())
    }

    private val DIGIPIN = arrayOf("FC98", "J327", "K456", "LMPT")

    /** India Post's digital address: ten characters for a square of about 4 m. Null outside India's grid. */
    fun digipin(lat: Double, lon: Double): String? {
        var south = 2.5
        var west = 63.5
        var side = 36.0
        if (lat < south || lat >= south + side || lon < west || lon >= west + side) return null
        val code = StringBuilder()
        repeat(10) { i ->
            side /= 4
            val row = floor((lat - south) / side).toInt().coerceIn(0, 3)
            val column = floor((lon - west) / side).toInt().coerceIn(0, 3)
            code.append(DIGIPIN[3 - row][column])
            if (i == 2 || i == 5) code.append('-')
            south += row * side
            west += column * side
        }
        return code.toString()
    }

    private const val PLUS = "23456789CFGHJMPQRVWX"

    /** A Plus Code, which map apps can search for. */
    fun plusCode(lat: Double, lon: Double): String {
        var y = floor((lat.coerceIn(-90.0, 90.0) + 90) * 8000 + 1e-6).toLong().coerceIn(0, 180L * 8000 - 1)
        var x = Math.floorMod(floor((lon + 180) * 8000 + 1e-6).toLong(), 360L * 8000)
        val code = CharArray(10)
        for (i in 8 downTo 0 step 2) {
            code[i] = PLUS[(y % 20).toInt()]
            code[i + 1] = PLUS[(x % 20).toInt()]
            y /= 20
            x /= 20
        }
        return String(code, 0, 8) + "+" + String(code, 8, 2)
    }

    private val WINDS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    fun heading(degrees: Double): String {
        val d = Math.floorMod(degrees.roundToLong(), 360L)
        return "$d° ${WINDS[((d + 22) / 45 % 8).toInt()]}"
    }

    /** Height above the sea from a satellite sentence. The plain satellite height is about 90 m off in India. */
    fun seaLevel(nmea: String?): Double? {
        if (nmea == null || !nmea.startsWith("GGA", 3)) return null
        val p = nmea.split(",")
        return if (p.size < 11 || p[6].isEmpty() || p[6] == "0" || p[10] != "M") null else p[9].toDoubleOrNull()
    }
}
