# ADR-0009: Sets and the design system

Status: Accepted (2026-12-11, spec 005)

## Context
Spec 005 adds sets: named, ordered lists of tracks (SET-1 to SET-8). A track can be in many sets, once in each. Every change saves straight away (SET-7), and removing a track from a set can be undone (spec 005, AC-8). One set is active, remembered across restarts (AC-13). Deleting a track or a set must never leave a row pointing at nothing. And the set screens need the same tile colours and track rows as the library, while feature modules can't depend on each other (CLAUDE.md).

## Decision
1. **Three tables in the existing database**, at schema version 3:
   - `sets`: the id, the name, a unique `name_key` (the name trimmed and lower-case), and timestamps;
   - `set_entries`: (`set_id`, `track_id`) as the primary key, plus `position`;
   - `active_set`: one row, with a nullable `set_id`.

   It's an auto-migration from version 2, because it only adds tables.
2. **The database enforces the rules too**, behind the domain's own checks:
   - the unique `name_key` refuses a second "Friday";
   - the primary key keeps a track to once per set;
   - **foreign keys** remove a set's rows with the set, and a track's rows with the track (`CASCADE`);
   - deleting the active set leaves no set active (`SET NULL`).

   So nothing can be left pointing at a deleted set or track, whatever the code does.
3. **Positions only order the rows, and gaps are kept.** A new track gets the highest position + 1. Removing a track doesn't renumber the rest, so Undo can put it back exactly where it was, and each change writes one row. The number shown is the row's place in the list. Spec 006's drag and drop renumbers a set when it reorders it.
4. **The active set lives in the database, not in SharedPreferences.** It's one source of truth, it's saved like every other change, and the foreign key clears it when its set is deleted.
5. **`:core:designsystem`** holds what more than one feature draws: the tile colours and contrast functions, the track row (`TrackRowContent`), the file flag, and the playback colours. It depends only on `:core:domain` and Compose. The theme stays in `:app`.

## Consequences
- Deleting a track from the library removes it from every set in the same statement, through the cascade. `TrackUsage` names those sets in the confirmation first (ADR-0006).
- A set's running time is worked out by the query from the tracks' lengths, so renaming or re-flagging a track needs no change to its sets.
- Spec 006 adds end actions to `sets` and `set_entries` with a migration of its own (scope §5).
- iOS can use the same three tables, in SQLite or Core Data, with the same rules.
