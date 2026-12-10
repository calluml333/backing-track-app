# 001 – Plan

Status: Approved
Spec: [001 – TrackDeck Editions](spec.md) (Approved 2026-12-10)

## Approach
There are two independent pieces of work. They're done in this order, so a failure can always be pinned to one of them:

1. **Rename, without changing behaviour.** Move every package from `com.onbeat.backingtracks.*` to `com.jetoh.trackdeck.*`, and rename the classes, resources, Gradle names and docs. At the end of this step the build still produces a single APK, now named TrackDeck, and the green bar passes as before.
2. **Add the editions.** Add a product-flavor dimension `edition` with `lite` and `pro` to the application convention plugin. Then add the per-edition resources, the `Edition` constant, the Pro-leak check, and the Docker/script/doc updates.

### Decisions in this plan

| Topic | Decision | Why |
|---|---|---|
| Where flavors live | Only `:app` has flavors. Library modules stay flavor-free. | Shared code is identical in both editions, so flavoring it would double build work for nothing. A Pro-only module is a separate flavor-free module that only `proImplementation` pulls in. |
| Application IDs | `defaultConfig.applicationId = "com.jetoh.trackdeck"` in `:app`. The convention plugin adds the suffix `.lite` or `.pro` per flavor, and `.debug` for debug builds. | The IDs come out exactly as in AC-4, and the edition list lives in one place (AC-3). |
| `:app` namespace | `com.jetoh.trackdeck`. App classes go in `com.jetoh.trackdeck` and `com.jetoh.trackdeck.ui`. | `R` and `BuildConfig` stay outside `com.jetoh.trackdeck.pro.*`, so the leak check never flags generated shared code. |
| Pro-only code | `app/src/pro/kotlin/com/jetoh/trackdeck/pro/...`, plus future `:pro:*` modules with namespaces `com.jetoh.trackdeck.pro.<name>`. | One package prefix, `com.jetoh.trackdeck.pro`, marks Pro-only code wherever it lives, so one check covers both places. |
| Edition constant (AC-6) | An `enum class Edition { LITE, PRO }` in `:core:domain`. Each flavor sets a typed `BuildConfig.EDITION` field (`com.jetoh.trackdeck.core.domain.Edition.LITE` or `.PRO`) from the convention plugin. | It's set at compile time, so there's nothing to switch at runtime. It lives in the domain, so future features and use cases can read it without depending on `:app`. |
| Launcher and screen names | Flavor resources: `src/lite/res/values/strings.xml` and `src/pro/res/values/strings.xml` define `app_name` and `edition_name`. `src/liteDebug/res` and `src/proDebug/res` override `app_name` with " (debug)". `src/debug/res` is deleted. | Android gives build-type resources priority over flavor resources, so a shared `src/debug` label would hide the edition name. Per-variant folders are plain resources with no build code. |
| Icons (AC-5) | The shared foreground vector uses `@color/edition_accent`, defined per flavor: Lite `#FFFFB300`, Pro `#FFA78BFA`. | One icon definition, two colours. |
| Theme | `TrackDeckTheme(edition)` sets `primary` to the edition accent: amber for Lite, violet for Pro. Green and red are not used (scope §6.1, colour roles). | Each edition looks like itself on screen as well as in the launcher. This is a two-line change. |
| Verification script | Rename `scripts/verify-m0.sh` to `scripts/verify-guardrails.sh`. | It now checks spec 001's rules too, and future specs will add more. |
| Builds per run | Both editions, every time (decided in spec 001, question 2). | So that neither edition can quietly break. |

## Modules & files touched

**Rename (step 1)**
- Every module's `build.gradle.kts`: `namespace` changes to `com.jetoh.trackdeck.<module>`.
- All Kotlin sources and tests move to `com/jetoh/trackdeck/...` with `git mv`, so history follows them.
- `BackingTracksApp` becomes `TrackDeckApp`, and `BackingTracksTheme` becomes `TrackDeckTheme`. `AndroidManifest.xml` and `themes.xml` change to match (`Theme.TrackDeck`).
- `settings.gradle.kts`: `rootProject.name = "trackdeck"`.
- `build-logic/convention/build.gradle.kts`: `group = "com.jetoh.trackdeck.buildlogic"`.
- `docker/Dockerfile`: comments only. The image name `jetoh/android-build` is named after the maker (renamed from `onbeat/` in T1a).
- Docs: `CLAUDE.md`, `README.md` and `docs/adr/0001`. Spec 000 files and ADR-0002/0003 are kept as written history (AC-2).

