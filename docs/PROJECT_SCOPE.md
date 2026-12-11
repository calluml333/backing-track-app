# TrackDeck (by Jetoh): Project Scope

> Status: Draft v0.3 · 2026-12-10 (product named TrackDeck; Lite and Pro editions)
> Name check (2026-12-10): "TrackPal" was dropped because "TrackPal Lite" is already on the App Store. No "TrackDeck" app was found on Google Play or the App Store.
> Maker (2026-12-10): **Jetoh**, replacing "OnBeat", which is already a registered company on Companies House. You checked Jetoh: no Companies House match, no matching trademarks, and no websites on .com, .co.uk or .it. Packages and app IDs use `com.jetoh.*`.
> This is the top-level scope document (the "constitution") for the project. Every feature spec in `/specs` must trace back to a requirement here. If a spec needs something that isn't in here, change this document first.

---

## 1. Vision

**TrackDeck**, made by **Jetoh**, is a simple, reliable Android app (iOS later) that lets performing musicians **load backing tracks, arrange them into sets, and trigger them on stage**. The app has one job, and it must not fail during a show.

### Editions
TrackDeck comes in two editions, published as **two separate apps** from one codebase:

| Edition | Price | What it is |
|---|---|---|
| **TrackDeck Lite** | Free | The core loop: import tracks, organise them into sets on a grid, and play them reliably on stage. Everything in §3.1. |
| **TrackDeck Pro** | Paid (one-off, on the Play Store) | Everything in Lite, plus the advanced live features in §3.2. |

There are no in-app purchases and no licence checks: an edition is simply a different app, so both stay fully offline (NFR-8). **Lite comes first.** Pro work starts after Lite v1 ships.

### Design principles (in priority order)
1. **Reliability over features.** Playback must never stutter, stop by accident, or be interrupted by the OS.
2. **Glanceable on stage.** Big touch targets, high contrast, dark theme, readable at arm's length in low light.
3. **Offline only.** No network, no accounts and no cloud, in either edition. Everything is on the device.
4. **Simple first.** Ship the core loop (import → organise → play) before anything else.
5. **Portable core.** Keep domain logic free of Android dependencies so an iOS port is practical.

---

## 2. Glossary

| Term | Meaning |
|---|---|
| **Edition** | Lite or Pro: a separately published app built from the same code (§6.4). |
| **Track** | One imported audio file plus its metadata (title, colour, duration, notes). |
| **Library** | All tracks imported into the app. |
| **Set** | An ordered, named collection of references to tracks (a set list). A track can appear in many sets. |
| **Grid** | The main UI: tracks shown as tiles in a grid, in the order of the current set or the library. |
| **Active track** | The track that is loaded or playing right now. |
| **Cued track** | The track that plays next. |

---

## 3. Scope

### 3.1 TrackDeck Lite v1 (in scope now)
Everything in this section ships in **TrackDeck Lite** and is also part of **TrackDeck Pro**.


**Library**
- **LIB-1** Import one or more audio files from device storage through the system file picker (Storage Access Framework).
- **LIB-2** Copy imported files into app-private storage, so tracks still work if the original file is moved or deleted.
- **LIB-3** Supported formats: WAV, MP3, M4A/AAC, FLAC, OGG.
- **LIB-4** Read the duration and title at import time. The title defaults to the filename without its extension.
- **LIB-5** Edit track metadata: title, tile colour (from a fixed palette), and an optional short note.
- **LIB-6** Delete a track from the library, with confirmation. This also removes it from every set, and the warning says which sets are affected.
- **LIB-7** On startup, check that every track's audio file exists and plays. A missing or corrupt file is flagged on its tile and in the set overview, so problems appear in soundcheck, not mid-show.

**Sets**
- **SET-1** Create, rename, duplicate, and delete sets.
- **SET-2** Add tracks from the library to a set. The same track can be in many sets, but only once per set in v1.
- **SET-3** Reorder tracks in a set by drag and drop on the grid.
- **SET-4** Remove a track from a set. The track stays in the library.
- **SET-5** Select the active set. The grid shows that set's tracks in order.
- **SET-6** Show the set's total running time.
- **SET-7** Every change to a set saves straight away. There is no Save button, so no edits can be lost.
- **SET-8** Switching to another set while a track is playing asks for confirmation, or isn't allowed, so the current song never stops by accident.

