# 003 – Track metadata: tasks

Status: Approved (2026-12-11)
Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md) · ADR: [0006](../../docs/adr/0006-track-storage-and-import.md)

**Rules for every task:**
- Work on `feature/003-track-metadata`, and check the branch before committing, because Android Studio shares this folder.
- Make one commit per task, starting with its ID (`003-T3: …`), only when green, and push it straight away.
- Green means `docker compose run --rm build`, `test` and `lint` pass. Also run `scripts/verify-guardrails.sh` for any task that touches build logic or a guard rail.
- Tests are named after the behaviour, in backticks. JUnit 5 and Kotest for JVM tests, Turbine for Flows.
- Merge only through the PR, after T9's sign-off and your approval.

The domain comes first, because it carries the rules and most of the tests. Then the adapters, the screen, and the device checks.

## Tasks

- [x] **T1: Domain text rules and the palette.**
  In `com.jetoh.trackdeck.core.domain.library`:
  - `TileColour` gains `BLUE, CYAN, INDIGO, PURPLE, PINK, BROWN, SLATE`, after `DEFAULT`;
  - `TrackText.kt`: `cleanTitle`, `cleanNote`, `MAX_TITLE_LENGTH = 100` and `MAX_NOTE_LENGTH = 200`;
  - `formatFileSize(bytes)` next to `formatDuration`, without `String.format`.

  *Tests:*
  - titles: blank, spaces only, leading and trailing spaces, line breaks become spaces, over 100 characters is cut, emoji and accents kept;
  - notes: blank and spaces-only are no note, line breaks, over 200 characters is cut;
  - file sizes: 0 B, 999 B, 850 KB, 4.2 MB, 1.1 GB, and the boundaries between units;
  - `DEFAULT` is still the first colour.

  *Done when:* green. *(AC-3, AC-5, AC-9, and AC-1's details)*
  *Result:* done, 33 new tests (18 for text, 15 for sizes). Cutting never splits an emoji, and a cut that ends in a space drops the space. `formatFileSize` uses decimal units (1 KB = 1000 B), as Android does, and moves up a unit when rounding reaches 1000 (999,500 B is "1.0 MB"). **Moved forward from T4:** the colour values in `TilePalette.kt`, because adding the enum entries makes the library's colour `when` incomplete, which doesn't compile. `DEFAULT` still comes from the theme. T4 keeps the palette's tests and the colour names.

- [x] **T2: Ports and use cases for saving and deleting.**
  - `TrackRepository` gains `find`, `updateDetails` and `delete`. `TrackFileStore` gains `delete`. New port: `TrackUsage`.
  - The spec 002 fakes get the new methods, each able to fail on request.
  - `UpdateTrackDetails` and `DeleteTrack`, as the plan describes.

  *Tests:*
  - saving writes title, colour and note together; an invalid title writes nothing; a missing track is `NotFound` (AC-11, AC-3);
  - a rename re-sorts the library (AC-2);
  - deleting removes the row, then the file (AC-15); a file that's missing or fails to delete still deletes the track (AC-16, AC-17);
  - a simulated crash between the row and the file: `CleanUpTrackFiles` removes the leftover file at the next start (AC-16);
  - the delete confirmation's sets come from `TrackUsage` (AC-14);
  - after a delete, `ImportTracks` imports the same file again without a duplicate question (AC-18).

  *Done when:* green. *(AC-2, AC-3, AC-11, AC-14 to AC-18)*
  *Result:* done, 14 new tests. **Moved forward from T3:** the Room and file implementations of the new port methods (`TrackDao.find`, `updateDetails`, `deleteById`, a `@Transaction` `delete` that returns the removed row, and `FileTrackStore.delete`), because Kotlin won't compile the adapters without them. T3 keeps their tests, `TrackUsage`'s adapter, the Hilt wiring and the ADR. The fakes' edit and delete steps fail through a separate `EditStep` list, so the import tests' "a failure at any step" still covers only import steps. `DeleteTrack` reuses import's best-effort helper for the file, now `internal`.

- [x] **T3: Adapters.**
  - `TrackDao`: find by id, update title, colour and note in one `UPDATE`, delete by id. `RoomTrackRepository` implements the new methods.
  - `FileTrackStore.delete` with `Files.deleteIfExists`.
  - `NoSetsYet` implements `TrackUsage`, bound in `DataBindings`. Hilt provides `UpdateTrackDetails` and `DeleteTrack`.
  - **ADR-0006:** add the *Deleting a track* section.

  *Tests:*
  - `FileTrackStore`: delete removes the file, a missing file is fine, other files are untouched;
  - device tests, added to `TrackDaoDeviceTest` and run in T8: find, update (all three fields), delete, and an unknown colour name reads as Default;
  - **the schema is unchanged:** after the build, `git diff --exit-code core/data/schemas/` is clean (AC-19).

  *Done when:* green, and the schema diff is clean. *(AC-8, AC-15, AC-16, AC-19)*
  *Result:* done. 2 new `FileTrackStore` tests, and 4 new DAO device tests to run in T8 (find, update all three fields and nothing else, delete returning the row, every palette colour by name plus an unknown name reading as Default). `TrackUsage` is a one-line Hilt provider returning an empty list, rather than a `NoSetsYet` class. The use-case providers moved to their own Hilt object, `LibraryUseCases`, because `DataModule` passed detekt's function limit. ADR-0006 has its *Deleting a track* section. After the build, `git diff --exit-code core/data/schemas/` is clean: schema version 1 is unchanged (AC-19).

- [x] **T4: Library list changes.**
  - `TrackRow` gains `note`. The row shows the note on one line under the title, with "…" (AC-10).
  - Rows are clickable, with the TalkBack action "Edit". The row description becomes "title, duration[, note][, flag]".
  - `TilePalette.kt`: the 7 named colours from the plan. `DEFAULT` stays the theme's `primaryContainer`. Each colour has a name string.

  *Tests:*
  - `LibraryViewModel`: the note reaches the row; no note gives `null`;
  - **palette test** in `:feature:library`: white text on each named colour is at least 4.5:1; no colour has a green hue (90°–165°) or a saturated red one (within 20° of red with saturation over 40%); every colour has a name; the 7 named colours are all different (AC-6, AC-7).

  *Done when:* green. *(AC-6, AC-7, AC-10)*
  *Result:* done, 18 new tests: 17 for the palette (contrast and hue for each of the 7 colours, distinct shades, distinct names) and 1 for notes in rows. The colour values had already moved to T1. Rows are clickable, and TalkBack announces the action as "Edit". `LibraryScreen` takes an `onOpenTrack` callback, which does nothing until T6 wires the edit screen. TalkBack's row text is now built by joining title, duration, note and flag with commas, replacing the two fixed-format strings.

- [x] **T5: Edit screen ViewModel.**
  `EditTrackViewModel`, as the plan describes: loads the track and its health, holds the draft in `SavedStateHandle`, and exposes `EditTrackUiState` and one-off events.

  *Tests* (fakes, Turbine):
  - the screen opens with the track's title, colour, note and details, and its health flag (AC-1, AC-17);
  - `canSave` is false while the title is blank, and true once something valid has changed (AC-3);
  - `hasChanges` drives Cancel: without changes it closes, with changes it asks (AC-11);
  - Save sends `Saved`; a failing save sends `SaveFailed` and keeps the draft (AC-12);
  - the draft comes back from `SavedStateHandle` (rotation, process death);
  - Delete asks first, carrying the sets; confirming sends `Deleted(title)` (AC-13, AC-14).

  *Done when:* green. *(AC-1, AC-3, AC-11 to AC-14, AC-17)*
  *Result:* done, 17 tests. `hasChanges` compares the *cleaned* title and note, so spaces alone don't count as a change, and don't trigger "Discard changes?". Typing stops at 100 and 200 characters. Each dialog is answered with one call (`answerDiscard(discard)`, `answerDelete(delete)`), the same way `resolveDuplicates(importAnyway)` works, and the draft is kept by a small `DraftStore`, keyed by the track, so a draft for one track is never restored on another. These changes keep the ViewModel within detekt's function limit. A save or delete that throws is shown as one message, "Couldn't save the changes" or "Couldn't delete the track", with the edits kept.

- [x] **T6: Edit screen UI.**
  - `EditTrackScreen` as a full-screen dialog: top bar with Cancel and Save; the preview tile; title, colour swatches (48 dp, tick, TalkBack name and "selected"), note with a counter; read-only details; **Delete track**, outlined, not red.
  - The **Discard changes?** and **Delete "…"?** dialogs. A snackbar in the library after a delete.
  - The library route opens the screen for a tapped row, keeping its id with `rememberSaveable`.
  - Icons: a tick and a bin, as vector drawables. Strings in `strings.xml`, with plurals for the set count.
  - Previews in `:app` for both editions: a plain track, a flagged one, and the delete confirmation.

  *Tests:* green, including lint's accessibility checks. The behaviour is in T5's tests. The look is checked on the device in T8.
  *Done when:* green. *(AC-1, AC-5, AC-7, AC-9, AC-11, AC-13)*
  *Result:* done. The screen is split into `EditTrackScreen.kt` (route and layout), `EditTrackFields.kt` (tile preview, fields, swatches, details, Delete) and `EditTrackDialogs.kt`, to stay within detekt's limits. Swatches are 48 dp radio buttons, announced as "Blue, selected". Strings are read with `LocalResources`, as lint requires. **A bug found while wiring it, and fixed:** a ViewModel keyed per track stays alive with the activity, so reopening a track after saving showed stale state. Now one ViewModel serves the edit screen, `open()` always reloads the track, the draft is cleared when the screen closes (save, discard or delete), and the state carries its track id, so another track's state is never drawn, even for a frame. 2 new ViewModel tests cover it (19 in all). Previews in `:app`: the library with colours and notes, plus edit screens for Lite, Pro (flagged, blank title) and the delete confirmation.

- [x] **T7: Docs.**
  - README *Using the app*: editing, colours, notes and deleting.
  - `specs/README.md`: the status.
  - `CLAUDE.md`, only if this spec turns up a new gotcha.

  *Done when:* green. *(supports all)*
  *Result:* done. README *Using the app* covers editing, the colours, notes and deleting, and drops the old "clear the app's storage" workaround. `specs/README.md` shows the status. No new gotcha for `CLAUDE.md`: the two lint and detekt findings (`LocalResources`, file names matching their single class) are reported clearly by the tools themselves.

- [x] **T8: On the tablet.** ⏸
  1. **Device tests** from the dev container over Wi-Fi: all of `:core:data` and `:core:playback` pass, including T3's new DAO tests.
  2. **Manual checks**, on both editions:
     - tap a track: the edit screen shows its details (AC-1);
     - rename it, and see the list re-sort (AC-2); try a blank title (AC-3);
     - **every colour**, side by side in both editions, looking for anything that reads as green, red or the edition's amber or violet (AC-5, AC-6);
     - TalkBack on the swatches and on a row with a note (AC-7, AC-10);
     - a long note in the list (AC-10);
     - Cancel with and without changes; rotate with unsaved edits (AC-11);
     - delete a track, and check with `adb shell run-as` that its private file is gone (AC-13, AC-15);
     - delete a flagged track (AC-17);
     - re-import the deleted file (AC-18).
  3. Screenshots in `specs/003-track-metadata/screenshots/`.

  *Done when:* every check passes, and the results are recorded here. *(AC-1 to AC-18 on the device)*
  *Result:* done on the Galaxy Tab, 2026-12-11, both editions updated in place (ADR-0007), keeping the library.
  1. **Device tests:** 19 of 19 pass: 8 for Room (including T3's find, update, delete and colour-by-name tests) and 11 for the probe.
  2. **Manual checks**, all passed:
     - the edit screen shows a track's details; renaming re-sorts the list; a blank title disables Save with "Enter a title";
     - notes show under the title, cut short with "…";
     - Cancel with and without changes, and rotation with unsaved edits;
     - TalkBack's text, read from the accessibility tree: "Track 003, 0:01, File missing";
     - deleting Track 002 removed its private copy (199 left, none with its contents); deleting Track 003, flagged "File missing" after its copy was removed over `adb`, worked; both re-imported with no duplicate question (AC-18).
  3. **Palette change, from the check:** Blue (`#1E5AA8`) and Indigo (`#3949AB`) looked too alike. The darker one stays, named **Blue**, and **Orange** (`#B34700`) takes the free place (`14ce0c5`). Bright yellow was left out for now: white text on it is unreadable. That led to **Amendment A** (tile text colour), below.
  4. Screenshot: [`screenshots/library-after-reimport-lite.png`](screenshots/library-after-reimport-lite.png).

- [ ] **T9: PR, sign-off and merge.** ⏸
  - Open the PR with `spec:003`, `type:feature` and `edition:shared`.
  - All five checks green.
  - Fill in the acceptance checklist, set the spec to Implemented, and merge **only with your approval**.

  *Done when:* every AC is met, you sign off, and the PR is merged.

---

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Tap opens the edit screen | T5, T6, T8 | |
| AC-2 Rename re-sorts | T2, T8 | |
| AC-3 Title rules | T1, T2, T5, T8 | |
| AC-4 Original name kept | T5, T8 | |
| AC-5 Palette of 8 | T1, T6, T8 | |
| AC-6 Contrast; never green or red | T4, T8 | |
| AC-7 Not colour alone; 48 dp | T4, T6, T8 | |
| AC-8 Stored by name; unknown is Default | T3 | |
| AC-9 Note rules | T1, T6 | |
| AC-10 Note in the list | T4, T8 | |
| AC-11 Save and Cancel; Discard | T2, T5, T8 | |
| AC-12 Off the main thread; failed save | T5 | |
| AC-13 Delete confirmation | T5, T6, T8 | |
| AC-14 Sets listed | T2, T5 | |
| AC-15 File removed | T2, T3, T8 | |
| AC-16 Crash-safe delete | T2 | |
| AC-17 Flagged tracks | T2, T5, T8 | |
| AC-18 Re-import after delete | T2, T8 | |
| AC-19 No schema change | T3 | |