**Editions (step 2)**
- `build-logic/.../AndroidApplicationConventionPlugin.kt`: adds a `configureEditions()` call.
- New `build-logic/.../Editions.kt`:
  - defines the flavor dimension, the ID suffixes and the `EDITION` BuildConfig field;
  - registers `verifyNoProCodeInLite`.
- New `build-logic/.../VerifyNoProCodeTask.kt`.
- `build-logic/.../Architecture.kt`: no change. `verifyNoInternetPermission` already runs once per variant, so it picks up all four automatically.
- `core/domain/.../Edition.kt`.
- `app/src/{lite,pro,liteDebug,proDebug}/res/values/*.xml`.
- `app/src/pro/kotlin/com/jetoh/trackdeck/pro/ProPlaceholder.kt`: an internal object that proves where Pro code goes and gives the leak check something to look for.
- `app/.../ui/PlaceholderScreen.kt`: shows `edition_name` and "by Jetoh · v0.0.1".
- `app/.../ui/theme/Theme.kt`.
- `docker-compose.yml`: `lint` runs `:app:lintLiteDebug :app:lintProDebug` instead of `:app:lintDebug`. The header comments give the two APK paths.
- `scripts/verify-guardrails.sh`.
- `CLAUDE.md` gets an Editions section. `README.md` gets per-edition build and install steps.
- New `docs/adr/0004-editions-as-flavors.md`.

## Data model / migration changes
There's no database yet. The only thing to migrate is the old debug app on the tablet: `com.onbeat.backingtracks.debug` is uninstalled once, by hand, during the device check.

## Public interfaces (Kotlin signatures)

```kotlin
// :core:domain: com.jetoh.trackdeck.core.domain
/** Which TrackDeck app this build is. Fixed when the app is built and never changes while it runs (spec 001, AC-6). */
enum class Edition { LITE, PRO }
```

```kotlin
// build-logic: Editions.kt
internal const val EDITION_DIMENSION = "edition"
internal fun ApplicationExtension.configureEditions()   // flavors lite/pro, ID suffixes, BuildConfig.EDITION
internal fun Project.registerVerifyNoProCodeInLite()    // one task per lite variant, wired into verifyArchitecture and check
```

```kotlin
// build-logic: VerifyNoProCodeTask.kt
@CacheableTask
abstract class VerifyNoProCodeTask : DefaultTask() {
    @get:InputFiles @get:Classpath abstract val allJars: ListProperty<RegularFile>
    @get:InputFiles @get:Classpath abstract val allDirectories: ListProperty<Directory>
    @get:Input abstract val forbiddenPackagePrefix: Property<String>   // "com/jetoh/trackdeck/pro/"
    @get:Input abstract val variantName: Property<String>
    @get:OutputFile abstract val reportFile: RegularFileProperty
    @TaskAction fun verify()   // fails, naming each offending class and where it came from
}
```

The leak check reads the variant's **compiled classes from every scope**: the app's own classes plus every dependency's jars. It gets these through the Variant API (`artifacts.forScope(ScopedArtifacts.Scope.ALL).use(task).toGet(ScopedArtifact.CLASSES, …)`). That's exactly what goes into the APK, so a leak through a source set or through a wrong `implementation(...)` dependency is caught. It also doesn't need the APK to be built or dexed, so `lint` stays fast.

## Test strategy (map each AC to a test)

