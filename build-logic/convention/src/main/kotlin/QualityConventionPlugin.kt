import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jlleitschuh.gradle.ktlint.KtlintExtension
import java.io.File

/**
 * `onbeat.quality`: ktlint (formatting) + detekt (static analysis) for every module.
 * Both fail the build on any finding; there is no baseline, because there is no legacy code to excuse.
 * Android Lint is configured on :app only (see [configureAndroidLint]).
 */
class QualityConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jlleitschuh.gradle.ktlint")
            pluginManager.apply("dev.detekt")

            tasks.register(VERIFY_ARCHITECTURE) {
                group = "verification"
                description = "Runs this module's architecture checks (spec 000, AC-9 and AC-12)."
            }

            extensions.configure<KtlintExtension> {
                version.set(libs.versionOf("ktlint"))
                // Generated sources (Hilt, BuildConfig, Compose resources) are not ours to format.
                filter { exclude { it.file.path.contains("${File.separator}build${File.separator}") } }
            }

            extensions.configure<DetektExtension> {
                buildUponDefaultConfig.set(true)
                config.setFrom(rootProject.file("config/detekt/detekt.yml"))
                basePath.set(rootProject.layout.projectDirectory)
                parallel.set(true)
            }
        }
    }
}
