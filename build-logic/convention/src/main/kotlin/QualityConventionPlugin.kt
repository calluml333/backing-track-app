import org.gradle.api.Plugin
import org.gradle.api.Project

/** `onbeat.quality`: ktlint + detekt for every module. Filled in by task 000-T9. */
class QualityConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = Unit
}