| AC | How it's proved |
|---|---|
| AC-1 Names | Device check (AC-11): the launcher labels and the placeholder screen show "TrackDeck Lite" / "TrackDeck Pro" and "by Jetoh · v0.0.1". `aapt2 dump badging` on both APKs in the verify script checks `application-label`. A search for "Backing Tracks" in `app/src` finds nothing. |
| AC-2 Packages | The verify script searches the sources for `backingtracks`/`BackingTracks`, excluding `specs/000-*`, ADR-0002/0003 and `.git`, and expects no matches. Namespaces are checked by the build itself, because a wrong one breaks `R` imports. |
| AC-3 Flavor defined once | Review. The verify script also checks that `productFlavors` appears only in `build-logic/`. |
| AC-4 IDs | The verify script runs `aapt2 dump badging` on each debug APK and checks `package: name='com.jetoh.trackdeck.lite.debug'` and `…pro.debug`. |
| AC-5 Icons | Device check, by eye: amber and violet. |
| AC-6 Edition constant | Compile-time: `BuildConfig.EDITION` has type `Edition`, so a wrong value doesn't compile. Each placeholder screen chooses its accent from it, which the device check sees. There's no runtime switch to test: a search for `SharedPreferences`/settings mentioning edition comes up empty. |
| AC-7 Leak check | **Negative test** in the verify script: add `com.jetoh.trackdeck.pro.Leak` to `app/src/main`, expect `lint` to fail with "Pro-only class", then restore. **Positive:** `ProPlaceholder` exists in `src/pro`, and the verify script checks that the Pro APK contains it and the Lite APK doesn't (by searching the dex files inside each APK with `unzip -p` and `grep`). |
| AC-8 Both APKs | The verify script checks both files exist after `build`. |
| AC-9 Lint and INTERNET on all variants | `lint` runs both flavor lint tasks, and `verifyArchitecture` depends on all four `verify*NoInternetPermission` tasks. The existing negative INTERNET test still has to fail `lint`. The script also checks that four report files exist. |
| AC-10 Script | `scripts/verify-guardrails.sh` passes end to end. Every negative test, old and new, fails as expected. |
| AC-11 Device | Manual, on the Galaxy Tab A11: uninstall the old app, install both APKs, open each, and take a screenshot of the launcher with both icons. The screenshot is saved as `specs/001-trackdeck-editions/t10-device.png`. |
| AC-12 Docs | Review, plus the AC-2 search. ADR-0004 exists and is Accepted. |

The existing domain tests (`DurationFormattingTest`) move package and must still pass. `Edition` gets no unit test of its own: it's a two-value enum with no behaviour, and the compile-time checks above cover it.

## Risks & mitigations

| Risk | Mitigation |
|---|---|
| **Build time roughly doubles for `:app`.** KSP/Hilt, Compose compilation and dexing now run once per flavor. | Library modules aren't flavored, so they still build once. The cold and warm `build` times are measured and recorded in the task's Result line. The spec's threshold is a warm `build` of about 60 s (it's 33 s today). If it's crossed, I'll stop and raise it with you instead of quietly switching to one edition. |
| **Resource priority.** A label left in `src/debug` would override the flavor names. | `src/debug/res` is deleted, and the `aapt2 dump badging` label check in the verify script catches a regression. |
| **The Variant API scoped-artifacts call** (`forScope(ALL).use().toGet()`) is less common than the manifest artifact we already use. | It's stable API in AGP 9. If it misbehaves under AGP 9.3.3, the fallback is to read the lite variant's APK with `SingleArtifact.APK` and scan its dex files. That's slower, but simple. Either way, the AC-7 negative test proves it works. |
| **Configuration cache.** New tasks must not capture `Project`. | Inputs are only properties and providers, like the existing checks. Configuration cache stays on, and a warning there fails the run. |
| **The package rename misses a file.** | The AC-2 search in the verify script, plus the compiler: a missed `R` or `BuildConfig` import breaks the build. |
| **The old app is still on the tablet.** | The device check uninstalls `com.onbeat.backingtracks.debug` first. The README mentions it once. |

## ADRs raised
- **ADR-0004: Editions as product flavors** (new, Proposed with this plan; Accepted when spec 001 is signed off). It records:
  - separate apps rather than in-app purchases;
  - flavors only in `:app`;
  - the `com.jetoh.trackdeck.pro` package rule and the leak check;
  - the compile-time `Edition` constant;
  - the permanent application IDs;
  - green and red reserved for playback status.
- **ADR-0001** gets a short note that the app is now called TrackDeck. Its decision is unchanged.
