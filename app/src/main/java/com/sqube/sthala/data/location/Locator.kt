package com.sqube.sthala.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.location.altitude.AltitudeConverter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.sqube.sthala.core.Coordinates
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Where the phone is. A fix is never older than it says. */
data class Here(
    val allowed: Boolean = false,
    val switchedOn: Boolean = true,
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracy: Float? = null,
    val altitude: Double? = null,
    val at: Long = 0,
    /** Another app sets a mock location. Then no place is known here. */
    val mock: Boolean = false,
    val address: String? = null,
) {
    val found get() = lat != null
}

/** Reads location and direction while the camera is open. It uses Android only, no extra library. */
class Locator(private val context: Context) : LocationListener, SensorEventListener {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val state = MutableStateFlow(Here())
    val here: StateFlow<Here> = state.asStateFlow()

    /** Where the back camera looks, from true north when the place is known. */
    var heading: Double? = null
        private set

    private var last: Location? = null
    private var mockAt = 0L
    private var running = false
    private var wantsAddress = false
    private var asked: Location? = null
    private var asking: Job? = null
    private val converter by lazy { if (Build.VERSION.SDK_INT >= 34) AltitudeConverter() else null }
    private val sentences = OnNmeaMessageListener { text, _ -> Coordinates.seaLevel(text)?.let(::height) }

    private fun has(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start() {
        val allowed = has(Manifest.permission.ACCESS_COARSE_LOCATION)
        val exact = has(Manifest.permission.ACCESS_FINE_LOCATION)
        state.update { it.copy(allowed = allowed, switchedOn = manager?.isLocationEnabled == true) }
        if (running) {
            if (!allowed || manager == null) return
            stop() // the permission may have changed
        }
        running = true
        sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        if (!allowed || manager == null) return
        val names = listOfNotNull(LocationManager.GPS_PROVIDER.takeIf { exact }, LocationManager.NETWORK_PROVIDER,
            if (Build.VERSION.SDK_INT >= 31) LocationManager.FUSED_PROVIDER else null).filter { it in manager.allProviders }
        for (name in names) {
            manager.getLastKnownLocation(name)?.let { if (age(it) < 30) take(it) }
            manager.requestLocationUpdates(name, 1000, 0f, this, Looper.getMainLooper())
        }
        // Newer phones work out the height above the sea themselves.
        if (exact && Build.VERSION.SDK_INT < 34) manager.addNmeaListener(sentences, main)
    }

    fun stop() {
        running = false
        sensors?.unregisterListener(this)
        heading = null
        manager?.removeUpdates(this)
        manager?.removeNmeaListener(sentences)
    }

    private fun age(l: Location) = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1e9

    /**
     * The best place wins; a rough one never replaces a fresh, exact one.
     * A mock location is never used. A mock app often replaces only the satellites, so the real place from
     * Wi-Fi and mobile masts still counts. The mixed source doesn't then, as it may be built on the mock one.
     */
    private fun take(l: Location): Boolean {
        if (if (Build.VERSION.SDK_INT >= 31) l.isMock else @Suppress("DEPRECATION") l.isFromMockProvider) {
            mockAt = SystemClock.elapsedRealtime()
            if (last?.let { age(it) < 30 } == true) return false // the real place is still fresh
            last = null
            asked = null
            asking?.cancel()
            state.update { Here(it.allowed, true, mock = true) }
            return false
        }
        if (mockAt > 0 && SystemClock.elapsedRealtime() - mockAt < 10_000 && l.provider != LocationManager.NETWORK_PROVIDER) return false
        last?.let { if (age(it) < 10 && l.accuracy > it.accuracy * 1.5f) return true }
        last = l
        state.update {
            val moved = asked?.distanceTo(l) ?: 0f
            it.copy(lat = l.latitude, lon = l.longitude, accuracy = l.accuracy, mock = false, switchedOn = true,
                at = System.currentTimeMillis() - (age(l) * 1000).toLong(), address = if (moved > 100) null else it.address)
        }
        findAddress()
        return true
    }

    override fun onLocationChanged(location: Location) {
        if (!take(location)) return
        if (Build.VERSION.SDK_INT < 34 || !location.hasAltitude()) return
        scope.launch(Dispatchers.IO) {
            val copy = Location(location)
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    if (!copy.hasMslAltitude()) converter?.addMslAltitudeToLocation(context, copy)
                    if (copy.hasMslAltitude()) withContext(Dispatchers.Main) { height(copy.mslAltitudeMeters) }
                }
            } catch (e: IOException) {
                // The satellites' own sentence still gives the height.
            } catch (e: IllegalArgumentException) {
                // A location without all it needs.
            }
        }
    }

    private fun height(metres: Double) = state.update {
        val old = it.altitude
        it.copy(altitude = if (old == null || kotlin.math.abs(metres - old) > 30) metres else old + 0.2 * (metres - old))
    }

    override fun onProviderEnabled(provider: String) = state.update { it.copy(switchedOn = manager?.isLocationEnabled == true) }
    override fun onProviderDisabled(provider: String) = state.update { it.copy(switchedOn = manager?.isLocationEnabled == true) }
    @Deprecated("Android 10 still calls this") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    // ---- address

    /** The address comes from the phone's own address service, usually Google. It is only asked when the user wants it. */
    fun address(on: Boolean) {
        wantsAddress = on
        if (!on) {
            asking?.cancel()
            asked = null
            state.update { it.copy(address = null) }
        } else {
            findAddress()
        }
    }

    private fun findAddress() {
        val l = last ?: return
        if (!wantsAddress || asking?.isActive == true || !Geocoder.isPresent()) return
        asked?.let { if (state.value.address != null && it.distanceTo(l) < 25) return }
        asking = scope.launch {
            val found = lookUp(l)
            asked = l
            if (found != null && wantsAddress) state.update { it.copy(address = found) }
            else kotlinx.coroutines.delay(5000) // no network: try again a little later
        }
    }

    private suspend fun lookUp(l: Location): String? = withContext(Dispatchers.IO) {
        val coder = Geocoder(context, Locale.ENGLISH)
        val found: Address? = if (Build.VERSION.SDK_INT >= 33) {
            suspendCancellableCoroutine { next ->
                coder.getFromLocation(l.latitude, l.longitude, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(list: MutableList<Address>) = next.resume(list.firstOrNull())
                    override fun onError(message: String?) = next.resume(null)
                })
            }
        } else {
            try {
                @Suppress("DEPRECATION") coder.getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()
            } catch (e: IOException) {
                null
            }
        }
        // Without the Plus Code that Google puts in front when a place has no street.
        found?.getAddressLine(0)?.replace(Regex("^[23456789CFGHJMPQRVWX]{4,8}\\+[23456789CFGHJMPQRVWX]{2,3},? *"), "")?.trim()?.ifEmpty { null }
    }

    // ---- direction

    private val matrix = FloatArray(9)

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(matrix, event.values.copyOf(minOf(4, event.values.size)))
        // The back camera looks along the negative z axis. Straight down it has no direction, so the top edge is used.
        val flat = kotlin.math.hypot(matrix[2], matrix[5]) < 0.3f
        val east = if (flat) matrix[1] else -matrix[2]
        val north = if (flat) matrix[4] else -matrix[5]
        val shift = last?.let { GeomagneticField(it.latitude.toFloat(), it.longitude.toFloat(), 0f, System.currentTimeMillis()).declination } ?: 0f
        heading = (Math.toDegrees(atan2(east, north).toDouble()) + shift + 360) % 360
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
