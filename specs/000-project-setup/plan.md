# 000 – Plan: Project Setup

Status: Approved (2026-12-09)
Spec: [spec.md](spec.md) (approved 2026-12-09)

## Approach

Work proceeds risk-first, in four phases, and each phase ends on a green command:

1. **Docker spike.** Prove that an Android build runs in Docker on Apple Silicon before anything else is built on it. This is the main risk in the spec (AC-7). The spike is a throwaway one-module app built inside the container. If it fails, we stop and revisit §6.2 before writing more.
2. **Build skeleton.** Version catalog, convention plugins, and all seven modules compiling through `docker compose run --rm build`.
3. **Guard rails.** Tests, ktlint, detekt, Android Lint, the pure-domain check (AC-9) and the no-internet check (AC-12), all wired into the `test` and `lint` services.
4. **App shell & docs.** Placeholder screen, then on-device install, `CLAUDE.md`, `README.md` and ADRs.

### Version policy (AC-5)
Each version is defined **exactly once**:

| What | Where |
|---|---|
| Kotlin, AGP, Compose BOM, Hilt, Media3, Room, JUnit, Kotest, ktlint, detekt | `gradle/libs.versions.toml` |
| compileSdk, targetSdk, minSdk, build-tools | `gradle/libs.versions.toml` (`[versions]` entries read by the convention plugins) |
| Gradle | `gradle/wrapper/gradle-wrapper.properties`, with `distributionSha256Sum` |
| JDK, Android command-line tools | `docker/Dockerfile` `ARG`s |

The exact numbers are chosen in the first task, as the latest *stable* releases on that day, checked against each tool's release notes for compatibility between AGP, Kotlin, Gradle and the JDK. They are recorded in ADR-0003. We use no `+`, `latest` or dynamic versions anywhere.

To keep the SDK version in one place, the Docker image **does not pre-install SDK platforms or build-tools**. It installs only the JDK, the command-line tools and the accepted licences. On the first build, AGP downloads the exact platform and build-tools that the catalog asks for into a cached volume. *Fallback if this proves flaky:* bake the packages into the image with `ARG`s and add a Gradle check that fails if the image and the catalog disagree.

## Docker design

### `docker/Dockerfile`
- **Base image:** `eclipse-temurin:<JDK>-jdk`, pinned by digest, with platform `linux/amd64`. This is the expected answer to the arm64 risk; the spike confirms it.
- **Android command-line tools:** installed to `/opt/android-cmdline-tools`, outside the SDK volume. The download URL and SHA-256 are pinned in `ARG`s, and the checksum is verified.
- **Licences:** `yes | sdkmanager --licenses` runs at image build into `/opt/android-licenses`. The entrypoint copies them into `$ANDROID_HOME/licenses` if they're missing, so the SDK volume never stalls on a prompt.
- **User:** runs as the non-root user `builder`, with UID and GID set by build args (default 1000). On Docker Desktop for Mac, files in bind mounts already show up as owned by the host user. The UID args matter for Linux CI.
- **Working directory:** `/workspace`, which is the repo bind mount.
- **Environment:**
  - `ANDROID_HOME=/opt/android-sdk`
  - `GRADLE_USER_HOME=/home/builder/.gradle`
  - `GRADLE_OPTS="-Dorg.gradle.daemon=false"`

### `docker-compose.yml`
```yaml
x-android: &android
  build: { context: ., dockerfile: docker/Dockerfile }
  image: onbeat/android-build:local
  platform: linux/amd64          # Android build-tools are x86_64-only, so this uses Rosetta on Apple Silicon (ADR-0002)
  volumes:
    - .:/workspace
    - gradle-cache:/home/builder/.gradle
    - android-sdk:/opt/android-sdk
  entrypoint: ["/usr/local/bin/entrypoint.sh"]

services:
  build: { <<: *android, command: ["./gradlew", "assembleDebug"] }
  test:  { <<: *android, command: ["./gradlew", "test"] }
  lint:  { <<: *android, command: ["./gradlew", "ktlintCheck", "detekt", "lintDebug", "verifyArchitecture"] }
  shell: { <<: *android, command: ["bash"] }    # for debugging the image

volumes:
  gradle-cache:
  android-sdk:
```

### Memory
`gradle.properties` sets `org.gradle.jvmargs=-Xmx3g` and `kotlin.daemon.jvmargs=-Xmx2g`. The README tells you to give Docker Desktop at least 6 GB of memory and to turn on "Use Rosetta for x86_64/amd64 emulation". QEMU is too slow and has been known to crash `aapt2`.

## Gradle structure

