# ADR-0002: Docker build environment on linux/amd64

- Status: Accepted (2026-12-09). The T3 spike passed, so it's a GO.
- Spec: [000 – Project Setup](../../specs/000-project-setup/spec.md) (AC-1, AC-6, AC-7)

## Context
Builds, tests and lint checks must be reproducible from a fresh clone with only Docker installed, and must match whatever CI we add later. The main development machine is an Apple Silicon (arm64) Mac.

Google ships its Linux Android build tools, such as `aapt2`, only for x86_64. An Android emulator can't run usefully inside Docker on macOS.

## Decision
1. **Docker is the source of truth for build, test and lint.** The `build`, `test` and `lint` services in `docker-compose.yml` define "green". Android Studio on the host is used only to run the app, debug and profile it, and for the emulator.
2. **The image runs as `linux/amd64`.** On Apple Silicon, Docker Desktop runs it through **Rosetta**, which must be turned on (see the README).
3. **Image contents:** Temurin JDK 21 (pinned by digest) and the Android command-line tools (pinned by SHA-256). It runs as the non-root `builder` user. SDK platforms and build-tools are **not** baked in. AGP downloads the exact versions in `gradle/libs.versions.toml` into the cached `android-sdk` volume (ADR-0003).
4. **Licences:** command-line tools 24 replaced `sdkmanager --licenses` with the new `android` CLI, which records acceptance when a package is installed. The image installs `platform-tools` once, with `--no-metrics`, and keeps only the `licenses/` folder. The entrypoint copies it into the SDK volume.
5. **Gradle in containers:** `-Dorg.gradle.daemon=false`, because containers are one-shot, and `-Dorg.gradle.vfs.watch=false`. File watching fails under Rosetta with `NativeException: Couldn't poll for events, error = 4`, and a one-shot build gains nothing from it.
6. **Caches:** named volumes `gradle-cache` (at `~/.gradle`) and `android-sdk`.

## Spike results (T3, 2026-12-09)
A throwaway single-module app was built with the full pinned toolchain (ADR-0003): AGP 9.3.3, Kotlin 2.4.21, the Compose BOM, Hilt and KSP, ktlint and detekt. It ran on an Apple Silicon Mac with Docker Desktop, Rosetta and 8 GB of memory.

| Check | Result |
|---|---|
| AGP downloads build-tools 37.0.0, platforms 37.0/37.2 and platform-tools, using the seeded licences | ✅ No prompts |
| `aapt2` and the rest of the x86_64 build-tools under Rosetta | ✅ |
| Kotlin and Compose compile, and Hilt code generation through KSP (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@Inject`) | ✅ |
| `assembleDebug` produces an APK on the host, owned by the host user | ✅ 13 MB debug APK |
| `aapt2 dump badging` | ✅ target 37, compile 37 |
| `aapt2 dump permissions` | ✅ No `INTERNET` (only AndroidX's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which is the app's own) |
| ktlint 14.2.0 catches a deliberate violation | ✅ `Unnecessary long whitespace` |
| detekt 2.0.0-alpha.7 runs and reports | ✅ Found a real issue (`FunctionOnlyReturningConstant`) in spike code |

**Timings.** These are rough; T12 measures them properly.

| Run | Time |
|---|---|
| First build, including the SDK and all dependency downloads | ~3 min 20 s |
| Build after compileSdk changed to 37.2 (one platform download) | 1 min 36 s |
| Warm `clean assembleDebug` | 25 s |
| No-change `assembleDebug` | 22 s (mostly JVM start-up and configuration under emulation) |
| `ktlintCheck` + `detekt` | ~20–35 s |

**Problems found and fixed:**
- Compose 1.13.1 needs **compileSdk 37.1 or later**. Android API levels now have minor versions, so plain `compileSdk = 37` resolves to 37.0 and fails `checkDebugAarMetadata`. Fixed with `compileSdk { version = release(37) { minorApiLevel = 2 } }`, recorded in ADR-0003.
- Gradle's file watcher fails under Rosetta. Fixed by turning it off in the image, as in point 5 above.

**Measured timings (T12, 2026-12-09).** These replace the rough spike numbers above.

| Run | Time |
|---|---|
| Cold `docker compose run --rm build` (empty volumes) | 5 min 18 s |
| Warm, after `clean` | 33 s |
| No change | 19 s |

## Consequences
- Each container run pays about 20 s of fixed overhead for JVM start-up and Gradle configuration under emulation. That's fine for green checks. For quick edit-and-run loops, build in Android Studio on the host, and run Docker before committing.
- Rosetta must stay turned on in Docker Desktop. QEMU emulation is slower and has been known to crash `aapt2`.
- CI on x86_64 Linux runs the same image natively, and will be faster.

## Alternatives considered
- **Native arm64 image with a community `aapt2` build** (`android.aapt2FromMavenOverride`): not needed, because Rosetta works. It would add a tool from outside Google that isn't pinned.
- **Building on the host only:** this loses reproducibility and the match with CI.
- **SDK baked into the image:** this defines the SDK version twice, once in the Dockerfile and once in the catalog. We keep it as the fallback if auto-download turns out to be flaky.
