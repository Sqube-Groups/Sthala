package com.sqube.sthala.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.sqube.sthala.core.Settings
import com.sqube.sthala.core.Stamp
import com.sqube.sthala.core.Template
import com.sqube.sthala.data.location.Here
import com.sqube.sthala.ui.*
import com.sqube.sthala.ui.camera.CameraViewModel

/** Style and content of the stamp, with the camera still visible above. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StampSheet(vm: CameraViewModel, s: Settings, here: Here, close: () -> Unit) {
    ModalBottomSheet(close, scrimColor = Color(0x33000000)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Text("Stamp", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            // An example stands in until the place is known.
            val shot = vm.shot(if (here.found) here else Here(lat = 12.9716, lon = 77.5946, accuracy = 4f, at = System.currentTimeMillis()), s)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                for (t in Template.entries) {
                    val on = t == s.template
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton) { vm.change { it.copy(template = t) } }
                        .semantics { selected = on; contentDescription = t.label }, horizontalAlignment = Alignment.CenterHorizontally) {
                        val picture = Brush.linearGradient(listOf(Color(0xFF6FA8C9), Color(0xFFB9C48B), Color(0xFF7C6A4C)))
                        Canvas(Modifier.fillMaxWidth().aspectRatio(0.95f).clip(RoundedCornerShape(14.dp)).background(picture).border(if (on) 3.dp else 0.dp, if (on) Gold else Color.Transparent, RoundedCornerShape(14.dp))) {
                            drawIntoCanvas { vm.painter.draw(it.nativeCanvas, size.width.toInt(), size.height.toInt(), Stamp.text(shot, s), s.copy(template = t, size = com.sqube.sthala.core.Size.LARGE), vm.logo(s.logo)) }
                        }
                        Text(t.label, Modifier.padding(vertical = 8.dp), if (on) Gold else Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Section("Show on the photo")
            Toggle("Address", s.address, "Send coordinates over HTTPS to Komoot’s Photon service while the camera is open. Address data © OpenStreetMap contributors.") { on -> vm.change { it.copy(address = on) } }
            Toggle("Coordinates", s.place, null) { on -> vm.change { it.copy(place = on) } }
            Toggle("DIGIPIN", s.digipin, "India Post's digital address, exact to about 4 m") { on -> vm.change { it.copy(digipin = on) } }
            Toggle("Date and time", s.time) { on -> vm.change { it.copy(time = on) } }
            Toggle("Accuracy", s.accuracy, "How exact the location is") { on -> vm.change { it.copy(accuracy = on) } }
            Toggle("Note", s.note) { on -> vm.change { it.copy(note = on) } }
            Toggle("Height above the sea", s.altitude) { on -> vm.change { it.copy(altitude = on) } }
            Toggle("Direction", s.heading, "Where the camera looks, such as 248° W") { on -> vm.change { it.copy(heading = on) } }
            Toggle("Photo number", s.number, "Counts up: next is ${s.nextNumber}") { on -> vm.change { it.copy(number = on) } }
            Toggle("Plus Code", s.plusCode, "A short code that Google Maps can find") { on -> vm.change { it.copy(plusCode = on) } }
        }
    }
}

/** A note for the next photos, with the last ones to tap. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteSheet(s: Settings, change: ((Settings) -> Settings) -> Unit, close: () -> Unit) {
    var text by remember { mutableStateOf(s.noteText) }
    val focus = remember { FocusRequester() }
    val save = { t: String ->
        change { it.withNote(t).copy(note = true) }
        close()
    }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Text("Note on the photo", style = MaterialTheme.typography.titleLarge)
            Text("It stays for the next photos until you change it.", color = Soft, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(text, { text = it.take(120) }, Modifier.fillMaxWidth().padding(vertical = 14.dp).focusRequester(focus), label = { Text("Site, work or name") },
                placeholder = { Text("Site A - Pillar 3") }, maxLines = 2, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { save(text) })
            if (s.recentNotes.isNotEmpty()) {
                Choices(s.recentNotes, s.noteText.ifEmpty { null }, { it ?: "" }) { save(it ?: "") }
                Spacer(Modifier.height(16.dp))
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                if (s.noteText.isNotEmpty()) FilledTonalButton({ save("") }, Modifier.weight(1f).height(52.dp)) { Text("Remove") }
                Button({ save(text) }, Modifier.weight(1f).height(52.dp)) { Text("Save") }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
