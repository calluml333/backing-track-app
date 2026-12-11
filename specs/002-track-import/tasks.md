# 002 – Track import: tasks

Status: Approved (2026-12-10). **Done** (2026-12-11).
Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md) · ADR: [0006](../../docs/adr/0006-track-storage-and-import.md)

**Rules for every task:**
- Work on `feature/002-track-import`, and check the branch before committing, because Android Studio shares this folder.
- Make one commit per task, starting with its ID (`002-T3: …`), only when green, and push it straight away.
- Green means `docker compose run --rm build`, `test` and `lint` pass. Also run `scripts/verify-guardrails.sh` for any task that touches build logic or a guard rail.
- Tests are named after the behaviour, in backticks. JUnit 5 and Kotest for JVM tests, Turbine for Flows.
- Merge only through the PR, after T12's sign-off and your approval.

The domain comes first, because it carries the rules and most of the tests. The Media3 probe comes next among the adapters, because it's the biggest technical risk.

## Tasks

- [x] **T1: Build setup.**
  - Version catalog:
    - Room 2.8.5: runtime, compiler, Gradle plugin;
    - Media3 1.11.1 `media3-exoplayer`;
    - `kotlinx-coroutines-guava`, `-core` and `-test` 1.11.0;
    - Lifecycle 2.11.1: `viewmodel-compose`, `runtime-compose`;
    - `hilt-lifecycle-viewmodel-compose` 1.4.0;
    - Turbine 1.2.1;
    - AndroidX Test runner 1.7.0 and `ext:junit` 1.3.0, and JUnit 4.13.2, for device tests only.

    Before adding each, confirm it's still the newest stable version and is compatible (Room with KSP 2.3.15, Media3 with compileSdk 37).
  - Convention plugins:
    - JUnit 5, Kotest and Turbine for Android modules' local unit tests (JUnit Platform);
    - `testInstrumentationRunner` and the `androidTest` dependencies in `jetoh.android.library`.
  - `:core:data` applies the Room plugin (`schemaDirectory("$projectDir/schemas")`).
  - Each module gets only the dependencies it uses, as the plan says.
  - Record the versions in ADR-0003.

  *Tests:* green, and `verify-guardrails.sh` ALL PASSED. A placeholder JUnit 5 test in `:core:data` runs under `test`, and is deleted again in T5.
  *Done when:* green, and the guard rails pass. *(enables everything)*
  *Result:* done. Instead of applying the Room plugin in `core/data/build.gradle.kts`, there's a `jetoh.room` convention plugin (KSP, the Room plugin, `schemaDirectory`, runtime and compiler), so module build files keep only plugins, namespace and dependencies (CLAUDE.md). Unit-test and device-test setup moved into `UnitTests.kt`, shared by every module. Lifecycle and `hiltViewModel` come with `jetoh.android.feature`. Versions unchanged since the plan; recorded in ADR-0003.

