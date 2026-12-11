# 005 – Sets: plan

Status: Approved (2026-12-11)
Spec: [spec.md](spec.md) (approved 2026-12-11)

## Approach
- **The rules live in the domain** (ADR-0006): set names, duplicating, choosing the active set, and Next and Previous. They're tested on the JVM against fakes. Room stores sets in `:core:data`, behind a new `SetRepository` port.
- **Next and Previous reuse the player's tap** (spec 004). Tapping a track already means "load it, or make it Up next if a song is playing". Next works out which track comes next, skipping flagged ones, and taps it. So Next can never interrupt a song: that rule is already proven in `Player`.
- **The set screens go in `:feature:sets`**, the module that's been waiting as a placeholder since spec 000. `:app` wires the screens together and keeps the player bar on every screen.
- **A new `:core:designsystem` module.** The set screens need the tile colours and the same track row as the library. Feature modules can't depend on each other, and CLAUDE.md says to add `:core:designsystem` once a second module needs the shared look. That moment is now. **This is a change to the approved spec, which doesn't mention it, so approving this plan adds one line to its summary** (see *Change to the spec*).
- **Room schema version 3** adds two tables and a one-row table for the active set. It's an auto-migration, because it only adds tables, with a `MigrationTestHelper` device test (NFR-6).

## Domain (`com.jetoh.trackdeck.core.domain.sets`)
```kotlin
@JvmInline value class SetId(val value: String)

data class TrackSet(val id: SetId, val name: String, val createdAt: Instant, val updatedAt: Instant)

/** One row of a set: the track, in order. `position` orders; the number shown is the row's index + 1. */
data class SetEntry(val track: Track, val position: Int)

/** A set with its tracks in order, for the main screen. */
data class SetDetail(val set: TrackSet, val entries: List<SetEntry>) {
    val totalMs: Long  // sum of the tracks' lengths (AC-14)
}

/** For the sets list (AC-5). */
data class SetSummary(val set: TrackSet, val trackCount: Int, val totalMs: Long, val active: Boolean)

interface SetRepository : TrackUsage {             // TrackUsage: spec 003's hook for deleting a track (AC-10)
    fun observeSummaries(): Flow<List<SetSummary>>
    fun observeActive(): Flow<SetDetail?>          // the active set, live; null when none (AC-11, AC-12)
    suspend fun names(): List<String>
    suspend fun create(set: TrackSet)
    suspend fun rename(id: SetId, name: String, at: Instant)
    suspend fun duplicate(from: SetId, to: TrackSet) // copies the entries in one transaction (AC-3)
    suspend fun delete(id: SetId)                  // entries go with it; tracks don't (AC-4)
    suspend fun addTracks(id: SetId, tracks: List<TrackId>)  // to the end, skipping ones already there (AC-6, AC-7)
    suspend fun removeTrack(id: SetId, track: TrackId): Int? // returns the position, for Undo (AC-8)
    suspend fun restoreTrack(id: SetId, track: TrackId, position: Int)
    suspend fun setActive(id: SetId?)              // remembered across restarts (AC-13)
}
```
- **`SetNames`** (pure): trims, refuses blank names, and compares names ignoring case and the spaces at either end (AC-1, AC-2). Its `copyName(name, taken)` gives "[name] (copy)", then "(copy 2)", "(copy 3)" and so on (AC-3).
- **`ManageSets(sets, ids, clock)`**: `create`, `rename`, `duplicate` and `delete`, each returning a result such as `Done`, `Blank`, `NameTaken(name)` or `Failed`. Creating a set also makes it active (AC-1).
- **`ChooseSet(sets, player)`**: returns `Refused` while the player is playing or paused, so the UI can say "Stop the track to change sets". Otherwise it sets the active set (AC-17).
- **`StepThroughSet(sets, health, player)`** for Next and Previous (AC-19 to AC-22):
  - **Where it starts:** Up next if there is one, otherwise the loaded track. If neither is in the active set, it starts before the first entry.
  - **Next** walks forward, skipping flagged tracks and collecting their titles for the "Skipped “…”" message, and taps the first playable track with `Player.tap`. **Previous** walks backwards in the same way.
  - `state: Flow<Steps>` gives `canGoBack` and `canGoForward` for disabling the buttons.
