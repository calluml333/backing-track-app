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
    // Awaits Media3's ListenableFuture results from coroutines.
    implementation(libs.kotlinx.coroutines.guava)
}
