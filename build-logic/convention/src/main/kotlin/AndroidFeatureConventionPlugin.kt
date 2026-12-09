import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `onbeat.android.feature`: a UI feature module (:feature:*). Android library + Compose + Hilt,
 * depending on :core:domain. Features never depend on each other (see CLAUDE.md).
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("onbeat.android.library")
            pluginManager.apply("onbeat.hilt")
            extensions.configure<LibraryExtension> {
                configureCompose(this)
            }
            dependencies {
                add("implementation", project(":core:domain"))
            }
        }
    }
}
