plugins {
    alias(libs.plugins.onbeat.android.library)
    alias(libs.plugins.onbeat.hilt)
}

android {
    namespace = "com.onbeat.trackdeck.core.data"
}

dependencies {
    implementation(projects.core.domain)
}
