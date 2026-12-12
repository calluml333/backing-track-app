# TrackDeck (by Jetoh)

TrackDeck is an offline Android app for loading backing tracks, arranging them into sets and playing them on stage. It ships as two separate apps from one codebase:

| App | Application ID | Accent |
|---|---|---|
| **TrackDeck Lite** (free) | `com.jetoh.trackdeck.lite` | amber |
| **TrackDeck Pro** (paid) | `com.jetoh.trackdeck.pro` | violet |

The scope is in [`docs/PROJECT_SCOPE.md`](docs/PROJECT_SCOPE.md), and the way we work is in [`CLAUDE.md`](CLAUDE.md).

## Prerequisites
- **Docker Desktop.** That's all the Mac needs to build, test and lint.
  - On Apple Silicon, go to *Settings → General* and turn on **"Use Rosetta for x86_64/amd64 emulation"**. The build image is `linux/amd64` ([ADR-0002](docs/adr/0002-docker-build-amd64.md)).
  - In *Resources*, set the memory to **at least 6 GB**.
- **Android Studio** (optional), to run and debug the app on a device. It provides the emulator and debugger, and an `adb` that can use USB.

## Build, test, lint
```bash
docker compose run --rm build   # both editions → app/build/outputs/apk/{lite,pro}/debug/app-{lite,pro}-debug.apk
                                # (also compiles the device tests, without running them)
docker compose run --rm test    # unit tests (JVM, every module)
docker compose run --rm lint    # ktlint, detekt, Android Lint (both editions), architecture checks
```
All three must pass before any commit. `scripts/verify-guardrails.sh` runs them and also proves every guard rail fails when its rule is broken. It takes about 10–15 minutes on Apple Silicon.

**The first run is slow.** It downloads the Android SDK, Gradle and all dependencies into cached Docker volumes. Measured on an Apple Silicon Mac:

| Build (both editions) | Time |
|---|---|
| Cold | about 5–6 min |
| After changing one app file | about 45 s |
| No change | about 20 s |

Volumes are named `trackdeck_*` whatever the folder is called, because `docker-compose.yml` sets `name: trackdeck`. To start completely fresh, run `docker compose down -v`. It deletes the caches, your dev container GitHub sign-in and adb pairings.

## Dev container
Developer tools live in a container, so nothing else needs installing on the Mac. The `dev` stage of [`docker/Dockerfile`](docker/Dockerfile) is the build image plus `gh` (GitHub CLI) and `adb`, each pinned by version and checksum.

- **From a terminal:** `docker compose run --rm dev <command>`, for example `docker compose run --rm dev gh pr list`.
- **In VS Code:** run *Dev Containers: Reopen in Container*. [`.devcontainer/devcontainer.json`](.devcontainer/devcontainer.json) uses the same `dev` service, which also works with the `devcontainer` CLI and GitHub Codespaces. Android Studio doesn't work in containers, so keep it on the Mac.

**Sign in to GitHub once:**
```bash
docker compose run --rm dev gh auth login
```
Choose *GitHub.com*, then *HTTPS*, then *Paste an authentication token*.
- **Token:** use a **fine-grained token**, with *Repository access → Only select repositories → `trackdeck`*, and an expiry (90 days is reasonable). Repository permissions:

  | Permission | Access | Used for |
  |---|---|---|
  | Metadata | Read | Required; GitHub adds it |
  | Contents | Read and write | Merging PRs, because a merge writes to `main` |
  | Pull requests | Read and write | Creating, editing and viewing PRs |
  | Issues | Read and write | Labels: GitHub manages PR labels through the Issues API, including `sync-labels.sh` |
  | Actions | Read and write | Reading runs and artifacts; rerunning jobs and deleting old caches |
  | Commit statuses | Read | Reading PR check results |
  | Administration | **Off** | Add it only for a rare repository-settings change, such as the `main` ruleset or a rename, then remove it |

  Git pushes go from the Mac over SSH, so the token needs no Workflows permission. When `gh auth login` asks *"Authenticate Git with your GitHub credentials?"*, answer **n**.
