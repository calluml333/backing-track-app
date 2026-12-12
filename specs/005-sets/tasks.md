# 005 – Sets: tasks

Status: Approved (2026-12-11)
Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md) · ADR: 0009 (written in T3)

**Rules for every task:**
- Work on `feature/005-sets`, and check the branch before committing, because Android Studio shares this folder.
- Make one commit per task, starting with its ID (`005-T2: …`), only when green, and push it straight away.
- Green means `docker compose run --rm build`, `test` and `lint` pass. Also run `scripts/verify-guardrails.sh` for a task that adds a module or touches build logic or a guard rail (T1).
- Tests are named after the behaviour, in backticks. JUnit 5 and Kotest for JVM tests, Turbine for Flows. Device tests are JUnit 4.
- Merge only through the PR, after T7's sign-off and your approval.

The shared look moves first, while nothing new depends on it. Then come the rules, the storage, the screens, Next and Previous with the app's navigation, and the tablet.

## Tasks

- [x] **T1: The design system module.**
  - A new `:core:designsystem` module (namespace `com.jetoh.trackdeck.core.designsystem`), depending on `:core:domain` and Compose.
  - It takes `tileColour` and the file-problem flag from `:feature:library`, and `PlaybackColours` from `:feature:player`, moved unchanged.
  - A new `TrackRowContent`: the tile, title, note, flag and length, with an optional position number. The library's rows use it.
  - `area:designsystem` goes into `.github/labeler.yml` and `.github/labels.yml`, then `sync-labels.sh`. CLAUDE.md's architecture table gains a row.

  *Tests:* the palette and contrast tests move with the code. Every existing test and preview passes unchanged.
  *Done when:* green, `verify-guardrails.sh` passes (`verify-areas.sh` included), and the library and player bar look the same in the previews. *(No AC: the spec's shared-look line)*
  *Result:* green; `verify-guardrails.sh` 37 passed. `TilePaletteTest` moved with the palette; the colour-name test stayed in the library as `TileColourNamesTest`, because the names' strings belong to the edit screen.
  - Moved unchanged, now public: the palette and contrast functions, `PlaybackColours`, the file flag (`flagText`, `FileFlag`), its icon, and its two strings (renamed `flag_file_missing` and `flag_file_damaged`). The library's rows draw through the new `TrackRowContent`.
  - The module uses the `jetoh.android.feature` convention, as planned. That also brings Hilt and the ViewModel libraries it doesn't use; a Compose-only convention can come later if they get in the way.
  - The previews can't be looked at in Docker, so "they look the same" is checked on the tablet in T6.

- [x] **T2: Set rules in the domain.**
  In a new package, `com.jetoh.trackdeck.core.domain.sets`:
  - `SetId`, `TrackSet`, `SetEntry`, `SetDetail` (with `totalMs`) and `SetSummary`;
  - the `SetRepository` port, which extends `TrackUsage`;
  - `SetNames`, `ManageSets`, `ChooseSet` and `StepThroughSet`, as in the plan;
  - `Player.isMidSong()`.

  *Tests (against an in-memory fake repository):*
  - `SetNames`: blank refused; trimmed; duplicates found ignoring case; "(copy)", "(copy 2)", "(copy 3)";
  - `ManageSets`: create makes the set active; rename; duplicate copies the tracks in order; a taken name is refused; a repository error becomes `Failed`;
  - `ChooseSet`: refused while playing or paused; allowed when ready, stopped or empty;
  - `StepThroughSet`:
    - when idle, Next loads the next track and Previous the one before;
    - while playing, Next cues it, a second Next moves Up next on, and Previous moves it back;
    - flagged tracks are skipped, and their titles returned;
    - at either end nothing happens, and `canGoForward` or `canGoBack` is false;
    - with a loaded track outside the set, it starts from the top;
  - `SetDetail.totalMs` adds the lengths.

  *Done when:* green. *(AC-1 to AC-4, AC-7, AC-14, AC-17, AC-19 to AC-22: the rules)*
  *Result:* green. `SetNamesTest` 4, `ManageSetsTest` 6, `ChooseSetTest` 3, `StepThroughSetTest` 9 and `SetDetailTest` 1; `PlayerTest` unchanged and passing.
  - **Changes from the plan:**
    - `ChooseSet` and `StepThroughSet` depend on a small `PlaybackCursor` port (the loaded track, Up next, playing or paused, `tap`, `cancelUpNext`), which `Player` implements, rather than on `Player`. That keeps their tests free of an engine. `Player.isMidSong()` became `Cursor.midSong`.
    - The port has `all()` instead of `names()`, so renaming a set can ignore its own name, and no `find()`, which nothing needed.
  - **Previous back onto the playing song** drops Up next rather than tapping the song: a tap on it would change nothing.
  - **Outside the set,** a loaded track or none, both buttons go to the first playable track, as the spec says.
  - To stay inside detekt's limits, `Player`'s session state moved out of the class, unchanged.

- [x] **T3: Storing sets.**
  - `SetEntity`, `SetEntryEntity` and `ActiveSetEntity` with the keys, indexes and foreign keys from the plan; `SetDao`; and `RoomSetRepository`.
  - Schema version 3, with `AutoMigration(2, 3)`; `3.json` is exported and committed.
  - Hilt: `SetRepository` and `TrackUsage` are bound to `RoomSetRepository`, replacing the empty `TrackUsage`. The domain's set use cases are provided.
  - **ADR-0009** (sets, the active set, and the design system module), plus a line in ADR-0006 that deleting a track now removes it from its sets.

  *Tests:*
  - JVM: the entity mapping (names, the name key, positions);
  - device tests, run in T6:
    - create, rename and the unique name key;
    - add appends and skips members, and the primary key refuses a second copy;
    - remove, then restore, puts it back in its place;
    - duplicate copies entries, and the copies are independent;
    - deleting a set cascades to its entries and clears the active set, but keeps the tracks;
    - deleting a track removes it from every set;
    - the active set survives closing and reopening the database;
    - `MigrationTestHelper` 2 → 3 keeps the tracks.

  *Done when:* green, and the device tests compile. *(AC-4, AC-6 to AC-8, AC-10, AC-13, AC-16, AC-24)*
  *Result:* green; the device tests compile. `SetEntityTest` 1 on the JVM; `SetDaoDeviceTest` 8 and the 2 → 3 test in `TrackDatabaseSchemaDeviceTest` wait for T6.
  - **Change from the plan:** the DAO is split in two, `SetDao` (the sets and the active set) and `SetEntryDao` (the tracks in them), to stay within detekt's function limit. `RoomSetRepository` keeps one method for each of the port's, with a commented suppression.
  - The list of sets is sorted by name, ignoring case; its counts, totals and active flag come from one query.
  - `PlaybackModule` binds `PlaybackCursor` to `Player`, for `ChooseSet` and `StepThroughSet`.

- [x] **T4: The set screens.**
  In `:feature:sets`, replacing `ModulePlaceholder.kt`:
  - `SetScreen` with its empty state, `SetsScreen` with the name dialog and each set's menu, and `AddTracksScreen`;
  - `SetViewModel`, `SetsViewModel` and `AddTracksViewModel`;
  - remove with Undo; "Stop the track to change sets"; "Couldn't save the change";
  - the strings, the TalkBack names, and previews in `:app`.

  *Tests (ViewModels, against fakes):*
  - Set: rows numbered with total time; tapping a row loads it; remove then Undo; the empty state;
  - Sets: sorted, with counts, totals and "Active"; a refused choice gives the message; create and rename show errors inline; delete;
  - Add tracks: members ticked and disabled; adds in the ticked order; flagged tracks keep their flag.

  *Done when:* green. *(AC-1 to AC-6, AC-8, AC-9, AC-11, AC-12, AC-14, AC-17, AC-18)*
  *Result:* green. `SetViewModelTest` 5, `SetsViewModelTest` 8 and `AddTracksViewModelTest` 4; `EditSetTracksTest` 3 and a new `ManageSetsTest` case in the domain. Previews of all three screens are in `:app` (`SetsPreviews.kt`).
  - **Changes from the plan:**
    - **New set while a song plays or is paused.** AC-1 makes a new set active, but AC-17 says the active set can't change mid-song. `ManageSets.create` now asks the player: mid-song it makes the set but leaves it inactive (`SetChange.NotActive`), and the screen says "Stop the track to change sets". `ManageSets` takes the `PlaybackCursor` port for this.
    - **`EditSetTracks`** is a new domain use case for adding, removing and Undo, with the same "Couldn't save the change" handling as `ManageSets`, so the ViewModels hold no error handling.
    - **Add tracks works on the active set,** so `AddTracks` needs no set id. It's only reachable from the active set's screen, and the set can't change while the picker is open.
    - The back arrow (`ic_arrow_back`) is in `:core:designsystem`, because the library uses it too in T5.

- [x] **T5: Next, Previous and the app.**
  - The player bar gains Previous and Next (56 dp, named for TalkBack), driven by `StepThroughSet`. The skip message goes on the bar's own line.
  - `MainActivity`: the four screens (`Set`, `Sets`, `Library` and `AddTracks`), with back to the set screen, and the player bar at the bottom of every one. `LibraryRoute` gets a back arrow.
  - The README: using sets, and Next and Previous.

  *Tests:* Player VM: the buttons are enabled from `StepThroughSet`'s state, and the skip message is shown.
  *Done when:* green. *(AC-15, AC-19 to AC-23)*
  *Result:* green; every module's device tests compile. `PlayerViewModelTest` 4: the buttons follow `Steps`, both presses reach the set, a skipped track is named on the bar for 6 s, and the next clean move clears it.
  - **Changes from the plan:**
    - **Two more small ports, for testing the bar without a real player.** `PlayerViewModel` depends on `PlayerControls` (which `Player` implements) and `SetStepper` (which `StepThroughSet` implements), rather than on the classes.
    - **The skip message says why.** `Step.Moved` lists each `SkippedTrack` with its health, so the bar can say "file missing" or "file damaged".
    - **The navigation is in `TrackDeckScreens`** in `:app`'s `ui` package rather than in `MainActivity` itself. A fifth state, `NEW_SET`, opens the sets screen with the name dialog, for **New set** on the empty main screen.
  - Previous sits left of Play/Pause and Next right of Stop, both 56 dp, named "Previous track" and "Next track". The media buttons are unchanged (AC-23).

- [x] **T6: On the tablet.**
  1. Back up both editions' databases. Update both editions in place, so the library migrates, and compare the tracks with the backup.
  2. **Device tests:** all pass.
  3. **Manual checks, both editions:**
     - create, rename, duplicate and delete sets, including duplicate and blank names;
     - add tracks, including flagged ones; remove one, and Undo;
     - the total time; restart, and the same set is active;
     - switching sets refused mid-song, and allowed when stopped; editing the set mid-song leaves the music alone;
     - Next and Previous between songs and during a song, skipping a flagged track, at the ends; `adb` MEDIA_NEXT does nothing;
     - deleting a track that's in two sets;
     - a 200-track set scrolls smoothly;
     - the library and player bar look unchanged after T1.
  4. Screenshots in `screenshots/`, and TalkBack's text from the accessibility tree.

  *Done when:* every check passes, and the results are recorded here. *(AC-1 to AC-24 on the device)*
  *Result (2026-12-12, Galaxy Tab A11, SM-X130, Android 16):* every check passes, after three fixes found here. 28 screenshots, the accessibility tree of the set screen, and the files listed below are in `screenshots/`.
  1. **Update in place:** both editions were backed up, updated over the old build and opened. The database went from version 2 to 3 with the three new tables. Every field of Lite's 202 tracks and Pro's 3 is unchanged.
  2. **Device tests:** 37 of 37 pass: `Media3AudioProbeDeviceTest` 11, `Media3PlaybackEngineDeviceTest` 8, `TrackDaoDeviceTest` 7, `TrackDatabaseSchemaDeviceTest` 3 (with 2 → 3) and `SetDaoDeviceTest` 8. `SetDaoDeviceTest` first failed to start because some tests returned a value; JUnit 4 needs `runBlocking<Unit>`, as found in spec 004.
  3. **Manual checks, Lite** (screenshots 01–23):
     - new set, blank and taken names (" friday ", "FRIDAY" on rename), rename, duplicate and delete;
     - adding tracks in ticked order, with a missing and a damaged track (made by removing and changing two test files, restored afterwards); members ticked and disabled;
     - remove and Undo; restart keeps the active set, with nothing loaded;
     - switching refused while playing and paused, allowed when stopped or only loaded, with the track kept loaded;
     - renaming, adding and removing (the playing track too) mid-song never touched the music;
     - Next and Previous loading between songs, cueing Up next during a song, back onto the playing song clearing Up next, both ends disabled, starting from the top for a track outside the set, and skipping both flagged tracks with their messages;
     - `adb` MEDIA_NEXT and MEDIA_PREVIOUS change nothing, and the media session offers only play, pause and seek (actions 642);
     - deleting a track in two sets names both and removes it from both;
     - the library and player bar look as before T1, with the new back arrow.
  4. **Pro:** opens on "No set chosen" in violet; new set, add tracks, Next mid-song cues, switching refused mid-song and allowed after Stop (screenshot 24).
  5. **A 201-track set** (made by adding a set to the database directly): 1 janky frame in 1758 with 12 machine flings each way, 90th percentile 24 ms, against the library's 36 ms. A slight stutter on the very first pass is the debug build compiling Compose on first use; it was smooth afterwards.
  6. **TalkBack:** each set row reads as one line, such as "4, Track 005, 0:01, File missing", and its ⊖ as "Remove “Track 005” from the set" (`talkback-set-screen.xml`).

  **Fixed here:**
  - **Stale Undo.** Removing tracks quickly queued "Removed …" messages that showed later on another set, and Undo on an old one could restore the wrong track. Undo is now one offer in the set screen's state: only the latest removal, never on another set, dropped when the screen is left or the message ends. The other messages show newest-first. Tests in `SetViewModelTest`.
  - **Opening the active set mid-song** was refused with "Stop the track to change sets". Choosing the set that's already active now always succeeds and writes nothing (`ChooseSetTest`).
  - **The player bar's title** was cut to "TrackDeck…" in portrait, with four buttons. Narrower than 840 dp, the title now has its own line above the buttons (screenshots 25 and 27, portrait and landscape). The empty set's message is centred (26), and TalkBack reads "1, …" rather than "1., …".

- [x] **T7: PR, sign-off and merge.**
  The PR is labelled `spec:005`, `type:feature` and `edition:shared`, with all checks green. Fill in the checklist below, set the spec to Implemented, and merge after your approval.
  *Result (2026-12-12):* PR calluml333/trackdeck#8, with all checks green. Signed off and merge approved on 2026-12-12. AC-1 now records that a new set made mid-song isn't made active.
  *Extra, asked for at sign-off (2026-12-12):* set names and track titles start each word with a capital by default. The New set and Rename dialogs and the track's Title field ask the keyboard for word capitals (`KeyboardCapitalization.Words`); the performer can still type lower case, and imported titles are left as they are. On the tablet, the field's input type is `0xa001` (text, word capitals, autocorrect). The note stays as typed.

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 New set | T2, T4, T6 | Yes: shots 02–05 |
| AC-2 Rename | T2, T4, T6 | Yes: shots 07, 08 |
| AC-3 Duplicate | T2, T3, T6 | Yes: shot 09; `SetDaoDeviceTest` |
| AC-4 Delete a set | T2, T3, T4, T6 | Yes: shot 10 |
| AC-5 Sets list | T4, T6 | Yes: shot 06 |
| AC-6 Add tracks | T3, T4, T6 | Yes: shots 12, 13 |
| AC-7 Once per set | T2, T3 | Yes: shot 13; `SetDaoDeviceTest` |
| AC-8 Remove with Undo | T3, T4, T6 | Yes: shot 14; fixed in T6 |
| AC-9 Flagged tracks in sets | T4, T6 | Yes: shots 12, 20 |
| AC-10 Deleting a track in sets | T3, T6 | Yes: shot 22 |
| AC-11 Main screen shows the set | T4, T6 | Yes: shot 12 |
| AC-12 No active set | T4, T6 | Yes: shots 01, 24 |
| AC-13 Remembered across restarts | T3, T6 | Yes: shot 15 |
| AC-14 Total time | T2, T4, T6 | Yes: shots 12, 14 |
| AC-15 Library reachable | T5, T6 | Yes: shot 23 |
| AC-16 Saved straight away | T3, T6 | Yes: shot 15; `SetDaoDeviceTest` |
| AC-17 No switching mid-song | T2, T4, T6 | Yes: shot 16; fixed in T6 |
| AC-18 Edits don't touch playback | T4, T6 | Yes: T6 step 7 |
| AC-19 Previous and Next buttons | T5, T6 | Yes: shots 17–19, 25, 27 |
| AC-20 Next loads when idle | T2, T6 | Yes: shot 18 |
| AC-21 Next cues while playing | T2, T6 | Yes: shot 19 |
| AC-22 Skipping and the ends | T2, T5, T6 | Yes: shots 17, 18, 20 |
| AC-23 Media buttons unchanged | T6 | Yes: shot 21 |
| AC-24 Schema 3 migration | T3, T6 | Yes: T6 step 1; `TrackDatabaseSchemaDeviceTest` |
