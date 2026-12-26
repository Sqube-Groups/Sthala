package com.sqube.sthala.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sqube.sthala.BuildConfig
import com.sqube.sthala.core.*
import com.sqube.sthala.ui.*
import com.sqube.sthala.ui.camera.CameraViewModel

private val COLOURS = listOf(0xFFFFC83D to "Gold", 0xFFFFFFFF to "White", 0xFF7CE7AC to "Green", 0xFF7CC8FF to "Blue", 0xFFFF9B7A to "Orange", 0xFFFF8FB8 to "Pink")

@Composable
fun Page(title: String, back: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.back, "Back", back = Color.Transparent, onClick = back)
            Text(title, Modifier.weight(1f).padding(start = 4.dp), Color.White, maxLines = 1, style = MaterialTheme.typography.titleLarge)
            actions()
        }
        content()
    }
}

@Composable
fun SettingsScreen(vm: CameraViewModel, back: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var policy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) vm.setLogo(it) }
    if (policy) {
        val context = LocalContext.current
        val text = remember { context.assets.open("privacy.txt").bufferedReader().use { it.readText() }.substringAfter('\n').trim() }
        Page("Privacy policy", { policy = false }) {
            SelectionContainer { Text(text, Modifier.verticalScroll(rememberScrollState()).padding(20.dp), Color(0xFFDADBE0), style = MaterialTheme.typography.bodyMedium) }
        }
        return
    }
    Page("Settings", back) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Section("Your name and logo")
                var title by remember { mutableStateOf(s.title) }
                OutlinedTextField(title, { v -> title = v.take(60); vm.change { it.copy(title = title) } }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Company, project or your name") },
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words))
                Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    val logo = remember(s.logo) { vm.logo(s.logo)?.asImageBitmap() }
                    if (logo != null) Image(logo, "Your logo", Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
                    FilledTonalButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.height(48.dp)) { Text(if (logo == null) "Add your logo" else "Change logo") }
                    if (logo != null) TextButton({ vm.setLogo(null) }) { Text("Remove") }
                }

                Section("Coordinates")
                Choices(PlaceFormat.entries, s.placeFormat, { it.label }) { v -> vm.change { it.copy(placeFormat = v) } }
                Section("Date and time")
                Choices(TimeFormat.entries, s.timeFormat, { it.label }) { v -> vm.change { it.copy(timeFormat = v) } }

                Section("Look of the stamp")
                Choices(Size.entries, s.size, { it.label }) { v -> vm.change { it.copy(size = v) } }
                Spacer(Modifier.height(10.dp))
                Choices(listOf(false, true), s.top, { if (it) "At the top" else "At the bottom" }) { v -> vm.change { it.copy(top = v) } }
                Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(6.dp)) {
                    for ((c, name) in COLOURS) {
                        val on = c == s.colour
                        Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.RadioButton) { vm.change { it.copy(colour = c) } }.semantics { selected = on; contentDescription = name }, Alignment.Center) {
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(if (on) 3.dp else 0.dp, if (on) Color.White else Color.Transparent, CircleShape))
                            if (on) Icon(Icons.check, null, Modifier.size(20.dp), Color.Black)
                        }
                    }
                }
                Text("Darkness behind the text", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.bodyLarge)
                Slider(s.dark, { v -> vm.change { it.copy(dark = v) } }, valueRange = 0.2f..1f)

                Section("Camera")
                Toggle("Keep the photo without stamp too", s.keepOriginal, "Saved in Pictures/Sthala/Originals") { on -> vm.change { it.copy(keepOriginal = on) } }
                Toggle("Grid lines", s.grid, "Help to keep the camera straight") { on -> vm.change { it.copy(grid = on) } }
                var number by remember(s.nextNumber) { mutableStateOf(s.nextNumber.toString()) }
                OutlinedTextField(number, { v -> number = v.filter(Char::isDigit).take(6); number.toIntOrNull()?.let { n -> vm.change { it.copy(nextNumber = n) } } }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    label = { Text("Next photo number") }, supportingText = { Text("Used when Photo number is on in Stamp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

                Section("About")
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { policy = true }.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) { Text("Privacy policy", style = MaterialTheme.typography.bodyLarge) }
                Text("Sthala ${BuildConfig.VERSION_NAME} · Made by Sqube\nThe volume keys also take a photo.", color = Soft, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
