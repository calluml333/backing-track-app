import com.android.build.api.dsl.ApplicationExtension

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
