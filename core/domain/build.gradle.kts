plugins {
    alias(libs.plugins.jetoh.jvm.library)
}

dependencies {
    // Flow and StateFlow are part of the domain's interfaces (ports), so consumers see them too.
    api(libs.kotlinx.coroutines.core)
}
