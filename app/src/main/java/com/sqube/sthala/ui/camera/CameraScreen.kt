package com.sqube.sthala.ui.camera

import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import android.content.Context
import android.view.OrientationEventListener
import android.view.Surface
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sqube.sthala.core.Flash
import com.sqube.sthala.core.Ratio
import com.sqube.sthala.core.Settings
import com.sqube.sthala.core.Stamp
import com.sqube.sthala.data.image.Photo
import com.sqube.sthala.data.image.Photos
import com.sqube.sthala.data.location.Here
import com.sqube.sthala.ui.*
import com.sqube.sthala.ui.settings.NoteSheet
import com.sqube.sthala.ui.settings.StampSheet
import kotlinx.coroutines.delay

@Composable
fun CameraScreen(vm: CameraViewModel, photos: Photos, askLocation: () -> Unit, openGallery: () -> Unit, openSettings: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    val front by vm.front.collectAsStateWithLifecycle()
    val all by vm.photos.collectAsStateWithLifecycle()
    val waiting by vm.waiting.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    val buzz = LocalHapticFeedback.current
    var sheet by remember { mutableStateOf<String?>(null) }

    val config = LocalConfiguration.current
    val context = LocalContext.current
    val screen = remember(config) { screenTurn(context) }
    LaunchedEffect(s.ratio, front, screen) { vm.open(owner, s.ratio, front, screen) }
    LifecycleResumeEffect(Unit) {
        vm.look()
        onPauseOrDispose { vm.rest() }
    }
    val quarters = quarters(vm, screen)
    val turn by animateFloatAsState(quarters * 90f, tween(220), label = "turn")

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row {
                val hasFlash by vm.hasFlash.collectAsStateWithLifecycle()
                if (hasFlash) {
                    FlashButton(s.flash, turn) { vm.change { it.copy(flash = Flash.entries[(it.flash.ordinal + 1) % 3]) } }
                    Spacer(Modifier.width(8.dp))
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(Card).clickable(onClickLabel = "Change shape", role = Role.Button) {
                    vm.change { it.copy(ratio = Ratio.entries[(it.ratio.ordinal + 1) % 3]) }
                }.semantics { contentDescription = "Photo shape ${s.ratio.label}" }, Alignment.Center) {
                    Text(s.ratio.label, Modifier.rotate(turn), style = MaterialTheme.typography.labelMedium)
                }
            }
            PlaceChip(here, Modifier.weight(1f, false).padding(horizontal = 8.dp), askLocation)
            RoundButton(Icons.settings, "Settings", turn = turn, back = Card, onClick = openSettings)
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            // On a sideways tablet the picture is wide, on a phone it is tall.
            val lying = config.orientation == Configuration.ORIENTATION_LANDSCAPE
            val short = if (lying) minOf(maxHeight, maxWidth / s.ratio.tall) else minOf(maxWidth, maxHeight / s.ratio.tall)
            val long = short * s.ratio.tall
            Box(Modifier.size(if (lying) long else short, if (lying) short else long).clip(RoundedCornerShape(18.dp))) {
                Finder(vm, s, here, quarters, Modifier.fillMaxSize())
                // Always at the edge across from the stamp.
                val edge = listOf(Alignment.TopCenter, Alignment.CenterEnd, Alignment.BottomCenter, Alignment.CenterStart)[Math.floorMod(quarters + if (s.top) 2 else 0, 4)]
                Zooms(vm, Modifier.align(edge).padding(10.dp), turn, quarters % 2 != 0)
            }
        }

        Row(Modifier.padding(top = 10.dp).padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
            Chip(Icons.stamp, "Stamp") { sheet = "stamp" }
            Chip(Icons.pin, "Address", lit = s.address) {
                if (s.address) vm.change { it.copy(address = false) }
                else sheet = "address"
            }
            Chip(Icons.note, s.noteText.ifEmpty { "Add note" }, lit = s.noteText.isNotEmpty()) { sheet = "note" }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            LastPhoto(all.firstOrNull(), photos, waiting > 0, turn, openGallery)
            val ready by vm.ready.collectAsStateWithLifecycle()
            Shutter(ready) { buzz.performHapticFeedback(HapticFeedbackType.LongPress); vm.take() }
            RoundButton(Icons.flip, "Switch camera", Modifier.size(56.dp), turn, back = Card) { vm.flip() }
        }
    }
    when (sheet) {
        "address" -> AlertDialog(
            onDismissRequest = { sheet = null },
            title = { Text("Look up street addresses?") },
            text = { Text("While the camera is open, Sthala sends coordinates to Komoot’s Photon service over HTTPS to find nearby addresses. Photos stay on your phone. Address data © OpenStreetMap contributors.") },
            confirmButton = { TextButton(onClick = {
                sheet = null
                if (!here.allowed) askLocation()
                vm.change { it.copy(address = true) }
            }) { Text("Turn on") } },
            dismissButton = { TextButton(onClick = { sheet = null }) { Text("Cancel") } }
        )
        "stamp" -> StampSheet(vm, s, here) { sheet = null }
        "note" -> NoteSheet(s, vm::change) { sheet = null }
    }
}

