# CLAUDE.md: Working agreement

**TrackDeck** (by **Jetoh**) is an offline Android app (iOS later) for loading backing tracks, arranging them into sets, and playing them on stage. It ships as two separate apps from one codebase: **TrackDeck Lite** (free) and **TrackDeck Pro** (paid). Lite comes first.

The source of truth is [`docs/PROJECT_SCOPE.md`](docs/PROJECT_SCOPE.md), with feature specs in [`specs/`](specs/README.md) and decisions in [`docs/adr/`](docs/adr). Read the scope document and the relevant spec before changing anything.

## Priorities (in order)
1. **Live-playback reliability beats every other concern.** Playback must never stutter, stop by accident, or be interrupted by the OS. When in doubt, choose the safer behaviour.
2. **Never add network access.** No `INTERNET` permission, no analytics, no crash reporters that phone home (NFR-8). The build enforces this; never work around it.
3. **Keep it simple.** Build what the approved spec asks for, nothing speculative.

## Workflow: spec-driven, with approval gates
Every feature lives in `specs/NNN-feature-name/` and goes through four stages:

1. **Specify:** `spec.md` covers *what* and *why*. It has user stories, Given/When/Then acceptance criteria tracing to requirement IDs in the scope document (LIB-*, SET-*, PLAY-*, LIVE-*, NFR-*), edge cases, and what's out of scope.
2. **Plan:** `plan.md` covers *how*: modules, data model, interfaces, how each acceptance criterion is tested, and risks. Architecture decisions go in an ADR.
3. **Tasks:** `tasks.md` is an ordered list of small, checkable tasks. Each names its tests and the acceptance criteria it covers.
4. **Implement:** work task by task, in order.

**Stop after each stage and wait for the user's explicit approval.** When it's given, set that document's `Status:` to Approved. Never start code without an approved `tasks.md`. If a task turns up a change to the plan, say so, record it in the task's *Result* line, and update the ADR or spec.

## Branches and commits
- Each spec has its own branch, `feature/NNN-feature-name`, cut from `main`. **Never commit or push to `main` directly.**
- Make one commit per task, with the message starting with the task ID, for example `001-T3: Import audio files via SAF`. Only commit when the task is green.
- **Push every task commit** to `origin` (GitHub `calluml333/trackdeck`) straight after committing.
- **Merge only through a pull request** into `main`. A PR needs:
  - exactly one `spec:*`, one `type:*` and one `edition:*` label (`.github/labels.yml`);
  - all five checks green: `build`, `test`, `lint`, `guardrails` and `labels`;
  - the spec signed off, and the user's approval for the merge.
