# ADR-0003: Version pinning policy and initial versions

- Status: Accepted (2026-12-09), including the detekt 2.0.0-alpha.7 exception, which you approved
- Date: 2026-12-09
- Spec: [000 – Project Setup](../../specs/000-project-setup/spec.md) (AC-5)

## Context
A live-performance app needs builds that can be reproduced. Every build tool and library version must be exact, defined once, and chosen on purpose. The Android, Kotlin and Gradle ecosystems move fast, and their newest versions do not always officially support each other.

## Decision

### Policy
1. **Exact versions only.** No `+`, `latest`, ranges, or SNAPSHOT, alpha, beta or RC versions. The one exception is listed under "Exceptions" below.
2. **Defined once:**

   | What | Where |
   |---|---|
   | Libraries, plugins, SDK levels, build-tools | `gradle/libs.versions.toml` |
   | Gradle | `gradle/wrapper/gradle-wrapper.properties`, with `distributionSha256Sum` |
   | JDK base image, Android command-line tools | `docker/Dockerfile` `ARG`s (image pinned by digest, zip pinned by checksum) |
3. **How a version is chosen:** take the newest stable release. If a published compatibility table, or a known constraint, says it doesn't work with the rest of the toolchain, take the **newest version inside the tables** instead. Being officially supported matters more than being newest.
4. **The JDK comes only from the pinned image** (ADR-0002), or from Android Studio's Gradle JDK setting on the Mac. Gradle never downloads one: `gradle.properties` sets `org.gradle.java.installations.auto-download=false`, and `gradle/gradle-daemon-jvm.properties` is ignored by git and blocked by the guard-rail script. *Added 2026-12-10 (spec 008, Amendment A):* a Studio-written `toolchainVersion=25` had made Docker builds quietly download an unpinned JDK 25 from foojay.io and run on it.
5. **Upgrades** happen deliberately, on their own `feature/` branch. The upgrade updates this ADR, or adds a new ADR that replaces it, and must pass the full green bar.

### Chosen versions (checked 2026-12-09)

| Tool | Version | Newest stable seen | Why this one |
|---|---|---|---|
| JDK (Temurin) | **21** LTS | 25 LTS | Every tool in the chain supports and tests on 21. detekt is built on JDK 21, and AGP needs at least 17. JDK 25 brings us nothing yet. |
| Gradle | **9.7.1** | 9.9.3 | KGP 2.4.21 is tested up to Gradle 9.7.0 (9.7.1 is a patch release of that). AGP 9.3 needs at least 9.5.0. |
| Android Gradle Plugin | **9.3.3** | 9.5.3 | The newest AGP inside KGP 2.4.21's tested range (≤ 9.3.1, and 9.3.3 is a patch release). Supports API 37. Compose needs at least 9.2.0. |
| Kotlin (KGP) | **2.4.21** | 2.5.0 | 2.5.0 came out on 2026-12-02. Neither KSP nor Hilt has said it supports it yet, and Hilt's Kotlin-metadata reader is a known breaking point when Kotlin moves ahead. Revisit in about January 2027. |
| KSP | **2.3.15** | 2.3.15 | Latest. Needs KGP 2.2.10 or later and Gradle 8.13 or later, both met. 2.3.13 has a known defect, which 2.3.14 fixed. |
| Hilt (Dagger) | **2.61** | 2.61 | Latest. The Hilt Gradle plugin needs AGP 9 or later, which is met. The new strict validations only affect new code. |
| Compose BOM | **2026.12.00** | 2026.12.00 | Compose UI 1.13.1 and Material 3 1.5.0. Needs AGP 9.2.0 or later and compileSdk 37, both met. |
| androidx.activity:activity-compose | **1.13.0** | 1.13.0 | Latest |
| androidx.core:core-ktx | **1.19.1** | 1.19.1 | Latest |
| compileSdk | **37.2** (`release(37) { minorApiLevel = 2 }`) | 37.2 | Latest stable platform, including its minor release. Compose 1.13.1 *needs* compileSdk 37.1 or later, which the T3 spike found. AGP 9.3 supports up to API 37. |
| targetSdk | **37** | 37 | Latest stable. Minor API levels don't apply to targetSdk. |
| minSdk | **26** | — | NFR-4 |
| Build-tools | **37.0.0** | 37.0.0 | Latest stable. AGP 9.3 needs at least 36.0.0. |
| Android command-line tools | **24.0** (build 17093898) | 24.0 | Latest. The Linux zip is pinned by SHA-256, which is computed in T2. |
| JUnit (BOM) | **6.1.3** | 6.1.3 | Latest. JUnit 6 needs Java 17 or later, which is met. |
| Kotest (assertions) | **6.2.7** | 6.2.7 | Latest |
| ktlint Gradle plugin | **14.2.0** | 15.0.0 | 15.0.0 is a new major version released on 2026-12-07 and aimed at ktlint 2.0, which isn't final. 14.2.0 supports AGP 9's built-in Kotlin (added in 14.1.0). |
| ktlint engine | **1.8.0** | 1.8.0 | Latest stable |
| detekt | **2.0.0-alpha.7** ⚠ | 1.23.8 (stable) | **Exception.** See below. |