@Suppress("DEPRECATION")
private fun screenTurn(context: Context) = context.getSystemService(android.view.WindowManager::class.java).defaultDisplay.rotation

/** Notices when the phone is turned, so that sideways photos get an upright stamp. */
@Composable
private fun quarters(vm: CameraViewModel, screen: Int): Int {
    val context = LocalContext.current
    var held by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                val near = ((degrees + 45) / 90) % 4
                val off = kotlin.math.abs(((degrees - near * 90 + 540) % 360) - 180)
                if (off > 35) return // in between: keep the last one
                vm.turn(intArrayOf(Surface.ROTATION_0, Surface.ROTATION_270, Surface.ROTATION_180, Surface.ROTATION_90)[near])
                held = near
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }
    // The screen itself may be turned too, on tablets.
    val turned = Math.floorMod(-held - screen, 4)
    return if (turned == 3) -1 else turned
}

@Composable
private fun Finder(vm: CameraViewModel, s: Settings, here: Here, quarters: Int, modifier: Modifier) {
    val request by vm.surface.collectAsStateWithLifecycle()
    val taken by vm.shutter.collectAsStateWithLifecycle()
    val transformer = remember { MutableCoordinateTransformer() }
    var focus by remember { mutableStateOf<Offset?>(null) }
    val blink = remember { Animatable(0f) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(if (s.heading) 250 else 1000 - now % 1000)
        }
    }
    LaunchedEffect(taken) {
        if (taken > 0) {
            blink.snapTo(0.75f)
            blink.animateTo(0f, tween(180))
        }
    }
    LaunchedEffect(focus) {
        if (focus != null) {
            delay(900)
            focus = null
        }
    }
    val words = Stamp.text(vm.shot(here, s, now), s)
    Box(modifier.background(Color(0xFF0C0D10)).clipToBounds()
        .pointerInput(Unit) { detectTransformGestures { _, _, zoom, _ -> if (zoom != 1f) vm.zoomBy(zoom) } }
        .pointerInput(Unit) {
            detectTapGestures { at ->
                val r = vm.surface.value ?: return@detectTapGestures
                focus = at
                val on = with(transformer) { at.transform() }
                vm.focus(SurfaceOrientedMeteringPointFactory(r.resolution.width.toFloat(), r.resolution.height.toFloat()).createPoint(on.x, on.y))
            }
        }
        .clearAndSetSemantics {
            contentDescription = "Camera. Stamp: " + (listOfNotNull(words.title, words.note, words.address) + words.cells.map { "${it.label} ${it.value}" }).joinToString(", ")
        }) {
        request?.let { CameraXViewfinder(it, Modifier.fillMaxSize(), coordinateTransformer = transformer) }
        Canvas(Modifier.fillMaxSize()) {
            if (s.grid) for (i in 1..2) {
                val line = Color(0x55FFFFFF)
                drawLine(line, Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height), 1.dp.toPx())
                drawLine(line, Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 1.dp.toPx())
            }
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                val sideways = quarters == 1 || quarters == -1
                val w = if (sideways) size.height else size.width
                val h = if (sideways) size.width else size.height
                n.save()
                n.translate(size.width / 2, size.height / 2)
                n.rotate(quarters * 90f)
                n.translate(-w / 2, -h / 2)
                vm.painter.draw(n, w.toInt(), h.toInt(), words, s, vm.logo(s.logo))
                n.restore()
            }
            focus?.let { drawCircle(Gold, 32.dp.toPx(), it, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())) }
            if (blink.value > 0) drawRect(Color.Black.copy(alpha = blink.value))
        }
    }
}