```
settings.gradle.kts            includes build-logic, all modules; repositories: google(), mavenCentral()
gradle/libs.versions.toml
gradle.properties
build-logic/convention/        included build with convention plugins:
  onbeat.android.application   compile/target/minSdk, Kotlin JVM target, Compose, buildTypes (.debug suffix)
  onbeat.android.library       same SDK/Kotlin config for Android libraries
  onbeat.android.feature       library + Compose + Hilt + depends on :core:domain
  onbeat.jvm.library           pure Kotlin/JVM, JUnit 5 + Kotest, adds verifyPureKotlin
  onbeat.hilt                  KSP + Hilt wiring
  onbeat.quality               ktlint + detekt, applied to every module
app/                           com.onbeat.backingtracks
core/domain/                   onbeat.jvm.library
core/data/                     onbeat.android.library + hilt
core/playback/                 onbeat.android.library + hilt
feature/library/               onbeat.android.feature
feature/sets/                  onbeat.android.feature
feature/player/                onbeat.android.feature
```

Each module's `build.gradle.kts` holds only its plugin IDs, its namespace and its dependencies (AC-10).

**Module dependency rules** (enforced by review and documented in CLAUDE.md, checked automatically where noted):
- `:core:domain` → nothing. Checked automatically (AC-9).
- `:core:data` and `:core:playback` → `:core:domain`.
- `:feature:*` → `:core:*`. Features never depend on each other.
- `:app` → everything. It is the only module that wires the app together.

**Package names:** `com.onbeat.backingtracks.<module>`, for example `com.onbeat.backingtracks.core.domain`.

**Theme location:** the Material 3 dark theme lives in `:app` for now. When a second module needs it, a later spec adds `:core:designsystem`. That is a scope change, recorded in §6.3.

## Guard-rail checks

### `verifyPureKotlin` (AC-9)
Applied by `onbeat.jvm.library` and hooked into `check`. It resolves `compileClasspath` and `runtimeClasspath` and fails if any artifact's group starts with `androidx.`, `com.android.` or `com.google.android.`. The error message names the offending dependency and the path that pulled it in.

`android.jar` is not on a JVM module's classpath, so `import android.*` already fails to compile. That covers the platform side.

### `verifyNoInternetPermission` (AC-12)
Registered in `onbeat.android.application` through the AGP Variant API. It reads the `SingleArtifact.MERGED_MANIFEST` for each variant and fails if any `<uses-permission>` is `android.permission.INTERNET`. The error names the permission and points to the manifest-merger report, which shows which library added it.

We deliberately do **not** add `tools:node="remove"` up front. A library that wants INTERNET should be a visible decision, not hidden silently.

### `verifyArchitecture`
A root aggregate task that depends on both checks above, so the `lint` service runs them. Both are also part of `check`.

### Linters
- **ktlint:** the `org.jlleitschuh.gradle.ktlint` plugin with the official Kotlin style. `.editorconfig` holds the few overrides, such as allowing PascalCase names for `@Composable` functions.
- **detekt:** a default config plus `config/detekt/detekt.yml`. Builds fail on any issue, with no baseline file, because there's no legacy code to excuse.
- **Android Lint:** `abortOnError = true`, `warningsAsErrors = true`, `checkDependencies = true` on `:app`. Lint runs on `:app` and covers the modules it depends on.

## App shell (AC-13, AC-14)
- `MainActivity` (Compose) shows a centred "Backing Tracks" title and the subtitle "OnBeat · v0.0.1", using `BackingTracksTheme`: Material 3, always dark (`darkColorScheme`), with no dynamic colour because stage visibility needs predictable contrast.
- **Application ID:** `com.onbeat.backingtracks`. The debug build uses `applicationIdSuffix = ".debug"` and the app name "Backing Tracks (debug)".
- **Launcher icon:** an adaptive icon with a vector placeholder (a simple play glyph on a solid colour).
- `@HiltAndroidApp class BackingTracksApp`, which shows Hilt is wired. It has no bindings yet.
- `minSdk` is 26, and `targetSdk` and `compileSdk` come from the catalog.

## Domain seed test (AC-2)
A small, real piece of domain code that later specs will use:
- `fun formatDuration(ms: Long): String` in `:core:domain`. It returns `m:ss` below an hour and `h:mm:ss` from an hour up. Negative input is clamped to 0.
- This is needed by PLAY-4 (elapsed and remaining time) and SET-6 (set running time).
- Tests: 0, 999 ms (rounds down to `0:00`), 59 s, 60 s, 59:59, 1:00:00, and negative input.

## Docs & ADRs (AC-15, AC-16)
- **`CLAUDE.md`:**
  - **Workflow and gates:** the spec → plan → tasks → implement workflow, and that the assistant stops for approval after each stage.
  - **Green:** a change is only "done" when it passes all three Docker services.
  - **Architecture:** the module dependency rules and the version policy.
  - **Code style:** ktlint and detekt are the source of truth, with no wildcard imports. Prefer immutable data and `Flow`. Don't do work on the main thread.
  - **Priorities:** live reliability beats features. Never add network access.
  - **Branches:** every spec gets its own `feature/NNN-feature-name` branch, cut from `main`. Nothing is committed directly to `main`. A branch is merged only after the spec is signed off and you approve the merge.
  - **Commits:** small, one task each, with the message naming the task ID.
