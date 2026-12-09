plugins {
    alias(libs.plugins.onbeat.android.library)
    alias(libs.plugins.onbeat.hilt)
}

android {
    namespace = "com.onbeat.backingtracks.core.data"
}

dependencies {
    implementation(projects.core.domain)
}
