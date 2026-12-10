import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.ScopedArtifacts
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/** The single product-flavor dimension. Only :app has flavors; library modules are shared (ADR-0004). */
internal const val EDITION_DIMENSION = "edition"

/** Type of the `BuildConfig.EDITION` field. It lives in :core:domain so any module can read it. */
private const val EDITION_TYPE = "com.jetoh.trackdeck.core.domain.Edition"

/**
 * TrackDeck Lite and TrackDeck Pro as two separate apps from one codebase (spec 001, AC-3, AC-4, AC-6).
 *
 * The application ID comes from `defaultConfig.applicationId` in :app (`com.jetoh.trackdeck`) plus the
 * flavor suffix here, plus `.debug` for debug builds. Release IDs are permanent once published.
 * The edition is a compile-time constant; there is no runtime switch.
 */
internal fun ApplicationExtension.configureEditions() {
    flavorDimensions += EDITION_DIMENSION
    productFlavors {
        create("lite") {
            dimension = EDITION_DIMENSION
            applicationIdSuffix = ".lite"
            buildConfigField(EDITION_TYPE, "EDITION", "$EDITION_TYPE.LITE")
        }
        create("pro") {
            dimension = EDITION_DIMENSION
            applicationIdSuffix = ".pro"
            buildConfigField(EDITION_TYPE, "EDITION", "$EDITION_TYPE.PRO")
        }
    }
}

/** Class-file path of the Pro-only package. Anything under it must never reach TrackDeck Lite (AC-7). */
private const val PRO_PACKAGE_PATH = "com/jetoh/trackdeck/pro/"

/**
 * AC-7: one `verify<Variant>NoProCode` task per Lite variant, reading every class that goes into it.
 * Aggregated as `verifyNoProCodeInLite`, which `check` and `verifyArchitecture` depend on.
 */
internal fun Project.registerVerifyNoProCodeInLite() {
    val aggregate =
        tasks.register("verifyNoProCodeInLite") {
            group = "verification"
            description = "Fails if any TrackDeck Lite variant contains a class from the Pro-only package."
        }
    tasks.named("check") { dependsOn(aggregate) }
    tasks.named(VERIFY_ARCHITECTURE) { dependsOn(aggregate) }

    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants(selector().withFlavor(EDITION_DIMENSION to "lite")) { variant ->
            val name = "verify${variant.name.replaceFirstChar { it.uppercase() }}NoProCode"
            val verify =
                tasks.register<VerifyNoProCodeTask>(name) {
                    group = "verification"
                    forbiddenPackagePath.set(PRO_PACKAGE_PATH)
                    variantName.set(variant.name)
                    reportFile.set(layout.buildDirectory.file("reports/architecture/$name.txt"))
                }
            variant.artifacts
                .forScope(ScopedArtifacts.Scope.ALL)
                .use(verify)
                .toGet(ScopedArtifact.CLASSES, VerifyNoProCodeTask::allJars, VerifyNoProCodeTask::allDirectories)
            aggregate.configure { dependsOn(verify) }
        }
    }
}
