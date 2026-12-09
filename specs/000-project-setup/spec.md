# 000 – Project Setup

Status: Implemented (2026-12-09). All 17 acceptance criteria met; see tasks.md.
Requirements: Milestone M0, §6.1 Stack, §6.2 Docker, §6.3 Repo layout, NFR-4, NFR-8

## Summary
Build the empty foundation of the app: a multi-module Android project that builds, tests and lints inside Docker, plus an empty app that installs and opens on a real phone. No user-facing features are built here. The goal is for every later spec to start from a reproducible, green baseline, with the architecture rules (portable core, no network) checked by tooling rather than by memory.

## User stories
- As the developer, I want a single command to build the app, so I don't need a local Android SDK and builds match everywhere.
- As the developer, I want tests and code-quality checks to run in Docker, so each task in later specs has a clear "green" bar.
- As the developer, I want the module structure and dependency rules in place from day one, so the domain layer stays portable to iOS.
- As the developer (and AI assistant), I want a `CLAUDE.md` working agreement, so every session follows the same workflow and conventions.
- As a performer, I want the app to open on my phone, even empty, so we know the full build → install → run path works before features land.

## Acceptance criteria

**Docker build environment**
- **AC-1** (§6.2) Given a fresh clone on a machine with only Docker installed, when I run `docker compose run --rm build`, then a debug APK is produced at a documented path on the host.
- **AC-2** (§6.2) Given the same clone, when I run `docker compose run --rm test`, then all unit tests across all modules run and the command exits 0. At least one real test exists in `:core:domain`.
- **AC-3** (§6.2) Given the same clone, when I run `docker compose run --rm lint`, then ktlint, detekt and Android Lint run across all modules and the command exits 0.
- **AC-4** (§6.2) Given a deliberate formatting violation, or a deliberate test failure, when I run the matching service, then it exits non-zero with a readable message pointing to the file.
- **AC-5** (§6.2) Given the Android SDK platform, build-tools, JDK and Gradle versions, then each is pinned to an exact version in a single, documented place. Nothing resolves to "latest".
- **AC-6** (§6.2) Given a second run of any service, then Gradle and dependency caches are reused through a named volume, and the run is noticeably faster than the first.
- **AC-7** (§6.2) Given an Apple Silicon (arm64) Mac, when I run any service, then it works. If the Android build tools need x86_64 emulation, the platform is set in `docker-compose.yml` and the reason is documented.

**Project structure**
- **AC-8** (§6.1, §6.3) The Gradle project contains these modules: `:app`, `:core:domain`, `:core:data`, `:core:playback`, `:feature:library`, `:feature:sets`, `:feature:player`. Each one compiles.
- **AC-9** (§6.1) `:core:domain` is a pure Kotlin/JVM module. A build check fails if it gains a dependency on any Android or AndroidX artifact.
- **AC-10** (§6.1) Dependency versions live in one Gradle version catalog (`gradle/libs.versions.toml`). Shared build config, such as SDK levels, Kotlin options and lint setup, lives in one place, such as convention plugins, and is not copied into each module.
- **AC-11** (NFR-4) `minSdk` is 26, and `targetSdk` and `compileSdk` are the latest stable SDK, pinned.

**App shell**
- **AC-12** (NFR-8) The merged manifest of the debug APK contains no `INTERNET` permission. A build check fails if one appears, including through a library.
- **AC-13** (§1 principles) Given the APK installed on a physical Android device with `adb install`, when I open it, then it shows a single placeholder screen with the app name, in a dark Material 3 theme, and it does not crash.
- **AC-14** The app has a working application ID, name and launcher icon placeholder, and the debug build installs alongside any future release build.

**Working agreement**
- **AC-15** (§7) `CLAUDE.md` exists at the repo root and covers:
  - the spec-driven workflow and its approval gates
  - where specs and ADRs live
  - the Docker commands that define "green"
  - the module dependency rules
  - code style
  - the rule that live-playback reliability beats other concerns
- **AC-16** `README.md` explains, in under a page, how to build, test, lint, and install on a device from a fresh clone, including installing `adb` on the host.
- **AC-17** `.gitignore` excludes build outputs, local Gradle and IDE files, `local.properties` and signing material.

## Edge cases & failure modes
- **Android SDK licence acceptance.** The image must accept the SDK licences non-interactively at build time, so builds never stall on a prompt.
- **arm64 hosts.** As far as we know, Google ships Linux Android build tools (such as `aapt2`) only for x86_64. Expect to need `linux/amd64` and Rosetta emulation in Docker Desktop. This is the main technical risk of this spec, so prove it first.
- **File ownership.** Build outputs written to the mounted repo must not end up owned by root, which would make them hard to delete from the host.
- **Gradle daemon in containers.** Containers are short-lived, so a daemon gives no benefit and can leave locks behind in the cache volume. Use `--no-daemon` or an equivalent.
- **Memory.** Gradle and Kotlin compile can be killed for running out of memory under default Docker Desktop limits. Document the minimum Docker memory and set JVM args to match.
- **Gradle wrapper.** The wrapper must be committed, with its checksum checked, so the container never downloads an unpinned Gradle.

## Out of scope
- Any feature code: import, sets, playback or grid. Those are specs 001 and later.
- Room, Media3 and Hilt setup, beyond declaring versions in the catalog. Each is wired up by the first spec that needs it.
- Release signing, Play Console and app store listing.
- A CI pipeline. There is no git remote yet. The Docker services are designed so CI can call them unchanged later.
- Running an emulator inside Docker.
- Instrumented (on-device) tests. Spec 003 brings these in for playback.

## Open questions
1. ~~**Application ID and app name**~~ **Resolved:** business name **OnBeat**. Application ID `com.onbeat.backingtracks` (permanent once published), and debug builds use the suffix `.debug`. App name "Backing Tracks" is a working title that can change any time.
2. ~~**Dependency injection**~~ **Resolved:** Hilt in the Android modules only (`:app`, `:core:data`, `:core:playback`, `:feature:*`). `:core:domain` uses no DI framework.
3. ~~**Test framework**~~ **Resolved:** JUnit 5 with Kotest assertions for the JVM modules. Android modules use whatever their tooling supports best, decided in the plan.
4. ~~**Host tooling**~~ **Resolved:** full Android Studio on the host, for `adb`, the emulator, logcat and the debugger. Docker stays the source of truth for build, test and lint.
