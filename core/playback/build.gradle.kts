plugins {
    alias(libs.plugins.jetoh.android.library)
    alias(libs.plugins.jetoh.hilt)
}

android {
    namespace = "com.jetoh.trackdeck.core.playback"
}

dependencies {
    implementation(projects.core.domain)
}
