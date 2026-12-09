import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Jetpack Compose for an Android module: compiler plugin, build feature and the BOM-managed UI libraries. */
internal fun Project.configureCompose(extension: CommonExtension) {
    pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
    extension.buildFeatures.compose = true
    dependencies {
        val bom = platform(libs.library("compose-bom"))
        add("implementation", bom)
        add("implementation", libs.library("compose-material3"))
        add("implementation", libs.library("compose-ui-tooling-preview"))
        add("debugImplementation", libs.library("compose-ui-tooling"))
    }
}