- **Auto-merge** ("merge when ready") is allowed on the repository, but **turn it on for a PR only after the user approves that merge**. It merges once every required check passes. If a check fails for an outside reason (for example Maven Central's "429 Too Many Requests"), rerun the failed job: `gh run rerun <run-id> --failed`.
- GitHub tasks (`gh pr create`, labels) run in the dev container: `docker compose run --rm dev gh …`. After adding a spec folder, run `docker compose run --rm dev scripts/sync-labels.sh` to create its `spec:NNN` label.
- `area:*` labels are set automatically from `.github/labeler.yml`. **When you add a module or a top-level folder, give it an area:** add it to `.github/labeler.yml` and `.github/labels.yml`, then run `sync-labels.sh`. `scripts/verify-areas.sh` (in `guardrails`) fails until you do.

## Definition of green
A change is done only when all three pass:

```bash
docker compose run --rm build   # both editions → app/build/outputs/apk/{lite,pro}/debug/app-{lite,pro}-debug.apk
docker compose run --rm test    # all unit tests
docker compose run --rm lint    # ktlint, detekt, Android Lint (both editions), verifyArchitecture
```

`scripts/verify-guardrails.sh` re-proves the guard rails: it breaks each rule and expects a failure. Run it after changing build logic, Docker or a guard rail. CI runs it on every PR.

Docker is the source of truth (ADR-0002). It runs `linux/amd64` under Rosetta on Apple Silicon, so expect about 20 s of fixed overhead per run. CI runs the same compose services on GitHub (ADR-0005). Android Studio on the host is for running, debugging and profiling only.

## Editions (ADR-0004)
- Two apps from one codebase. The flavor dimension `edition` (`lite`, `pro`) is defined once, in the `jetoh.android.application` convention plugin. **Only `:app` has flavors.** Library modules are shared and stay flavor-free.
- Application IDs are permanent once published: `com.jetoh.trackdeck.lite` and `com.jetoh.trackdeck.pro`. Debug builds add `.debug`.
- **Pro-only code** lives in the `com.jetoh.trackdeck.pro` package, either in `app/src/pro/` or in `:pro:*` modules added with `proImplementation`, never `implementation`. **Lite never contains Pro code:** `verifyNoProCodeInLite` fails the build if it does.
- The edition is a compile-time constant, `BuildConfig.EDITION` of type `Edition` (in `:core:domain`). There are no runtime switches, settings or licence checks.
- Colours: Lite's accent is amber `#FFB300` and Pro's is violet `#A78BFA`. **Green (playing) and red (stopped) are reserved for playback status** and are never an accent or tile colour.
- Build features into shared code so both editions get them, unless the spec says Pro-only.

## Architecture rules
| Module | May depend on | Notes |
|---|---|---|
| `:core:domain` | nothing | Pure Kotlin/JVM. **No Android or AndroidX**, enforced by `verifyPureKotlin`. No DI framework. Domain models, rules and use cases live here. |
| `:core:data` | `:core:domain` | Room, file storage, repositories. Hilt. |
| `:core:playback` | `:core:domain` | Media3 `MediaSessionService`, audio focus and output handling. Hilt. |
| `:core:designsystem` | `:core:domain` | What several features draw: the tile colours, the track row, the file flag and the playback colours (spec 005). Compose only; no screens or ViewModels. |
| `:feature:*` | `:core:*` | Compose UI and ViewModels. **Features never depend on each other.** |
| `:app` | everything | Wires the app together: navigation, the Hilt application, the theme. |

- **Rules in the domain, behind ports; adapters stay thin** (ADR-0006). Use cases and their interfaces ("ports", such as `TrackRepository` or `AudioProbe`) live in `:core:domain`. Android code in `:core:data` and `:core:playback` implements a port and binds it with Hilt in its own module. Logic that can be tested on the JVM belongs in the domain.
- Shared build config lives in the `build-logic/` convention plugins (`jetoh.android.application`, `jetoh.android.library`, `jetoh.android.feature`, `jetoh.jvm.library`, `jetoh.hilt`, `jetoh.quality`). A module's `build.gradle.kts` holds only plugins, `namespace` and dependencies.
- Packages and namespaces are `com.jetoh.trackdeck.<module>`, and `:app` is `com.jetoh.trackdeck`.
- The theme lives in `:app`. Look shared by several modules lives in `:core:designsystem` (spec 005); add to it only what a second module needs.

## Versions
- Every version lives in exactly one place:
  - `gradle/libs.versions.toml` for libraries, plugins and SDK levels;
  - the wrapper properties for Gradle;
  - the Dockerfile `ARG`s for the JDK image, the command-line tools, and the dev tools (`gh`, platform-tools);
  - commit SHAs in `.github/` for GitHub Actions.
- Exact stable versions only. The single documented exception is detekt 2.0.0-alpha.7 (ADR-0003).
- Upgrades happen on purpose, on their own branch, and update ADR-0003.

## Code style
- **ktlint** (`ktlint_official`, 120 columns) and **detekt** are the source of truth, and there are no baselines. Run `ktlintFormat` to fix formatting. Don't suppress a detekt finding without a comment saying why.
- No wildcard imports. Prefer immutable data, `val`, and `Flow`/`StateFlow` for state.
- **Never block the main thread.** Imports, file input/output, database work and decoding run on background dispatchers (LIVE-5).
- Don't format user-visible text with `String.format`, because it follows the device locale. Use locale-independent formatting, as `formatDuration` does.
- **Local unit tests**, in every module, including Android ones, use JUnit 5 with Kotest assertions, plus Turbine and kotlinx-coroutines-test for Flows (`UnitTests.kt`). Name tests after the behaviour, in backticks.
- **Device tests** (`src/androidTest`, JUnit 4, as AndroidX Test requires) are for what only Android can prove: real audio decoding, Room against its schema. CI compiles them but can't run them (no emulator). Run them on the tablet in each spec's device task (README, *Device tests*).
- **Room:** apply `jetoh.room`. Every schema version is exported to `schemas/` and committed. A schema change needs a migration and a `MigrationTestHelper` device test.

## Gotchas found so far
- Android API levels now have minor versions. Compose needs `compileSdk` **37.1 or later**, configured as `release(37) { minorApiLevel = 2 }` in the convention plugin.
- Gradle file watching fails under Rosetta, so the image turns it off. Incremental KSP is off too (`ksp.incremental=false`), because it broke on classpath snapshot changes.
- The `android` CLI in command-line tools 24 collects usage data by default. Always pass `--no-metrics`.
- **Gradle never downloads a JDK** (`org.gradle.java.installations.auto-download=false`). Android Studio's *daemon JVM criteria* writes `gradle/gradle-daemon-jvm.properties`. That once made Docker builds quietly run on a downloaded JDK 25. The file is ignored by git, and `verify-guardrails.sh` refuses to run while it exists. Set Studio's Gradle JDK to a JDK 21 instead.
- **After moving or renaming packages, delete the modules' `build/` folders** (`rm -rf app/build core/*/build feature/*/build`). Otherwise Hilt's generated sources keep the old package and `hiltJavaCompile` fails with "Could not find class file for …".
- Shell scripts must run on macOS's bash 3.2 as well as Linux: no associative arrays, and no `grep -q` at the end of a pipe under `pipefail` (it causes SIGPIPE, exit 141).
- Docker Desktop on macOS can't pass USB devices to containers. `adb` in the dev container reaches a phone only over Wi-Fi.
- In coroutine tests, `advanceUntilIdle()` ignores work in `backgroundScope`. Use `runCurrent()` for app-scope sessions that run there.
- The guard rails reject the old app name "Backing Tracks" (any case) in code and resources. In user-facing text, say "tracks".
- Media3's metadata and extractor APIs are `@UnstableApi`. Opt in where they're used, with a comment, as `Media3AudioProbe` does.
