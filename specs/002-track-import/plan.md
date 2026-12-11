# 002 – Track import: plan

Status: Approved (2026-12-10). **Implemented** (2026-12-11).
Spec: [spec.md](spec.md), approved 2026-12-10
Decisions: [ADR-0006](../../docs/adr/0006-track-storage-and-import.md) (Proposed)

## Approach
- **The rules live in `:core:domain`, as plain Kotlin.** That covers:
  - what an import does, step by step;
  - how titles and sort order are worked out;
  - what counts as a duplicate;
  - what the health check flags.

  The domain talks to the outside world only through small interfaces ("ports"). So nearly every acceptance criterion is tested in fast JVM tests, in Docker and in CI.
- **Android-specific adapters implement the ports:**
  - `:core:data`: Room, private file storage, reading picked files through the Storage Access Framework, and free space.
  - `:core:playback`: reading audio with **Media3**, the same library that will play the tracks in spec 004. So "it imported" means "the player can read it".
- **`:feature:library`** is the screen and its ViewModel. **`:app`** wires everything together with Hilt, and runs the startup cleanup and health check.

```
:feature:library ──▶ :core:domain ◀── :core:data      (Room, files, SAF, free space)
        ▲                 ▲        ◀── :core:playback  (Media3 audio probe)
        └────── :app (Hilt wiring, theme, startup) ───┘
```

No module rule changes. Features and core modules depend only on `:core:domain`, and `:app` connects them.

## Data model

**Domain** (`com.jetoh.trackdeck.core.domain.library`):

```kotlin
@JvmInline value class TrackId(val value: String)          // random UUID
enum class TileColour { DEFAULT }                          // spec 003 adds the palette
data class Track(
    val id: TrackId, val title: String, val fileName: String, val originalName: String,
    val durationMs: Long, val sizeBytes: Long, val contentHash: String,   // SHA-256, hex
    val trimStartMs: Long = 0, val trimEndMs: Long? = null,
    val colour: TileColour = TileColour.DEFAULT, val note: String? = null, val importedAt: Instant,
)
enum class TrackHealth { CHECKING, OK, MISSING, DAMAGED }
enum class ImportFailureReason { UNSUPPORTED_FORMAT, DAMAGED, NO_SPACE, UNREADABLE }
```

`Instant` is `kotlin.time.Instant`, which is pure Kotlin. The domain keeps no Android or `java.time` dependency.

**Room** (`:core:data`): one table, `tracks`, at **schema version 1**:

| Column | Type | Notes |
|---|---|---|
| `id` | TEXT | Primary key |
| `title` | TEXT | |
| `file_name` | TEXT | Unique, for example `3f2a….flac` |
| `original_name` | TEXT | |
| `duration_ms` | INTEGER | |
| `size_bytes` | INTEGER | |
| `content_hash` | TEXT | Indexed |
| `trim_start_ms` | INTEGER | |
| `trim_end_ms` | INTEGER | Nullable |
| `colour` | TEXT | Enum name |
| `note` | TEXT | Nullable |
| `imported_at` | INTEGER | Epoch milliseconds |

- The schema is exported to `core/data/schemas/` with the Room Gradle plugin, and committed (AC-16).
- `TrackEntity` maps to and from `Track`, so Room never leaks into the domain.
- **Files:** `filesDir/tracks/<id>.<ext>`, where `ext` is the original extension in lower case, or `audio` if there isn't one. While copying, the file is `<id>.<ext>.part`.

## Ports (interfaces in `:core:domain`)

