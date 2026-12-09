import com.android.build.api.dsl.ApplicationExtension

/**
 * Android Lint on :app, covering every module it depends on (`checkDependencies`).
 * Warnings are errors. The only issues disabled are "newer version available" checks: versions are
 * pinned deliberately and upgraded on purpose (ADR-0003), and those checks would also need network.
 */
internal fun configureAndroidLint(extension: ApplicationExtension) {
    extension.lint {
        abortOnError = true
        warningsAsErrors = true
        checkDependencies = true
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
    }
}
