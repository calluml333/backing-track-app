# 003 – Track metadata: plan

Status: Approved (2026-12-11). **Amendment A** (tile text colour) approved 2026-12-11.
Spec: [spec.md](spec.md), approved 2026-12-11
Decisions: [ADR-0006](../../docs/adr/0006-track-storage-and-import.md) gets a short section on deleting (see *ADRs*). No new ADR.

## Approach
Spec 003 builds on spec 002's design, with the same split:
- **The rules go in `:core:domain`:** what a valid title and note are, what saving changes, and the order of a delete. They're tested on the JVM with the fakes spec 002 already has.
- **The adapters grow a little.** The repository gains find, update and delete. The file store gains delete. One new port, `TrackUsage`, answers "which sets is this track in?" (AC-14). Until spec 005 its adapter always answers "none".
- **`:feature:library` gets the edit screen**, opened by tapping a track. It's a full-screen dialog in the same module, with its own ViewModel. There's no navigation library yet (see *Risks*).
- **No database change** (AC-19). Spec 002's table already holds the title, the colour (by name) and the note. New colours are new enum names in the same `colour` column.

```
:feature:library (list + edit screen) ──▶ :core:domain (rules, ports) ◀── :core:data (Room, files, TrackUsage)
```

No module rule changes.

## Data model
**Domain** (`com.jetoh.trackdeck.core.domain.library`):

```kotlin
// The palette, in display order. DEFAULT stays first; stored by name, so new entries need no migration.
enum class TileColour { DEFAULT, BLUE, CYAN, PURPLE, PINK, ORANGE, BROWN, SLATE }   // changed in T8

/** What the edit screen changes, already checked (AC-3, AC-9). */
data class TrackDetails(val title: String, val colour: TileColour, val note: String?)
```

**Room:** no change. Schema version stays **1**, and `schemas/…/1.json` must come out of the build unchanged (AC-19). A colour name a version doesn't know still reads as `DEFAULT` (spec 002's `toTrack`), so an older build never crashes on a newer library (AC-8).

## Domain rules (`:core:domain`)
- **`TrackText.kt`**, pure functions:
  - `cleanTitle(raw): String?`: line breaks become spaces, then leading and trailing spaces are trimmed. A blank result is `null`, meaning "Enter a title" (AC-3). The limit is `MAX_TITLE_LENGTH = 100`.
  - `cleanNote(raw): String?`: the same, with blank meaning *no note*. The limit is `MAX_NOTE_LENGTH = 200` (AC-9).
  - The limits are enforced by the text fields as you type, and checked again by `cleanTitle` and `cleanNote`, which cut anything longer, for example a paste.
- **`UpdateTrackDetails(tracks)`**: `invoke(id, title, colour, note): UpdateResult`, which is `Saved`, `InvalidTitle` or `NotFound`. It cleans the text, then writes **all three fields in one update** (AC-11). Nothing is written if the title is invalid.
- **`DeleteTrack(tracks, files, usage)`**:
  - `setsContaining(id): List<String>`: the set names for the confirmation (AC-14), from `TrackUsage`.
  - `invoke(id): DeleteResult`, which is `Deleted(title)` or `NotFound`. **First the row is deleted, then the file** (AC-16). A file that's already gone (AC-17), or that can't be deleted, is not an error. The startup cleanup from spec 002 removes any leftover file, because no track refers to it any more.
- **Re-importing after a delete** (AC-18) needs no new rule: duplicates are found by `findByHash`, and the row is gone.

## Ports
| Port | Change | Adapter |
|---|---|---|
| `TrackRepository` | adds `find(id): Track?`, `updateDetails(id, title, colour, note): Boolean` (`false` if no such track) and `delete(id): Track?` (the deleted track, or `null`) | `RoomTrackRepository`, using new DAO queries: `@Query` by id, `UPDATE tracks SET title, colour, note WHERE id` and `DELETE … WHERE id` |
| `TrackFileStore` | adds `delete(fileName)`. It does nothing if the file doesn't exist. | `FileTrackStore` (`Files.deleteIfExists`) |
| **`TrackUsage`** (new) | `fun interface`: `suspend fun setsContaining(id: TrackId): List<String>` | `NoSetsYet` in `:core:data`, which returns an empty list. **Spec 005 replaces it** with a Room query, and makes deleting a track also remove its set entries. |

