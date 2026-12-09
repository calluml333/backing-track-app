import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

/** `onbeat.jvm.library`: a pure Kotlin/JVM module with no Android dependencies (:core:domain). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            // Lets :app's Android Lint (checkDependencies) analyse this module too.
            pluginManager.apply("com.android.lint")
            pluginManager.apply("onbeat.quality")
            extensions.configure<JavaPluginExtension> {
                sourceCompatibility = javaVersion()
                targetCompatibility = javaVersion()
            }
            configureKotlinJvmTarget()
            configureJUnit5()
            registerVerifyPureKotlin()
        }
    }
}

/** JUnit 5 (Jupiter) + Kotest assertions for JVM modules. */
private fun Project.configureJUnit5() {
    dependencies {
        add("testImplementation", platform(libs.library("junit-bom")))
        add("testImplementation", libs.library("junit-jupiter"))
        add("testImplementation", libs.library("kotest-assertions-core"))
        add("testRuntimeOnly", libs.library("junit-platform-launcher"))
    }
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        testLogging {
            events(TestLogEvent.PASSED, TestLogEvent.FAILED, TestLogEvent.SKIPPED)
            showStandardStreams = false
        }
    }
}
