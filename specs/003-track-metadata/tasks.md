# 003 – Track metadata: tasks

Status: Approved (T1–T9, 2026-12-11). **Amendment A** tasks (T10–T12) approved 2026-12-11.
Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md) · ADR: [0006](../../docs/adr/0006-track-storage-and-import.md)

**Rules for every task:**
- Work on `feature/003-track-metadata`, and check the branch before committing, because Android Studio shares this folder.
- Make one commit per task, starting with its ID (`003-T3: …`), only when green, and push it straight away.
- Green means `docker compose run --rm build`, `test` and `lint` pass. Also run `scripts/verify-guardrails.sh` for any task that touches build logic or a guard rail.
- Tests are named after the behaviour, in backticks. JUnit 5 and Kotest for JVM tests, Turbine for Flows.
- Merge only through the PR, after T9's sign-off and your approval. **T9 runs last, after Amendment A's T10–T12.**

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

### Amendment A: tile text colour (AC-20 to AC-26)

- [x] **T10: Text colour in the domain and the database (schema version 2).**
  These go together, because the repository's new parameter needs the new column to compile.
  - Domain: `TileColour` gains `YELLOW, SKY, SILVER` after `SLATE`; `TileText { WHITE, BLACK }`; `Track.textColour: TileText? = null`; `TileColour.defaultText`; `Track.tileText()`.
  - `TrackRepository.updateDetails` and `UpdateTrackDetails` take `textColour`. The fakes follow.
  - Room: `TrackEntity.textColour` (`text_colour`, nullable); the DAO's `UPDATE` sets all four fields; `TrackDatabase` version 2 with `AutoMigration(1, 2)`; `2.json` exported and committed, `1.json` untouched.
  - The palette's three new colours in `TilePalette.kt`, with names, so the app still compiles.
  - **ADR-0006:** the migration line.

  *Tests:*
  - domain: the default text of every colour (black on the three bright ones, white on the rest); `tileText()` with and without a choice; with Automatic, changing the colour changes the text; a save writes the text colour in the same single write (AC-20, AC-21);
  - `TrackEntity`: the text colour round-trips; `null` stays Automatic; an unknown name reads as Automatic;
  - device tests, run in T12: **migration 1 → 2** with `MigrationTestHelper` (a version 1 track survives with every field, and Automatic text); version 2 matches `2.json`; the DAO update writes the text colour (AC-25).

  *Done when:* green, `git diff core/data/schemas/…/1.json` is empty, and `2.json` is committed. *(AC-20, AC-21, AC-23, AC-25)*
  *Result:* green. `1.json` unchanged, `2.json` exported with `text_colour`. Room's auto-migration compiled first time; the migration device test runs in T12. Two plan details: the palette test switched to each colour's default text here, not in T11, because the bright colours would fail the white-text rule; and `TrackTextTest`'s palette size moved from 8 to 11. Until T11, saving writes Automatic text.

- [x] **T11: Text colour on the edit screen.**
  - `TrackDraft.text`, saved by `DraftStore`, and part of `hasChanges`.
  - The text chooser: *Automatic (black or white)*, *White*, *Black*, as a radio group, 48 dp, named for TalkBack.
  - The preview tile draws its title in the resolved text colour.
  - `contrast(background, text)` moves into `TilePalette.kt`. The warning "Hard to read on stage", with the icon, shows below 4.5:1 and doesn't block Save.
  - Previews: a bright colour with black text, and a warning case.

  *Tests:*
  - palette: each colour's **default** text is at least 4.5:1; still no green or red; 11 colours, all named;
  - `contrast()`: white on black is 21:1, and white on white is 1:1;
  - the warning shows for Black on Blue and White on Yellow, and never for a default pairing;
  - ViewModel: choosing a text colour is a change; it's saved; it survives in `SavedStateHandle`.

  *Done when:* green. *(AC-21, AC-22, AC-24, AC-26)*
  *Result:* green. The chooser and warning live in a new `EditTrackText.kt`; the warning reuses the file-problem triangle, never red. `editDraft` moved out of the ViewModel to stay within detekt's function limit. The palette test now uses the app's own `contrast()`.