- **`README.md`:**
  - **Prerequisites:** Docker Desktop with Rosetta on and 6 GB of memory, and Android Studio.
  - **Build, test and lint:** the three commands.
  - **Where the APK lands:** `app/build/outputs/apk/debug/app-debug.apk`.
  - **Installing on a phone:** `adb install -r`, plus how to turn on USB debugging and how to add Android Studio's `platform-tools` to PATH.
  - **First build:** a note that the first run is slow and later runs are fast, with measured timings for AC-6.
- **ADRs**, in `docs/adr/`:
  - `0001-native-kotlin-stack.md`: records the decision in §6.1.
  - `0002-docker-build-amd64.md`: the build runs in Docker, an emulator can't run there, and `linux/amd64` with Rosetta handles Apple Silicon. Includes the spike results.
  - `0003-version-pinning.md`: the version policy above and the versions chosen.
- **`.gitignore` (AC-17):** `build/`, `.gradle/`, `.kotlin/`, `local.properties`, `.idea/` (except shared code style), `*.iml`, `captures/`, `*.jks`, `*.keystore`, `keystore.properties`, and `.DS_Store`.

## Test strategy: how each AC is verified

| AC | Verification |
|---|---|
| AC-1 | Clone into a temporary folder, run `docker compose run --rm build`, and check the APK exists. Manual and scripted in `scripts/verify-m0.sh`. |
| AC-2 | `test` service exits 0, and the `formatDuration` tests show in the report. |
| AC-3 | `lint` service exits 0. |
| AC-4 | `scripts/verify-m0.sh` adds a temporary bad indent and a failing test, checks each service exits non-zero, then puts the files back. |
| AC-5 | Review: grep finds no dynamic versions, and each version is defined once. Checked when ADR-0003 is reviewed. |
| AC-6 | Time the first and second runs and record them in the README. |
| AC-7 | All services pass on this Mac (arm64). The spike result is in ADR-0002. |
| AC-8 | `./gradlew projects` lists all seven modules, and `assembleDebug` compiles them. |
| AC-9 | A temporary `androidx.annotation` dependency in `:core:domain` makes `verifyArchitecture` fail. Scripted in `verify-m0.sh`. |
| AC-10 | Review: module build files hold only plugins, namespace and dependencies. |
| AC-11 | `aapt2 dump badging` on the APK shows `minSdkVersion 26` and the expected target. |
| AC-12 | A temporary INTERNET permission in the `:app` manifest makes `verifyArchitecture` fail. Scripted. `aapt2 dump permissions` on the real APK lists no INTERNET. |
| AC-13 | Manual: `adb install`, open the app, and take a screenshot for the PR or commit notes. |
| AC-14 | Manual: install debug, check the label and icon in the launcher, and run `adb shell pm list packages \| grep onbeat` to confirm the `.debug` ID. |
| AC-15 to AC-17 | Review of each file against the spec. |

`scripts/verify-m0.sh` turns the negative tests (AC-4, AC-9, AC-12) into one repeatable script that runs on the host and calls the Docker services. It restores every file it touches even if it fails partway, using a `trap` plus `git stash` or `git checkout`.

## Risks & mitigations

| Risk | Likelihood | Mitigation |
|---|---|---|
| Android build-tools don't run under Rosetta or QEMU on arm64 | Medium | Phase 1 spike before anything else. If Rosetta fails, look for community arm64 `aapt2` builds (via the `android.aapt2FromMavenOverride` property), or build natively on the host and use Docker only for CI. Record the result in ADR-0002. |
| Builds under emulation are slow (minutes) | High | Cached Gradle and SDK volumes, Gradle configuration cache and build cache turned on. Builds in Android Studio on the host stay available for quick local runs, but Docker is the source of truth. |
| AGP auto-downloading the SDK is flaky in the container | Low | Fallback described under "Version policy": bake the packages into the image and add a check that the image and catalog agree. |
| JUnit 5 friction in Android modules | Low (no Android tests in 000) | JUnit 5 only in JVM modules for now. Android unit test setup is decided in the first spec that needs it (001 or 003). |
| Version incompatibility between AGP, Kotlin, KSP and Hilt | Medium | Choose versions together in the first task using each project's compatibility tables, and prove them by the end of Phase 2. |

## ADRs raised
- ADR-0001: Native Kotlin and Compose stack
- ADR-0002: Docker build environment on `linux/amd64`
- ADR-0003: Version pinning policy and initial versions

## Effect on the scope document
- §6.3 Repo layout: adds `build-logic/`, `config/detekt/` and `scripts/`.
- §6.1: notes that the theme lives in `:app` until `:core:designsystem` is needed.
