package com.onbeat.backingtracks

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Application entry point. Hilt's component root; bindings arrive with the first feature specs. */
@HiltAndroidApp
class BackingTracksApp : Application()