## Edit screen (`:feature:library`)
**Opening it.** Tapping a row in the library opens the edit screen for that track (AC-1). Each row gets an `onClick` labelled "Edit" for TalkBack. The open track's id is kept with `rememberSaveable`, so the screen comes back after rotation or when the app returns from the background.

**`EditTrackViewModel`** (`@HiltViewModel`, one per open track):
- loads the track with `find(id)`, together with its health from `LibraryHealthMonitor`;
- holds the **draft** (title, colour, note) in `SavedStateHandle`, so unsaved edits survive rotation and the app being killed in the background (spec edge case);
- exposes `EditTrackUiState`:
  - the draft, the read-only details and the health flag;
  - `titleError` (blank) and `canSave` (the title is valid and something has changed);
  - `hasChanges`, for "Discard changes?";
  - a one-off event: `Saved`, `SaveFailed`, `Deleted(title)` or `ConfirmDelete(sets)`;
- runs saving and deleting on `viewModelScope`. The repository is already off the main thread (LIVE-5, AC-12). A failed save keeps the draft and shows "Couldn't save the changes".

**`EditTrackScreen`**, a full-screen `Dialog` (`usePlatformDefaultWidth = false`):
- **Top bar:** Cancel (✕), "Edit track", and **Save**, enabled only when `canSave`.
- **Preview tile:** the title on the chosen colour, as the grid will show it in spec 006.
- **Title:** a one-line text field, limited to 100 characters, with the error "Enter a title" when blank.
- **Colour:** 8 swatches in a `FlowRow`, each at least **48 dp**. The selected one shows a tick. Each has TalkBack semantics: the colour's name, plus "selected" (AC-7).
- **Note:** a one-line text field, limited to 200 characters, with a counter.
- **Details**, read-only: duration (`formatDuration`), original file name, file size, import date, and the health flag if any (AC-17).
- **Delete track:** an outlined button with a bin icon. It's deliberately **not red**, because red is reserved for "stopped".

**Dialogs:**
- **Discard changes?** with *Discard* and *Keep editing*. It's shown by Cancel, the back gesture or tapping outside, when there are changes (AC-11).
- **Delete "…"?** with *Cancel* as the default and *Delete*. When sets are listed, it adds "It will also be removed from n sets: …" (AC-13, AC-14).
- After a delete, the screen closes, and the library shows a snackbar: "Deleted "Mr Brightside"".

**Formatting:**
- **File size:** a new domain function, `formatFileSize(bytes)`, gives "850 KB", "4.2 MB" or "1.1 GB". It's built without `String.format`, like `formatDuration`.
- **Import date:** formatted with Android's medium date format for the device's language. That's correct for dates, and it's not number formatting, so the CLAUDE.md rule doesn't apply.

**Library list changes:**
- `TrackRow` gains `note`. A row shows it under the title, on one line with "…" (AC-10). The flag chip goes below the note.
- The row's TalkBack text becomes "title, duration[, note][, flag]".

**Palette (`TilePalette.kt`):** a `when` over `TileColour`. `DEFAULT` stays the theme's `primaryContainer`. The proposed shades, all confirmed by tests (AC-6):

| Colour | Hex | Hue |
|---|---|---|
| Blue | `#3949AB` (was Indigo; the lighter `#1E5AA8` was dropped in T8) | about 232° |
| Cyan | `#00687A` | about 189° |
| Purple | `#7B2FA0` | about 281° |
| Pink | `#A0287E` | about 316° |
| Orange (added in T8) | `#B34700` | about 24° |
| Brown | `#5D4037` | about 16°, low saturation |
| Slate | `#455A64` | about 200°, low saturation |

The swatch names are strings ("Blue", "Cyan" …), used for TalkBack.

**Ready for the app colour setting (SETT-2, spec 007).** `DEFAULT` is drawn from the theme's `primaryContainer`, never from a fixed hex value. So when spec 007 lets you choose the app's colour, Default tiles follow it with no change to this spec's code. The 7 named colours stay fixed. Spec 007 must keep its own accent choices distinct from them, and its contrast test covers both.

## Build changes
None expected. `FlowRow` is in Compose Foundation, which the feature module already has. The tick and bin icons are small vector drawables, like `ic_file_problem.xml`, so no icon library is added.

## How each acceptance criterion is tested

