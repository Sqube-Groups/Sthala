package com.sqube.sthala.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.edit
import com.sqube.sthala.core.Settings
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The user's choices and logo, in the app's private storage. */
class Store(private val context: Context) {
    private val box = context.getSharedPreferences("sthala", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    private var logo: Pair<Int, Bitmap?>? = null
    val settings: StateFlow<Settings> = state.asStateFlow()

    private fun read(): Settings = try {
        JSON.decodeFromString(box.getString("settings", "{}")!!)
    } catch (e: SerializationException) {
        Settings()
    } catch (e: IllegalArgumentException) {
        Settings()
    }

    fun change(how: (Settings) -> Settings) {
        state.update(how)
        box.edit { putString("settings", JSON.encodeToString(Settings.serializer(), state.value)) }
    }

    /** Each photo gets the next number, once. */
    fun takeNumber(): Int {
        val n = state.value.nextNumber
        change { it.copy(nextNumber = n + 1) }
        return n
    }

    private fun file(id: Int) = File(context.filesDir, "logo-$id.png")

    /** Every logo has its own number, so a photo that still waits keeps the right one. */
    fun logo(id: Int): Bitmap? {
        if (id == 0) return null
        logo?.let { if (it.first == id) return it.second }
        return BitmapFactory.decodeFile(file(id).path).also { logo = id to it }
    }

    suspend fun setLogo(from: Uri?) = withContext(Dispatchers.IO) {
        val old = state.value.logo
        if (from == null) {
            change { it.copy(logo = 0) }
        } else {
            val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, from)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val most = maxOf(info.size.width, info.size.height)
                if (most > 512) decoder.setTargetSize(maxOf(1, info.size.width * 512 / most), maxOf(1, info.size.height * 512 / most))
            }
            val id = old + 1
            file(id).outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            change { it.copy(logo = id) }
        }
        (1 until old).forEach { file(it).delete() }
    }

    companion object {
        val JSON = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    }
}
