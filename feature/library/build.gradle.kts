plugins {
    alias(libs.plugins.jetoh.android.feature)
}

android {
    namespace = "com.jetoh.trackdeck.feature.library"
}

dependencies {
    // rememberLauncherForActivityResult: opens the system file picker (LIB-1).
    implementation(libs.androidx.activity.compose)
}
