# 001 – TrackDeck Editions

Status: **Implemented** (signed off 2026-12-10). Approved (AC-1 to AC-12, 2026-12-10). **Amendment A** (PR checks and dev container, AC-13 to AC-20) approved 2026-12-10.
Requirements: Scope §1 Editions, §6.4 Editions in the build, NFR-8 (no network, both editions), NFR-4

## Summary
Rename the app from its working title "Backing Tracks" to **TrackDeck**, made by **Jetoh**, and set up the build to produce two separate apps from one codebase: **TrackDeck Lite** (free) and **TrackDeck Pro** (paid).

No features are added. Both editions still show the placeholder screen. The point is to fix the permanent identities now (application IDs, package names), before anything is published and while renaming is cheap. Every later spec then builds Lite features in shared code, and Pro features have a clear place to go.

**Amendment A (2026-12-10).** You asked for every merge into `main` to go through a labelled GitHub pull request with automatic checks. Spec 001 is the first branch to merge, so it sets that up too. From now on the green bar runs on GitHub for every PR, not just on this Mac. The amendment also adds a reusable dev container, so tools like the GitHub CLI live in Docker and are never installed on the Mac.

## User stories
- As Jetoh, I want the app to be called TrackDeck everywhere (launcher, code, docs), so the brand is consistent from the start.
- As Jetoh, I want Lite and Pro to be separate apps with their own permanent IDs, so they can be separate Play Store listings: one free, one paid.
- As a performer, I want Lite and Pro to install side by side and look different in the launcher, so I can tell which one I'm opening, and trying Pro never overwrites Lite.
- As the developer, I want one command to build, test and lint both editions, so neither edition can quietly break.
- As the developer, I want it to be impossible for Pro-only code to end up in Lite, so the free app never ships paid features.
- As the developer, I want every pull request into `main` to be checked automatically with the same commands I run locally, so nothing broken can be merged.
- As the developer, I want every pull request labelled with its spec, its type and the editions it affects, so the history of `main` is easy to follow.
- As the developer, I want a reusable dev environment in a container, so that a new machine only needs Docker, and the Mac itself stays clean.

## Acceptance criteria

**Naming**
- **AC-1** (§1) Every user-visible name is **TrackDeck Lite** or **TrackDeck Pro**, and the maker is shown as **Jetoh**. The placeholder screen shows the edition name and "by Jetoh · v0.0.1". No user-visible text says "Backing Tracks".
- **AC-2** Kotlin packages and Android namespaces are `com.jetoh.trackdeck.<module>`, for example `com.jetoh.trackdeck.core.domain`. Code names follow, for example `TrackDeckApp` and `TrackDeckTheme`. Searching the source for `backingtracks` or `BackingTracks` finds nothing outside the history in `specs/000-*` and the ADRs.

**Editions**
- **AC-3** (§6.4) A product-flavor dimension `edition` with flavors `lite` and `pro` is defined once, in the application convention plugin, and not copied into module build files.
- **AC-4** (§6.4) The flavors have these permanent application IDs, and debug builds add `.debug`:

  | Edition | Release ID | Debug ID | Launcher name (debug adds " (debug)") |
  |---|---|---|---|
  | Lite | `com.jetoh.trackdeck.lite` | `com.jetoh.trackdeck.lite.debug` | TrackDeck Lite |
  | Pro | `com.jetoh.trackdeck.pro` | `com.jetoh.trackdeck.pro.debug` | TrackDeck Pro |
- **AC-5** Each edition has a **visually distinct launcher icon**. Both stay placeholders, for example the same play glyph in each edition's accent colour: amber `#FFB300` for Lite, violet `#A78BFA` for Pro.
- **AC-6** Code can tell which edition it's in at build time, through a typed constant such as `Edition.LITE` or `Edition.PRO`. There is no runtime switch, setting or licence check that could change the edition.
- **AC-7** Pro-only code has a defined home: `src/pro/` source sets, and Pro-only modules that only `pro` depends on. A build check fails if the Lite APK contains any class from a Pro-only package (`com.jetoh.trackdeck.pro.*`). This spec proves the check with a placeholder Pro-only class.

