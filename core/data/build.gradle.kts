plugins {
    alias(libs.plugins.jetoh.android.library)
    alias(libs.plugins.jetoh.hilt)
    alias(libs.plugins.jetoh.room)
}

android {
    namespace = "com.jetoh.trackdeck.core.data"
}

dependencies {
    implementation(projects.core.domain)
    implementation(libs.androidx.core.ktx)
}