| Where | Runs | Covers |
|---|---|---|
| **Domain JVM tests** (JUnit 5, Kotest, the spec 002 fakes) | Docker and CI | **AC-2** (a rename re-sorts, through `sortedForLibrary`), **AC-3** (blank, spaces, line breaks, over 100 characters, emoji kept), **AC-9** (blank note is no note, limit), **AC-11** (all three fields in one update; nothing written for an invalid title), **AC-14** (sets come from `TrackUsage`), **AC-15** and **AC-16** (row first, then file; a failing file delete still removes the track; after a simulated crash between the two, `CleanUpTrackFiles` removes the file), **AC-17** (missing file), **AC-18** (the same file imports normally after a delete, through `ImportTracks`), `formatFileSize` |
| **`:core:data` JVM tests** | Docker and CI | `FileTrackStore.delete`: removes the file, a missing file is fine, it never touches other files |
| **`:feature:library` JVM tests** (ViewModels with fakes, Turbine) | Docker and CI | **AC-1** (details shown), **AC-3** (`canSave` false while blank), **AC-11** (`hasChanges`; Cancel without changes closes, with changes asks), **AC-12** (a failing save keeps the draft and reports it), **AC-13** and **AC-14** (the delete confirmation carries the sets), the draft restored from `SavedStateHandle`, `TrackRow.note`. A **palette test**: white text on every palette colour is at least 4.5:1 (**AC-6**), no colour has a green hue (90°–165°) or a saturated red one (within 20° of red, saturation over 40%), and every colour has a name (**AC-7**). |
| **Device tests** (tablet) | Device task | **AC-19** and **AC-8**: the DAO's update, delete and find against Room v1. An unknown colour name reads as Default. The exported schema is unchanged (checked in the task by `git diff` on `1.json`). |
| **Manual device check**, both editions | Device task | **AC-1**, **AC-5** (each colour on the tablet, in a dim room if possible), **AC-7** (TalkBack reads swatches and rows), **AC-10**, **AC-11** (Discard), rotation with unsaved edits, **AC-13** and **AC-15** (the private file is gone, checked with `adb shell run-as`), **AC-17** (deleting a flagged track), **AC-18** (re-import). |
| **Existing guard rails** | Docker and CI | No network, no old app name, every file has an area. |

## Risks

| Risk | Mitigation |
|---|---|
| **No navigation library yet.** A full-screen dialog keeps this spec simple, but specs 005 and 006 bring real screens (sets, the grid). | The edit screen is a self-contained composable plus ViewModel, taking a track id. Moving it to a navigation destination later is a small change. The choice of navigation library is left to spec 005, which needs it. |
| A palette colour looks wrong on the real screen, for example Cyan reading as green, or Brown as amber. | The palette test enforces the hue rules. The device task checks every colour next to the others in both editions. Hex values can change in the task without changing the spec. |
| **A track is deleted while an import is asking about a duplicate of it.** Skip then throws away the only copy. | Rare: it needs the edit screen open over the duplicate question. Accepted: the original file is untouched, so you can simply import it again (AC-18). Noted in the task's tests as known behaviour. |
| **The health check is probing a file while it's deleted.** | The check only reads, and its result for a track that no longer exists is ignored, because the list shows only tracks in the library. |
| Unsaved edits are lost when Android kills the app in the background. | The draft is kept in `SavedStateHandle`, and tested. |
| The schema changes by accident, for example through a new column default. | AC-19's check: the build must leave `1.json` unchanged. A real change would need a migration and a `MigrationTestHelper` test. |

## ADRs
- **ADR-0006** (Accepted) gains a short section, *Deleting a track*: the row goes first, then the file, and leftover files are removed by the startup cleanup. That's the mirror of import's file-first, row-second order. Spec 005 adds deleting the track's set entries in the same transaction as the row.
- No new ADR. The navigation decision is deferred to spec 005, so nothing is decided here.

---

## Amendment A: tile text colour and bright colours
Spec: AC-20 to AC-26, approved 2026-12-11. It reverses AC-19: the schema moves to version 2.

### Data model
**Domain:**

```kotlin
enum class TileColour { DEFAULT, BLUE, CYAN, PURPLE, PINK, ORANGE, BROWN, SLATE, YELLOW, SKY, SILVER }
enum class TileText { WHITE, BLACK }

data class Track(/* … */ val textColour: TileText? = null)   // null = Automatic (AC-21)

/** The colour's own text colour (AC-20): black on the bright colours, white on everything else. */
val TileColour.defaultText: TileText
/** What a tile actually uses: the track's choice, or its colour's default. */
fun Track.tileText(): TileText = textColour ?: colour.defaultText
```