- **Where it's stored:** in the `gh-config` Docker volume, as a file. A container has no keychain.
- **Signing out:** `docker volume rm trackdeck_gh-config`.

## Install on a phone or tablet
1. On the device, go to *Settings → About* and tap **Build number** 7 times. Then turn on **USB debugging** in *Developer options*.
2. Connect `adb`, in one of two ways:
   - **USB, from the Mac:** put Android Studio's `adb` on your PATH, connect the cable, and accept the prompt on the device.
     ```bash
     echo 'export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"' >> ~/.zshrc && source ~/.zshrc
     ```
   - **Wi-Fi, from the dev container:** Docker Desktop on macOS can't pass USB to containers. The device must be on the same Wi-Fi as the Mac.
     - **Pair once per device.** Turn on *Developer options → Wireless debugging* and tap *Pair device with pairing code*. Then run this and enter the code when asked:
       ```bash
       docker compose run --rm dev adb pair <ip>:<pairing-port>
       ```
       The `adb-keys` volume keeps the key, so the device stays paired across containers. Run `docker volume rm trackdeck_adb-keys` to forget it.
     - **Connect each session**, using the port on the main Wireless debugging screen. It differs from the pairing port, and changes when wireless debugging restarts. Each `docker compose run` is a new container, so connect and install in the same command:
       ```bash
       docker compose run --rm dev bash -c 'adb connect <ip>:<port> && adb install -r app/build/outputs/apk/lite/debug/app-lite-debug.apk'
       ```
       If `adb connect` fails right after turning wireless debugging on, try again after a few seconds. "Connection refused" means the port has changed: turn wireless debugging off and on, and read it again.
     - Replace `<ip>`, `<pairing-port>` and `<port>` with the values on the device, without the angle brackets. zsh reads `<` as a redirect.
3. Build, then install either edition, or both. They install side by side.
   ```bash
   adb install -r app/build/outputs/apk/lite/debug/app-lite-debug.apk
   adb install -r app/build/outputs/apk/pro/debug/app-pro-debug.apk
   ```
   They appear as **"TrackDeck Lite (debug)"** and **"TrackDeck Pro (debug)"** (`com.jetoh.trackdeck.lite.debug` and `.pro.debug`).

   **Before spec 001**, the app was called "Backing Tracks" (`com.onbeat.backingtracks.debug`). It's a different app ID, so it isn't replaced. Remove it once:
   ```bash
   adb uninstall com.onbeat.backingtracks.debug
   ```

For quick edit-and-run loops, open the project in Android Studio, pick the `liteDebug` or `proDebug` build variant, and press Run. Docker stays the check before committing.

**Android Studio's Gradle JDK:** in *Settings → Build, Execution, Deployment → Build Tools → Gradle*, set **Gradle JDK** to a JDK 21, such as the bundled JetBrains Runtime 21. If Studio offers *Daemon JVM criteria*, decline. That option writes `gradle/gradle-daemon-jvm.properties`, which would switch every build, Docker included, to another JDK. The build blocks that: Gradle never downloads a JDK, so a sync with that file fails with "Toolchain auto-provisioning is not enabled". Delete the file and set the Gradle JDK as above.

## Device tests
A few tests need a real Android device, because they check Android itself: Media3 reading each audio format (`core/playback/src/androidTest`) and the Room database against its saved schema (`core/data/src/androidTest`). **CI can't run them**, because there's no emulator in Docker. CI does compile them on every PR. Run them on the tablet in each spec's device task, and whenever you change audio reading or the database.

