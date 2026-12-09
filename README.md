# Backing Tracks (OnBeat)

An offline Android app for loading backing tracks, arranging them into sets and playing them on stage. The scope is in [`docs/PROJECT_SCOPE.md`](docs/PROJECT_SCOPE.md), and the way we work is in [`CLAUDE.md`](CLAUDE.md).

## Prerequisites
- **Docker Desktop.** On Apple Silicon, go to *Settings → General* and turn on **"Use Rosetta for x86_64/amd64 emulation"**. In *Resources*, set the memory to **at least 6 GB**. The build image is `linux/amd64` ([ADR-0002](docs/adr/0002-docker-build-amd64.md)).
- **Android Studio**, to install and run the app on a device. It provides `adb`, the emulator and the debugger.

## Build, test, lint
```bash
docker compose run --rm build   # debug APK → app/build/outputs/apk/debug/app-debug.apk
docker compose run --rm test    # unit tests
docker compose run --rm lint    # ktlint, detekt, Android Lint, architecture checks
```
All three must pass before any commit. `scripts/verify-m0.sh` runs them and also proves the guard rails fail when a rule is broken. It takes about 3 minutes.

**The first run is slow.** It downloads the Android SDK, Gradle and all dependencies into cached Docker volumes. Measured on an Apple Silicon Mac:

| Build | Time |
|---|---|
| Cold | about 5 min 20 s |
| Warm, after `clean` | about 35 s |
| No change | about 20 s |

To start completely fresh, run `docker compose down -v`, which deletes the caches.

## Install on a phone
1. Put `adb` on your PATH. Android Studio installs it in its SDK folder:
   ```bash
   echo 'export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"' >> ~/.zshrc && source ~/.zshrc
   ```
2. On the phone, go to *Settings → About phone* and tap **Build number** 7 times. Then go to *Settings → System → Developer options* and turn on **USB debugging**. Connect the phone by USB and accept the prompt.
3. Build, then install:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   The debug build appears as **"Backing Tracks (debug)"** (`com.onbeat.backingtracks.debug`), so it can sit alongside a future release build.

For quick edit-and-run loops you can also open the project in Android Studio and press Run. Docker stays the check before committing.

## Project layout
```
app/              application shell (Hilt app, theme, navigation)
core/domain/      pure Kotlin domain: no Android allowed (checked by the build)
core/data/        persistence and storage
core/playback/    Media3 playback service
feature/*/        library, sets and player UI
build-logic/      Gradle convention plugins (shared build config)
docker/           build image (Dockerfile, entrypoint)
docs/             scope document and ADRs
specs/            one folder per feature: spec → plan → tasks
scripts/          verification scripts
```