- **`Player`** gains `isMidSong()`, which is true while playing or paused, for `ChooseSet`. Otherwise it's unchanged: Next uses `tap`, so a playing song keeps playing.
- **`DeleteTrack`** is unchanged. Its `TrackUsage` now comes from `SetRepository`, and the database's foreign keys remove the track from its sets (AC-10).

## Data (`:core:data`, `com.jetoh.trackdeck.core.data.sets`)
| Table | Columns | Notes |
|---|---|---|
| `sets` | `id` PK, `name`, `name_key` **unique**, `created_at`, `updated_at` | `name_key` is the name trimmed and lowercased, so the database also refuses two "Friday" sets, as a backstop to `SetNames` (AC-1). |
| `set_entries` | `set_id` FK → `sets` **on delete cascade**, `track_id` FK → `tracks` **on delete cascade**, `position`; PK (`set_id`, `track_id`); index on `track_id` | The primary key makes "once per set" a database rule too (AC-7). The cascades handle deleting a set or a track (AC-4, AC-10). |
| `active_set` | `id` PK, always 0; `set_id` FK → `sets` **on delete set null** | One row. Deleting the active set leaves no set active (AC-4). |

- **Positions** are only an ordering. A new track gets the highest position + 1. Removing a track leaves a gap rather than renumbering, so Undo can put it back exactly where it was (AC-8), and every change touches one row. The number on screen comes from the row's place in the list. Spec 006's drag and drop renumbers when it reorders.
- **`RoomSetRepository`** implements `SetRepository`. Duplicating is one `@Transaction`. Every write runs on Room's own background executor (LIVE-5), and errors reach the domain as exceptions, which become `Failed` (spec edge cases: "Couldn't save the change").
- **Schema 3:** `AutoMigration(from = 2, to = 3)`, since it only adds tables. `3.json` is exported and committed. Room turns foreign keys on for its connections; a device test proves the cascades work.
- **Hilt:** `DataBindings` binds `SetRepository` and `TrackUsage` to `RoomSetRepository`. That replaces the empty `TrackUsage` stand-in from spec 003. A `SetUseCases` module provides `ManageSets`, `ChooseSet` and `StepThroughSet`.

## Design system (`:core:designsystem`, new)
- It holds what both features draw:
  - `tileColour`, moved from `:feature:library`'s `TilePalette.kt`;
  - the file-problem flag, moved too;
  - a `TrackRowContent` composable: the tile, title, note, flag and length;
  - `PlaybackColours`, moved from `:feature:player`, so green and red are defined once.
- It depends on `:core:domain` (for `TileColour` and `TrackHealth`) and on Compose. It's an Android library built with the `jetoh.android.feature` convention, but holds no screens or ViewModels. The theme stays in `:app` (CLAUDE.md).
- It needs an area: `area:designsystem` goes into `.github/labeler.yml` and `.github/labels.yml`, then `sync-labels.sh`, otherwise `verify-areas.sh` fails. The architecture table in CLAUDE.md gains a row.

## UI (`:feature:sets`)
- **`SetScreen`, the new main screen** (AC-11, AC-12, AC-15):
  - The top bar shows the set's name and total time, with **Sets** and **Library** buttons.
  - Below that is a numbered list of the set's tracks, using `TrackRowContent` with the position number added. Tapping a row loads the track (`TrackLoader`). A **Remove from set** button on each row removes it, with Undo in the snackbar (AC-8).
  - **Add tracks** sits at the end of the list.
  - With no active set, it shows **New set** and **Choose a set** instead.
- **`SetsScreen`** (AC-1 to AC-5, AC-17):
  - Each row shows a set's name, track count and total time, with "Active" and an icon on the active set. Tapping a row makes it the active set, or says "Stop the track to change sets".
  - Each row's menu offers **Rename**, **Duplicate** and **Delete**.
  - **New set** opens a name dialog that shows the error inline.
- **`AddTracksScreen`** (AC-6, AC-9): the library with checkboxes. Tracks already in the set are ticked and disabled, and flagged tracks keep their flag. **Add (n)** confirms.
- **ViewModels:** `SetViewModel`, `SetsViewModel` and `AddTracksViewModel`. Each exposes a `StateFlow` and one-off messages through a `Channel`, as the library does.
- **The player bar** (`:feature:player`) gains **Previous** and **Next** (56 dp, named for TalkBack), driven by `StepThroughSet` (AC-19 to AC-22). Skip messages use the bar's own line, like Up next, so the bar doesn't need a snackbar.

