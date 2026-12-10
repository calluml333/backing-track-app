import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `jetoh.android.library`: an Android library module (e.g. :core:data, :core:playback). */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            pluginManager.apply("jetoh.quality")
            extensions.configure<LibraryExtension> {
                configureAndroidCommon(this)
                lint.targetSdk = libs.intVersionOf("android-targetSdk")
                testOptions.targetSdk = libs.intVersionOf("android-targetSdk")
                defaultConfig.testInstrumentationRunner = ANDROID_TEST_RUNNER
            }
            configureUnitTests()
            configureDeviceTests()
        }
    }
}
