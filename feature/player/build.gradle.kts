plugins {
    alias(libs.plugins.jetoh.android.feature)
}

android {
    namespace = "com.jetoh.trackdeck.feature.player"
}

dependencies {
    implementation(projects.core.designsystem)
}
