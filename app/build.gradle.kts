plugins {
    alias(libs.plugins.onbeat.android.application)
    alias(libs.plugins.onbeat.hilt)
}

android {
    namespace = "com.onbeat.backingtracks"

    defaultConfig {
        applicationId = "com.onbeat.backingtracks"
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
    implementation(projects.feature.library)
    implementation(projects.feature.sets)
    implementation(projects.feature.player)
}