@Composable
private fun FlashButton(flash: Flash, turn: Float, onClick: () -> Unit) {
    Box {
        RoundButton(if (flash == Flash.OFF) Icons.flashOff else Icons.flash, "Flash ${flash.label}", turn = turn, tint = if (flash == Flash.OFF) Color.White else Gold, back = Card, onClick = onClick)
        if (flash == Flash.AUTO) Text("A", Modifier.align(Alignment.BottomEnd).padding(end = 9.dp, bottom = 5.dp), Gold, style = MaterialTheme.typography.labelSmall)
    }
}

/** Says in a few words how well the place is known. */
@Composable
private fun PlaceChip(here: Here, modifier: Modifier, ask: () -> Unit) {
    val exact = here.accuracy?.let { it <= 20 } == true
    val old = here.found && System.currentTimeMillis() - here.at > 60_000
    val (text, colour) = when {
        !here.allowed -> "Add location" to Gold
        here.mock -> "Mock location on" to Warn
        !here.switchedOn && !here.found -> "Location is off" to Warn
        !here.found -> "Finding place…" to Warn
        old -> "Weak signal" to Warn
        else -> "±${maxOf(1, here.accuracy!!.toInt())} m" to if (exact) Color(0xFF6EE7A8) else Warn
    }
    Row(modifier.clip(CircleShape).background(Card).clickable(role = Role.Button, onClick = ask).heightIn(min = 44.dp).padding(horizontal = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Icon(Icons.pin, null, Modifier.size(18.dp), colour)
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Zooms(vm: CameraViewModel, modifier: Modifier, turn: Float, tall: Boolean) {
    val zoom by vm.zoom.collectAsStateWithLifecycle()
    val buttons = @Composable {
        for (z in listOf(1f, 2f, 5f)) {
            val on = z == listOf(5f, 2f, 1f).firstOrNull { zoom >= it - 0.01f } || z == 1f && zoom < 1f
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) Color(0xB3000000) else Color.Transparent).clickable(role = Role.Button) { vm.zoomTo(z) }
                .semantics { contentDescription = "Zoom ${z.toInt()} times" }, Alignment.Center) {
                val text = if (on) (if (zoom % 1f < 0.05f) "${zoom.toInt()}×" else String.format(java.util.Locale.US, "%.1f×", zoom)) else "${z.toInt()}"
                Text(text, Modifier.rotate(turn), if (on) Gold else Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val look = modifier.clip(CircleShape).background(Color(0x73000000)).padding(4.dp)
    if (tall) Column(look, Arrangement.spacedBy(2.dp)) { buttons() } else Row(look, Arrangement.spacedBy(2.dp)) { buttons() }
}

@Composable
private fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, lit: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.clip(CircleShape).background(Card).clickable(role = Role.Button, onClick = onClick).heightIn(min = 46.dp).widthIn(max = 150.dp).padding(horizontal = 14.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), Gold)
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (lit) Gold else Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Shutter(ready: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(80.dp).border(4.dp, Color.White, CircleShape).padding(8.dp).clip(CircleShape).background(if (ready) Gold else Gold.copy(alpha = 0.35f))
        .clickable(onClickLabel = "Take photo", role = Role.Button, onClick = onClick).semantics { contentDescription = "Take photo" })
}

@Composable
private fun LastPhoto(photo: Photo?, photos: Photos, busy: Boolean, turn: Float, onClick: () -> Unit) {
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, photo?.uri) { value = photo?.let { photos.picture(it, 200)?.asImageBitmap() } }
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Card).clickable(onClickLabel = "Photos", role = Role.Button, onClick = onClick).semantics { contentDescription = "Photos" }, Alignment.Center) {
        val p = picture
        if (p != null) Image(p, null, Modifier.fillMaxSize().rotate(turn), contentScale = ContentScale.Crop) else Icon(Icons.photos, null, Modifier.size(24.dp), Color.White)
        if (busy) CircularProgressIndicator(Modifier.size(28.dp), Color.White, 3.dp)
    }
}
