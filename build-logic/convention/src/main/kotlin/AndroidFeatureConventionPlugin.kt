import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `jetoh.android.feature`: a UI feature module (:feature:*). Android library + Compose + Hilt,
 * depending on :core:domain. Features never depend on each other (see CLAUDE.md).
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("jetoh.android.library")
            pluginManager.apply("jetoh.hilt")
            extensions.configure<LibraryExtension> {
                configureCompose(this)
            }
            dependencies {
                add("implementation", project(":core:domain"))
                // Every screen has a ViewModel, injected by Hilt and collected with the lifecycle.
                add("implementation", libs.library("androidx-lifecycle-viewmodel-compose"))
                add("implementation", libs.library("androidx-lifecycle-runtime-compose"))
                add("implementation", libs.library("androidx-hilt-lifecycle-viewmodel-compose"))
            }
        }
    }
}
