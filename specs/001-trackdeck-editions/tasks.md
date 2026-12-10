# 001 – Tasks: TrackDeck Editions

Status: Approved (2026-12-10). **Done** (2026-12-10). T9–T16 were revised for Amendment A and approved on 2026-12-10.
Plan: [plan.md](plan.md) (approved 2026-12-10, including Amendment A)

Rules:
- All work happens on `feature/001-trackdeck-editions`. **Nothing is committed directly to `main`.** The branch is merged only through its pull request, after spec 001 is signed off (T16), every check is green, and you approve the merge.
- Work in order. Each task ends with its **Done when** check passing, then one commit whose message starts with the task ID, for example `001-T3: …`. **Every task commit is pushed** to `origin` (from T6 onwards).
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

- [x] **T7: Pro-only code and the leak check.**
  - Add `app/src/pro/kotlin/com/jetoh/trackdeck/pro/ProPlaceholder.kt`, an internal object with KDoc that explains the Pro-only package rule.
  - Add `VerifyNoProCodeTask` and `registerVerifyNoProCodeInLite()`. They read the classes from every scope through the Variant API, for each lite variant, and are wired into `verifyArchitecture` and `check`.

  *Tests:* manually, before committing:
  - add `com.jetoh.trackdeck.pro.Leak` to `app/src/main` and confirm `lint` fails with a message naming the class;
  - remove it and confirm `lint` passes.

  If the scoped-artifacts API misbehaves, use the plan's fallback (scan the lite APK's dex files) and record it in the Result line.
  *Done when:* green, and the manual leak test above behaves as described. *(AC-7)*
  *Result (2026-12-10):* green.
  - **API:** the scoped-artifacts call (`forScope(ALL).use().toGet(CLASSES, …)`) works under AGP 9.3.3, so the fallback wasn't needed.
  - **Where it runs:** `verifyLiteDebugNoProCode` and `verifyLiteReleaseNoProCode` run under `lint` (through `verifyArchitecture`), and both report OK.
  - **Leak test:** with `com.jetoh.trackdeck.pro.Leak` planted in `app/src/main`, `lint` failed on both Lite variants, naming the class and the fix. With it removed, `lint` passed again.
  - **Cost:** the release variant's classes now get compiled during `lint`.
  - **Times:** `build` 76 s, `test` 32 s, `lint` 80 s (was about 50–63 s).

## Phase 3: Guard rails

- [x] **T8: Verification script.**
  `git mv scripts/verify-m0.sh scripts/verify-guardrails.sh` and update it:
  - **Both APKs:** they exist, they request no INTERNET permission (`aapt2 dump permissions`), and their package names and labels are correct (`aapt2 dump badging`).
  - **Four** `verify*NoInternetPermission` reports exist after `lint`.
  - `ProPlaceholder` is in the Pro APK's dex and not in the Lite APK's dex.
  - The AC-2 old-name search finds nothing (it excludes `specs/000-*`, ADR-0002/0003 and `.git`).
  - `productFlavors` appears only in `build-logic/`.
  - **New negative test:** a Pro-only class in `app/src/main` must fail `lint`.
  - All the existing negative tests (ktlint, a failing test, an AndroidX dependency in the domain, INTERNET) still fail as expected.

  *Done when:* the script passes end to end. *(AC-2, AC-3, AC-4, AC-7, AC-8, AC-9, AC-10)*
  *Result (2026-12-10):* passes end to end, **28 of 28 checks** (`verify-guardrails: ALL PASSED`), and the working tree is restored afterwards. Results are labelled by spec and AC, for example `001/AC-7`.
  - **First run, a bug in the script:** "Pro APK contains ProPlaceholder" failed with exit 141. `grep -q` stops reading at the first match, which kills `unzip` with SIGPIPE, and `pipefail` turns that into a failure. The APK was fine: it held 2 matches, and Lite held 0. Fixed by counting matches instead.
  - **Portability:**
    - The script avoids bash 4 features, because macOS ships bash 3.2.
    - The build-tools version is read from `gradle/libs.versions.toml`, not hard-coded.
    - All `aapt2` calls share one container run, to save about 20 s per call.
  - **Scope document:** §6.2 and §6.3 now name the new script. `README.md` and `CLAUDE.md` still mention `verify-m0.sh`; T12 updates them.

