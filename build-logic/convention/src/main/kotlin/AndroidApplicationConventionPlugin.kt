import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `onbeat.android.application`: the :app module. Android + Compose + quality checks. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("onbeat.quality")
            extensions.configure<ApplicationExtension> {
                configureAndroidCommon(this)
                configureCompose(this)
                defaultConfig.targetSdk = libs.intVersionOf("android-targetSdk")
                buildTypes.getByName("debug").applicationIdSuffix = ".debug"
                configureAndroidLint(this)
            }
            registerVerifyNoInternetPermission()
        }
    }
}
