# 000 – Tasks: Project Setup

Status: Complete (2026-12-09). All tasks done; M0 sign-off pending.
Plan: [plan.md](plan.md) (approved 2026-12-09)

Rules:
- All work for this spec happens on the branch `feature/000-project-setup`. **Nothing is committed directly to `main`.** The branch is merged into `main` only after M0 sign-off (T17) and with your approval.
- Work in order. Each task ends with its **Done when** check passing, then one commit. The commit message starts with the task ID, for example `000-T3: …`.
- "Green" means `docker compose run --rm build`, `test` and `lint` all exit 0. Green becomes the bar from **T9** onwards, once all three services exist.
- A task marked ⏸ needs you, for example on-device checks or a go/no-go decision.

---

## Phase 1: Docker spike (risk first)

- [x] **T1: Choose and record versions.**
  Find the latest stable versions of: JDK (LTS), Gradle, AGP, Kotlin, KSP, Compose BOM, Hilt, JUnit 5, Kotest, the ktlint Gradle plugin and ktlint, detekt, the Android command-line tools, compileSdk/targetSdk and build-tools. Check that AGP, Kotlin, KSP, Hilt, Gradle and the JDK are compatible, using each project's release notes or compatibility tables.
  *Output:* `docs/adr/0003-version-pinning.md`, with the policy from plan.md and a table of the chosen versions and their sources.
  *Done when:* every version in the table is an exact stable release, and the compatibility of each pairing is cited. *(AC-5)*

- [x] **T2: Docker image.**
  Write `docker/Dockerfile` and `docker/entrypoint.sh` as described in plan.md:
  - Temurin base image pinned by digest, with platform `linux/amd64`.
  - Command-line tools pinned by URL and SHA-256, with the checksum verified.
  - Licences accepted into `/opt/android-licenses`, and the entrypoint copies them into `$ANDROID_HOME`.
  - Non-root `builder` user.
  - `GRADLE_OPTS` with the daemon turned off.

  Write `docker-compose.yml` with the `x-android` anchor, the `shell` service only for now, and the `gradle-cache` and `android-sdk` volumes.
  *Done when:* `docker compose build` succeeds on this Mac, and `docker compose run --rm shell -c 'java -version && sdkmanager --version && ls $ANDROID_HOME/licenses'` prints the expected versions and licence files. *(AC-7 partial)*
  *Result (2026-12-09):* passed. The container runs as `builder` on x86_64 under Rosetta, with JDK 21.0.13.1. Files written to `/workspace` are owned by the host user. **A deviation from plan.md:** command-line tools 24 replace `sdkmanager --licenses` with the new `android` CLI, where licences are recorded when a package is installed. So the image seeds the licences by installing `platform-tools` once, with `--no-metrics` to opt out of Google's usage collection. Nothing else changes.

- [x] **T3: Spike build. ⏸ go/no-go.**
  In the scratchpad (not the repo), create a minimal single-module Android app with the T1 versions, and build it inside the container from T2. This covers:
  - AGP auto-downloading the platform and build-tools.
  - `aapt2` running under Rosetta.
  - The APK appearing on the host.

  Record the cold and warm build times.
  *Output:* `docs/adr/0002-docker-build-amd64.md`, with the decision, the spike results and the timings. If the spike fails, try the fallbacks from the risks table in plan.md (the SDK baked into the image, or an `aapt2` override). If those fail too, **stop and bring the options to you** before going further.
  *Done when:* an APK is built in Docker on this Mac, and ADR-0002 is written. *(AC-7)*
  *Result (2026-12-09):* **GO.** The full toolchain builds in Docker under Rosetta. Two fixes came out of it: compileSdk is now **37.2**, because Compose 1.13.1 needs 37.1 or later (recorded in ADR-0003), and Gradle file watching is turned off in the image, because it fails under Rosetta (recorded in ADR-0002). The checksum-pinned Gradle 9.7.1 wrapper generated for the spike gets reused in T4.

## Phase 2: Build skeleton

- [x] **T4: Gradle root and wrapper.**
  - Add the Gradle wrapper at the T1 version, with `distributionSha256Sum` set, and commit the wrapper jar.
  - Write `settings.gradle.kts`, with repositories and `includeBuild("build-logic")`.
  - Write `gradle.properties` (JVM args, configuration cache, build cache, `android.useAndroidX`).
  - Write `gradle/libs.versions.toml`, filled in from ADR-0003, including the SDK levels.
  - Add `.gitignore` and `.editorconfig`.
  *Done when:* `docker compose run --rm shell -c './gradlew help'` succeeds. *(AC-5, AC-17)*