## Phase 4: Dev container and PR checks (Amendment A)

- [x] **T9: Dev container.**
  - Split `docker/Dockerfile` into named stages: `build`, which is today's image unchanged apart from `USER_UID`/`USER_GID` coming from build arguments, and `dev` (`FROM build`).
  - In `dev`, add:
    - `gh` from its release tarball;
    - `adb` from the `platform-tools` zip, unpacked to `/opt/platform-tools` and put on the `PATH`.

    Each is pinned by exact version, URL and SHA-256 in `ARG`s. Look up the current stable versions and record them in ADR-0003.
  - `docker-compose.yml`:
    - add `target: build` and the UID/GID build args (`${HOST_UID:-1000}`, `${HOST_GID:-1000}`) to the existing services;
    - add a `dev` service (image `jetoh/android-dev:local`) and a `gh-config` volume at `/home/builder/.config/gh`.
  - Add `.devcontainer/devcontainer.json`, pointing at the compose `dev` service, with workspace `/workspace` and user `builder`.
  - Check that `.dockerignore` keeps `.github/` and `.devcontainer/` from affecting the image cache.

  *Tests:*
  - `docker compose build dev`.
  - `docker compose run --rm dev bash -c 'gh --version && adb version && git --version && id -un'` prints the pinned versions and `builder`.
  - `docker compose run --rm build which gh adb` finds neither.

  *Done when:* green, the tests above pass, and the image size of `build` hasn't grown. ⏸ **Then you sign in once:** `docker compose run --rm dev gh auth login`, with a fine-grained token for this repository only. Optionally, check that VS Code's "Reopen in Container" opens at `/workspace`. *(AC-19, AC-20)*
  *Result (2026-12-10):* green (`build` 22 s, `test` 17 s, `lint` 23 s). Waiting for your one-time `gh auth login`.
  - **Pinned tools:**

    | Tool | Version | Pinned by |
    |---|---|---|
    | `gh` | 2.106.1 (released 2026-12-04) | SHA-256 `1bbab1a7…266d`, matching the release's `gh_2.106.1_checksums.txt` |
    | platform-tools (`adb`) | 37.0.3 | SHA-256 `21454814…50d1`; SHA-1 `e1579b28…` matches Google's `repository2-3.xml` |

    37.0.4 is newer, but it's on Google's channel-2 (beta). The stable-only rule from ADR-0003 points to 37.0.3, on channel-0.
  - **Dev image:** `gh version 2.106.1`, `adb` "Version 37.0.3-16887417", `git version 2.43.0`, user `builder`, and `~/.config/gh` owned by `builder`.
  - **Build image:** `which gh adb` finds nothing, and its size is unchanged at 514,638,715 bytes. The dev image is 539,185,371 bytes.
  - `.dockerignore` already sends only `docker/` to the build, so `.github/` and `.devcontainer/` can't affect the image cache. No change was needed.
  - **Known gap, carried over from spec 000:** `git` comes from Ubuntu's apt (`1:2.43.0-1ubuntu7.5`). Its version is fixed by the base-image digest, but it isn't pinned on the `apt-get install` line. Pinning an apt version breaks the build when Ubuntu replaces that version in `noble-updates`. Recorded in ADR-0003 in T12.

- [x] **T10: Labels and PR template.**
  - Add `.github/labels.yml`:
    - `spec:000` and `spec:001`;
    - `type:feature`, `type:fix`, `type:build` and `type:docs`;
    - `edition:lite` (amber `FFB300`), `edition:pro` (violet `A78BFA`) and `edition:shared` (grey).

    Each label gets a colour and description.
  - Add `scripts/sync-labels.sh`. It reads the file, adds a `spec:NNN` label for every `specs/NNN-*` folder, and runs `gh label create --force` for each, inside the dev container.
  - Add `.github/pull_request_template.md`, which asks for the spec, the ACs covered, the labels, and a "green bar passed locally" checkbox.
  - Run `docker compose run --rm dev scripts/sync-labels.sh`.

  *Tests:* `gh label list` shows every label. Running the script a second time changes nothing.
  *Done when:* green, and the labels exist on GitHub. *(AC-16 partial, AC-17)*
  *Result (2026-12-10):* green.
  - **Labels on GitHub:** `scripts/sync-labels.sh` created 9 labels: `type:feature`, `type:fix`, `type:build`, `type:docs`, `edition:lite` (FFB300), `edition:pro` (A78BFA), `edition:shared`, `spec:000` and `spec:001`. A second run left `gh label list` byte-for-byte the same. GitHub's 10 default labels are left alone.
  - **Small change from the plan:** the dev image has neither `yq` nor `python3`, so `labels.yml` uses a strict, simple layout that the script reads with `awk`. The script checks each colour is valid.
  - **Sign-in:** `gh auth status` shows a **classic** OAuth token (scopes `repo`, `workflow`, `gist`, `read:org`), not the fine-grained one suggested. It works, but it reaches every repository on the account. Swapping it for a fine-grained token is recommended later.