**Green bar covers both editions**
- **AC-8** `docker compose run --rm build` produces **both** debug APKs: `app/build/outputs/apk/lite/debug/app-lite-debug.apk` and `app/build/outputs/apk/pro/debug/app-pro-debug.apk`.
- **AC-9** `docker compose run --rm test` and `docker compose run --rm lint` cover both editions. Android Lint runs on both flavors. The no-INTERNET check (`verifyNoInternetPermission`) runs on all four variants (lite/pro × debug/release) and passes.
- **AC-10** The verification script (`scripts/verify-m0.sh`, renamed if the plan says so) passes. It checks both APKs for INTERNET and also proves the AC-7 check fails when Pro code leaks into Lite.

**Device**
- **AC-11** Both debug APKs install **side by side** on the Galaxy Tab A11, each opens to its own placeholder screen without crashing, and they show as two separate icons in the launcher.

**Docs**
- **AC-12** `CLAUDE.md`, `README.md` and the ADRs use the new names. CLAUDE.md gains a short **Editions** section: where Pro-only code goes, that Lite never contains Pro code, and that there are no runtime edition switches. README shows how to build and install each edition. ADR-0004 records the editions decision (separate apps, flavors, no in-app purchases).

**PR checks (Amendment A)**
- **AC-13** A GitHub Actions workflow, `.github/workflows/pr-checks.yml`, runs on every pull request into `main` and on every push to `main`. It runs the three green-bar commands, **unchanged**, as separate checks named `build`, `test` and `lint`: `docker compose run --rm build`, `test` and `lint`. The Docker image is built from the same `docker/Dockerfile`, so CI and this Mac can't drift apart (ADR-0002).
- **AC-14** A fourth check, `guardrails`, runs `scripts/verify-guardrails.sh` (from T8), so every PR proves the guard rails still fail when they should.
- **AC-15** When `build` succeeds, both debug APKs are attached to the run as downloadable artifacts. When any check fails, its Gradle reports (test, lint, detekt, ktlint) are attached so the failure can be read without re-running locally.
- **AC-16** A fifth check, `labels`, fails unless the PR has **exactly one** label from each group, and it re-runs when labels change:

  | Group | Labels |
  |---|---|
  | Spec | `spec:000`, `spec:001`, … (one per spec in `specs/`) |
  | Type | `type:feature`, `type:fix`, `type:build`, `type:docs` |
  | Edition | `edition:lite`, `edition:pro`, `edition:shared` |

  The labels are defined in a file in the repo (`.github/labels.yml`), with a colour and description each, so they can be recreated. Edition labels reuse the edition accents: amber for Lite, violet for Pro, and grey for shared.
- **AC-17** A PR template (`.github/pull_request_template.md`) asks for the spec, which acceptance criteria the PR covers, the labels, and confirmation that the green bar passed locally.
- **AC-18** `main` is protected on GitHub. Changes only arrive through pull requests, all five checks must pass, the branch must be up to date with `main`, and force-pushes and deletion are blocked. You change this setting, or approve me changing it, because it is a repository setting (see open question 4).
**Dev container (Amendment A)**
- **AC-19** `docker/Dockerfile` gains a `dev` stage on top of the existing build stage. It has the same JDK, Android SDK and Gradle, plus `git`, the GitHub CLI `gh` and `adb` (platform-tools), all pinned to exact versions (ADR-0003). The build and CI image is unchanged, and doesn't contain the dev tools. `.devcontainer/devcontainer.json` uses the `dev` stage, so VS Code ("Reopen in Container"), the `devcontainer` CLI and GitHub Codespaces all open the same environment, as the non-root `builder` user.
- **AC-20** `docker-compose.yml` gains a `dev` service on the `dev` stage, so tools can be run without opening an editor, for example `docker compose run --rm dev gh pr list`. The GitHub sign-in lives in a named volume (`gh-config`), so you sign in once (`gh auth login` inside the container) and it survives rebuilds. The README explains the setup, the sign-in, and wireless `adb` (`adb pair` / `adb connect`), because Docker Desktop on macOS can't pass USB devices to containers. Nothing apart from Docker needs installing on the Mac.
- **Spec 001's own PR** is the first to use all of this. It carries `spec:001`, `type:feature` and `edition:shared`, and it merges only when every check is green and you approve.

