plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
}

ktlint {
    version.set(libs.versions.ktlint)
}

group = "com.jetoh.trackdeck.buildlogic"

dependencies {
    // compileOnly: the root build puts the real plugins on the classpath at the catalog versions.
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.ktlint.gradlePlugin)
    compileOnly(libs.detekt.gradlePlugin)
    compileOnly(libs.room.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id =
                libs.plugins.jetoh.android.application
                    .get()
                    .pluginId
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id =
                libs.plugins.jetoh.android.library
                    .get()
                    .pluginId
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidFeature") {
            id =
                libs.plugins.jetoh.android.feature
                    .get()
                    .pluginId
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("jvmLibrary") {
            id =
                libs.plugins.jetoh.jvm.library
                    .get()
                    .pluginId
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("hilt") {
            id =
                libs.plugins.jetoh.hilt
                    .get()
                    .pluginId
            implementationClass = "HiltConventionPlugin"
        }
        register("room") {
            id =
                libs.plugins.jetoh.room
                    .get()
                    .pluginId
            implementationClass = "RoomConventionPlugin"
        }
        register("quality") {
            id =
                libs.plugins.jetoh.quality
                    .get()
                    .pluginId
            implementationClass = "QualityConventionPlugin"
        }
    }
}
