plugins {
    alias(libs.plugins.jetoh.android.library)
    alias(libs.plugins.jetoh.hilt)
}

android {
    namespace = "com.jetoh.trackdeck.core.playback"
}

dependencies {
    implementation(projects.core.domain)
    implementation(libs.media3.exoplayer)
    // MetadataRetriever: reads a file's tracks and duration with the player's own extractors (ADR-0006).
    implementation(libs.media3.inspector)
    // MediaSessionService: the foreground service and media notification for playback (spec 004, ADR-0008).
    implementation(libs.media3.session)
    // Dispatchers.Main: the player and its engine run on the main thread, as Media3 requires.
    implementation(libs.kotlinx.coroutines.android)
    // Awaits Media3's ListenableFuture results from coroutines.
    implementation(libs.kotlinx.coroutines.guava)
}
