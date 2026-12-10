import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

/**
 * Local unit tests, the same in every module: JUnit 5 (Jupiter) on the JUnit Platform, Kotest assertions,
 * kotlinx-coroutines-test and Turbine for Flows. Android modules' local tests run on the JVM too (spec 002).
 */
internal fun Project.configureUnitTests() {
    dependencies {
        add("testImplementation", platform(libs.library("junit-bom")))
        add("testImplementation", libs.library("junit-jupiter"))
        add("testImplementation", libs.library("kotest-assertions-core"))
        add("testImplementation", libs.library("kotlinx-coroutines-test"))
        add("testImplementation", libs.library("turbine"))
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

/**
 * Device tests (`src/androidTest`), run on a phone or tablet with `connected…AndroidTest`. CI has no
 * emulator, so these run in each spec's device task (ADR-0006). AndroidX Test needs JUnit 4 here.
 */
internal fun Project.configureDeviceTests() {
    dependencies {
        add("androidTestImplementation", libs.library("androidx-test-runner"))
        add("androidTestImplementation", libs.library("androidx-test-ext-junit"))
        add("androidTestImplementation", libs.library("junit4"))
        add("androidTestImplementation", libs.library("kotest-assertions-core"))
        add("androidTestImplementation", libs.library("kotlinx-coroutines-test"))
    }
}

internal const val ANDROID_TEST_RUNNER = "androidx.test.runner.AndroidJUnitRunner"