**Grid & Playback**
- **PLAY-1** Show tracks as a grid of tiles with title, duration, colour, and position number.
- **PLAY-2** Tapping a tile loads that track as active. Playback needs an explicit Play action, so a stray tap never starts audio.
- **PLAY-3** Transport controls: Play/Pause, Stop, and Next/Previous within the set.
- **PLAY-4** Show elapsed and remaining time, plus a progress bar for the active track.
- **PLAY-5** Seek within the active track by scrubbing the progress bar.
- **PLAY-6** Stop protection: when a track is playing, Stop needs a long press or a confirmation, which you can turn off in settings.
- **PLAY-7** Each set entry has an **end action** for when its track finishes:
  - **Cue next** (default): the next track is cued but does not start.
  - **Play next**: the next track starts after an optional gap of 0–15 s.
  - **Repeat**: the track loops, for intros, walk-ons or ambient beds.
  - **Stop**: playback stops and nothing is cued.

  Each set has a default end action, and individual entries can override it. The action belongs to the *set entry*, not the track, because the same song may need different behaviour in different sets.
- **PLAY-8** The active and cued tiles are visually distinct at a glance.

**Live-safety (non-negotiable)**
- **LIVE-1** Playback runs in a foreground service (Media3 `MediaSessionService`), so it survives screen-off, app switching, and memory pressure.
- **LIVE-2** The screen stays awake while the app is in the foreground. This is a setting, on by default.
- **LIVE-3** Notifications, other apps, and audio focus changes must not pause playback. The app does not duck or pause on focus loss.
- **LIVE-4** Unplugging headphones or an audio interface does **not** auto-pause, which is the opposite of the Android default. This is configurable.
- **LIVE-5** The UI never blocks the audio thread. Import, waveform work, and database writes run off the main thread.

  *iOS note (2026-12-11, spec 004):* iOS always interrupts audio for phone calls and Siri, and swiping an app away ends it. Apps can't prevent either, so on iOS LIVE-1 and LIVE-3 hold for everything else. The iOS spec handles an interruption by pausing, never resuming by itself. See [spec 004's plan](../specs/004-playback-service/plan.md#ios-parity-for-the-later-ios-port-nothing-built-now).

**Settings**
- **SETT-1** Keep screen awake, stop protection, and the behaviour when an output device disconnects.
- **SETT-2** App colour: choose the app's accent from a fixed set of colours. The choice recolours the accent (title, buttons) and the deep shade of tiles left on Default, keeping them matched. Each edition starts in its own colour (Lite amber, Pro violet), so a fresh install shows which app it is. Green and red are never offered, because they mean playing and stopped. *(Added 2026-12-11, during spec 003.)*

### 3.2 TrackDeck Pro (planned: design for it, don't build it yet)
These features are **Pro only**. They are not built until Lite v1 has shipped, but Lite's architecture must not make them hard to add:
- **Channel routing / split output**: click to the left channel for in-ears and track to the right for front-of-house, or multi-channel USB interfaces. *(The headline Pro feature.)*
- Click track / metronome generation, and per-track BPM and count-in.
- MIDI or Bluetooth foot-pedal control (next, previous, play).
- Cue points or markers inside a track, plus loop regions.
- Waveform display on tiles.
- Crossfade or gapless transitions between tracks.
- Pitch or tempo change.
- Backup and restore or export of the library and sets (a zip file). **Lite needs at least *export* before Pro launches**, so people can move their tracks and sets from Lite to Pro (see §9).
- **Trim**: start and end offsets per track that leave the audio file untouched (to cut a count-in or a long tail). This is cheap with Media3 clipping, so it is a likely early Pro feature, and the data model includes the fields now.
- **Lyrics and notes**: plain text or timed lyrics, chord charts or PDFs shown with the active track, plus a second screen for the band.
- Pinned set tabs on the grid for one-tap switching between sets.
- A list view as an alternative to the grid.
- Import over Wi-Fi from a browser, by pairing the browser with the app through a QR code.
- iOS app (both editions; later).

### 3.3 Explicitly out of scope
- Accounts, cloud sync, sharing, and streaming.
- Recording.
- In-app purchases, licence checks or a track store. Pro is a separate paid app instead (§1 Editions).
- Editing audio files.

---

## 4. Non-Functional Requirements

| ID | Requirement |
|---|---|
| NFR-1 | Time from tapping Play to audible output is **under 150 ms** on a mid-range device (2022 or newer). |
| NFR-2 | No audible dropouts during a 2-hour continuous session with screen off/on cycles. |
| NFR-3 | Cold start to an interactive grid takes **under 2 s** with 200 tracks in the library. |
| NFR-4 | Minimum Android version: **API 26 (Android 8.0)**. Target the latest stable SDK. |
| NFR-5 | Tablet and phone layouts, in portrait and landscape. The grid reflows by width. |
| NFR-6 | All data survives app updates. Database migrations are tested. |
| NFR-7 | Accessibility: minimum touch target of 56dp on the grid, TalkBack labels, and contrast at WCAG AA or better. |
| NFR-8 | No network permission in the manifest. |

---

## 5. Domain Model (initial)

```
Track
  id: UUID
  title: String
  fileName: String          // name in app-private storage
  originalName: String
  durationMs: Long
  sizeBytes: Long           // size at import; the startup check compares against it (spec 002)
  contentHash: String       // SHA-256 of the file; finds duplicates (spec 002)
  trimStartMs: Long = 0     // reserved for trim (Pro); 0 = no trim
  trimEndMs: Long? = null   // null = play to end
  colour: TileColour (enum) // DEFAULT = the edition's deep shade (spec 002)
  note: String?
  importedAt: Instant

TrackSet
  id: UUID
  name: String
  defaultEndAction: EndAction = CueNext
  createdAt / updatedAt: Instant

SetEntry                    // join table, ordered
  setId: UUID
  trackId: UUID
  position: Int             // 0-based, contiguous
  endAction: EndAction?     // null = use set default
  gapMs: Long = 0           // only used with PlayNext (0–15000)

EndAction = CueNext | PlayNext | Repeat | Stop

PlaybackState (in-memory, not persisted)
  activeTrackId?, cuedTrackId?, status: Idle|Ready|Playing|Paused|Ended, positionMs
```

Room is the source of truth (spec 002, ADR-0006). Audio files live in `filesDir/tracks/`, one private copy per track.

---

## 6. Technical Approach

### 6.1 Stack (confirmed 2026-12-09)
| Concern | Choice | Why |
|---|---|---|
| Language | **Kotlin** | First-class on Android, and Kotlin Multiplatform is a route to iOS. |
| UI | **Jetpack Compose** (Material 3, dark theme) | Modern, and grid and drag-and-drop are straightforward. It can move to Compose Multiplatform later. |
| Playback | **AndroidX Media3 (ExoPlayer) + MediaSessionService** | Proven, handles formats and foreground service, and gives fine control over audio focus and becoming-noisy behaviour. |
| Persistence | **Room** (with a note to evaluate SQLDelight if KMP happens) | Reactive with Flow. |
| DI | **Hilt**, in Android modules only. `:core:domain` uses no DI framework. | Keeps the domain trivially portable. |
| Async | Kotlin Coroutines + Flow | |
| Architecture | MVVM / unidirectional data flow. Modules: `:app`, `:core:domain` (pure Kotlin), `:core:data`, `:core:playback`, `:feature:library`, `:feature:sets`, `:feature:player` | Keeping `:core:domain` pure Kotlin makes porting easier. |
| Testing | **JUnit 5 + Kotest assertions** for JVM modules. Turbine for Flows, Robolectric where needed, and Compose UI tests come in with the specs that need them. | |
| Lint / format | ktlint + detekt + Android Lint, plus the architecture checks `verifyPureKotlin` and `verifyNoInternetPermission` | The build enforces the rules ([CLAUDE.md](../CLAUDE.md)). |

Exact versions and the reasons for them are in [ADR-0003](adr/0003-version-pinning.md). The stack decision is [ADR-0001](adr/0001-native-kotlin-stack.md).

**Theme:** the Material 3 always-dark theme lives in `:app` until a second module needs it. At that point a spec adds `:core:designsystem`.

**Colour roles (decided 2026-12-10):**
- Edition accent: amber `#FFB300` for Lite and violet `#A78BFA` for Pro. These are each edition's **starting** colour: SETT-2 lets you choose another.
- **Green means playing and red means stopped**, in both editions. Nothing else uses them, so status is never confused with branding.
- The track tile palette (LIB-5) must stay clearly distinct from the status green and red. Spec 003 defines that palette.

> **Alternative considered:** Flutter or React Native for cross-platform from day one. We rejected them for v1 because low-latency, interruption-proof audio is the core risk, and native Media3 or AVAudioEngine gives the most control. KMP keeps a shared-logic path open.

### 6.2 Docker usage
Docker gives a **reproducible build and test environment**, not a way to run the app. Emulators inside Docker on macOS, especially Apple Silicon, are not practical.

- `docker/Dockerfile`: Temurin JDK 21 (pinned by digest) and the Android command-line tools (pinned by checksum), as `linux/amd64` under Rosetta on Apple Silicon. SDK platforms and build-tools are downloaded by AGP, at the catalog's versions, into a cached volume. Gradle has its own cache volume. See [ADR-0002](adr/0002-docker-build-amd64.md).
- `docker-compose.yml` services:
  - `build`: `./gradlew assembleDebug assembleDebugAndroidTest` (device tests are compiled, not run)
  - `test`: `./gradlew test`
  - `lint`: `./gradlew ktlintCheck :build-logic:convention:ktlintCheck detekt :app:lintLiteDebug :app:lintProDebug verifyArchitecture`
  - `shell`: an interactive shell in the build image
  - `dev`: the dev container, which is the build image plus `gh` and `adb`. It's also used by `.devcontainer/` ([ADR-0005](adr/0005-ci-and-dev-container.md)).
- `scripts/verify-guardrails.sh` re-proves the green bar and the guard rails.
- **CI:** GitHub Actions runs the same compose services, plus the guard-rail script and a labels check, on every pull request into `main` ([ADR-0005](adr/0005-ci-and-dev-container.md)). Local and CI builds match.
- **Running and instrumented tests:** use a physical device over ADB or the host's Android Studio emulator. The APK built in Docker installs with `adb install` from the host.

### 6.3 Repo layout
```
/docs            PROJECT_SCOPE.md (this file), ADRs in /docs/adr
/specs           one folder per feature: spec.md → plan.md → tasks.md
/docker          Dockerfile (build and dev stages), entrypoint.sh
/.devcontainer   dev container (uses the compose `dev` service)
/.github         CI workflows, PR template, labels
/build-logic     Gradle convention plugins (shared build config, architecture checks)
/config/detekt   detekt overrides
/scripts         verify-guardrails.sh, sync-labels.sh
/gradle          libs.versions.toml (all versions), wrapper
/app, /core/*, /feature/*
docker-compose.yml, docker-compose.ci.yml
CLAUDE.md        working agreement for AI-assisted development
README.md        build, test, lint and install
```

### 6.4 Editions in the build
- One codebase, with a Gradle **product flavor** dimension `edition` containing `lite` and `pro`.
- Each flavor has its own **application ID**, app name and launcher icon, so the two install side by side and publish as separate Play Store listings.
- Shared code lives in the existing modules. Pro-only features go in the `com.jetoh.trackdeck.pro` package, in `src/pro/` source sets or in Pro-only modules that only the `pro` flavor depends on. **Lite never contains Pro code:** the build check `verifyNoProCodeInLite` enforces it.
- There is no runtime switch between editions: the edition is fixed at build time.
- Details are in spec `001-trackdeck-editions`.

---

## 7. Spec-Driven Workflow

Each feature moves through four gated stages. Each stage produces a file in `specs/NNN-feature-name/` and needs your sign-off before the next stage starts.

1. **Specify** (`spec.md`): *what* and *why*. User stories, acceptance criteria (Given/When/Then), edge cases, and requirement IDs from §3. No implementation detail.
2. **Plan** (`plan.md`): *how*. Modules touched, data model changes, interfaces, risks, and test strategy. Architecture decisions go in `docs/adr/`.
3. **Tasks** (`tasks.md`): an ordered checklist of small, independently verifiable tasks. Each task names its tests.
4. **Implement**: work task by task. Write tests first where practical. Each task ends green in the Docker `test` and `lint` services.

**Branching:** each spec is developed on its own branch, `feature/NNN-feature-name`, cut from `main`. Its spec, plan, tasks and code are all committed there. Nothing is committed directly to `main`. The branch is merged into `main` only when the feature meets the Definition of Done and you approve the merge.

**Definition of Done for a feature:** all acceptance criteria have automated tests or a documented manual test, Docker build, test, and lint pass, it works on a real device, and the spec is updated to match what shipped.

See `specs/README.md` for the templates.

---

## 8. Milestones

| # | Milestone | Specs | Exit criteria |
|---|---|---|---|
| M0 | **Foundation** | `000-project-setup` | Multi-module Gradle project, Docker build, test, and lint all green, CLAUDE.md written, empty app runs on a device. |
| M0.5 | **TrackDeck editions** | `001-trackdeck-editions` | Renamed to TrackDeck; `lite` and `pro` flavors build, test and lint green; both install side by side. |
| M1 | **Library** | `002-track-import`, `003-track-metadata` | LIB-1 to LIB-7 |
| M2 | **Playback engine** | `004-playback-service` | PLAY-2 to PLAY-5 and LIVE-1 to LIVE-5 on a single track, plus a latency measurement for NFR-1. |
| M3 | **Sets & Grid** | `005-sets`, `006-grid-ordering` | SET-1 to SET-8, PLAY-1, PLAY-7, PLAY-8 |
| M4 | **Stage-ready polish** | `007-stage-mode-settings` | PLAY-6, SETT-1, SETT-2, NFR-5, NFR-7, and a 2-hour soak test (NFR-2). |
| M5 | **TrackDeck Lite v1 release** | — | Internal testing track on Play Console, and use at a real rehearsal. |

**TrackDeck Pro** milestones get planned after M5. The first is likely export and import (so users can move from Lite) followed by channel routing.

The playback engine (M2) comes before the grid on purpose: it is the riskiest part, so we prove it early.

---

## 9. Open Questions

1. ~~**Stack confirmation**~~ **Resolved 2026-12-09:** native Kotlin, Jetpack Compose and Media3 (§6.1).
2. ~~**Channel routing**~~ **Resolved 2026-12-10:** it's a Pro feature (§3.2).
3. **Tap behaviour:** should tapping a tile *load* the track (recommended, safer) or *play* it straight away?
4. **Library vs set view:** is the grid always showing a set, with the library as a separate picker screen, or can you play straight from the library grid?
5. **Device targets:** phone, tablet, or both? Which device will you test on?
6. ~~**Distribution**~~ **Resolved 2026-12-10:** the Play Store, as two separate apps: TrackDeck Lite (free) and TrackDeck Pro (paid).
7. ~~**Trim and lyrics**~~ **Resolved 2026-12-10:** both are Pro features (§3.2).
8. **Moving from Lite to Pro:** because the editions are separate apps, Pro can't see Lite's data. Should Lite v1 include *export* (a zip of tracks and sets) so users can move to Pro, or can it wait until just before Pro launches? Recommendation: add it to Lite before Pro ships, not in Lite v1.

---

## 10. Kickoff Prompt (for AI-assisted development)

Use this prompt to start each new feature with an AI coding assistant:

> You are working on TrackDeck (by Jetoh), an Android app with Lite and Pro editions. Read `docs/PROJECT_SCOPE.md` and `CLAUDE.md` first; they are the source of truth.
> We follow a spec-driven workflow: **Specify → Plan → Tasks → Implement**, and you stop for my approval after each stage.
>
> Feature: **`<NNN-feature-name>`**, which covers requirements **`<IDs from §3>`**.
>
> Step 1: Draft `specs/<NNN-feature-name>/spec.md` using the template in `specs/README.md`. Include user stories, Given/When/Then acceptance criteria that trace to the requirement IDs, edge cases (especially live-performance failure modes), and anything explicitly out of scope. Do not write code or a plan yet. List any questions where the scope document is ambiguous.
>
> Constraints: Kotlin, Jetpack Compose, Media3, Room, and a pure-Kotlin `:core:domain`. Every change must pass `docker compose run --rm test` and `docker compose run --rm lint`. Reliability during live playback beats every other concern.
