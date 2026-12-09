import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure

/** `onbeat.jvm.library`: a pure Kotlin/JVM module with no Android dependencies (:core:domain). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            pluginManager.apply("onbeat.quality")
            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = javaVersion()
                targetCompatibility = javaVersion()
            }
            configureKotlinJvmTarget()
        }
    }
}