- [x] **T5: Convention plugins.**
  Create `build-logic/convention`, containing `onbeat.android.application`, `onbeat.android.library`, `onbeat.android.feature`, `onbeat.jvm.library` and `onbeat.hilt`. Each one reads its SDK levels and versions from the catalog. `onbeat.quality` is a stub for now and gets filled in at T9.
  *Done when:* `./gradlew help` still succeeds in Docker, and the plugins compile. *(AC-10, AC-11)*

- [x] **T6: Modules.**
  Create `:core:domain`, `:core:data`, `:core:playback`, `:feature:library`, `:feature:sets`, `:feature:player` and `:app`.
  - Each module's build file holds only its plugins, namespace (`com.onbeat.backingtracks.<module>`) and dependencies, following the module dependency rules in plan.md.
  - Android modules get a manifest only where one is needed.
  - Add one placeholder Kotlin file per module, so each module compiles.
  *Done when:* `./gradlew projects` lists all 7 modules, and `./gradlew assembleDebug` succeeds in Docker. *(AC-8, AC-10)*

- [x] **T7: App shell.**
  - `BackingTracksApp` with `@HiltAndroidApp`.
  - `MainActivity` showing the Compose placeholder screen.
  - `BackingTracksTheme`: always dark, Material 3, with no dynamic colour.
  - Strings in resources.
  - An adaptive launcher icon with a vector placeholder.
  - Application ID `com.onbeat.backingtracks`, with a `.debug` suffix and the "(debug)" label for debug builds.
  - `minSdk` 26.

  Add the `build` service to `docker-compose.yml`.
  *Done when:* `docker compose run --rm build` produces `app/build/outputs/apk/debug/app-debug.apk`, and `aapt2 dump badging` (run in the container) shows the package `com.onbeat.backingtracks.debug`, `minSdkVersion 26`, and the expected target SDK. *(AC-1, AC-11, AC-14 partial)*
  *Result (2026-12-09):* passed. The APK is 13 MB and owned by the host user. `aapt2` shows package `com.onbeat.backingtracks.debug`, version 0.0.1, minSdk 26, targetSdk 37, compileSdk 37, the label "Backing Tracks (debug)" and the adaptive icon. The only permission is AndroidX's own `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. There is no INTERNET permission.

## Phase 3: Guard rails

- [x] **T8: Domain seed and test service.**
  - Add `formatDuration(ms: Long): String` to `:core:domain`, with JUnit 5 and Kotest tests for the cases in plan.md (0, 999 ms, 59 s, 60 s, 59:59, 1:00:00, negative input).
  - Set up JUnit 5 in `onbeat.jvm.library`.
  - Add the `test` service.
  *Done when:* `docker compose run --rm test` exits 0, and the test report lists all the `formatDuration` cases. *(AC-2)*

- [x] **T9: Linters and lint service.**
  - Fill in `onbeat.quality` with the ktlint plugin and detekt (with `config/detekt/detekt.yml` and no baseline), and apply it to every module.
  - Set Android Lint on `:app`: `abortOnError`, `warningsAsErrors` and `checkDependencies`.
  - Add the `lint` service, without `verifyArchitecture` for now.
  - Fix any issues the linters find.
  *Done when:* `docker compose run --rm lint` exits 0. **Green starts here:** build, test and lint all pass. *(AC-3)*
  *Result (2026-12-09):* green. Build took 109 s, test 39 s and lint 35 s. Lint now covers more than the plan listed:
  - `com.android.lint` is applied to JVM modules, so `:app:lintDebug` (with `checkDependencies`) analyses `:core:domain` too.
  - ktlint also checks `build-logic/` and the root `*.gradle.kts` scripts.

  Android Lint disables only the "newer version available" checks (`GradleDependency`, `AndroidGradlePluginVersion`, `NewerVersionAvailable`), because versions are pinned on purpose (ADR-0003).

- [x] **T10: Architecture checks.**
  - Add `verifyPureKotlin` to `onbeat.jvm.library`. It checks the classpath for `androidx.`, `com.android.` and `com.google.android.` groups, and the error names the dependency and the path that pulled it in.
  - Add `verifyNoInternetPermission` to `onbeat.android.application`, using the Variant API on the merged manifest.
  - Add the root `verifyArchitecture` aggregate task, and add it to the `lint` service command and to `check`.
  *Done when:* green, and checking by hand that each check fails when its rule is broken (T11 automates this). *(AC-9, AC-12)*
  *Result (2026-12-09):* green. Checked by hand:
  - Adding `androidx.annotation:1.11.0` to `:core:domain` fails `verifyPureKotlin`, and the error prints the dependency path.
  - Adding INTERNET to the `:app` manifest fails `verifyDebugNoInternetPermission`, and the error points to the manifest-merger report.

  Both the debug and release variants are checked. Each module has a `verifyArchitecture` lifecycle task, which the lint service runs.

