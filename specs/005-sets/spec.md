# 005 – Sets

Status: **Implemented** (signed off 2026-12-12). Approved 2026-12-11; AC-1 amended at sign-off.
Requirements: SET-1, SET-2, SET-4 to SET-8, and PLAY-3's Next and Previous (held over from spec 004, Q7). Also NFR-6 (the database's next schema version, with a migration) and NFR-7 (accessibility).
Edition: shared (Lite and Pro)

## Summary
This spec adds **sets**: named, ordered lists of tracks from the library, one per show or rehearsal. It's the first half of milestone M3. The grid of tiles, reordering by drag and drop, and what happens when a track ends come in spec 006.

- **Sets:** create, rename, duplicate and delete them (SET-1).
- **Tracks in a set:** add tracks from the library, to the end of the set, and remove them. A removed track stays in the library. A track can be in many sets, but only once in each (SET-2, SET-4).
- **The active set:** one set at a time is active. The main screen shows it as a list, in order, with its total running time. Spec 006 turns the list into the grid (SET-5, SET-6).
- **Saved straight away:** every change to a set is kept the moment it's made. There's no Save button, so nothing can be lost (SET-7).
- **Next and Previous** in the player bar move through the active set. They change what's loaded, or what's Up next while a song plays, and never interrupt a playing song (PLAY-3).
- **A song is never stopped by a set change:** you can't switch sets while a track is playing or paused (SET-8).
- **Shared look** *(added with the plan, 2026-12-11)*: the tile colours, the track row and the playback colours move to a new `:core:designsystem` module, shared by the library, the sets and the player bar (CLAUDE.md). Nothing a performer sees changes.

## User stories
- As a performer, I want a set for each show, in running order, so I can play the night from top to bottom without hunting through the library.
- As a performer, I want to reuse a set as the starting point for the next show, so I don't build it from scratch.
- As a performer, I want to see a set's total time, so I know whether it fits the slot.
- As a performer, I want Next to get the next song ready, so the gap between songs is one tap.
- As a performer, I want nothing I do to the sets mid-song to stop the music.

## Acceptance criteria

**Sets (SET-1)**
- **AC-1** (SET-1) **Given** the sets screen, **when** I tap **New set** and give it a name, **then** the set is created, empty, and becomes the active set. A name can't be blank, and can't match another set's name, ignoring case and spaces at either end: "A set called “…” already exists." *(Amended at sign-off, 2026-12-12; found in T3.)* While a track is playing or paused, the new set is created but doesn't become active, and it says so, because AC-17 keeps the active set unchanged mid-song.
- **AC-2** (SET-1) **When** I rename a set, **then** the new name shows everywhere straight away. The same naming rules apply.
- **AC-3** (SET-1) **When** I duplicate a set, **then** a new set called "[name] (copy)", or "(copy 2)" and so on if that's taken, holds the same tracks in the same order. Changing either set afterwards doesn't touch the other.
- **AC-4** (SET-1) **When** I delete a set, **then** it asks first: "Delete “[name]”? Its tracks stay in the library." Confirming removes the set. **No track or audio file is deleted.** If it was the active set, no set is active (AC-12).
- **AC-5** (SET-1, NFR-7) The sets screen lists every set by name, with its number of tracks and total time, in alphabetical order. The active set is marked with an icon and the word "Active", not colour alone.

**Tracks in a set (SET-2, SET-4)**
- **AC-6** (SET-2) **Given** a set, **when** I tap **Add tracks**, **then** I see the library with a checkbox on each track. Tracks already in the set are shown ticked and can't be unticked there. **When** I tick tracks and confirm, **then** they're added to the end of the set, in the order I ticked them.
- **AC-7** (SET-2) A track can't be in the same set twice. It can be in any number of sets.
- **AC-8** (SET-4) **When** I remove a track from a set, **then** it leaves the set straight away, the tracks after it move up, and the track stays in the library. **Undo** in the snackbar puts it back where it was.
- **AC-9** (SET-2) Flagged tracks (**File missing** or **File damaged**) can be added and shown in a set, with their flag, so a set doesn't silently lose a song. They're refused when loaded, as in spec 004.
- **AC-10** (spec 003 AC-14) **When** I delete a track from the library and it's in sets, **then** the confirmation lists them: "It will also be removed from 2 sets: *Friday gig*, *Wedding*." Confirming removes it from those sets as well.

**The active set (SET-5, SET-6)**
- **AC-11** (SET-5) The main screen shows the **active set**: its name, its total time, and its tracks in order. Each row shows the position number, title, length, note and flag, and the tile colour. Tapping a row loads that track, as in the library (spec 004).
- **AC-12** (SET-5) **Given** no set is active (the first start, or after deleting the active set), **then** the main screen says so and offers **New set** and **Choose a set**.
- **AC-13** (SET-5) The active set is **remembered across restarts**. After a restart nothing is loaded, as in spec 004.
- **AC-14** (SET-6) The total time is the sum of the tracks' lengths in the set, shown as `m:ss`, or `h:mm:ss` from an hour. It updates straight away when tracks are added or removed. Flagged tracks still count, with their length at import.
- **AC-15** The library stays reachable from the main screen, for importing and editing tracks, and for loading a track that isn't in the set.

