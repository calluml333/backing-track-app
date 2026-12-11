package com.jetoh.trackdeck

import android.app.Application
import com.jetoh.trackdeck.core.data.library.LibraryStartup
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** Application entry point and Hilt's component root. */
@HiltAndroidApp
class TrackDeckApp : Application() {
    @Inject lateinit var libraryStartup: LibraryStartup

    override fun onCreate() {
        super.onCreate()
        // Cleanup of half-finished imports, then the library health check, in the background: the first
        // screen never waits for either (spec 002, AC-6, AC-13, AC-14).
        libraryStartup.start()
    }
}