Connect over Wi-Fi as in [Install on a phone or tablet](#install-on-a-phone-or-tablet), then, in the same command:
```bash
docker compose run --rm dev bash -c 'adb connect <ip>:<port> && ./gradlew :core:playback:connectedDebugAndroidTest :core:data:connectedDebugAndroidTest --console=plain'
```
Reports land in `core/*/build/reports/androidTests/connected/`. Gradle uses the `adb` in the SDK volume, and `adb connect` uses the dev image's. Both are 37.0.3 today. If Gradle ever reports "adb server version doesn't match" and loses the device, connect with `/opt/android-sdk/platform-tools/adb connect …` instead.

**Test audio files.** The probe's fixtures (one second of tone in each format, plus files that must be rejected) are committed under `core/playback/src/androidTest/assets/fixtures/`. Regenerate them with `scripts/make-audio-fixtures.sh`, which uses an `ffmpeg` image pinned by digest.

## Using the app
- **The main screen is your set:** the **active set**, in running order, numbered, with its total time at the top. Tap a track to load it, as in the library. **Library** opens the library, for importing, editing, and loading a track that isn't in the set; **Sets** opens the list of sets. With no set chosen, the screen offers **New set** and **Choose a set**.
- **Sets:** in **Sets**, tap **New set** and give it a name, which can't match another set's. The new set becomes the active one. Tap a set to make it active. Each set's **⋮** menu offers **Rename**, **Duplicate** (a copy called "… (copy)", with the same tracks) and **Delete**, which asks first and never deletes any tracks. You can't change the active set while a song is playing or paused: stop it first.
- **Tracks in a set:** on the set, tap **Add tracks**, tick tracks in the order you want them, and tap **Add**. They go to the end of the set. Tracks already in it are ticked and greyed out, because a track can be in a set only once (but in any number of sets). The **⊖** button on a row takes a track out of the set; it stays in the library, and **Undo** puts it back. Every change is saved at once: there's no Save button. Reordering by drag and drop comes with the grid, in a later version; until then, remove a track and add it again to move it to the end.
- **Next and Previous:** the **⏭** and **⏮** buttons in the player bar move through the active set. When nothing is playing they load the next or previous track, silent. While a song plays they change what's **Up next**, and the song carries on: they never interrupt it. Tracks flagged **File missing** or **File damaged** are stepped over, and the bar says so. Each button is greyed out at its end of the set.
- **Import tracks:** tap **Import**, then pick one or more audio files: WAV, MP3, M4A/AAC, FLAC or OGG (Vorbis or Opus). TrackDeck copies each one into its own storage, so moving or deleting the original later doesn't matter. Files are checked by reading them, so a renamed text file is refused, and the summary says why. If a file is already in the library, you're asked once for the whole batch whether to skip it or import it anyway.
- **Health check:** at every start, each track's file is checked in the background. A track whose file has gone or changed shows **File missing** or **File damaged**. Nothing is deleted automatically.
- **Edit a track:** tap its pencil (**Edit**) button in the library. You can change its title, pick a tile colour (Default, the app's own deep amber or violet, or Blue, Cyan, Purple, Pink, Orange, Brown, Slate, or the bright Yellow, Sky or Silver), choose its text colour (Automatic picks white or black to suit the colour; choosing the other warns if it's hard to read on stage), and add a one-line note, such as "capo 2", which shows under the title. Changes are kept only when you tap **Save**. Leaving with unsaved changes asks first.
- **Delete a track:** on its edit screen, tap **Delete track** and confirm. TrackDeck removes the track and its own copy of the audio. The original file you imported isn't touched, so you can import it again. Tracks flagged **File missing** or **File damaged** can be deleted too. A track that's playing or paused can't be deleted: stop it first.
- **Play a track:** tap it in the library to **load** it into the player bar at the bottom. It's ready, but silent until you tap **Play**, so a stray tap never starts a song. **Pause** keeps your place; **Stop** goes back to the start. Drag along the bar to move through the song; it moves when you let go, and a single tap on the bar does nothing. Tapping another track while one plays puts it **Up next**: it loads, silent, when the song stops or ends. Nothing plays on by itself.
- **On stage:** playback carries on with the screen off, in another app, or if you swipe TrackDeck away. Notifications, other apps, calls and unplugging a cable don't pause it, and headphone or Bluetooth buttons can only play and pause. The screen stays on while TrackDeck is open. **Turn on Do Not Disturb for a show**, so notification sounds and ringtones don't play over the PA: TrackDeck doesn't stop them.
- **Track starts:** Android fades in the first few milliseconds whenever playback starts, in every app, so a hit right at 0:00 comes out softer. Leave a short gap, a beat or even 50 ms, before the first sound in your tracks. While TrackDeck plays, its controls are in the media card in the Quick panel (swipe down from the top), which shows the track's title.

## Pull requests
All work happens on `feature/NNN-name` branches. Every task commit is pushed, and changes reach `main` only through a pull request:

```bash
docker compose run --rm dev gh pr create --base main --fill   # the template asks for spec, ACs and checklist
docker compose run --rm dev gh pr edit --add-label spec:001,type:feature,edition:shared
```

Every PR needs **exactly one** label from each group in [`.github/labels.yml`](.github/labels.yml):

| Group | Labels |
|---|---|
| Spec | `spec:000`, `spec:001`, … |
| Type | `type:feature`, `type:fix`, `type:build`, `type:docs` |
| Edition | `edition:lite`, `edition:pro`, `edition:shared` |

After adding a new spec folder, create its label with `docker compose run --rm dev scripts/sync-labels.sh`.

**Area labels** (`area:*`) say which parts of the repo a PR touches. A PR can have several. They're set **automatically** from the changed files by the `areas` workflow, which also removes areas a later push no longer touches. They're informational, so the `labels` check doesn't require them.

| Label | Paths |
|---|---|
| `area:app` | `app/` |
| `area:domain`, `area:data`, `area:playback` | `core/domain/`, `core/data/`, `core/playback/` |
| `area:library`, `area:sets`, `area:player` | `feature/library/`, `feature/sets/`, `feature/player/` |
| `area:build` | `build-logic/`, `gradle/`, `config/`, `scripts/`, root Gradle files, `.editorconfig`, `.gitignore` |
| `area:docker` | `docker/`, `docker-compose*.yml`, `.dockerignore`, `.devcontainer/` |
| `area:ci` | `.github/` |
| `area:docs` | `docs/`, `specs/`, `README.md`, `CLAUDE.md` |

The mapping lives only in [`.github/labeler.yml`](.github/labeler.yml). `scripts/verify-areas.sh` fails if a tracked file has no area. `guardrails` runs it on every PR, and it takes a second to run locally. There are no `api` or `network` labels, because the app has no network access by design.

These five checks run on every PR, and all must be green before merging:

| Check | Runs |
|---|---|
| `build`, `test`, `lint` | the same `docker compose run` commands as above |
| `guardrails` | `scripts/verify-guardrails.sh`, which includes the area check |
| `labels` | the label rule |

A sixth workflow, `areas`, sets the area labels. It isn't required, so it never blocks a merge.

A green `build` attaches both debug APKs to the run, so you can install a PR's build without building locally. A failed check attaches its reports. The workflows are in [`.github/workflows/`](.github/workflows), and the details are in [ADR-0005](docs/adr/0005-ci-and-dev-container.md).

## Project layout
```
app/              application shell (Hilt app, theme); src/lite, src/pro for per-edition resources and Pro-only code
core/domain/      pure Kotlin domain: no Android allowed (checked by the build)
core/data/        Room database (schemas/ holds every exported version), private track files, picker access
core/playback/    Media3: reading audio files now, the playback service later
feature/*/        library, sets and player UI
build-logic/      Gradle convention plugins (shared build config, editions, architecture checks)
docker/           build and dev image (Dockerfile, entrypoint)
.devcontainer/    dev container definition (uses the compose `dev` service)
.github/          CI workflows, PR template, labels
docs/             scope document and ADRs
specs/            one folder per feature: spec → plan → tasks
scripts/          verify-guardrails.sh, verify-areas.sh, sync-labels.sh, make-audio-fixtures.sh
```
