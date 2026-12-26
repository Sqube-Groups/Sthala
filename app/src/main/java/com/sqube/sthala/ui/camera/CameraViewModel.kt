package com.sqube.sthala.ui.camera

import android.app.Application
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraUnavailableException
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.MeteringPoint
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.sqube.sthala.App
import com.sqube.sthala.core.Flash
import com.sqube.sthala.core.Ratio
import com.sqube.sthala.core.Settings
import com.sqube.sthala.core.Shot
import com.sqube.sthala.data.location.Here
import java.time.ZoneId
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Runs the camera and collects what belongs to a photo at the moment it is taken. */
class CameraViewModel(app: Application) : AndroidViewModel(app) {
    private val parts = app as App
    val settings = parts.store.settings
    val here = parts.locator.here
    val photos = parts.photos.all
    val waiting = parts.saver.waiting
    val failed = parts.saver.failed
    val painter get() = parts.saver.painter

    private val request = MutableStateFlow<SurfaceRequest?>(null)
    val surface: StateFlow<SurfaceRequest?> = request.asStateFlow()
    private val words = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = words.asStateFlow()
    private val taken = MutableStateFlow(0)
    /** Goes up with every photo, for the short flash on the screen. */
    val shutter: StateFlow<Int> = taken.asStateFlow()
    private val faces = MutableStateFlow(false)
    val front: StateFlow<Boolean> = faces.asStateFlow()
    private val closer = MutableStateFlow(1f)
    val zoom: StateFlow<Float> = closer.asStateFlow()
    private val light = MutableStateFlow(true)
    val hasFlash: StateFlow<Boolean> = light.asStateFlow()

    private val open = MutableStateFlow(false)
    /** The camera has started and can take a photo. */
    val ready: StateFlow<Boolean> = open.asStateFlow()

    private var camera: Camera? = null
    private var capture: ImageCapture? = null
    private var busy = false
    /** How the phone is held: 0 upright, 1 to 3 quarter turns. */
    private var held = Surface.ROTATION_0

    init {
        viewModelScope.launch { parts.photos.refresh() }
    }

    fun change(how: (Settings) -> Settings) {
        parts.store.change(how)
        parts.locator.address(settings.value.address)
        flash()
    }

    fun setLogo(from: android.net.Uri?) = viewModelScope.launch {
        try {
            parts.store.setLogo(from)
        } catch (e: java.io.IOException) {
            say("This picture can't be opened.")
        }
    }

    fun logo(id: Int) = parts.store.logo(id)

    fun look() {
        parts.locator.start()
        parts.locator.address(settings.value.address)
    }

    fun rest() = parts.locator.stop()

    /** Shows the camera until the caller is cancelled. [screen] is how the screen is turned, which changes on tablets. */
    suspend fun open(owner: LifecycleOwner, ratio: Ratio, front: Boolean, screen: Int) {
        val shape = ResolutionSelector.Builder().setAspectRatioStrategy(
            if (ratio == Ratio.R16_9) AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY else AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
        val preview = Preview.Builder().setResolutionSelector(shape).setTargetRotation(screen).build().apply { setSurfaceProvider { request.value = it } }
        val photo = ImageCapture.Builder().setResolutionSelector(shape).setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).setJpegQuality(96).setTargetRotation(held).build()
        val provider = ProcessCameraProvider.awaitInstance(getApplication())
        try {
            val want = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val other = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            provider.unbindAll()
            val found = provider.bindToLifecycle(owner, if (provider.hasCamera(want)) want else other, preview, photo)
            camera = found
            capture = photo
            light.value = found.cameraInfo.hasFlashUnit()
            closer.value = 1f
            flash()
            open.value = true
            awaitCancellation()
        } catch (e: IllegalArgumentException) {
            say("This phone's camera can't be opened.")
        } catch (e: CameraUnavailableException) {
            say("The camera is busy. Close other camera apps and try again.")
        } finally {
            open.value = false
            capture = null
            camera = null
            busy = false
            provider.unbindAll()
        }
    }

    private fun flash() {
        capture?.flashMode = when (settings.value.flash) {
            Flash.AUTO -> ImageCapture.FLASH_MODE_AUTO
            Flash.ON -> ImageCapture.FLASH_MODE_ON
            Flash.OFF -> ImageCapture.FLASH_MODE_OFF
        }
    }

    fun flip() {
        faces.value = !faces.value
    }

    fun turn(rotation: Int) {
        held = rotation
        capture?.targetRotation = rotation
    }

    fun zoomBy(factor: Float) = zoomTo(closer.value * factor)

    fun zoomTo(value: Float) {
        val c = camera ?: return
        val range = c.cameraInfo.zoomState.value ?: return
        closer.value = value.coerceIn(range.minZoomRatio, minOf(range.maxZoomRatio, 10f))
        c.cameraControl.setZoomRatio(closer.value)
    }

    fun focus(point: MeteringPoint) {
        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
    }

    /** The details of a photo taken now; also used for the live preview. */
    fun shot(h: Here, s: Settings, time: Long = System.currentTimeMillis()) = Shot(time, ZoneId.systemDefault().id, h.lat, h.lon, h.accuracy, h.altitude, h.at, h.mock,
        if (s.heading) parts.locator.heading?.let { if (faces.value) (it + 180) % 360 else it } else null, h.address, s.noteText, if (s.number) s.nextNumber else null)

    fun take() {
        val photo = capture ?: return say("The camera is still starting. Try again in a moment.")
        if (busy) return
        busy = true
        val s = settings.value
        val shot = shot(here.value, s)
        val file = try {
            parts.saver.prepare(shot, s)
        } catch (e: java.io.IOException) {
            busy = false
            say("The photo could not be saved. Is the storage full?")
            return
        }
        if (s.number) parts.store.takeNumber()
        taken.value++
        photo.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(getApplication()), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                busy = false
                parts.saver.ready(file)
            }

            override fun onError(e: ImageCaptureException) {
                busy = false
                parts.saver.forget(file)
                if (s.number) parts.store.change { it.copy(nextNumber = minOf(it.nextNumber, s.nextNumber)) }
                say(if (e.imageCaptureError == ImageCapture.ERROR_FILE_IO) "The photo could not be saved. Is the storage full?" else "The photo was not taken. Please try again.")
            }
        })
    }

    fun say(text: String) {
        words.value = text
    }

    fun said() {
        words.value = null
        parts.saver.seen()
    }
}
