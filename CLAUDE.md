# CLAUDE.md: Working agreement

**OnBeat Backing Tracks** is an offline Android app (iOS later) for loading backing tracks, arranging them into sets, and playing them on stage.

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
- Each spec has its own branch, `feature/NNN-feature-name`, cut from `main`. **Never commit to `main` directly.** Merge into `main` only after the spec is signed off *and* the user approves the merge.
- Make one commit per task, with the message starting with the task ID, for example `001-T3: Import audio files via SAF`.
- Only commit when the task is green.

## Definition of green
A change is done only when all three pass:

```bash
docker compose run --rm build   # assembleDebug → app/build/outputs/apk/debug/app-debug.apk
docker compose run --rm test    # all unit tests
docker compose run --rm lint    # ktlint, detekt, Android Lint, verifyArchitecture
```

`scripts/verify-m0.sh` re-proves the guard rails (it breaks each rule and expects a failure). Run it after changing build logic.

Docker is the source of truth (ADR-0002). It runs `linux/amd64` under Rosetta on Apple Silicon, so expect about 20 s of fixed overhead per run. Android Studio on the host is for running, debugging and profiling only.

## Architecture rules
| Module | May depend on | Notes |
|---|---|---|
| `:core:domain` | nothing | Pure Kotlin/JVM. **No Android or AndroidX**, enforced by `verifyPureKotlin`. No DI framework. Domain models, rules and use cases live here. |
| `:core:data` | `:core:domain` | Room, file storage, repositories. Hilt. |
| `:core:playback` | `:core:domain` | Media3 `MediaSessionService`, audio focus and output handling. Hilt. |
| `:feature:*` | `:core:*` | Compose UI and ViewModels. **Features never depend on each other.** |
| `:app` | everything | Wires the app together: navigation, the Hilt application, the theme. |

- Shared build config lives in the `build-logic/` convention plugins (`onbeat.android.application`, `onbeat.android.library`, `onbeat.android.feature`, `onbeat.jvm.library`, `onbeat.hilt`, `onbeat.quality`). A module's `build.gradle.kts` holds only plugins, `namespace` and dependencies.
- Packages are `com.onbeat.backingtracks.<module>`. The application ID is `com.onbeat.backingtracks`, and debug builds add `.debug`.
- The theme lives in `:app` for now. Add `:core:designsystem` with a spec change when a second module needs it.

## Versions
- Every version lives in exactly one place: `gradle/libs.versions.toml` for libraries, plugins and SDK levels; the wrapper properties for Gradle; and the Dockerfile `ARG`s for the JDK image and command-line tools.
- Exact stable versions only. The single documented exception is detekt 2.0.0-alpha.7 (ADR-0003).
- Upgrades happen on purpose, on their own branch, and update ADR-0003.

## Code style
- **ktlint** (`ktlint_official`, 120 columns) and **detekt** are the source of truth, and there are no baselines. Run `ktlintFormat` to fix formatting. Don't suppress a detekt finding without a comment saying why.
- No wildcard imports. Prefer immutable data, `val`, and `Flow`/`StateFlow` for state.
- **Never block the main thread.** Imports, file input/output, database work and decoding run on background dispatchers (LIVE-5).
- Don't format user-visible text with `String.format`, because it follows the device locale. Use locale-independent formatting, as `formatDuration` does.
- Tests in JVM modules use JUnit 5 with Kotest assertions. Name tests after the behaviour, in backticks.

## Gotchas found so far
- Android API levels now have minor versions. Compose needs `compileSdk` **37.1 or later**, configured as `release(37) { minorApiLevel = 2 }` in the convention plugin.
- Gradle file watching fails under Rosetta, so the image turns it off. Incremental KSP is off too (`ksp.incremental=false`), because it broke on classpath snapshot changes.
- The `android` CLI in command-line tools 24 collects usage data by default. Always pass `--no-metrics`.
