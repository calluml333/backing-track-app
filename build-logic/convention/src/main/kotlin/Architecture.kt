import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/** Lifecycle task in every module; the lint service runs `verifyArchitecture` across all of them. */
internal const val VERIFY_ARCHITECTURE = "verifyArchitecture"

/** AC-9: :core:domain (and any future pure Kotlin module) stays free of Android/AndroidX. */
internal fun Project.registerVerifyPureKotlin() {
    val verify =
        tasks.register<VerifyPureKotlinTask>("verifyPureKotlin") {
            group = "verification"
            description = "Fails if this pure Kotlin module depends on Android or AndroidX artifacts."
            compileClasspath.set(
                configurations.named("compileClasspath").flatMap { it.incoming.resolutionResult.rootComponent },
            )
            runtimeClasspath.set(
                configurations.named("runtimeClasspath").flatMap { it.incoming.resolutionResult.rootComponent },
            )
            forbiddenGroupPrefixes.set(listOf("androidx.", "com.android.", "com.google.android."))
            reportFile.set(layout.buildDirectory.file("reports/architecture/verifyPureKotlin.txt"))
        }
    tasks.named("check") { dependsOn(verify) }
    tasks.named(VERIFY_ARCHITECTURE) { dependsOn(verify) }
}

/** AC-12: no variant of the app may request INTERNET, including via a library's manifest. */
internal fun Project.registerVerifyNoInternetPermission() {
    val aggregate =
        tasks.register("verifyNoInternetPermission") {
            group = "verification"
            description = "Fails if any app variant's merged manifest requests android.permission.INTERNET."
        }
    tasks.named("check") { dependsOn(aggregate) }
    tasks.named(VERIFY_ARCHITECTURE) { dependsOn(aggregate) }

    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            val name = "verify${variant.name.replaceFirstChar { it.uppercase() }}NoInternetPermission"
            val verify =
                tasks.register<VerifyNoInternetPermissionTask>(name) {
                    group = "verification"
                    mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                    variantName.set(variant.name)
                    reportFile.set(layout.buildDirectory.file("reports/architecture/$name.txt"))
                }
            aggregate.configure { dependsOn(verify) }
        }
    }
}