- [x] **T11: CI workflow.**
  - Add `.github/workflows/pr-checks.yml`. It runs on `pull_request` into `main` (opened, synchronize, reopened, labeled, unlabeled, edited) and on `push` to `main`. It has five jobs, `build`, `test`, `lint`, `guardrails` and `labels`, on `ubuntu-24.04`, each with a 30-minute timeout.
  - The first four jobs set `HOST_UID`/`HOST_GID`, build the `build` stage with Buildx and the GHA cache, restore the Gradle and SDK cache folders, and run the same compose service or script as on the Mac. They use the new `docker-compose.ci.yml` override, which mounts runner folders instead of named volumes. Only `build` saves the cache.
  - Artifacts: on success, `build` uploads both APKs (kept 14 days). Every job, on failure, uploads `**/build/reports/**` (kept 7 days).
  - `labels`: bash and `jq` over `github.event.pull_request.labels`, passed in through an environment variable. It requires exactly one `spec:*`, one `type:*` and one `edition:*`, and is skipped on pushes.
  - Security:
    - top-level `permissions: contents: read`;
    - no secrets, and only the `pull_request` trigger;
    - `concurrency` cancels superseded runs;
    - every action is pinned by full commit SHA, with its version in a comment. Look up the current SHAs and record them in ADR-0003.

  *Tests:* the workflow file passes `actionlint`, run once with `docker run --rm` and a pinned digest (nothing installed on the Mac). The real proof is in T14.
  *Done when:* green locally and `actionlint` is clean. *(AC-13, AC-14, AC-15, AC-16 partial)*
  *Result (2026-12-10):* green locally (`build` 21 s, `test` 17 s, `lint` 24 s).
  - **Lint results:**
    - `actionlint` 1.7.12 (pinned image digest) reports 0 errors in both workflows. Its built-in `shellcheck` 0.11.0 checks the inline scripts too.
    - `shellcheck` over `verify-guardrails.sh`, `sync-labels.sh` and `entrypoint.sh` found one real issue: `cd` without `|| exit`. It's fixed. The "function never invoked" notices are false alarms, because those functions are called through `check()`, so they're disabled at the top of the file with a comment.
  - **Two changes from the plan:**
    1. **The labels check is a separate workflow**, `pr-labels.yml`. If it lived in `pr-checks.yml`, every label change would re-run the whole build and, through `concurrency`, cancel one that was already running. The check names on the PR are still `build`, `test`, `lint`, `guardrails` and `labels`.
    2. **Shared job setup is a local composite action**, `.github/actions/prepare-build`, instead of the same steps copied into four jobs. It:
       - sets `HOST_UID`/`HOST_GID`, `CI_CACHE_DIR` and `COMPOSE_FILE=docker-compose.yml:docker-compose.ci.yml`;
       - builds the `build` stage with Buildx and the GHA cache, where only the `build` job writes the cache;
       - restores the Gradle and SDK folders, where only `build` saves them.
  - **Guard rails in CI:** setting `COMPOSE_FILE` means `verify-guardrails.sh` uses the CI volumes with no changes to the script. The `guardrails` job has a 45-minute timeout and every other job 30.
  - **Versions:** every pinned version and action SHA is in ADR-0003 (new section "Added by spec 001, Amendment A"), along with the known gap about apt's `git`.
  - **Still to prove:** the workflows haven't run on GitHub yet. That happens in T14.

## Phase 5: Docs, device, PR and sign-off

