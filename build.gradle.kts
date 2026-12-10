// Puts every plugin on the build classpath once, at the catalog version. Modules apply the
// jetoh.* convention plugins (build-logic/) instead of configuring Android/Kotlin themselves.
// kotlin.jvm also pins the Kotlin Gradle Plugin used by AGP 9's built-in Kotlin (ADR-0003).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    // Applied here (not just put on the classpath) so the root *.gradle.kts scripts are formatted too.
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt) apply false
}

ktlint {
    version.set(libs.versions.ktlint)
}