| Port | Methods (simplified) | Adapter |
|---|---|---|
| `TrackRepository` | `observeAll(): Flow<List<Track>>`, `all()`, `insert(track)`, `findByHash(hash): Track?` | `RoomTrackRepository` (`:core:data`) |
| `TrackFileStore` | `stage(source, fileName): StageResult` (opens the source, streams it to `.part`, returns size and SHA-256; changed in T3 so no `InputStream` appears in the domain), `commit(staged)` (atomic rename), `discard(staged)`, `stat(fileName): FileStat?` (exists, size), `pathOf(fileName)`, `cleanUp(keep: Set<String>)` | `FileTrackStore` (`:core:data`, `java.io` only) |
| `SourceFiles` | `describe(source): SourceInfo` (display name, size if known), `open(source): InputStream` | `SafSourceFiles` (`:core:data`, `ContentResolver`) |
| `StorageSpace` | `canFit(bytes): Boolean?` (`null` means unknown) | `AndroidStorageSpace` (`StorageManager.getAllocatableBytes`) |
| `AudioProbe` | `probe(path): ProbeResult`, which is `Audio(durationMs)`, `Unsupported` or `Damaged` | `Media3AudioProbe` (`:core:playback`) |
| `IdGenerator`, `Clock` | | `UUID.randomUUID()`, `Clock.System`; fixed fakes in tests |

`source` is an opaque `SourceRef(String)`, the picked `content://` URI. The domain never parses it.

## Use cases (`:core:domain`)
- **`titleFromFileName(name)`**: removes the last extension; a name with no extension, or a name like `.wav`, stays whole (AC-10).
- **`LibraryOrder`**: sorts by `title.lowercase()` (locale-independent in Kotlin), with `importedAt` as the tie-break, so the order is stable (AC-11).
- **`ImportTracks`**: runs one batch, **one file at a time**, and emits `ImportState` as it goes. For each file:
  1. Look it up (`describe`). If it can't be read: **UNREADABLE**.
  2. If its size is known and `canFit` is `false`: **NO_SPACE**, before copying.
  3. `stage`, which copies and hashes in one pass. An `IOException` from the source is **UNREADABLE**. A "no space" error from the store is **NO_SPACE**. Either way, the partial file is discarded.
  4. `probe` the private copy. `Unsupported` is **UNSUPPORTED_FORMAT**, and `Damaged` (or a duration of 0 or less) is **DAMAGED**. Either way, the copy is discarded.
  5. If the hash matches a track in the library, or a file committed earlier in this batch: **hold** the staged file as a pending duplicate.
  6. Otherwise, `commit` and then `insert`. The track appears in the library straight away (AC-2).

  At the end of the batch: if there are pending duplicates, the state becomes `AwaitingDuplicateDecision(list)`. **Skip** discards them, and **Import anyway** commits and inserts them. Then the state is `Finished(imported, failures)`.
  - **Cancel** sets a flag that's checked between files. A cancel during the copy itself is honoured as soon as `stage` returns: it discards the partial file and stops (AC-3a).
  - **Cancel at the duplicate question** means Skip.
- **`ImportController`**: a domain interface over a single app-wide import session: `state: StateFlow<ImportState>`, `start(sources)`, `cancel()`, `resolveDuplicates(importAnyway)`. Only one import runs at a time. `start` while one is running is ignored, and the Import button is disabled meanwhile.
- **`CleanUpTrackFiles`**: runs at startup **before anything else touches the files**. It deletes every `.part` file, and every file in `tracks/` that no track refers to. That covers a crash between `commit` and `insert`, and a kill during the duplicate question (AC-6).
- **`CheckLibraryHealth`**: runs after cleanup, in the background, one track at a time. A file that doesn't exist is **MISSING**. A wrong size, or a probe that isn't `Audio`, is **DAMAGED**. Otherwise **OK** (AC-13). The results are held in memory, as `StateFlow<Map<TrackId, TrackHealth>>` behind a `LibraryHealthMonitor` interface. They're never stored, so a fixed file is OK at the next start (AC-15).

## Adapters

**`:core:data`**
- `FileTrackStore`:
  - copies with a 64 KB buffer through `DigestInputStream` (SHA-256), never holding the whole file in memory;
  - writes to `.part`, `fsync`s, then renames it with `Files.move(ATOMIC_MOVE)`;
  - takes the root folder as a constructor argument, so it's tested on the JVM with a temporary folder.
