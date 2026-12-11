import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Project

/**
 * Signs every debug build with the committed `config/debug.keystore` (ADR-0007). Without it, each Docker or CI
 * run would create its own throwaway debug key, and Android refuses to update an app signed with another key:
 * the only way to install a new build would be to uninstall, which erases the library.
 *
 * Debug only, with Android's standard debug passwords. It is not a secret and never signs a release.
 */
internal fun Project.configureDebugSigning(extension: ApplicationExtension) {
    extension.signingConfigs.getByName("debug") {
        storeFile = rootProject.file("config/debug.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }
}
