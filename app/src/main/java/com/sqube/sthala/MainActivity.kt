package com.sqube.sthala

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sqube.sthala.ui.*
import com.sqube.sthala.ui.camera.CameraScreen
import com.sqube.sthala.ui.camera.CameraViewModel
import com.sqube.sthala.ui.gallery.GalleryScreen
import com.sqube.sthala.ui.gallery.GalleryViewModel
import com.sqube.sthala.ui.settings.SettingsScreen

class MainActivity : ComponentActivity() {
    private val camera: CameraViewModel by viewModels()
    private val gallery: GalleryViewModel by viewModels()
    private var atCamera = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        setContent { Look { Screens() } }
    }

    private fun may(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @Composable
    private fun Screens() {
        var page by rememberSaveable { mutableStateOf("camera") }
        var allowed by remember { mutableStateOf(may(Manifest.permission.CAMERA)) }
        var explain by remember { mutableStateOf<String?>(null) }
        var askedAt by remember { mutableLongStateOf(0L) }
        val settings by camera.settings.collectAsStateWithLifecycle()
        val message by camera.message.collectAsStateWithLifecycle()
        val failed by camera.failed.collectAsStateWithLifecycle()
        val bar = remember { SnackbarHostState() }
        LifecycleResumeEffect(Unit) {
            allowed = may(Manifest.permission.CAMERA)
            onPauseOrDispose { }
        }
        // Android answers at once when the user refused before. Then only the phone's settings can change it.
        fun refused() = SystemClock.elapsedRealtime() - askedAt < 400
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { given ->
            allowed = may(Manifest.permission.CAMERA)
            if (allowed) camera.change { it.copy(started = true) }
            if (Manifest.permission.CAMERA in given && !allowed && refused()) explain = "camera"
            if (Manifest.permission.CAMERA !in given && !may(Manifest.permission.ACCESS_COARSE_LOCATION) && refused()) explain = "location"
            camera.look()
        }
        val places = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        LaunchedEffect(message, failed) {
            (message ?: failed)?.let {
                bar.showSnackbar(it, duration = SnackbarDuration.Long)
                camera.said()
            }
        }
        atCamera = allowed && page == "camera"
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                when {
                    !allowed -> Welcome(settings.started) {
                        askedAt = SystemClock.elapsedRealtime()
                        ask.launch(arrayOf(Manifest.permission.CAMERA) + places)
                    }
                    page == "photos" -> GalleryScreen(gallery) { page = "camera" }
                    page == "settings" -> SettingsScreen(camera) { page = "camera" }
                    else -> CameraScreen(camera, gallery.photos, {
                        val here = camera.here.value
                        if (!may(Manifest.permission.ACCESS_FINE_LOCATION)) {
                            askedAt = SystemClock.elapsedRealtime()
                            ask.launch(places)
                        } else if (!here.switchedOn) {
                            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } else {
                            camera.say(when {
                                here.mock -> "A mock location app is on, so no place is added to photos. Turn it off to use your real location."
                                !here.found -> "Looking for your place. Outdoors is fastest. You can take photos already."
                                else -> "Your place is known to within ${here.accuracy?.toInt()} m. A clear view of the sky makes it better."
                            })
                        }
                    }, { page = "photos" }, { page = "settings" })
                }
            }
            SnackbarHost(bar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 150.dp))
        }
        explain?.let { what ->
            AlertDialog({ explain = null }, {
                TextButton({
                    explain = null
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                }) { Text("Open settings") }
            }, dismissButton = { TextButton({ explain = null }) { Text("Not now") } }, title = { Text(if (what == "camera") "The camera is off" else "Location is off") },
                text = { Text(if (what == "camera") "Sthala is a camera, so it needs this permission. Turn it on in the phone's settings, under Permissions." else "Photos still get the date and your note. To add the place, allow location in the phone's settings, under Permissions.") })
        }
    }

    @Composable
    private fun Welcome(again: Boolean, start: () -> Unit) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.size(132.dp).background(Gold, androidx.compose.foundation.shape.RoundedCornerShape(36.dp)), Alignment.Center) { Image(painterResource(R.drawable.icon_front), null, Modifier.requiredSize(180.dp)) }
            Text("Sthala", Modifier.padding(top = 24.dp), Color.White, style = MaterialTheme.typography.headlineSmall)
            Text("Photos with the place, date and your note on them.", Modifier.padding(top = 8.dp), Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            Text("No ads. No account. No watermark of ours. Photos stay on your phone.", Modifier.padding(top = 10.dp), Soft, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
            Button(start, Modifier.padding(top = 32.dp).fillMaxWidth().height(56.dp)) { Text(if (again) "Allow the camera" else "Start") }
            Text("Android will ask for the camera and your location. Location is optional.", Modifier.padding(top = 14.dp), Soft, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        }
    }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        if (atCamera && (code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_CAMERA)) {
            if (event.repeatCount == 0) camera.take()
            return true
        }
        return super.onKeyDown(code, event)
    }

    override fun onKeyUp(code: Int, event: KeyEvent): Boolean =
        atCamera && (code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP) || super.onKeyUp(code, event)
}