- [x] **T12: On the tablet, again.** ⏸
  1. Install the update over the current apps, so the **real migration** runs on the library of about 200 tracks: every track is still there with its title, colour and note.
  2. Device tests: all pass, including the new migration test.
  3. Manual, both editions: Yellow, Sky and Silver with black text; switching White and Black; the warning; TalkBack's text, read from the accessibility tree.
  4. Screenshots in `screenshots/`.

  *Done when:* every check passes, and the results are recorded here. *(AC-20 to AC-26 on the device)*
  *Result:* done on the Galaxy Tab, 2026-12-11.
  1. **Real migration:** both databases were backed up over `adb`, then the update was installed in place. Lite went from version 1 to 2 with all 200 tracks and Pro with its 1, every field identical to the backup, all with Automatic text.
  2. **Device tests:** 20 of 20 pass: 9 for Room, including `migratingFromOneToTwoKeepsEveryTrackWithAutomaticText`, and 11 for the probe.
  3. **Manual checks**, all passed in both editions: Yellow, Sky and Silver with black text and a black tick; "Automatic (black/white)"; the warning for White on Yellow and Black on Blue, with Save still working; Automatic following a colour change; saving, Cancel asking, and rotation; the bright colours distinct from each other and from Lite's amber.
  4. **TalkBack's text**, from the accessibility tree: "Silver, selected", the White option selected under "Text colour", and "Hard to read on stage".
  5. Screenshot: [`screenshots/edit-hard-to-read-warning.png`](screenshots/edit-hard-to-read-warning.png).

---

- [x] **T9: PR, sign-off and merge.** ⏸
  *Result:* PR #6, all checks green; acceptance checklist filled in; spec signed off 2026-12-11; merged after your approval, once the checks on the sign-off commit passed (`2a15dc6`). Auto-merge couldn't be used: it's turned off in the repository's settings.
  - Open the PR with `spec:003`, `type:feature` and `edition:shared`.
  - All five checks green.
  - Fill in the acceptance checklist, set the spec to Implemented, and merge **only with your approval**.

  *Done when:* every AC is met, you sign off, and the PR is merged.

---

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Tap opens the edit screen | T5, T6, T8 || ✅ |
| AC-2 Rename re-sorts | T2, T8 || ✅ |
| AC-3 Title rules | T1, T2, T5, T8 || ✅ |
| AC-4 Original name kept | T5, T8 || ✅ |
| AC-5 Palette (8, now 11) | T1, T6, T8 || ✅ Now 11 colours (T8 change, Amendment A) |
| AC-6 Contrast; never green or red | T4, T8 || ✅ |
| AC-7 Not colour alone; 48 dp | T4, T6, T8 || ✅ |
| AC-8 Stored by name; unknown is Default | T3 || ✅ |
| AC-9 Note rules | T1, T6 || ✅ |
| AC-10 Note in the list | T4, T8 || ✅ |
| AC-11 Save and Cancel; Discard | T2, T5, T8 || ✅ |
| AC-12 Off the main thread; failed save | T5 || ✅ |
| AC-13 Delete confirmation | T5, T6, T8 || ✅ |
| AC-14 Sets listed | T2, T5 || ✅ In unit tests. Real sets come with spec 005; until then none are listed |
| AC-15 File removed | T2, T3, T8 || ✅ |
| AC-16 Crash-safe delete | T2 || ✅ |
| AC-17 Flagged tracks | T2, T5, T8 || ✅ |
| AC-18 Re-import after delete | T2, T8 || ✅ |
| AC-19 ~~No schema change~~ Schema v2 (Amendment A) | T3, T10 || ✅ Version 2, as amended |
| AC-20 Default text per colour | T10, T11 || ✅ |
| AC-21 Automatic, White or Black | T10, T11, T12 || ✅ |
| AC-22 Hard-to-read warning | T11, T12 || ✅ |
| AC-23 Yellow, Sky, Silver | T10, T11, T12 || ✅ |
| AC-24 Text shows on tiles | T11, T12 || ✅ On the preview tile. The grid follows in spec 006 |
| AC-25 Migration 1 → 2 | T10, T12 || ✅ |
| AC-26 TalkBack names | T11, T12 || ✅ |