**Saving (SET-7)**
- **AC-16** (SET-7) Every change, whether creating, renaming, duplicating or deleting a set, or adding or removing tracks, is saved the moment it's made. Closing the app, Android stopping it, or a restart straight afterwards loses nothing. There's no Save button.

**Switching sets (SET-8)**
- **AC-17** (SET-8) **Given** a track is **playing or paused**, **then** the active set can't be changed: choosing another set says "Stop the track to change sets", and nothing changes. **Given** a track is only loaded, or stopped, **then** switching is allowed, and the loaded track stays loaded.
- **AC-18** (SET-8) Editing the active set while a track plays, by adding, removing or renaming, never touches playback. Removing the playing track from the set lets it play on, and the bar keeps showing it.

**Next and Previous (PLAY-3)**
- **AC-19** (PLAY-3) The player bar gains **Previous** and **Next** buttons, at least 56 dp, named for TalkBack. They work through the **active set's order**, starting from the loaded track.
- **AC-20** (PLAY-3) **Given** nothing is playing, **when** I tap Next, **then** the next track in the set is **loaded**, ready and silent (spec 004, AC-1). Previous loads the one before it. Nothing ever starts playing.
- **AC-21** (PLAY-3) **Given** a track is **playing**, **when** I tap Next, **then** the song carries on, and the next track in the set becomes **Up next** (spec 004, AC-3). Tapping Next again moves Up next one further on, and Previous moves it back. **Next never interrupts a playing song.**
- **AC-22** (PLAY-3) Flagged tracks are skipped by Next and Previous, with a short message: "Skipped “…”: file missing". At the first or last track, the button is disabled. With no active set, or a loaded track that isn't in it, Next and Previous start from the top of the set.
- **AC-23** Media buttons stay Play and Pause only (spec 004, AC-18). A pedal's Next is spec 006's question.

**Storage (NFR-6)**
- **AC-24** (NFR-6) Sets are stored in the database's next schema version, 3, with a tested migration from version 2. Existing tracks and their details survive the update unchanged.

## Edge cases & failure modes
- **A track in a set is deleted from the library:** it's removed from every set (AC-10), and the totals update.
- **A track's file goes missing:** it stays in its sets, flagged (AC-9), and Next and Previous step over it (AC-22).
- **Saving fails** (storage full): the change is undone on screen, with "Couldn't save the change". Playback is never affected.
- **A very long set** (200 tracks): the list scrolls smoothly, and the total is right.
- **The same track in many sets:** renaming or recolouring it in the library changes it everywhere.
- **Deleting the active set while a track plays:** allowed. The song plays on, and no set is active (AC-4, AC-18).
- **The loaded track is removed from the active set:** it stays loaded. Next and Previous then start from the top (AC-22).

## Out of scope
- **The grid of tiles,** and reordering by drag and drop (SET-3, PLAY-1): spec 006. Until then, tracks are added to the end, and the order is changed by removing and adding again.
- **End actions** (PLAY-7) and showing the active and cued tracks distinctly (PLAY-8): spec 006.
- Next and Previous from a pedal or headphones: spec 006 (AC-23).
- Replacing a flagged track's file while keeping its sets (003 Q5): a later spec (Q6).
- Exporting sets, or moving them to Pro (scope §9 Q8).
- The same track twice in one set: not in v1 (SET-2).

## Open questions
All resolved 2026-12-11: the user approved the spec with every recommendation.

1. ~~**Where sets live on screen.**~~ **Resolved 2026-12-11: as recommended.** **Recommended:** the main screen shows the active set. A **Sets** button opens the list of sets, and a **Library** button opens the library as it is today. That answers scope §9 Q4: the main screen is a set, and the library is a separate screen that can still load a track. Alternative: tabs along the top for Set, Sets and Library.
2. ~~**Switching sets mid-song**~~ **Resolved 2026-12-11: as recommended.** (SET-8). **Recommended: not allowed while playing or paused** (AC-17). It's the simplest rule to trust on stage. Alternative: allow it with a confirmation, keeping the song playing, with Up next cleared.
3. ~~**Next and Previous in this spec?**~~ **Resolved 2026-12-11: as recommended.** **Recommended: yes** (AC-19 to AC-22), since the set's order exists now, and they never interrupt a song. Alternative: leave them for spec 006 with end actions.
4. ~~**Unique set names?**~~ **Resolved 2026-12-11: as recommended.** **Recommended: yes** (AC-1). Two sets called "Friday" are easy to mix up on stage. Alternative: allow duplicates.
5. ~~**Undo when removing a track**~~ **Resolved 2026-12-11: as recommended.** (AC-8). **Recommended: yes, through the snackbar**, because removing is one tap and saves straight away (SET-7). Alternative: ask "Remove “…”?" first, which is slower on a long set.
6. ~~**Replacing a flagged track's file, keeping its sets**~~ **Resolved 2026-12-11: as recommended.** (003 Q5). **Recommended: a later spec.** It touches import, and this spec is already a full milestone step.
