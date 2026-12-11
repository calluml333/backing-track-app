# ADR-0006: Track storage and the import pipeline

- Status: **Accepted** (2026-12-11), when spec 002 was signed off. Proposed 2026-12-10.
- Spec: [002 – Track import](../../specs/002-track-import/spec.md)

## Context
Tracks must keep working however the original files are moved or deleted (LIB-2). An import must never leave a broken track behind, whether the app is killed, the storage fills or the file is bad (spec 002, AC-6). It must also detect duplicates by content (AC-4c), and say what's wrong with a file (AC-4). Whatever imports must be playable by the player that spec 004 adds (Media3). And the logic must stay portable to iOS (scope §1, principle 5).

## Decision
1. **A private copy for every track.** Each track is copied byte for byte into `filesDir/tracks/<uuid>.<ext>`. The original is never referenced again. The app keeps no persistable URI permissions.
2. **Stage, check, then commit.**
   1. The copy is streamed into `<name>.part`, and the SHA-256 is calculated in the same pass.
   2. The copy is checked.
   3. It's moved into place with an atomic rename.
   4. Only then is the database row inserted.

   At every start, before anything else, cleanup deletes `.part` files and files that no row refers to. So a crash at any point leaves either a complete track or nothing.
3. **Read audio with Media3** (`:core:playback`), not the platform's `MediaExtractor`. Media3 bundles the same extractors the player will use, so the result doesn't depend on the Android version, and "imported" means "playable".
4. **The rules live in `:core:domain`, as plain Kotlin, behind ports.** Import steps, titles, sort order, duplicates and health rules are in the domain. Room, files, the Storage Access Framework, free space and Media3 are thin adapters. The import workflow is tested on the JVM in CI. Only the adapters need a device.
5. **One app-wide import session** (a Hilt singleton on an application scope), so an import survives rotation and leaving the screen. Only one runs at a time, one file after another.
6. **Health is held in memory, not stored.** It's recomputed at every start, in the background, after the library is shown.
7. **Room from schema version 1**, with the schema exported to the repo, so every later change comes with a tested migration (NFR-6).

## Consequences
- Storage use doubles while the original still exists. That's accepted, and it's the point of LIB-2.
- **Device tests**, for the probe across formats and for Room, **can't run in CI**, because there's no emulator in Docker. They run on the tablet over Wi-Fi from the dev container, in each spec's device task. The domain tests carry most of the coverage.
- Detecting duplicates costs nothing extra: the hash comes from the copy that's happening anyway.
- WorkManager was considered and rejected for now. An import needs the app open, because the picker is interactive. A killed import is cleaned up and simply re-run, so a background job would add complexity for little gain.

## Deleting a track (added by spec 003)
- **Row first, then file.** Deleting is import in reverse. The database row is removed first, then the private file, as a best effort. A file that is already missing, or can't be deleted, doesn't stop the delete. No row refers to it any more, so the startup cleanup in decision 2 removes it. That means a track is never in the library without its file because of a delete (spec 003, AC-16).
- **The original picked file is never touched**, matching decision 1.
- **Sets.** A `TrackUsage` port tells the delete confirmation which sets use a track (AC-14). It answers "none" until spec 005, which supplies the real answer and removes the track's set entries in the same transaction as its row.
- **No schema change.** The title, colour (stored by name) and note were already in schema version 1. New colours are new names in the same column, and a name an older version doesn't know reads as the default.

**Added by spec 005:** the database's foreign keys now remove a deleted track from every set, in the same statement as its row ([ADR-0009](0009-sets-and-design-system.md)), and `TrackUsage` names those sets.

**Added by spec 004:** delete asks the player first, through the `TrackInPlayback` port. A track that's playing or paused isn't deleted, and a loaded one that's silent is unloaded before its row goes ([ADR-0008](0008-playback-engine.md)).

## Schema changes (added by spec 003, Amendment A)
The first change, version 1 → 2 (a nullable `text_colour` column), uses a Room **auto-migration**, generated from the committed `1.json` and `2.json`. Each version step gets a `MigrationTestHelper` device test that migrates a real row and reads it back. A change Room can't generate safely, such as a rename or a split, gets a hand-written `Migration` instead, with the same test.