- [x] **T12: Docs.**
  - `CLAUDE.md`:
    - new names and packages, the APK paths in "Definition of green", and the new script name;
    - the T1 gotcha (delete the `build/` folders after a package rename);
    - a new **Editions** section: where Pro-only code goes, that Lite never contains Pro code, that there are no runtime edition switches, and that green and red are kept for playback status;
    - "Branches and commits" now says: push every task, and merge only through a labelled PR with green checks.
  - `README.md`:
    - building and installing each edition, and uninstalling the old `com.onbeat.backingtracks.debug` once;
    - the dev container (VS Code, CLI, compose), the one-time `gh auth login` and the token advice;
    - wireless `adb`;
    - the PR flow and labels.
  - New `docs/adr/0005-ci-and-dev-container.md`. ADR-0001 gets a note about the name.
  - `docs/PROJECT_SCOPE.md` §6.2/§6.4 and `specs/README.md` status: check they match what was built.

  *Done when:* green, and the T8 old-name search still passes. *(AC-12, AC-20 docs)*
  *Result (2026-12-10):* green (`build`, `test` and `lint` all pass).
  - **`CLAUDE.md`:**
    - TrackDeck by Jetoh, with Lite and Pro;
    - packages `com.jetoh.trackdeck.*`, and both APK paths in "Definition of green";
    - `verify-guardrails.sh`, which CI also runs;
    - a new **Editions** section;
    - "Branches and commits" now covers pushing every task, merging only through a labelled PR with five green checks, and `gh` through the dev container;
    - "Versions" now includes the dev tools and action SHAs;
    - three new gotchas: delete `build/` after a package rename, bash 3.2 and `pipefail`/SIGPIPE, and no USB in containers on macOS.
  - **`README.md`:** rewritten for both editions (IDs, accents, APK paths and labels), the dev container and `gh` sign-in, USB or Wi-Fi `adb`, removing the old `com.onbeat.backingtracks.debug`, and the PR flow, labels and five checks.
  - **ADRs:**
    - new ADR-0005 (CI and dev container, Proposed);
    - ADR-0001 notes the TrackDeck name;
    - the ADR-0003 versions were already added in T11.
  - **Scope document:** §6.2 has the new lint command, the `dev` service and CI. §6.3 has the new folders and files. §6.4 has the Pro package rule and `verifyNoProCodeInLite`.
  - **Searches:** the old-name search over code, CI and dev container files finds nothing. `verify-m0` is now only mentioned in the spec 000/001 history and ADRs.

- [x] **T12a: Keep adb pairing between containers.** *(Added 2026-12-10 with your approval, before T13.)*
  Add an `adb-keys` volume at `/home/builder/.android` to the compose `dev` service, and create that folder in the `dev` stage so it's owned by `builder`. Update the README's Wi-Fi steps (pair once, then connect per session) and ADR-0005.
  *Done when:* green, and adb's key is the same in two separate dev containers. *(AC-20)*
  *Result (2026-12-10):* green. In two separate `docker compose run --rm dev` containers, `~/.android/adbkey.pub` had the same SHA-256 (`4180e00d…`). `~/.android` is owned by `builder`. The build image is unchanged.

- [x] **T13: On the tablet.**
  - `adb uninstall com.onbeat.backingtracks.debug`.
  - `adb install` both debug APKs.
  - Open each one and check the label, the icon colour, the edition name and the accent.
  - Save a screenshot of the launcher showing both icons as `specs/001-trackdeck-editions/t13-device.png`.

  Done over Wi-Fi from the dev container (your choice, 2026-12-10). The Mac's `adb` over USB is the fallback.
  *Done when:* you confirm that both apps install side by side, open without crashing, and look right. *(AC-1, AC-5, AC-11)*
  *Result (2026-12-10):* you confirmed both look good. Device: Galaxy Tab SM-X130, Android 16, over Wi-Fi from the dev container.
  - The old `com.onbeat.backingtracks.debug` was installed; `adb uninstall` returned Success.
  - Both APKs installed (Success). `pm list packages` shows `com.jetoh.trackdeck.lite.debug` and `com.jetoh.trackdeck.pro.debug` side by side.
  - Each opened (`am start -W` Status ok, about 1.1 s and 1.0 s), was still running 3 s later, and the crash log was empty.
  - Lite shows "TrackDeck Lite" in amber with an amber icon; Pro shows "TrackDeck Pro" in violet with a violet icon. Both read "by Jetoh · v0.0.1". No green or red.
  - The app drawer screenshot is `t13-device.png`.
  - **Found on the way:** the first `adb connect` after turning wireless debugging back on can fail; retrying a couple of seconds later works. A "Connection refused" means the port on screen is stale, so toggle wireless debugging and read it again.

