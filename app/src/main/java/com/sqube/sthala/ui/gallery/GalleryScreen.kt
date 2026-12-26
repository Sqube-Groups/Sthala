package com.sqube.sthala.ui.gallery

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sqube.sthala.App
import com.sqube.sthala.core.Coordinates
import com.sqube.sthala.data.image.Photo
import com.sqube.sthala.ui.*
import com.sqube.sthala.ui.settings.Page
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class GalleryViewModel(app: Application) : AndroidViewModel(app) {
    private val parts = app as App
    val photos = parts.photos
    val report = MutableStateFlow<Uri?>(null)
    val working = MutableStateFlow(false)
    val problem = MutableStateFlow(false)

    fun refresh() = viewModelScope.launch { photos.refresh() }
    fun delete(some: Collection<Photo>) = viewModelScope.launch { photos.delete(some) }

    fun makeReport(some: List<Photo>) {
        if (working.value) return
        working.value = true
        viewModelScope.launch {
            try {
                report.value = photos.report(some, parts.store.settings.value)
            } catch (e: IOException) {
                problem.value = true
            } finally {
                working.value = false
            }
        }
    }
}

private fun Context.share(uris: List<Uri>, type: String) {
    val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    i.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    i.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    startActivity(Intent.createChooser(i, null))
}

private fun day(time: Long): String {
    val d = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (d) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> d.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(vm: GalleryViewModel, back: () -> Unit) {
    val all by vm.photos.all.collectAsStateWithLifecycle()
    val working by vm.working.collectAsStateWithLifecycle()
    val report by vm.report.collectAsStateWithLifecycle()
    val problem by vm.problem.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var open by remember { mutableStateOf<Uri?>(null) }
    var chosen by remember { mutableStateOf(emptySet<Uri>()) }
    var deleting by remember { mutableStateOf<List<Photo>>(emptyList()) }
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(report) {
        report?.let {
            vm.report.value = null
            chosen = emptySet()
            Toast.makeText(context, "Saved in Downloads/Sthala", Toast.LENGTH_SHORT).show()
            context.share(listOf(it), "application/pdf")
        }
    }
    LaunchedEffect(problem) {
        if (problem) Toast.makeText(context, "The report could not be saved. Is the storage full?", Toast.LENGTH_LONG).show()
        vm.problem.value = false
    }
    if (deleting.isNotEmpty()) AlertDialog({ deleting = emptyList() }, { TextButton({ vm.delete(deleting); chosen = emptySet(); deleting = emptyList() }) { Text("Delete") } },
        dismissButton = { TextButton({ deleting = emptyList() }) { Text("Keep") } },
        title = { Text(if (deleting.size == 1) "Delete this photo?" else "Delete ${deleting.size} photos?") }, text = { Text("They are removed from your phone.".takeIf { deleting.size > 1 } ?: "It is removed from your phone.") })

    val at = all.indexOfFirst { it.uri == open }
    if (at >= 0) {
        Viewer(vm, all, at, { open = null }, { open = it }) { deleting = listOf(it) }
        return
    }
    val some = all.filter { it.uri in chosen }
    BackHandler(chosen.isNotEmpty()) { chosen = emptySet() }
    Page(if (chosen.isEmpty()) "Photos" else "${chosen.size} chosen", { if (chosen.isEmpty()) back() else chosen = emptySet() }, {
        if (chosen.isNotEmpty()) {
            if (working) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 3.dp)
            else RoundButton(Icons.pdf, "PDF report", back = Color.Transparent) { vm.makeReport(some) }
            RoundButton(Icons.share, "Share", back = Color.Transparent) { context.share(some.map { it.uri }, "image/jpeg") }
            RoundButton(Icons.delete, "Delete", back = Color.Transparent) { deleting = some }
        } else if (all.isNotEmpty()) {
            TextButton({ chosen = all.filter { day(it.time) == day(all[0].time) }.map { it.uri }.toSet() }) { Text("Choose") }
        }
    }) {
        if (all.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(40.dp), Alignment.Center) { Text("Your photos will be here.\n\nThey are also in your phone's gallery, in the Sthala folder.", color = Soft, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge) }
        }
        LazyVerticalGrid(GridCells.Adaptive(112.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((name, list) in all.groupBy { day(it.time) }) {
                item(name, { GridItemSpan(maxLineSpan) }) { Text(name, Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp), Color.White, style = MaterialTheme.typography.titleMedium) }
                items(list, { it.uri.toString() }) { p ->
                    val on = p.uri in chosen
                    val flip = { chosen = if (on) chosen - p.uri else chosen + p.uri }
                    val picture by produceState<ImageBitmap?>(null, p.uri) { value = vm.photos.picture(p, 360)?.asImageBitmap() }
                    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Card)
                        .combinedClickable(onLongClick = flip, onClick = { if (chosen.isEmpty()) open = p.uri else flip() })
                        .semantics { selected = on; contentDescription = "Photo ${p.shot?.note.orEmpty()} ${p.name}" }) {
                        picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        if (on) Box(Modifier.fillMaxSize().background(Color(0x66000000))) {
                            Icon(Icons.check, null, Modifier.align(Alignment.TopEnd).padding(6.dp).clip(CircleShape).background(Gold).padding(3.dp).size(20.dp), Color.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Viewer(vm: GalleryViewModel, all: List<Photo>, at: Int, back: () -> Unit, moved: (Uri) -> Unit, delete: (Photo) -> Unit) {
    val pager = rememberPagerState(at) { all.size }
    val context = LocalContext.current
    val photo = all.getOrNull(pager.settledPage) ?: return
    LaunchedEffect(photo.uri) { moved(photo.uri) }
    Page(photo.shot?.note?.ifBlank { null } ?: "Photo", back) {
        HorizontalPager(pager, Modifier.weight(1f), key = { all.getOrNull(it)?.uri?.toString() ?: it }) { i -> all.getOrNull(i)?.let { ZoomPicture(vm, it) } }
        val lat = photo.shot?.lat
        val lon = photo.shot?.lon
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.SpaceEvenly) {
            Action(Icons.share, "Share") { context.share(listOf(photo.uri), "image/jpeg") }
            if (lat != null && lon != null) {
                Action(Icons.copy, "Copy place") {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Coordinates", Coordinates.plain(lat, lon)))
                    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                }
                Action(Icons.map, "Map") {
                    val p = Coordinates.plain(lat, lon)
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$p?q=$p")))
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "No map app found", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Action(Icons.delete, "Delete") { delete(photo) }
        }
    }
}

@Composable
private fun Action(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundButton(icon, name, back = Card, onClick = onClick)
        Text(name, Modifier.padding(top = 4.dp), Soft, style = MaterialTheme.typography.labelMedium)
    }
}

/** Two fingers zoom and move; one finger still turns the page when the photo is not zoomed. */
@Composable
private fun ZoomPicture(vm: GalleryViewModel, photo: Photo) {
    val picture by produceState<ImageBitmap?>(null, photo.uri) { value = vm.photos.picture(photo, 2400)?.asImageBitmap() }
    var scale by remember { mutableFloatStateOf(1f) }
    var move by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                if (event.changes.size > 1 || scale > 1f) {
                    scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                    val far = Offset(size.width * (scale - 1) / 2, size.height * (scale - 1) / 2)
                    val next = move + event.calculatePan()
                    move = Offset(next.x.coerceIn(-far.x, far.x), next.y.coerceIn(-far.y, far.y))
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }, Alignment.Center) {
        picture?.let { Image(it, photo.name, Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = move.x, translationY = move.y), contentScale = ContentScale.Fit) }
    }
}
