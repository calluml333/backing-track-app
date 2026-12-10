import androidx.room.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `jetoh.room`: a Room database in an Android library (:core:data). The schema of every version is exported
 * to `schemas/` and committed, so each later change comes with a tested migration (NFR-6; ADR-0006).
 */
class RoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("androidx.room")
            extensions.configure<RoomExtension> {
                schemaDirectory("$projectDir/schemas")
            }
            dependencies {
                add("implementation", libs.library("androidx-room-runtime"))
                add("ksp", libs.library("androidx-room-compiler"))
                // MigrationTestHelper: checks the real database against the exported schemas on a device.
                add("androidTestImplementation", libs.library("androidx-room-testing"))
            }
        }
    }
}
