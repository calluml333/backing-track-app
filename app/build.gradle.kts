plugins {
    alias(libs.plugins.jetoh.android.application)
    alias(libs.plugins.jetoh.hilt)
}

android {
    namespace = "com.jetoh.trackdeck"

    defaultConfig {
        applicationId = "com.jetoh.trackdeck"
        versionCode = 1
        versionName = "0.0.1"
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(projects.core.domain)
    implementation(projects.core.data)
    implementation(projects.core.playback)
    implementation(projects.core.designsystem)
    implementation(projects.feature.library)
    implementation(projects.feature.sets)
    implementation(projects.feature.player)
}