## Edge cases & failure modes
- **Leftover old installs.** The tablet still has `com.onbeat.backingtracks.debug` installed from spec 000. After the rename it's a different app and won't be replaced. The device check removes it first (`adb uninstall com.onbeat.backingtracks.debug`), and the README notes this once.
- **Build time.** Building two editions doubles some of the work. Tasks that don't depend on the flavor, such as the JVM domain module, run only once. If the warm `build` grows past about 60 s, the plan should look at building one edition by default with an option for both. The green bar must still cover both before commits.
- **Pro-only modules can't leak through dependencies.** A Pro-only module must use `proImplementation`, never `implementation`, in `:app`. The AC-7 check catches mistakes.
- **IDs are permanent.** Once either edition is published, its application ID can never change. A web search on 2026-12-10 found no app called "TrackDeck" on Google Play or the App Store. ("TrackPal" was dropped because "TrackPal Lite" already exists on the App Store.) Before first publication, search inside both stores and check trademark registers (class 9).
- **Maker name.** The maker was "OnBeat" until 2026-12-10, when it changed to **Jetoh** because OnBeat is already a registered company on Companies House. Packages and IDs use `com.jetoh.*`.
- **CI security.**
  - The workflow only reads the repository: `permissions: contents: read`. The labels check additionally gets `pull-requests: read`.
  - It uses no secrets, and it uses the `pull_request` trigger, never `pull_request_target`, so a PR's code can never act with write access.
  - Third-party actions are pinned to a full commit SHA, in the same spirit as ADR-0003's exact versions.
- **CI build time.** GitHub's runners are x86, so the image runs natively, without Rosetta. The Docker image layers and the Gradle cache are cached between runs. If a full PR run takes more than about 20 minutes, the plan should look at caching more, before splitting or dropping any check.
- **The GitHub token in the dev container.** With no system keychain in the container, `gh` stores its token as a file in the `gh-config` volume, not in macOS Keychain. Use a fine-grained token limited to this repository, and never commit or print it. Deleting the volume signs you out.
- **The tablet and the dev container.** USB isn't available inside containers on macOS. The container's `adb` reaches the tablet over Wi-Fi (Android wireless debugging). One-off device checks may still use the Mac's own `adb`, as in spec 000.
- **Rosetta.** On Apple Silicon the dev container runs x86 under Rosetta, like the build. That's fine for tools and builds, but slower than native for heavy interactive work. Android Studio stays on the Mac for running, debugging and profiling (CLAUDE.md).
- **The app still never uses the network.** CI downloads build tools and libraries, just as the local Docker build does. NFR-8 is about the app, and the no-INTERNET check still runs in `lint`.
- **Shared data.** The two editions can't see each other's data. Moving from Lite to Pro needs export and import. That is deliberately not in this spec (scope §9, question 8).

## Out of scope
- Any real Pro features. Spec 001 only creates the place where they'll live.
- Export and import between editions.
- Play Store listings, pricing, signing and release builds for publishing.
- Final branding: icon artwork, colours and fonts. The placeholders only need to be distinct.
- Renaming the local repository folder. It only affects local paths, and you can do it any time: Compose's project name is fixed as `trackdeck` (T16a).
- Release automation: signing, version bumps, Play Store uploads and tagged releases. CI builds and checks debug APKs only.
- Running on a device or emulator in CI. The device check (AC-11) stays manual.
- Android Studio inside the container. It doesn't support dev containers properly, so it stays on the Mac.

## Open questions
1. ~~**Pro's application ID**~~ **Resolved 2026-12-10:** `com.jetoh.trackdeck.pro`, matching `com.jetoh.trackdeck.lite`.
2. ~~**Build both by default?**~~ **Resolved 2026-12-10:** yes. `docker compose run --rm build` always builds both editions.
3. ~~**Accent colours**~~ **Resolved 2026-12-10:** Lite keeps amber `#FFB300`. Pro uses violet `#A78BFA`. Green and red are kept for playback status (playing and stopped) in both editions, so neither edition uses them as its accent.
4. ~~**How should GitHub be set up?**~~ **Resolved 2026-12-10:** through the dev container (AC-19, AC-20). `gh` lives in the container, and you sign in once inside it. I create the labels and open PRs with it. I change branch protection (AC-18) only after you approve that specific change.
5. ~~**Repository name.**~~ **Resolved 2026-12-10:** keep `backing-track-app`. **Changed later on 2026-12-10, at your request:** renamed to `calluml333/trackdeck` (T16a).
