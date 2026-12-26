package com.sqube.sthala

import android.app.Application
import com.sqube.sthala.data.Store
import com.sqube.sthala.data.image.PhotoSaver
import com.sqube.sthala.data.image.Photos
import com.sqube.sthala.data.location.Locator

/** Holds the few parts that live as long as the app. */
class App : Application() {
    val store by lazy { Store(this) }
    val locator by lazy { Locator(this) }
    val photos by lazy { Photos(this) }
    val saver by lazy { PhotoSaver(this, photos, store) }

    override fun onCreate() {
        super.onCreate()
        saver.start()
    }
}