## App (`:app`)
- **Navigation** is a small saved state in `MainActivity`: `Set`, `Sets`, `Library` and `AddTracks(setId)`. The back button returns to `Set`. That's four screens and no navigation library: one more dependency isn't worth it yet (CLAUDE.md: keep it simple). The player bar is the `bottomBar` of every screen.
- `LibraryRoute` gets a back arrow when it's opened from the set screen.

## How each acceptance criterion is tested
| AC | JVM tests | Device tests | Manual, on the tablet |
|---|---|---|---|
| AC-1, AC-2 | `SetNames`: blank, trimmed, case-insensitive duplicates; `ManageSets`: create makes it active, rename | `sets.name_key` unique index refuses a duplicate | Make and rename sets |
| AC-3 | `SetNames.copyName`: copy, copy 2, copy 3; `ManageSets.duplicate` | Duplicate copies entries; changing one leaves the other | ✓ |
| AC-4 | `ManageSets.delete` | Cascade removes entries; tracks stay; active set becomes none | ✓ |
| AC-5 | Sets VM: sorted, counts, totals, "Active" | | TalkBack text |
| AC-6, AC-7 | Add-tracks VM: ticked and disabled for members; adds in ticked order | `addTracks` appends and skips members; PK refuses a second copy | ✓ |
| AC-8 | Set VM: remove, then Undo restores the position | `removeTrack` and `restoreTrack` round trip | ✓ |
| AC-9 | Add-tracks VM shows flags | | Flag a track (move its file aside) |
| AC-10 | `DeleteTrack` lists sets (existing test, now with real names) | Cascade on deleting a track | Delete a track that's in two sets |
| AC-11, AC-12, AC-15 | Set VM: rows numbered, tap loads, empty state | | ✓ |
| AC-13 | | `active_set` survives closing and reopening the database | Restart the app |
| AC-14 | `SetDetail.totalMs`; formatting over an hour | | ✓ |
| AC-16 | (every VM action goes straight to the repository) | Writes are visible after reopening the database | Force-stop straight after a change |
| AC-17, AC-18 | `ChooseSet`: refused while playing or paused, allowed when ready or stopped | | Try to switch mid-song; edit the set mid-song |
| AC-19 to AC-22 | `StepThroughSet`: loads when idle; cues while playing; moves Up next on; skips flagged; ends; starts from the top | | Next and Previous during a song and between songs |
| AC-23 | (spec 004's command filter is unchanged) | | `adb` MEDIA_NEXT does nothing |
| AC-24 | | `MigrationTestHelper` 2 → 3, with tracks kept | Update both editions in place; compare with a backup |

## Risks
| Risk | Mitigation |
|---|---|
| **Foreign keys** are only enforced if SQLite's `foreign_keys` is on for the connection. | Room turns them on. A device test deletes a track and a set and checks the cascades, so a mistake shows up before the tablet. |
| **Moving shared UI into `:core:designsystem`** touches the library and the player bar, which are finished and signed off. | A move only, with no changes to how they look. The existing tests and previews must still pass, and T5 checks them on the tablet. |
| **Next while playing** could look like it did nothing, because the song carries on. | The bar's Up next line shows what was cued, and spec 006's tile markings make it clearer. On the tablet in T5. |
| **The migration** on your real library. | An auto-migration that only adds tables. The device test plus a backup and comparison on the tablet, as in spec 003. |
| A long set's list could stutter as the total updates. | The total comes from the same query as the rows, and the list uses stable keys. Checked with 200 tracks. |

## iOS parity (for the later iOS port; nothing built now)
Everything in this spec is data and screens, so iOS can match it exactly: the same tables in SQLite or Core Data, the same rules ported from the domain, and Next and Previous through the same tap rule. There are no platform limits like spec 004's.

## ADRs
- **ADR-0009: Sets and the design system.** It records:
  - the three tables and why positions keep gaps;
  - the foreign-key cascades;
  - the one-row active set, and why it isn't in SharedPreferences (one source of truth, saved in the same transaction);
  - the new `:core:designsystem` module.

## Change to the spec
Approved with the plan on 2026-12-11. Approving this plan adds a line to the spec's summary: *"The tile colours, the track row and the playback colours move to a new `:core:designsystem` module, shared by the library, the sets and the player bar (CLAUDE.md)."* Nothing a performer sees changes.
