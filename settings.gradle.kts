pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "trackdeck"

include(":app")
include(":core:domain")
include(":core:data")
include(":core:playback")
include(":core:designsystem")
include(":feature:library")
include(":feature:sets")
include(":feature:player")