### Added by spec 001, Amendment A (checked 2026-12-10)
Dev container tools (`docker/Dockerfile`, `dev` stage only, so the build image doesn't change):

| Tool | Version | How it's pinned |
|---|---|---|
| GitHub CLI `gh` | 2.106.1 (released 2026-12-04) | Release tarball URL plus SHA-256 `1bbab1a7006c882dcfb729ea48dd592958b0a681b38da26692018f941955266d`, which matches `gh_2.106.1_checksums.txt` |
| Android platform-tools (`adb`) | 37.0.3, stable channel-0 | URL plus SHA-256 `214548146cadb2ca3508143d8a1d4be4c59de5bb837253e3ede89ed74cf450d1`. The SHA-1 `e1579b28…` matches `repository2-3.xml`. 37.0.4 is on channel-2 (beta), so it isn't used |

CI (`.github/workflows/`, `.github/actions/prepare-build/`). Actions are pinned to the full commit SHA of the release tag:

| Action or tool | Version | Pinned to |
|---|---|---|
| Runner image | `ubuntu-24.04` | Named release, not `ubuntu-latest` |
| `actions/checkout` | v7.0.1 | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| `actions/cache` (and `actions/cache/restore`) | v6.1.0 | `55cc8345863c7cc4c66a329aec7e433d2d1c52a9` |
| `actions/upload-artifact` | v7.0.2 | `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |
| `docker/setup-buildx-action` | v4.4.1 | `f87e5991a6d7451dcb8d9637bfbc97413f497069` |
| `docker/build-push-action` | v7.4.0 | `c3c9e263c25d99ce0380d002d59b67737d91b0dc` |
| `actions/labeler` *(spec 008, 2026-12-10)* | v7.0.0 (released 2026-07-21) | `bf12e9b00b37c5c0ca2b87b79b2daf7891dbda13` |
| `shellcheck` (local check only) | 0.11.0 | Image `koalaman/shellcheck:v0.11.0`, by tag. It's also bundled in actionlint, which is pinned by digest. |
| `actionlint` (local check only, with shellcheck 0.11.0) | 1.7.12 | Image `rhysd/actionlint@sha256:b1934ee5f1c509618f2508e6eb47ee0d3520686341fec936f3b79331f9315667` |

**Known gap:** `git` in the build image comes from Ubuntu apt (`1:2.43.0-1ubuntu7.5` today). The base image is pinned by digest, which fixes the starting point, but `apt-get install git` isn't pinned to a version. Pinning it would break the build whenever Ubuntu removes that version from `noble-updates`. It is accepted as is: git isn't part of the app build's output.

### Added by spec 002 (checked 2026-12-10)
Libraries for track import (spec 002, ADR-0006). Each was the newest stable release on Google Maven or Maven Central when checked.

| Library | Version | Why this one |
|---|---|---|
| Room (`room-runtime`, `room-compiler`, Gradle plugin `androidx.room`) | **2.8.5** | Latest. Its compiler runs on KSP2, which KSP 2.3.15 is. The Gradle plugin exports the schema (NFR-6). |
| Media3 (`media3-exoplayer`) | **1.11.1** | Latest. The player of spec 004 and the audio probe of spec 002 use the same release. |
| kotlinx-coroutines (`core`, `guava`, `test`) | **1.11.0** | Latest. `guava` awaits Media3's `ListenableFuture`s. |
| Lifecycle (`lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`) | **2.11.1** | Latest |
| `androidx.hilt:hilt-lifecycle-viewmodel-compose` | **1.4.0** | Latest. `hiltViewModel()` for Compose. |
| Turbine | **1.2.1** | Latest. Tests Flows. |
| AndroidX Test `runner` / `ext:junit` | **1.7.0** / **1.3.0** | Latest. Device tests (`androidTest`) only. |
| JUnit 4 | **4.13.2** | Latest 4.x. AndroidX Test's instrumentation runner needs JUnit 4, so it is used **only** in `androidTest`. Every local test stays on JUnit 6 (Jupiter). |
| Media3 `media3-inspector` *(added in T6)* | **1.11.1** | Same release as `media3-exoplayer`. Since Media3 1.9, `MetadataRetriever` lives in this artifact. |

Test fixtures (`scripts/make-audio-fixtures.sh`, run by hand; its output is committed):

| Tool | Version | How it's pinned |
|---|---|---|
| ffmpeg | 9.0.2 (`linuxserver/ffmpeg:9.0.2-cli-ls92`, released 2026-12-04) | Image `linuxserver/ffmpeg@sha256:e8310ad08911ce7adada3a4d84f25050ded91fbe28beb58a6dff4338d824f809` (multi-arch index). It only generates fixtures, never builds the app. |

### Exceptions
**detekt 2.0.0-alpha.7.** The only stable detekt, 1.23.8, was built against Kotlin 2.0.21, AGP 8.8.1 and Gradle 8.12.1. Its Gradle plugin's Android integration predates AGP 9, which removed the old variant API, and its built-in Kotlin parser is four minor versions behind ours. The 2.0 alpha line is built and tested against Gradle 9.9.3, Kotlin 2.4.21 and AGP 9.5.3, which is our toolchain.

detekt is a check that only runs during development. It never ships in the APK, so an alpha version here cannot affect the app on stage.

*Fallback if alpha.7 misbehaves:* run the detekt 1.23.8 command-line tool through a `JavaExec` task, which avoids the plugin's AGP integration. If that fails too, drop detekt and rely on ktlint and Android Lint until detekt 2.0 is stable. Either fallback needs your approval.

*Exit:* move to detekt 2.0.0 stable when it is released.

## Consequences
- We are about one minor version behind the newest releases of Gradle, AGP and Kotlin. In return, every pairing is inside a published compatibility table.
- The T3 spike tests this exact set before anything else is built on it. If it fails, this ADR is revised before T4.
- Expect to revisit this around January 2027 for Kotlin 2.5 and AGP 9.4/9.5, once KSP, Hilt and KGP publish support.

## Sources
- AGP 9.3 compatibility (Gradle 9.5.0 or later, JDK 17, build-tools 36.0.0 or later, API 37 maximum): https://developer.android.com/build/releases/agp-9-3-0-release-notes
- AGP 9.5 compatibility: https://developer.android.com/build/releases/agp-9-5-0-release-notes
- KGP compatibility table (2.4.21: Gradle 7.6.3–9.7.0, AGP 8.5.2–9.3.1; 2.5.0: Gradle 8.14–9.8.1, AGP 8.8.2–9.4.1): https://kotlinlang.org/docs/gradle-configure-project.html
- Kotlin 2.5.0 release (2026-12-02): https://blog.jetbrains.com/kotlin/2026/12/kotlin-2-5-0-released/
- KSP releases (2.3.15 minimum KGP and Gradle; 2.3.13 defect): https://github.com/google/ksp/releases
- Dagger/Hilt releases (2.59 needs AGP 9; 2.61 notes): https://github.com/google/dagger/releases
- Compose UI release notes (compileSdk 37 needs AGP 9.2.0 or later): https://developer.android.com/jetpack/androidx/releases/compose-ui
- detekt compatibility table: https://detekt.dev/docs/introduction/compatibility
- ktlint-gradle releases: https://github.com/JLLeitschuh/ktlint-gradle/releases
- Version lists: Google Maven (`dl.google.com/dl/android/maven2`), Maven Central, the Gradle Plugin Portal, `services.gradle.org/versions`, and the Android SDK repository (`dl.google.com/android/repository/repository2-3.xml`), all queried on 2026-12-09.