- [x] **T2: Domain model and rules.**
  In `com.jetoh.trackdeck.core.domain.library`:
  - `TrackId`, `TileColour { DEFAULT }`, `Track` (all the spec's fields, including `sizeBytes` and `contentHash`), `TrackHealth` and `ImportFailureReason`;
  - `titleFromFileName`;
  - `LibraryOrder` (case-insensitive by title, then `importedAt`);
  - `IdGenerator` and the `Clock` port.

  *Tests:* titles for `Mr Brightside (backing).mp3`, `song.final.wav`, `noext`, `.wav`, emoji and accented names, and a 300-character name. Sort order: case, ties, and accented first letters sorting stably.
  *Done when:* green. *(AC-10, AC-11, AC-12)*
  *Result:* done, 21 new tests. The `Clock` port is Kotlin's own `kotlin.time.Clock` interface, so no wrapper. Added `privateExtensionFor` and `privateFileName` here, since they're name rules: a lower-case extension of up to 10 ASCII letters or digits, otherwise `audio`. Sort order compares by code point after locale-independent lower-casing, so an accented first letter ("Été") sorts after "z", the same on every device. A smarter, accent-aware order can come with spec 003 if it matters in practice.

- [x] **T3: Import use case.**
  - Ports: `TrackRepository`, `TrackFileStore`, `SourceFiles`, `StorageSpace` and `AudioProbe`, each with a fake in `src/test` that can be told to fail at any step.
  - `ImportTracks`, following the plan's steps: one file at a time, emitting `ImportState`, with cancel, held duplicates, and the duplicate decision.
  - The `ImportController` interface.

  *Tests:*
  - success, which stores every field and `TileColour.DEFAULT` (AC-12, AC-12a);
  - progress "n of m" (AC-2);
  - a mixed batch, with one failure of each reason, where the rest still import (AC-4);
  - no space, both known in advance and discovered mid-copy (AC-7);
  - a probe that's unsupported or damaged discards the copy (AC-9);
  - cancel between files and mid-copy, keeping finished files and discarding the partial one (AC-3a);
  - a duplicate against the library, a duplicate within the batch, Skip, Import anyway, and Cancel at the question meaning Skip (AC-4a to AC-4c);
  - a "crash" at each step leaves no inserted track without a committed file (AC-6).

  *Done when:* green. *(AC-2 to AC-4c, AC-6, AC-7, AC-12, AC-12a)*
  *Result:* done, 26 tests. **Plan change:** `TrackFileStore.stage` takes the `SourceRef` and opens the source itself, rather than the domain passing an `InputStream`, so no `java.io` type appears in the domain's ports. `FileTrackStore` (T5) gets a source-opening function instead. Other details:
  - duplicates within a batch need no special case: each file is inserted as soon as it's checked, so a later identical file finds it with `findByHash`;
  - a cancel during the copy is honoured when the copy returns, as planned;
  - if Cancel leaves files unprocessed, the held duplicates are skipped without asking;
  - an unexpected exception from an adapter fails only that file, as "couldn't read the file";
  - a failed insert after the commit leaves an orphan file, which startup cleanup (T4) removes; a test proves it.

- [x] **T4: Startup cleanup and health check.**
  - `CleanUpTrackFiles`, keeping only the file names the library refers to.
  - `CheckLibraryHealth` and the `LibraryHealthMonitor` interface: CHECKING, then OK, MISSING or DAMAGED per track, one at a time, as a `StateFlow`.

  *Tests:* cleanup removes `.part` files and orphans, and keeps referenced files. Health is MISSING when the file is gone; DAMAGED for a wrong size or a probe failure; OK otherwise; and back to OK on a later run once the file is fixed. Results stream in one by one (Turbine). The check never modifies or removes a track.
  *Done when:* green. *(AC-6, AC-13, AC-15)*
  *Result:* done, 7 tests. `CheckLibraryHealth` implements `LibraryHealthMonitor` itself; `LibraryHealthSession` (T7) only runs it after cleanup. Tracks are checked in library order, so the top of the list settles first. A probe that throws flags the track DAMAGED and the check carries on. Tracks imported after the check started aren't in the map, and the screen treats them as OK, since import has just probed them. The plan's port table is updated for T3's `stage` change.

- [x] **T5: `FileTrackStore`.**
  In `:core:data`, using only `java.io` and `java.nio.file`, with the root folder passed in:
  - `stage`: a 64 KB streamed copy to `.part`, with SHA-256 through `DigestInputStream`, then `fsync`;
  - `commit`: an atomic move;
  - `discard`, `stat`, `pathOf` and `cleanUp`;
  - a disk-full `IOException` is reported as no space.

  *Tests* (JUnit 5, temporary folder):
  - the hash matches a known value;
  - while staging, only `.part` exists, and after `commit` only the final file;
  - `discard` leaves nothing behind;
  - two sources with the same name never collide;
  - cleanup keeps the referenced files;
  - 64 MB streams through with a small test heap.

  *Done when:* green. *(AC-5, AC-6)*
  *Result:* done, 12 tests. Following T3's change, the store takes an `openSource` function and opens the picked file itself. Read failures (including `SecurityException`) are `Unreadable`; a write failure whose message says `ENOSPC` is `NoSpace`; any other write error is thrown, and the import reports that file as unreadable. `pathOf` returns the `.part` path while a file is only staged, because the probe reads it before commit. The SHA-256 is computed by hand over the 64 KB chunks rather than through `DigestInputStream`, and hex is built by hand, not with `String.format`. Instead of a small test heap, the 64 MB test checks that no read asks for more than 64 KB. The module's placeholder file and T1's placeholder test are deleted.

- [x] **T6: `Media3AudioProbe` and audio fixtures.**
  - First, check Media3 1.11.1's `MetadataRetriever` API, and use the extractor fallback from the plan if it doesn't fit. Record which one was used.
  - Write `scripts/make-audio-fixtures.sh`, using an `ffmpeg` image pinned by digest. It makes 1-second, low-bitrate fixtures:
    - WAV, MP3, M4A (AAC), FLAC, OGG Vorbis and OGG Opus;
    - `text-as.mp3` (a text file), `truncated.mp3` (the first 200 bytes of an MP3), `tune.mid` (MIDI), and `misnamed.wav` (MP3 data named `.wav`).

    Commit the fixtures under `core/playback/src/androidTest/assets/`, and record the image in ADR-0003.
  - Implement the probe, with a 10-second timeout.
  - Write a device test that probes each fixture. Every real format is `Audio` with a duration of about 1,000 ms (±100). `text-as.mp3` and `tune.mid` are `Unsupported`. `truncated.mp3` is `Damaged`. `misnamed.wav` is `Audio`.

  *Tests:* the device test compiles here (`assembleAndroidTest`), and runs in T11. JVM tests cover how results map to `ProbeResult`.
  *Done when:* green, and the device test compiles. *(AC-8, AC-9)*
  *Result:* done; the device test runs in T11. Findings and changes:
  - **`MetadataRetriever` fits the plan**, so no extractor fallback. Since Media3 1.9 it's in a separate artifact, **`media3-inspector` 1.11.1**, now in the catalog and ADR-0003. Its API is `@UnstableApi`, so the probe opts in, with the reason in a comment.
  - "No extractor recognised the file" (`UnrecognizedInputFormatException` anywhere in the cause chain) is **Unsupported**. Any other failure, a missing duration, or a timeout is **Damaged**. An **empty file** is Damaged before Media3 sees it, as the spec's edge cases say.
  - **Fixtures** (11 files, about 58 KB) from `linuxserver/ffmpeg` 9.0.2, pinned by digest: one second of tone in WAV, MP3, M4A, FLAC, OGG Vorbis and OGG Opus; plus `misnamed.wav` (MP3 data), `text-as.mp3`, `tune.mid`, `empty.mp3`, and `truncated.wav` (cut inside its header). **Plan change:** an MP3 cut to 200 bytes still carries a duration in its Xing header, so the probe would rightly accept it. The truncated fixture is a WAV cut inside its header instead.
  - The JVM tests check the result mapping (6 tests). `Uri` is a stub on the JVM, so Media3's exception is replaced by a stand-in there; the device test proves the real mapping.
  - **`docker compose run --rm build` now also runs `assembleDebugAndroidTest`**, so CI compiles the device tests on every PR, even though it can't run them.
  - The Hilt `@Binds` for `AudioProbe` lives in `:core:playback` (`PlaybackModule`), next to its adapter.

- [x] **T7: Data adapters and sessions.**
  - Room: `TrackEntity` and its mapping, `TrackDao`, `TrackDatabase` v1 with the schema exported and committed, and `RoomTrackRepository`.
  - `SafSourceFiles` and `AndroidStorageSpace`.
  - `ImportSession` (implements `ImportController`, waits for the startup cleanup, one batch at a time, on the app scope).
  - `LibraryHealthSession`.
  - The Hilt module binding the ports.
  - Device tests: the DAO (insert, `observeAll` sorted, `findByHash`) and the exported schema matching v1.

  *Tests:* JVM tests for the entity mapping and for `ImportSession` with fakes (one batch at a time, waits for cleanup). The device tests compile here and run in T11.
  *Done when:* green, and `core/data/schemas/…/1.json` is committed. *(AC-16, AC-2)*
  *Result:* done; 6 new JVM tests, and 4 device tests that run in T11. Changes from the plan:
  - **Use cases are provided by `:core:data`'s Hilt module** (`DataModule`), not `:app`'s, next to the sessions that use them. `AudioProbe` comes from `:core:playback`'s binding when Hilt assembles the app.
  - The plan's `LibraryHealthSession` is **`LibraryStartup`**: one start-up job, cleanup then the health check, which also serves as `LibraryHealthMonitor`. `ImportSession` waits for its cleanup, starting it if nothing has yet.
  - Sorting happens in `RoomTrackRepository` with the domain's `sortedForLibrary`, so SQL and Kotlin can't disagree about order.
  - A stored colour this version doesn't know reads as `DEFAULT`. `imported_at` is stored in milliseconds.
  - The schema test uses `MigrationTestHelper` (`room-testing` 2.8.5, added by `jetoh.room`), which validates the real database against `1.json`.
  - `:core:data` also uses `core-ktx` (`String.toUri`, which Android Lint asks for).
  - `runCurrent()` needs an opt-in to `ExperimentalCoroutinesApi` in tests. `advanceUntilIdle()` ignores `backgroundScope`, where the sessions run.

- [x] **T8: Library screen.**
  - `LibraryViewModel` and `LibraryUiState`.
  - `LibraryScreen`: the top bar; Import (`OpenMultipleDocuments` with `audio/*` and `application/ogg`); track rows with the colour block, title, duration and flag chip (at least 56 dp, with TalkBack descriptions); the progress bar with Cancel; the failure summary; the duplicates dialog; and the empty state.
  - All text in `strings.xml`, with plurals. Previews for Lite and Pro.

  *Tests:* JVM tests for the ViewModel with fakes: states for empty, importing, finished with failures, awaiting duplicates, and tracks with health flags; Import disabled while one is running.
  *Done when:* green. *(AC-1, AC-2, AC-3a, AC-4, AC-4a, AC-11, AC-13 UI)*
  *Result:* done, 8 ViewModel tests. Details:
  - The screen takes the app name and version as parameters, since `BuildConfig` belongs to `:app`. The Lite and Pro **previews live in `:app`** (T9), where the theme is.
  - A batch with no failures shows a short snackbar ("Imported 3 tracks") and returns to idle. A batch with failures shows a dialog listing each file and its reason, plus what was imported or skipped.
  - Dismissing the duplicate question (back, or a tap outside) means Skip. The Cancel button is disabled once tapped, and the text changes to "Cancelling after this file…".
  - Flags are a white warning icon and words on a dark chip, with no red, which is reserved for "stopped" (CLAUDE.md). TalkBack reads one line per track, for example "Intro, 3:45, File missing".
  - The icon is a small vector drawable, so the module needs no icon library.
  - The screen is split into `LibraryScreen.kt`, `TrackList.kt` and `ImportDialogs.kt` (detekt's per-file function limit). `:feature:library` adds `activity-compose` for the picker launcher.
  - Counts in strings are passed as text, like durations, so digits look the same on every device.

- [x] **T9: App wiring and theme.**
  - `MainActivity` shows `LibraryScreen`, with the edition name and version in the top bar. `PlaceholderScreen` is deleted.
  - `TrackDeckApp` runs the cleanup, then the health check, on the app scope.
  - Hilt modules provide the use cases.
  - Theme: `primaryContainer`, the deep amber `#7A4A00` or deep violet `#4B2A9A`, with white `onPrimaryContainer`.

  *Tests:*
  - an `:app` JVM contrast test: white on each shade is at least 4.5:1, and neither hue is green (90°–150°) or red (below 15° or above 345°);
  - `verify-guardrails.sh` ALL PASSED, which keeps the 001 checks on names and labels, INTERNET and Pro leaks.

  *Done when:* green, and the guard rails pass. *(AC-12a, AC-14 groundwork, AC-17)*
  *Result:* done, 3 contrast tests per edition. White on deep amber `#7A4A00` is about 7.5:1, and on deep violet `#4B2A9A` about 10:1. Hues are about 36° and 258°, within 30° of each accent and darker. `PlaceholderScreen` and its string are deleted. `TrackDeckApp.onCreate` starts `LibraryStartup` (cleanup, then the health check) on the app scope, so the first screen never waits. The use cases were already provided by `:core:data` (T7), so `:app` adds no Hilt module. The Lite and Pro previews of the library screen are in `app/…/ui/LibraryPreviews.kt`. The guard rails caught the phrase "backing tracks" in T8's empty-state text, because it matches the app's old name (001/AC-2); the text now says "tracks".

- [x] **T10: Docs.**
  - README: how to import tracks; the **device test** command (`connected<Variant>AndroidTest` from the dev container over Wi-Fi); that CI doesn't run device tests; and regenerating fixtures.
  - `CLAUDE.md`: JUnit 5 in Android modules' unit tests; device tests run in each spec's device task; and the ports-and-adapters rule ("rules in the domain behind ports; adapters stay thin").
  - Scope §5: add `sizeBytes` and `contentHash` to `Track`.
  - `specs/README.md`: the status.

  *Done when:* green. *(supports all)*
  *Result:* done. The README has *Device tests* (the Wi-Fi command, the report location, the two-`adb` note, regenerating fixtures) and *Using the app*. `CLAUDE.md` has the ports-and-adapters rule, local unit tests and device tests, Room migrations, and three new gotchas: `backgroundScope` and `advanceUntilIdle`, the old-name guard rail, and Media3's `@UnstableApi`. Scope §5 adds `sizeBytes` and `contentHash`. The device-test command was checked in the dev container without a device: Gradle finds `adb` in the SDK volume (also 37.0.3) and fails only with "No connected devices".

- [x] **T11: On the tablet.** ⏸
  1. **Device tests**, from the dev container over Wi-Fi: `:core:playback` and `:core:data` `connectedDebugAndroidTest`. Every fixture and DAO test passes.
  2. **Manual checks** on both editions:
     - pick several files from Downloads, and see progress, then the list (AC-1, AC-2);
     - cancel the picker (AC-3);
     - cancel mid-import (AC-3a);
     - include `text-as.mp3`, which gives a summary with its reason (AC-4);
     - re-import a file, which asks once, Skip and Import anyway both work (AC-4a);
     - delete an original, and the track is unaffected (AC-5);
     - deep amber or violet tiles (AC-12a);
     - durations and alphabetical order (AC-10, AC-11).
  3. **Health flags:** with `adb shell run-as`, delete one private copy and truncate another, then restart. They show "File missing" and "File damaged", with TalkBack reading the flags (AC-13). Restore them and restart: the flags clear (AC-15).
  4. **200 tracks:** import 200 small fixtures, then a cold start with `am start -W` gives a TotalTime under 2,000 ms, and the flags settle afterwards (AC-14).

  Screenshots go in `specs/002-track-import/`.
  *Done when:* everything passes, and you confirm. *(AC-1, AC-3, AC-5, AC-8, AC-9, AC-13 to AC-16)*
  *Result:* done on the Galaxy Tab (Android 16), 2026-12-11. Screenshots are in [`screenshots/`](screenshots/).
  1. **Device tests:** 15 of 15 pass. The probe (11) reads WAV, MP3, M4A, FLAC, OGG Vorbis, OGG Opus and `misnamed.wav` as about 1 s of audio; refuses `text-as.mp3` and `tune.mid` as unsupported, and `truncated.wav` and `empty.mp3` as damaged. Room (4) round-trips every field, orders, finds by hash, and matches the v1 schema. The first run failed because the DAO tests returned a value (`= runBlocking { … }`), which JUnit 4 rejects; fixed.
  2. **Manual checks**, all as expected:
     - an 11-file batch gave one duplicate question, four refusals with the right reasons, and the list in order with deep amber blocks;
     - a cancelled picker changed nothing; Import anyway added a second copy; deleting an original left the track alone; Pro showed deep violet;
     - a WAV from Google Drive imported (the cloud edge case);
     - cancel during a 200-file batch kept 12 tracks and no `.part` file; re-importing all 200 asked once about those 12 and imported 188.

     Within a batch, whichever identical file comes first is imported, and the later one is the duplicate. Files copied with `adb push` need a media rescan (`content call --uri content://media --method scan_volume --arg external_primary`) before the picker shows them. In one run a file was missing because it wasn't selected in the picker.
  3. **Health flags:** deleting one private copy and truncating another showed "File missing" and "File damaged" after a restart, read by the accessibility tree as "tone, 0:01, File missing". Both tracks stayed. Restoring the files cleared the flags at the next start.
  4. **200 tracks:** five cold starts (`am start -W`) took 1,227 to 1,243 ms, against 1,256 ms with 7 tracks, in a debug build. The health check settled with no flags.

  **Two bugs found and fixed:**
  - The message after an import with no failures never appeared, because returning to idle removed the effect that showed it. It's now shown from the screen's scope (`9e4c00d`).
  - Every Docker or CI build was signed with a new throwaway debug key, so a new build could only be installed by uninstalling, which erases the library. Every debug build now uses a committed debug key, with a guard-rail check (**ADR-0007**, `220a51f`).

- [x] **T12: PR, sign-off and merge.** ⏸
  - Open the PR with `spec:002`, `type:feature` and `edition:shared`. `areas` should add `app`, `domain`, `data`, `playback`, `library`, `build`, `docs` and `ci`, as touched.
  - All five checks green.
  - Fill in the acceptance checklist, set ADR-0006 to Accepted and the spec to Implemented, and merge **only with your approval**.

  *Done when:* every AC is met, you sign off, and the PR is merged.
  *Result:* done. [PR #3](https://github.com/calluml333/trackdeck/pull/3) was merged on 2026-12-11 as `7e10dc2`, with all five required checks green (and `areas`). AC-17 is met because `guardrails` passed on the PR. ADR-0006 is Accepted. The statuses are recorded here, in a docs-only follow-up PR, because `main` only takes changes through a pull request.

---

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Picker, multi-select, no permission | T8, T11 | ✅ |
| AC-2 Progress; usable UI | T3, T7, T8, T11 | ✅ |
| AC-3 Cancel picker | T11 | ✅ |
| AC-3a Cancel import | T3, T8, T11 | ✅ |
| AC-4 Partial failures with reasons | T3, T8, T11 | ✅ |
| AC-4a Ask about duplicates | T3, T8, T11 | ✅ |
| AC-4b Duplicates within a batch | T3 | ✅ |
| AC-4c Content fingerprint | T3, T5 | ✅ |
| AC-5 Private copy | T5, T11 | ✅ |
| AC-6 No half-imports | T3, T4, T5 | ✅ |
| AC-7 No space | T3, T5 | ✅ (JVM tests only; not forced on the device) |
| AC-8 Formats | T6, T11 | ✅ |
| AC-9 Reject by content | T3, T6, T11 | ✅ |
| AC-10 Title and duration | T2, T6 | ✅ |
| AC-11 List, sort, format | T2, T8, T11 | ✅ |
| AC-12 Stored fields | T2, T3, T7 | ✅ |
| AC-12a Edition tile shade | T3, T9, T11 | ✅ |
| AC-13 Health flags | T4, T8, T11 | ✅ |
| AC-14 Under 2 s with 200 tracks | T9, T11 | ✅ about 1.23 s |
| AC-15 Flags never delete; clear when fixed | T4, T11 | ✅ |
| AC-16 Room v1, schema exported | T7, T11 | ✅ |
| AC-17 No network | T9 (guard rails) | ✅ (`guardrails` green on PR #3) |
