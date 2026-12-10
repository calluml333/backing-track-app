# 001 – Tasks: TrackDeck Editions

Status: Approved (2026-12-10). In progress.
Plan: [plan.md](plan.md) (approved 2026-12-10)

Rules:
- All work happens on `feature/001-trackdeck-editions`. **Nothing is committed directly to `main`.** The branch is merged only after spec 001 is signed off (T11) and you approve the merge.
- Work in order. Each task ends with its **Done when** check passing, then one commit whose message starts with the task ID, for example `001-T3: …`.
- "Green" means `docker compose run --rm build`, `test` and `lint` all exit 0. **Every task ends green.**
- A task marked ⏸ needs you.

---

## Phase 1: Rename (no behaviour change)

- [x] **T1: Rename packages and namespaces.**
  - `git mv` every Kotlin source and test from `com/onbeat/backingtracks/...` to `com/jetoh/trackdeck/...`, in all seven modules.
  - Update `package` and `import` lines.
  - Set each module's `namespace` to `com.jetoh.trackdeck.<module>`, and `:app`'s to `com.jetoh.trackdeck`.
  - For now, keep `:app`'s `applicationId` as a single app: `com.jetoh.trackdeck`. T4 splits it.

  *Tests:* the existing `DurationFormattingTest` (moved) still passes.
  *Done when:* green. *(AC-2 partial)*
  *Result (2026-12-10):* green. All 9 `DurationFormattingTest` cases pass under `com.jetoh.trackdeck.core.domain`. Times: `build` 34 s, `test` 46 s, `lint` 87 s. **Gotcha:** the first `build` failed in `hiltJavaCompileDebug` with "Could not find class file for 'com.onbeat.backingtracks.BackingTracksApp'". Hilt's generated sources in `app/build` still had the old package, and non-incremental KSP didn't clear them. Deleting the modules' `build/` folders fixed it. After any package rename, delete those folders first.

- [x] **T1a: Change the maker name from OnBeat to Jetoh.** *(Added 2026-12-10 with your approval, after OnBeat turned out to be a registered company.)*
  - `git mv` `com/onbeat/` to `com/jetoh/` in every module, and update packages and namespaces to `com.jetoh.trackdeck.*`.
  - Rename the convention plugins from `onbeat.*` to `jetoh.*` (catalog IDs and accessors), the build-logic `group` to `com.jetoh.trackdeck.buildlogic`, and the Docker image to `jetoh/android-build`.
  - Replace "OnBeat" with "Jetoh" in the scope document, spec 001, plan, tasks, ADR-0004 and the memory notes. References to the old installed app `com.onbeat.backingtracks.debug` stay as they are, and so do spec 000 and ADR-0002/0003, which are history. `CLAUDE.md`, `README.md` and the verification script are fully rewritten in T9 and T8.
  - T1's text above now reads `com.jetoh`, but at the time T1 used `com.onbeat.trackdeck`.

  *Done when:* green. *(AC-1, AC-2 partial)*
  *Result (2026-12-10):* green. All 9 `DurationFormattingTest` cases pass under `com.jetoh.trackdeck.core.domain`. Times: `build` 199 s (it rebuilt everything, because the plugin IDs changed and the image was renamed), `test` 43 s, `lint` 74 s. The build-output folders were deleted first, per T1's gotcha. The old `onbeat/android-build:local` image is still on this Mac and can be deleted.

- [x] **T2: Rename classes, resources and Gradle names.**
  - `BackingTracksApp` becomes `TrackDeckApp`, `BackingTracksTheme` becomes `TrackDeckTheme`, and `Theme.BackingTracks` becomes `Theme.TrackDeck`. The manifest changes to match.
  - User-visible strings change to "TrackDeck" and "by Jetoh · v%1$s". The edition name arrives in T6.
  - `rootProject.name = "trackdeck"`.
  - The build-logic `group` becomes `com.jetoh.trackdeck.buildlogic`.
  - Update the Dockerfile comments.

  *Done when:* green, and searching the code (`app`, `core`, `feature`, `build-logic`, `docker`, `settings.gradle.kts`) for `backingtracks`, `BackingTracks` or "Backing Tracks" finds nothing. *(AC-1 partial, AC-2)*
  *Result (2026-12-10):* green. The old-name search finds nothing in the code. `aapt2 dump badging` shows `package: name='com.jetoh.trackdeck.debug'` and `application-label:'TrackDeck (debug)'`. Times (after deleting build outputs): `build` 74 s, `test` 39 s, `lint` 62 s.

## Phase 2: Editions