- [x] **T14: Open spec 001's PR and prove the checks.**
  1. Open the PR from `feature/001-trackdeck-editions` into `main` with `gh pr create`, using the template, with **no labels** at first. Expect `labels` to fail and list what's missing.
  2. Add `spec:001`, `type:feature` and `edition:shared`, and expect `labels` to pass.
  3. Briefly add a second `type:*` label, expect a failure, then remove it.
  4. Push a throwaway commit with a failing unit test. Expect `test` to go red with its report attached, then revert it.
  5. The final run is all green, with both APKs downloadable.

  Record each check's run time, and look at caching if a cached run takes more than about 20 minutes.
  *Done when:* all five checks are green on the PR. *(AC-13, AC-14, AC-15, AC-16, AC-17)*
  *Result (2026-12-10):* all five checks are green on PR [#1](https://github.com/calluml333/backing-track-app/pull/1). It was opened from the dev container with the template.
  1. **No labels:** `labels` failed with one error per group: missing `spec:*`, `type:*` and `edition:*`.
  2. **`spec:001`, `type:feature`, `edition:shared` added:** `labels` passed.
  3. **`type:docs` added as well:** `labels` failed with "More than one type:* label (type:feature, type:docs)". It passed again once `type:docs` was removed.
  4. **Throwaway failing test (`b4a06a5`):** `test` failed at `CiProbeTest.kt:10` and uploaded `test-reports`. `guardrails` also failed, because it runs the green bar first, and uploaded `guardrails-logs`. `build` and `lint` stayed green. The test was removed in `aafb5d4`.
  5. **Final run (`aafb5d4`):** all green, with `debug-apks` (25.6 MB, both APKs) attached.

  Run times:

  | Check | First run (cold caches) | Final run (warm) |
  |---|---|---|
  | `build` | 4 min 28 s | 1 min 40 s |
  | `test` | 3 min 8 s | 1 min 22 s |
  | `lint` | 3 min 50 s | 2 min 25 s |
  | `guardrails` | 6 min 42 s | 4 min 11 s |
  | `labels` | – | 3 s |

  Every run is well under the 20-minute threshold, so caching needs no work.
  - **Changes made on the way:** the missing-label error now reads "No edition:* label" instead of "Missing a edition:* label".
  - **Noticed:** `docker/build-push-action` also uploads a small build-record artifact (`*.dockerbuild`, about 40 KB) per job. It's harmless, so I left it.
  - **Tracking:** the app tracks the PR but couldn't read its checks ("Could not fetch PR state"), so they were read with `gh` in the dev container.

- [x] **T15: Protect `main`.**
  I show you the exact `gh api` ruleset command: require a PR, require the five checks, require the branch to be up to date, and block force-pushes and deletion. **I run it only after you approve.**
  *Tests:* `gh api` shows the ruleset, and the PR page shows merging as blocked whenever a check isn't green.
  *Done when:* the ruleset is active. *(AC-18)*
  *Result (2026-12-10):* ruleset "Protect main" (id 29204924) is active. You approved it in chat.
  - **Read back with `gh api`:**
    - It applies to `~DEFAULT_BRANCH`, with no bypass actors.
    - Its rules are `deletion`, `non_fast_forward`, `pull_request` (0 approvals) and `required_status_checks`.
    - The required checks are `build`, `test`, `lint`, `guardrails` and `labels`, and the branch must be up to date with `main`.
    - `rules/branches/main` lists the same four rules.
  - **Blocking proved:** PR #1 showed `BLOCKED` while `test` was red on `9089cfc`.
  - **Found on the way:** that `test` failure was Maven Central answering `429 Too Many Requests` for JUnit and Kotest. Only the `build` job saves the Gradle cache, and `assembleDebug` never resolves test or lint dependencies, so `test`, `lint` and `guardrails` download them on every run. This is a gap in the T11 cache design, and needs a fix before T16.

- [x] **T15a: One Gradle cache per CI job.** *(Added 2026-12-10 with your approval, after T15 found a Maven Central 429.)*
  In `.github/actions/prepare-build`, replace `save-cache` with a required `cache-name`. Every job restores and saves `gradle-sdk-<job>-<hash>`, falling back to `gradle-sdk-build-`. Only `build` still writes the image cache. Update plan.md and ADR-0005.
  *Tests:* `actionlint` is clean. On PR #1, one run seeds the four caches. A second run shows no `Download https://repo.maven.apache.org` lines in any job's log, and all five checks are green.
  *Done when:* both tests pass. *(AC-13, AC-14)*
  *Result (2026-12-10):* done. `actionlint` is clean, and all five checks are green on PR #1 (`3543ce9`).
  - **Seeding run** (run 48580983043, attempt 1):
    - `build`, `test` and `lint` found no cache, downloaded their dependencies and saved their own caches: 983 MB, 858 MB and 1.05 GB.
    - `guardrails` failed on another Maven Central `429`, because all four jobs were downloading from scratch at the same moment, so it saved nothing.
    - Rerunning only that job, it started from `gradle-sdk-build-…`, passed, and saved `gradle-sdk-guardrails-…`.
  - **Warm run** (attempt 3): every job logged "Cache hit occurred on the primary key gradle-sdk-<job>-…", the logs contain no `429`, and all five checks are green.

    | Check | Time |
    |---|---|
    | `build` | 1 min 32 s |
    | `test` | 1 min 31 s |
    | `lint` | 1 min 26 s |
    | `guardrails` | 3 min 15 s |
    | `labels` | 5 s |

  - **Change to this task's test:** Gradle doesn't log downloads at its normal log level, so searching for `Download https://repo.maven.apache.org` proves nothing either way. The evidence used instead is an exact cache hit in every job, plus no 429s.
  - **Remaining risk:** a fully cold run can still hit a 429, because four jobs download at once. That happens only after a dependency or Gradle file changes the cache key. The remedy is to rerun the failed job, which then starts from the `build` cache. This is recorded in ADR-0005.
  - **Left alone:** the old shared cache `gradle-sdk-<hash>` (983 MB) is no longer used. GitHub evicts caches after 7 days without use.

- [x] **T16a: Rename the repository to `trackdeck`.** *(Added 2026-12-10 at your request, during T16.)*
  Rename `calluml333/backing-track-app` to `calluml333/trackdeck` with `gh repo rename`, and point `origin` at the new URL. Set `name: trackdeck` in `docker-compose.yml`, so volume names don't depend on the folder. Copy the old volumes into the new ones, so the `gh` sign-in, adb pairing and Gradle caches carry over. Update `CLAUDE.md`, the README, ADR-0005 and spec Q5.
  *Done when:* green, `gh` is still signed in, the adb key is unchanged, and PR #1 and the ruleset show under the new name. *(AC-12, AC-20)*
  *Result (2026-12-10):* done.
  - **On GitHub:** the repo is now https://github.com/calluml333/trackdeck. PR #1 is now https://github.com/calluml333/trackdeck/pull/1, still open. The "Protect main" ruleset is still active. `origin` is `git@github.com:calluml333/trackdeck.git`.
  - **Volumes:** copied `backing-track-app_*` into `trackdeck_*` with `cp -a`: Gradle 2.2 GB, SDK 340 MB, `gh-config` 12 KB and `adb-keys` 280 MB.
    - `gh auth status` still shows you signed in.
    - `adbkey.pub` still has the fingerprint `4180e00d…`.
    - Every folder is owned by `builder`.
  - **Left for you:** the old `backing-track-app_*` volumes are no longer used, and I haven't deleted them. Links to the old repo in earlier Result lines still work, because GitHub redirects them.

- [x] **T16: Fresh-clone verification, sign-off and merge.**
  - Clone the branch into the scratchpad.
  - Run `build`, `test`, `lint` and `scripts/verify-guardrails.sh` from cold. Record the times.
  - Fill in the acceptance checklist below.
  - Set ADR-0004 and ADR-0005 to Accepted, and set the spec status to Implemented.
  - Push, wait for green checks, and **merge the PR only with your approval**.

  *Done when:* every AC is met, you sign off, and the PR is merged.
  *Progress (2026-12-10):*
  - **Fresh clone:** `8e5b4ce` cloned into the scratchpad, with new, empty Gradle and SDK volumes, so the run was truly cold.

    | Step | Result | Time |
    |---|---|---|
    | `build` | passed | 5 min 59 s |
    | `test` | passed | 52 s |
    | `lint` | passed | 2 min 5 s |
    | `verify-guardrails.sh` | ALL PASSED | 5 min 6 s |

    The clone's temporary volumes were removed afterwards.
  - **Acceptance checklist:** filled in below. AC-19 has one exception for you to accept.
  *Result (2026-12-10):* you signed off spec 001, accepted the AC-19 exception (`git` unpinned in the dev container), and approved the merge.
  - ADR-0004 and ADR-0005 are now Accepted, and the spec is Implemented.
  - PR #1 was merged into `main` with a merge commit, once all five checks were green. The merge commit keeps the one-commit-per-task history.

---

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Names | T2, T5, T6, T13 | ✅ Launcher shows "TrackDeck Lite (debug)" and "TrackDeck Pro (debug)"; screens show the edition name and "by Jetoh · v0.0.1" (T13). No "Backing Tracks" in the code (guard rail). |
| AC-2 Packages | T1, T1a, T2, T8 | ✅ Everything is in `com.jetoh.trackdeck.*`. `backingtracks` appears only in spec 000/001 history, ADRs, the README's uninstall note and the guard-rail pattern itself. |
| AC-3 Flavor defined once | T4, T8 | ✅ `productFlavors` appears only in `build-logic` (guard rail). |
| AC-4 Application IDs | T4, T5, T8 | ✅ aapt2 shows `com.jetoh.trackdeck.lite.debug` and `com.jetoh.trackdeck.pro.debug` (guard rail, T13). |
| AC-5 Distinct icons | T5, T13 | ✅ Amber and violet play icons, side by side in the launcher (`t13-device.png`). |
| AC-6 Edition constant | T3, T4, T6 | ✅ `BuildConfig.EDITION` of type `Edition`; no runtime switch. |
| AC-7 Pro leak check | T7, T8 | ✅ `verifyNoProCodeInLite` fails when a Pro class leaks into Lite (guard rail, locally and in CI). |
| AC-8 Both APKs | T4, T8 | ✅ `build` produces both, from a fresh clone too (T16). |
| AC-9 Lint and INTERNET on all variants | T4, T8 | ✅ `lintLiteDebug` and `lintProDebug` run; four NoInternet reports, all passing (guard rail). |
| AC-10 Verification script | T8 | ✅ `verify-guardrails.sh`: ALL PASSED, from a fresh cold clone (T16) and on every PR. |
| AC-11 Side by side on the tablet | T13 | ✅ Both installed and opened on the SM-X130 without crashing; you confirmed (T13). |
| AC-12 Docs | T12 | ✅ `CLAUDE.md` (with an Editions section), README, ADR-0004 and ADR-0005 updated (T12, T12a, T16a). |
| AC-13 CI runs the green bar | T11, T14 | ✅ `build`, `test` and `lint` run the same compose commands on PR #1 (T14, T15a). |
| AC-14 Guard rails in CI | T11, T14 | ✅ The `guardrails` check runs the script on every PR. |
| AC-15 APKs and reports as artifacts | T11, T14 | ✅ `debug-apks` on green runs; `test-reports` and `guardrails-logs` on failures (T14). |
| AC-16 Labels check | T10, T11, T14 | ✅ Fails with no labels and with two `type:` labels, passes with exactly one per group, and re-runs on label changes (T14). |
| AC-17 PR template | T10, T14 | ✅ PR #1 was opened with it. |
| AC-18 `main` protected | T15 | ✅ "Protect main" ruleset active; PR #1 showed BLOCKED while a check was red (T15). |
| AC-19 Dev container | T9 | ✅ Met, **with one exception, accepted by you on 2026-12-10:** `gh` and platform-tools are pinned by version and SHA-256, but `git` comes from Ubuntu's apt without a pinned version (ADR-0003, known gap). The build image doesn't contain the dev tools. |
| AC-20 `dev` service and sign-in | T9, T12 | ✅ `docker compose run --rm dev gh …` works; the `gh-config` and `adb-keys` volumes persist (T12a, T16a); the README covers sign-in and Wi-Fi `adb`. |