- [x] **T11: Verification script.**
  Write `scripts/verify-m0.sh`. It runs on the host and:
  - Runs the three services, and checks each one exits 0.
  - Runs the negative cases, putting each broken file back before the next case:
    - a formatting violation, which `lint` must fail on
    - a failing test, which `test` must fail on
    - an `androidx.annotation` dependency in `:core:domain`, which `lint` must fail on (the pure-Kotlin check)
    - an INTERNET permission in the `:app` manifest, which `lint` must fail on (the no-internet check)
  - Checks with `aapt2 dump permissions` that the APK has no INTERNET permission.
  - Uses a `trap` to restore every file, even after a failure.
  - Prints a pass or fail line for each acceptance criterion.
  *Done when:* the script exits 0, and `git status` is clean afterwards. *(AC-4, AC-9, AC-12)*
  *Result (2026-12-09):* `ALL PASSED`, 11 of 11 checks, in 2 min 48 s. The working tree was restored. The script reads the domain module's JUnit XML report rather than the console output, because Gradle prints no `PASSED` lines when tests are up to date. Each negative case must fail *for its own reason*, which is matched by a pattern in the output.

- [x] **T12: Cache timing.**
  Run `docker compose down -v`, time a cold `build`, then time a warm `build`. Write both timings in the README notes (T14).
  *Done when:* the warm build is clearly faster, and the numbers are recorded. *(AC-6)*
  *Result (2026-12-09), on Apple Silicon with Rosetta and 8 GB for Docker:*

  | Build | Time | What it includes |
  |---|---|---|
  | Cold `build` | 5 min 18 s | Empty volumes and no `build/` folders. Includes downloading the SDK, Gradle and every dependency. |
  | Warm `build` after `clean` | 33 s | Gradle build cache: 93 tasks from cache. |
  | No-change `build` | 19 s | Mostly JVM start-up under emulation. |

  The warm build is about **10× faster** than the cold one. These timings also go in the README (T14).

## Phase 4: Docs & device

- [x] **T13: CLAUDE.md and ADR-0001.**
  Write `CLAUDE.md` with the contents listed in plan.md: the workflow and its approval gates, green, module rules, the version policy, code style, the reliability-first and no-network rules, and the branch and commit conventions. Write `docs/adr/0001-native-kotlin-stack.md`.
  *Done when:* reviewed against AC-15. *(AC-15)*

- [x] **T14: README.**
  Write `README.md`, under a page, covering:
  - Prerequisites: Docker Desktop with Rosetta, 6 GB of memory, and Android Studio.
  - The three commands.
  - Where the APK lands.
  - Setting up `adb` on PATH, turning on USB debugging, and `adb install -r`.
  - The first-run note with the T12 timings.
  - `scripts/verify-m0.sh`.
  *Done when:* reviewed against AC-16. *(AC-16)*

- [x] **T15: Scope document update.**
  In `docs/PROJECT_SCOPE.md`, update §6.3 with `build-logic/`, `config/detekt/` and `scripts/`, and add the theme note to §6.1. In `specs/README.md`, set 000 to "Implemented" once T16 passes.
  *Done when:* the documents match the repo.
  *Result (2026-12-09):* updated §6.1 (DI, testing, lint, theme, links to the ADRs), §6.2 (the real image and services) and §6.3 (the actual layout). `specs/README.md` shows 000 as in progress. It moves to Implemented at T17.

- [x] **T16: On-device check. ⏸ needs you.**
  Install Android Studio, put `adb` on PATH, and connect your phone with USB debugging on. Then run:
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
  Open "Backing Tracks (debug)" and check that it shows the dark placeholder screen and doesn't crash, and that the launcher icon and label are right. Then confirm the package ID:
  ```bash
  adb shell pm list packages | grep onbeat
  ```
  *Done when:* you confirm it works, and we save a screenshot in `specs/000-project-setup/` as evidence. *(AC-13, AC-14)*
  *Result (2026-12-09):* tested on a Galaxy Tab A11 (SM-X130) running Android 16 (API 36).
  - `adb install` succeeded, and `pm list packages` shows `com.onbeat.backingtracks.debug`.
  - Cold launch took 1,180 ms. The process is running and the crash buffer has no crashes.
  - The screenshot is [t16-device.png](t16-device.png): dark placeholder screen, edge-to-edge, with the title and "OnBeat · v0.0.1".

  You confirmed the launcher icon (amber play triangle on dark) and the "Backing Tracks (debug)" label in the app drawer on 2026-12-09.

