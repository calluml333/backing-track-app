import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure

/** `jetoh.jvm.library`: a pure Kotlin/JVM module with no Android dependencies (:core:domain). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            // Lets :app's Android Lint (checkDependencies) analyse this module too.
            pluginManager.apply("com.android.lint")
            pluginManager.apply("jetoh.quality")
            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = javaVersion()
                targetCompatibility = javaVersion()
            }
            configureKotlinJvmTarget()
            configureUnitTests()
            registerVerifyPureKotlin()
        }
    }
}