- [x] **T3: `Edition` in the domain.**
  Add `enum class Edition { LITE, PRO }` to `:core:domain`, with KDoc that cites AC-6.
  *Tests:* none of its own, since it has no behaviour (see the plan's test strategy). `verifyPureKotlin` still passes.
  *Done when:* green. *(AC-6 partial)*
  *Result (2026-12-10):* green. `Edition.kt` added to `:core:domain`. `verifyPureKotlin` still passes, and it was up to date because the module's dependencies didn't change. Times: `build` 43 s, `test` 25 s, `lint` 50 s.

- [x] **T4: Flavors in the convention plugin.**
  Add `build-logic/.../Editions.kt` with `configureEditions()`, and call it from `AndroidApplicationConventionPlugin`. It sets:
  - the dimension `edition` and the flavors `lite` and `pro`;
  - `applicationIdSuffix` `.lite` or `.pro` per flavor;
  - a typed `BuildConfig.EDITION` field per flavor.

  `:app` keeps `applicationId = "com.jetoh.trackdeck"`.
  *Done when:* green. `build` produces `app/build/outputs/apk/lite/debug/app-lite-debug.apk` and `app/build/outputs/apk/pro/debug/app-pro-debug.apk`. `aapt2 dump badging` shows the package names `com.jetoh.trackdeck.lite.debug` and `com.jetoh.trackdeck.pro.debug`. `lint` must still pass at this point, so this task also changes `docker-compose.yml` to run `:app:lintLiteDebug :app:lintProDebug` instead of `:app:lintDebug`. **Record** the cold, warm and no-change `build` times in the Result line, and stop if the warm build takes more than about 60 s. *(AC-3, AC-4, AC-8, AC-9 partial)*
  *Result (2026-12-10):* green.
  - **APKs:** `build` produces `app-lite-debug.apk` and `app-pro-debug.apk`. `aapt2` shows `com.jetoh.trackdeck.lite.debug` and `com.jetoh.trackdeck.pro.debug`.
  - **Edition values:** the generated `BuildConfig.EDITION` is `Edition.LITE` and `Edition.PRO` respectively.
  - **No-INTERNET check:** it ran on all four variants (`verify{Lite,Pro}{Debug,Release}NoInternetPermission`).
  - **Labels:** both still show "TrackDeck (debug)" until T5, as expected.
  - **Build times** (spec 000's figures in brackets):

    | Build | Time |
    |---|---|
    | With `app/build` deleted | 102 s |
    | **Warm**, one `:app` source file changed | **43 s** (33 s) |
    | No change | 21 s (19 s) |

    The warm build is well under the 60 s threshold.
  - `test` took 30 s and `lint` 63 s, with lint now running `:app:lintLiteDebug` and `:app:lintProDebug`.

- [x] **T5: Per-edition resources and launcher icons.**
  - Add `app/src/lite/res/values/` and `app/src/pro/res/values/` (`app_name`, `edition_name`, `edition_accent`).
  - Add `app/src/liteDebug/res/values/strings.xml` and `app/src/proDebug/res/values/strings.xml` (`app_name` with " (debug)").
  - Delete `app/src/debug/res`.
  - The launcher foreground uses `@color/edition_accent`: Lite `#FFFFB300`, Pro `#FFA78BFA`.

  *Done when:* green, and `aapt2 dump badging` shows `application-label:'TrackDeck Lite (debug)'` and `'TrackDeck Pro (debug)'`. *(AC-1, AC-4, AC-5)*
  *Result (2026-12-10):* green.
  - **Labels:** `aapt2 dump badging` shows `application-label:'TrackDeck Lite (debug)'` and `'TrackDeck Pro (debug)'`.
  - **Accent colours:** `aapt2 dump resources` shows `color/edition_accent` as `#ffffb300` in Lite and `#ffa78bfa` in Pro.
  - **Small change from the plan:** `edition_name` isn't added yet. Nothing uses it until T6, and Lint's UnusedResources check (warnings count as errors) would fail on it. T6 adds it along with its use.
  - **Times:** `build` 54 s, `test` 20 s, `lint` 45 s.

- [x] **T6: Edition on screen.**
  - `PlaceholderScreen` shows `edition_name` and "by Jetoh · v0.0.1".
  - `TrackDeckTheme(edition: Edition)` uses amber for Lite and violet for Pro as `primary`.
  - `MainActivity` passes `BuildConfig.EDITION`.
  - Update the previews.

  *Done when:* green. *(AC-1, AC-6)*
  *Result (2026-12-10):* green.
  - `PlaceholderScreen` takes the edition name as a parameter, so its two previews can show "TrackDeck Lite" and "TrackDeck Pro" each in its own theme. The title is drawn in the accent (`primary`) colour, so you can see the accent on the device.
  - `edition_name` is added to the Lite and Pro strings, as T5 deferred. The unused `placeholder_title` is removed.
  - `Edition.accent()` maps Lite to amber and Pro to violet.
  - **Times:** `build` 69 s, `test` 19 s, `lint` 50 s.

- [ ] **T7: Pro-only code and the leak check.**
  - Add `app/src/pro/kotlin/com/jetoh/trackdeck/pro/ProPlaceholder.kt`, an internal object with KDoc that explains the Pro-only package rule.
  - Add `VerifyNoProCodeTask` and `registerVerifyNoProCodeInLite()`. They read the classes from every scope through the Variant API, for each lite variant, and are wired into `verifyArchitecture` and `check`.

  *Tests:* manually, before committing:
  - add `com.jetoh.trackdeck.pro.Leak` to `app/src/main` and confirm `lint` fails with a message naming the class;
  - remove it and confirm `lint` passes.

  If the scoped-artifacts API misbehaves, use the plan's fallback (scan the lite APK's dex files) and record it in the Result line.
  *Done when:* green, and the manual leak test above behaves as described. *(AC-7)*

## Phase 3: Guard rails and docs

- [ ] **T8: Verification script.**
  `git mv scripts/verify-m0.sh scripts/verify-guardrails.sh` and update it:
  - **Both APKs:** they exist, they request no INTERNET permission (`aapt2 dump permissions`), and their package names and labels are correct (`aapt2 dump badging`).
  - **Four** `verify*NoInternetPermission` reports exist after `lint`.
  - `ProPlaceholder` is in the Pro APK's dex and not in the Lite APK's dex.
  - The AC-2 old-name search finds nothing (it excludes `specs/000-*`, ADR-0002/0003 and `.git`).
  - `productFlavors` appears only in `build-logic/`.
  - **New negative test:** a Pro-only class in `app/src/main` must fail `lint`.
  - All the existing negative tests (ktlint, a failing test, an AndroidX dependency in the domain, INTERNET) still fail as expected.

  *Done when:* the script passes end to end. *(AC-2, AC-3, AC-4, AC-7, AC-8, AC-9, AC-10)*

- [ ] **T9: Docs.**
  - `CLAUDE.md`: new names and packages, the APK paths in "Definition of green", the new script name, and a new **Editions** section. That section says where Pro-only code goes, that Lite never contains Pro code, that there are no runtime edition switches, and that green and red are kept for playback status.
  - `README.md`: building and installing each edition, and uninstalling the old `com.onbeat.backingtracks.debug` once.
  - ADR-0001: a note about the name.
  - `docs/PROJECT_SCOPE.md` §6.4 and `specs/README.md` status: check they match what was built.

  *Done when:* green, and the T8 old-name search still passes. *(AC-12)*

- [ ] **T10: On the tablet. ⏸**
  - `adb uninstall com.onbeat.backingtracks.debug`.
  - `adb install` both debug APKs.
  - Open each one and check the label, the icon colour, the edition name and the accent.
  - Save a screenshot of the launcher showing both icons as `specs/001-trackdeck-editions/t10-device.png`.

  *Done when:* you confirm that both apps install side by side, open without crashing, and look right. *(AC-1, AC-5, AC-11)*

- [ ] **T11: Fresh-clone verification and sign-off. ⏸**
  - Clone the branch into the scratchpad.
  - Run `build`, `test`, `lint` and `scripts/verify-guardrails.sh` from cold. Record the times.
  - Fill in the acceptance checklist below.
  - Set ADR-0004 to Accepted, and set the spec status to Implemented.

  *Done when:* every AC is met and you sign off. The merge into `main` happens only with your approval.

---

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Names | T2, T5, T6, T10 | |
| AC-2 Packages | T1, T2, T8 | |
| AC-3 Flavor defined once | T4, T8 | |
| AC-4 Application IDs | T4, T5, T8 | |
| AC-5 Distinct icons | T5, T10 | |
| AC-6 Edition constant | T3, T4, T6 | |
| AC-7 Pro leak check | T7, T8 | |
| AC-8 Both APKs | T4, T8 | |
| AC-9 Lint and INTERNET on all variants | T4, T8 | |
| AC-10 Verification script | T8 | |
| AC-11 Side by side on the tablet | T10 | |
| AC-12 Docs | T9 | |