- [x] **T17: M0 sign-off.**
  From a fresh clone in the scratchpad, run `scripts/verify-m0.sh`. Tick off all 17 acceptance criteria in a short checklist at the end of this file, and set the spec status to Implemented.
  *Done when:* every acceptance criterion is ticked, and you sign off M0. *(AC-1, all)*
  *Result (2026-12-09):* a fresh clone of `feature/000-project-setup` at `af402d8`, starting with **zero** Docker volumes, passed `scripts/verify-m0.sh` (`ALL PASSED`, 11 of 11) in 9 min 45 s. That includes the image build and a cold `build` of 4 min 54 s. See the checklist below. *Waiting on:* your sign-off of M0.

---

## AC coverage

| AC | Tasks |
|---|---|
| AC-1 | T7, T17 |
| AC-2 | T8 |
| AC-3 | T9 |
| AC-4 | T11 |
| AC-5 | T1, T4 |
| AC-6 | T12 |
| AC-7 | T2, T3 |
| AC-8 | T6 |
| AC-9 | T10, T11 |
| AC-10 | T5, T6 |
| AC-11 | T5, T7 |
| AC-12 | T10, T11 |
| AC-13 | T16 |
| AC-14 | T7, T16 |
| AC-15 | T13 |
| AC-16 | T14 |
| AC-17 | T4 |

---

## Acceptance checklist (T17, 2026-12-09)

| AC | Status | Evidence |
|---|---|---|
| AC-1 Build from a fresh clone with only Docker | ✅ | The T17 fresh clone with zero volumes produced `app/build/outputs/apk/debug/app-debug.apk` |
| AC-2 Unit tests pass, with a real domain test | ✅ | `test` service; `DurationFormattingTest`, 9 of 9 (JUnit XML) |
| AC-3 ktlint, detekt and Android Lint pass | ✅ | `lint` service, which also covers `build-logic/`, the root scripts and `verifyArchitecture` |
| AC-4 Deliberate violations fail with readable output | ✅ | `verify-m0.sh`: the formatting probe fails `lint`, and the failing-test probe fails `test` |
| AC-5 Every version pinned in one place | ✅ | [ADR-0003](../../docs/adr/0003-version-pinning.md), `libs.versions.toml`, the wrapper's `distributionSha256Sum`, the image digest and the command-line tools SHA-256 |
| AC-6 Caches reused, so warm runs are faster | ✅ | T12: cold 5 min 18 s, warm 33 s, no-change 19 s |
| AC-7 Works on Apple Silicon | ✅ | `linux/amd64` with Rosetta, set in `docker-compose.yml`; see [ADR-0002](../../docs/adr/0002-docker-build-amd64.md) |
| AC-8 All seven modules exist and compile | ✅ | `./gradlew projects`, `assembleDebug` |
| AC-9 `:core:domain` can't depend on Android | ✅ | `verifyPureKotlin`; the `verify-m0.sh` negative case prints the dependency path |
| AC-10 One catalog, shared config in convention plugins | ✅ | `gradle/libs.versions.toml`, `build-logic/convention`; module build files hold only plugins, namespace and dependencies |
| AC-11 minSdk 26, latest stable target and compile SDK | ✅ | `aapt2 dump badging`: minSdk 26, target 37, compile 37 (37.2) |
| AC-12 No INTERNET permission, and a check that fails if one appears | ✅ | `aapt2 dump permissions`; `verifyNoInternetPermission` (debug and release); `verify-m0.sh` negative case |
| AC-13 Installs and opens on a real device, dark, no crash | ✅ | Galaxy Tab A11, Android 16: [t16-device.png](t16-device.png), cold start 1.18 s, no crashes |
| AC-14 App ID, name, icon; debug installs alongside release | ✅ | `com.onbeat.backingtracks.debug`; label and icon confirmed by you on the device |
| AC-15 `CLAUDE.md` working agreement | ✅ | [CLAUDE.md](../../CLAUDE.md) |
| AC-16 README under a page | ✅ | [README.md](../../README.md), 53 lines |
| AC-17 `.gitignore` covers build outputs, local files and signing material | ✅ | [.gitignore](../../.gitignore) |