- `RoomTrackRepository`, `TrackDatabase` and `TrackDao`. All queries are suspend functions or `Flow`, and they run on Room's background executors (LIVE-5).
- `SafSourceFiles`: `DISPLAY_NAME` and `SIZE` come from `OpenableColumns`, and `openInputStream` reads the file. A `SecurityException` or `FileNotFoundException` is UNREADABLE.
- `AndroidStorageSpace`: `StorageManager.getAllocatableBytes(getUuidForPath(filesDir))`, with a margin of 10 MB. It returns `null` if that fails.
- `ImportSession` (Hilt `@Singleton`) implements `ImportController`. It runs on an application-wide `CoroutineScope(SupervisorJob() + Dispatchers.IO)`, so leaving the screen or rotating doesn't stop an import. `LibraryHealthSession` implements `LibraryHealthMonitor` in the same way.

**`:core:playback`**
- `Media3AudioProbe`: Media3's `MetadataRetriever`, built for a `MediaItem` of the file. It reads the track groups and the duration, awaited with a 10-second timeout.
  - No audio track group means `Unsupported`.
  - An extractor or parsing error, or a missing duration, means `Damaged`.
  - "Unsupported versus damaged" follows Media3's error types. The exact mapping is checked against real files in T7.

**`:feature:library`**
- `LibraryViewModel` (`@HiltViewModel`) combines tracks, health and import state into one `LibraryUiState`, collected with `collectAsStateWithLifecycle`.
- **`LibraryScreen`** (Compose):
  - a top bar with the edition name and "by Jetoh · v0.0.1";
  - an **Import** button, which launches `ActivityResultContracts.OpenMultipleDocuments` with `arrayOf("audio/*", "application/ogg")`. Some file managers label `.ogg` as `application/ogg`;
  - a list of tracks;
  - a progress bar with "Importing *n* of *m*" and **Cancel**;
  - a summary dialog for failures, and a dialog for duplicates;
  - an empty state, "No tracks yet", that tells you to tap Import.
- **Track row:** a colour block in the track's tile colour, the title (white), the duration (`formatDuration`), and a flag chip ("File missing" or "File damaged", with a warning icon and a TalkBack description). A row is at least 56 dp tall (NFR-7).
- **Strings** go in `strings.xml`, with plurals for the counts. No text is built with `String.format` (CLAUDE.md).

**`:app`**
- `MainActivity` shows `LibraryScreen` instead of `PlaceholderScreen`, which is deleted.
- `TrackDeckApp.onCreate` launches cleanup, then the health check, on the app scope.
- Hilt modules provide the use cases and bind the ports to their adapters.
- **Theme:** adds `primaryContainer` (the deep shade) and `onPrimaryContainer` (white) for each edition. The library screen draws `TileColour.DEFAULT` with `primaryContainer`. The shades are **Lite `#7A4A00` (deep amber)** and **Pro `#4B2A9A` (deep violet)**, to be confirmed by the contrast test (AC-12a).

## Build changes
- **Version catalog** (and ADR-0003):
  - Room 2.8.5, with its runtime, compiler (KSP) and Gradle plugin;
  - Media3 1.11.1 `media3-exoplayer`, plus `kotlinx-coroutines-guava` to await its `ListenableFuture`;
  - Lifecycle 2.11.1 (`viewmodel-compose`, `runtime-compose`);
  - `androidx.hilt:hilt-lifecycle-viewmodel-compose` 1.4.0;
  - coroutines 1.11.0, plus `-test`;
  - Turbine 1.2.1;
  - AndroidX Test runner 1.7.0, `ext:junit` 1.3.0, and JUnit 4.13.2, for device tests only.
- **Convention plugins:**
  - JUnit 5 and Kotest for Android modules' **local unit tests** too, run on the JUnit Platform, so `:core:data` and `:app` tests look like the domain's;
  - `testInstrumentationRunner = AndroidJUnitRunner`, with the AndroidX Test dependencies for `androidTest`, in `jetoh.android.library`;
  - `:core:data` applies the Room plugin, with `schemaDirectory`.
