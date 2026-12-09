// Puts every plugin on the build classpath once, at the catalog version. Modules apply the
// onbeat.* convention plugins (build-logic/) instead of configuring Android/Kotlin themselves.
// kotlin.jvm also pins the Kotlin Gradle Plugin used by AGP 9's built-in Kotlin (ADR-0003).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}
