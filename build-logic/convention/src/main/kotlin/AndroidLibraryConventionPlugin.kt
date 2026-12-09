import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `onbeat.android.library`: an Android library module (e.g. :core:data, :core:playback). */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            pluginManager.apply("onbeat.quality")
            extensions.configure<LibraryExtension> {
                configureAndroidCommon(this)
                lint.targetSdk = libs.intVersionOf("android-targetSdk")
                testOptions.targetSdk = libs.intVersionOf("android-targetSdk")
            }
        }
    }
}