- **Audio fixtures:** 1-second test files in each format, plus a text file renamed `.mp3`, a truncated MP3 and a MIDI file. They're generated **once** by `scripts/make-audio-fixtures.sh`, using an `ffmpeg` Docker image pinned by digest, and committed as small files (a few KB each) under `core/playback/src/androidTest/assets/`. The script is kept so they can be regenerated. Its image is recorded in ADR-0003.

## How each acceptance criterion is tested

| Where | Runs | Covers |
|---|---|---|
| **Domain JVM tests** (JUnit 5, Turbine, fakes) | Docker and CI | AC-2 to AC-4c, AC-6, AC-7, AC-10, AC-11, AC-12, AC-13, AC-15 |
| **`:core:data` JVM tests** (`FileTrackStore` with a temporary folder) | Docker and CI | AC-5, AC-6: streamed copy, hash correct, `.part` never visible as a final file, rename, discard, and cleanup keeps only referenced files |
| **`:app` JVM test** (contrast) | Docker and CI | AC-12a: white on each deep shade is at least 4.5:1; neither shade is green or red in hue |
| **Device tests** (`androidTest`, on the tablet over Wi-Fi from the dev container) | You trigger them in a device task, like 001-T13. **CI can't run them** (no emulator). | AC-8, AC-9 (`Media3AudioProbe` on every fixture), AC-16 (Room DAO and the exported v1 schema), `SafSourceFiles` against a real picked file |
| **Manual device check** | Device task | AC-1, AC-3, AC-3a, AC-4a and AC-5 on the real picker. The flags in AC-13, using `adb shell run-as` to delete and truncate a private copy in the debug build. AC-14: import 200 small files, then a cold start with `am start -W` reports under 2,000 ms. |
| **Existing guard rails** | Docker and CI | AC-17 (`verifyNoInternetPermission`, every variant) |

The domain tests cover the most:
- partial failures, with each reason (AC-4);
- cancelling between files and mid-copy;
- no space, both known in advance and discovered during the copy;
- a probe failure discarding the copy;
- duplicates, against the library and within a batch, with Skip, Import anyway, and Cancel at the question;
- the fields of a stored track, and `TileColour.DEFAULT`;
- the health rules: missing, wrong size, probe failure, and OK after a fix.

## Risks

| Risk | Mitigation |
|---|---|
| **CI can't run device tests**, so format reading and Room aren't proved on every PR. | The logic is in the domain, with JVM tests. The adapters are thin. Device tests run in a device task, as T13 did, before sign-off, and the PR template asks for them. |
| Media3's `MetadataRetriever` API differs from what's planned. | T6 checks it first, against the 1.11.1 docs. If needed, it falls back to Media3's `DefaultExtractorsFactory`, reading one file with an extractor. That's still Media3, so it's still the player's view of the file. |
| Ogg Opus or another format behaves differently on older Android versions. | Media3 bundles its own extractors, so the behaviour doesn't depend on the Android version. That's the reason for Media3 rather than the platform's `MediaExtractor`. |
| The picker hides some `.flac` or `.ogg` files, because of how they're labelled. | `audio/*` plus `application/ogg`, checked by hand on the tablet with every fixture. |
| The app is killed mid-import or at the duplicate question. | `.part` files plus cleanup at startup (AC-6). The domain tests simulate a crash at every step. |
| Cleanup races with a new import at startup. | `ImportSession.start` waits for the cleanup job to finish first. |
| The health check over 200 tracks is slow. | It runs in the background, one track at a time, after the screen is shown (AC-14). A probe takes tens of milliseconds, so the whole check takes seconds, and nothing waits for it. |
| Large copies use memory or block the UI. | A streamed 64 KB copy on `Dispatchers.IO`. A JVM test streams 64 MB through `stage` with a small heap. |
