plugins {
    alias(libs.plugins.jetoh.android.feature)
}

android {
    namespace = "com.jetoh.trackdeck.feature.sets"
}

dependencies {
    implementation(projects.core.designsystem)
}
