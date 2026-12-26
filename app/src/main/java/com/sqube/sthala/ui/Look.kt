package com.sqube.sthala.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Gold = Color(0xFFFFC83D)
val Card = Color(0xFF1C1D21)
val Soft = Color(0xFFA9ABB3)
val Warn = Color(0xFFFF9F43)

@Composable
fun Look(content: @Composable () -> Unit) {
    val assets = LocalContext.current.assets
    val type = remember {
        @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
        val family = FontFamily(listOf(400, 500, 600).map {
            Font("outfit.ttf", assets, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
        })
        val t = Typography()
        Typography(titleLarge = t.titleLarge.copy(fontFamily = family, fontWeight = FontWeight.SemiBold), titleMedium = t.titleMedium.copy(fontFamily = family, fontWeight = FontWeight.SemiBold),
            bodyLarge = t.bodyLarge.copy(fontFamily = family), bodyMedium = t.bodyMedium.copy(fontFamily = family), bodySmall = t.bodySmall.copy(fontFamily = family),
            labelLarge = t.labelLarge.copy(fontFamily = family, fontWeight = FontWeight.SemiBold), labelMedium = t.labelMedium.copy(fontFamily = family), labelSmall = t.labelSmall.copy(fontFamily = family),
            headlineSmall = t.headlineSmall.copy(fontFamily = family, fontWeight = FontWeight.SemiBold))
    }
    MaterialTheme(darkColorScheme(primary = Gold, onPrimary = Color(0xFF241A00), secondary = Gold, background = Color.Black, surface = Color(0xFF121317), onSurface = Color.White,
        surfaceContainerLow = Color(0xFF121317), surfaceContainer = Card, surfaceContainerHigh = Card, surfaceContainerHighest = Color(0xFF2A2B31),
        onSurfaceVariant = Soft, outline = Color(0xFF6B6D76), secondaryContainer = Color(0xFF4A3B0C), onSecondaryContainer = Color(0xFFFFE6A3)), typography = type, content = content)
}

/** Simple line icons on a 24 grid. */
object Icons {
    private fun icon(vararg paths: String, solid: Boolean = false) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        for (p in paths) addPath(addPathNodes(p), fill = if (solid) SolidColor(Color.White) else null, stroke = if (solid) null else SolidColor(Color.White),
            strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()

    val flash = icon("M13,3 L6,13.5 H11.5 L11,21 L18,10.5 H12.5 Z")
    val flashOff = icon("M13,3 L10.5,6.8 M8,10.5 L6,13.5 H11.5 L11,21 L14.2,16.2 M16,13.5 L18,10.5 H13 M4,4 L20,20")
    val flip = icon("M4,11 A8,8 0 0 1 18.5,7 M19,3.5 V7.5 H15 M20,13 A8,8 0 0 1 5.5,17 M5,20.5 V16.5 H9")
    val settings = icon("M4,7 H13 M19,7 H20 M4,17 H5 M11,17 H20", "M16,4.5 A2.5,2.5 0 1 0 16,9.5 A2.5,2.5 0 1 0 16,4.5 Z", "M8,14.5 A2.5,2.5 0 1 0 8,19.5 A2.5,2.5 0 1 0 8,14.5 Z")
    val stamp = icon("M4,5 H20 V19 H4 Z", "M7,13.5 H17 M7,16 H13")
    val note = icon("M5,19 L5.8,15.2 L16,5 L19,8 L8.8,18.2 Z M14,7 L17,10")
    val pin = icon("M12,21 C12,21 5,14.8 5,10 A7,7 0 0 1 19,10 C19,14.8 12,21 12,21 Z", "M12,7.5 A2.5,2.5 0 1 0 12,12.5 A2.5,2.5 0 1 0 12,7.5 Z")
    val back = icon("M14.5,5 L7.5,12 L14.5,19")
    val close = icon("M7,7 L17,17 M17,7 L7,17")
    val share = icon("M12,15 V4 M8,7.5 L12,3.5 L16,7.5 M6,11 H5 V20 H19 V11 H18")
    val copy = icon("M9,9 H19 V20 H9 Z M15,9 V4 H5 V15 H9")
    val delete = icon("M5,7 H19 M10,7 V4 H14 V7 M7,7 L8,20 H16 L17,7 M10.5,11 V16 M13.5,11 V16")
    val map = icon("M4,6 L9.5,4 L14.5,6 L20,4 V18 L14.5,20 L9.5,18 L4,20 Z M9.5,4 V18 M14.5,6 V20")
    val pdf = icon("M6,3 H14 L19,8 V21 H6 Z M14,3 V8 H19", "M9,13 H16 M9,16.5 H14")
    val check = icon("M5,12.5 L10,17.5 L19,7")
    val photos = icon("M4,5 H20 V19 H4 Z M4,16 L9,11 L13,15 L15.5,12.5 L20,17", "M15.5,8.3 A1,1 0 1 0 15.5,10.3 A1,1 0 1 0 15.5,8.3 Z")
}

@Composable
fun RoundButton(icon: ImageVector, name: String, modifier: Modifier = Modifier, turn: Float = 0f, tint: Color = Color.White, back: Color = Color(0x66000000), onClick: () -> Unit) {
    Box(modifier.size(48.dp).clip(CircleShape).background(back).clickable(onClickLabel = name, role = Role.Button, onClick = onClick), Alignment.Center) {
        Icon(icon, name, Modifier.size(24.dp).rotate(turn), tint)
    }
}

@Composable
fun Section(name: String) = Text(name, Modifier.padding(top = 22.dp, bottom = 8.dp), Gold, style = MaterialTheme.typography.labelLarge)

@Composable
fun Toggle(name: String, on: Boolean, more: String? = null, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change).heightIn(min = 54.dp).padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (more != null) Text(more, color = Soft, style = MaterialTheme.typography.bodySmall)
        }
        Switch(on, null)
    }
}

/** A row of choices, one of them chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(all: List<T>, now: T, label: (T) -> String, change: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (one in all) {
            val on = one == now
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Gold else Card).clickable(role = Role.RadioButton) { change(one) }
                .semantics { selected = on }.heightIn(min = 46.dp).padding(horizontal = 16.dp, vertical = 12.dp), Alignment.Center) {
                Text(label(one), color = if (on) Color(0xFF241A00) else Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