`defaultText` is a domain rule, a `when` over `TileColour`, so it's tested on the JVM, and spec 006's grid reads the same rule.

**Room: schema version 2** (AC-25):
- `TrackEntity` gains `@ColumnInfo(name = "text_colour") val textColour: String?`, the enum name, or `null` for Automatic. An unknown name reads as Automatic, like colours.
- `TrackDatabase(version = 2, autoMigrations = [AutoMigration(from = 1, to = 2)])`. Room generates the migration from the exported `1.json` and `2.json`. Adding a nullable column needs no custom code, so every existing track becomes Automatic.
- `2.json` is exported and committed. `1.json` stays unchanged.

### Ports and use cases
- `TrackRepository.updateDetails` gains `textColour: TileText?`. The DAO's `UPDATE` sets all four fields in one statement (AC-11 still holds).
- `UpdateTrackDetails(id, title, colour, textColour, note)` passes it through. There's no new rule: any text choice can be saved, because the warning only advises (AC-22).

### Edit screen
- **Draft:** `TrackDraft` gains `text: TileText?`, saved by `DraftStore` like the other fields. `hasChanges` compares it too.
- **Text chooser** (AC-21, AC-26): below the colour swatches, three options in a radio group: *Automatic*, *White*, *Black*. Each is at least 48 dp tall, with a TalkBack name such as "Black, selected". Automatic shows which colour it resolves to: "Automatic (black)".
- **Preview tile:** draws its title in `draft.text ?: draft.colour.defaultText`.
- **Warning** (AC-22): when the resolved pairing is below 4.5:1, a line under the chooser shows the warning icon and "Hard to read on stage". TalkBack reads it, and it doesn't block Save. The check needs the drawn colour, and Default comes from the theme, so it's done in the feature: `contrast(background: Color, text: Color): Double`, the WCAG formula, moves from the tests into `TilePalette.kt`, and the tests use the same function.

### Palette
| Colour | Hex | Text | Contrast |
|---|---|---|---|
| Yellow | `#FFD60A` | black | 14.9:1 |
| Sky | `#7CC4FA` | black | 11.1:1 |
| Silver | `#C9CED6` | black | 13.3:1 |

The existing 8 keep white text. The palette test's rule becomes: **each colour's default text is at least 4.5:1**, and the colour is never green or red.

### Tests
| Where | Covers |
|---|---|
| Domain JVM | **AC-20**: the default text for every colour. `tileText()` with and without a choice. **AC-21**: with Automatic, changing the colour changes the text. `UpdateTrackDetails` saves the text colour in the same single write. |
| `:core:data` JVM | `TrackEntity`: the text colour round-trips, `null` stays Automatic, and an unknown name reads as Automatic. |
| `:feature:library` JVM | The palette test, now with each colour's default text (**AC-20**, **AC-23**). `contrast()`: known values (white on black is 21:1). The warning appears exactly when the pairing is below 4.5:1, such as Black on Blue, and not for any default (**AC-22**). ViewModel: picking a text colour is a change, it's saved, and it survives in `SavedStateHandle`. |
| **Device tests** | **AC-25**: `MigrationTestHelper` creates a version 1 database with a track, migrates it to version 2, validates it against `2.json`, and reads the track back with every field intact and Automatic text. Version 2 also matches its exported schema. The DAO's update writes the text colour. |
| **Manual, on the tablet** | The three bright colours with black text, in both editions. Switching White and Black, the warning, TalkBack names, and that the library survives the update from version 1. |

### Risks
| Risk | Mitigation |
|---|---|
| **The first migration runs on your tablet's real library** (about 200 test tracks). | The migration device test runs first, in a test database. The update is installed over the existing app, so the real migration is checked too. |
| Yellow tiles look like Lite's highlighted tile in spec 006. | Recorded against spec 006: active and cued tiles are marked with more than a fill colour (spec 003, Q6). |
| Room's auto-migration behaves unexpectedly. | The `MigrationTestHelper` test proves it. If it fails, the plan falls back to a hand-written `Migration(1, 2)` (`ALTER TABLE tracks ADD COLUMN text_colour TEXT`). |

### ADRs
- **ADR-0006** gets one line: the first schema change uses a Room auto-migration, with a `MigrationTestHelper` test for each version step. No new ADR.

