# 003 – Track metadata

Status: Approved (2026-12-11)
Requirements: LIB-5, LIB-6. Also NFR-6 (data survives updates), NFR-7 (accessibility), LIVE-5 (nothing heavy on the main thread).
Edition: shared (Lite and Pro)

## Summary
This spec finishes the library (milestone M1) by letting you **look after the tracks you've imported**.
- **Edit a track:** change its title, give its tile a colour from a fixed palette, and add a short note, such as "capo 2" or "start after the count-in".
- **Delete a track:** remove it from the library, after a confirmation that names the track. Its private copy is deleted too, so the space comes back.
- **Deal with broken tracks:** a track flagged "File missing" or "File damaged" by the startup check (spec 002) can be deleted like any other. Until now, the only fix was clearing the app's data.

Tile colours matter on stage because they let you find a song at a glance: all the ballads blue, the walk-on music purple, the songs with a click intro grey. The note is a one-line reminder that sits under the title.

Nothing plays yet: playback is spec 004. Sets come in spec 005. This spec still shows the library as a list.

## User stories
- As a performer, I want to fix a track's title, so "Mr_Brightside_FINAL_v3 (backing)" reads "Mr Brightside" on stage.
- As a performer, I want to give tracks colours, so I can tell types of song apart at a glance in a dim room.
- As a performer, I want a short note on a track, so a reminder like "capo 2" or "drummer counts in" is right where I need it.
- As a performer, I want to delete tracks I no longer need, so my library stays tidy and my storage isn't wasted.
- As a performer, I want to be asked before a track is deleted, and told what else it affects, so I never lose a song from a set by accident.
- As a performer, I want to remove a track the app has flagged as missing or damaged, so I can clean up and re-import it.

## Acceptance criteria

**Opening a track (LIB-5)**
- **AC-1** (LIB-5) **Given** the library, **when** I tap a track, **then** its **edit screen** opens. It shows the title, the tile colour, the note, and read-only details: duration, original file name, file size and import date. Tapping a track in the library never plays it (playback is spec 004, and the grid in spec 006 decides what a tap does there).

**Title (LIB-5)**
- **AC-2** (LIB-5) **Given** the edit screen, **when** I change the title and save, **then** the library shows the new title, and the list re-sorts alphabetically (spec 002, AC-11).
- **AC-3** (LIB-5) A title is trimmed of leading and trailing spaces, and must not be empty: **Save** is disabled while it's blank, with the message "Enter a title". It can be up to **100 characters**. Two tracks can share a title.
- **AC-4** (LIB-5) The original file name (`originalName`) never changes. It stays visible on the edit screen, so you can always tell which file a track came from.

**Tile colour (LIB-5)**
- **AC-5** (LIB-5) **Given** the edit screen, **then** I can pick the tile colour from a **fixed palette of 8** (Q1): **Default** (the edition's deep amber or deep violet, spec 002), then **Blue, Cyan, Purple, Pink, Orange, Brown and Slate** (changed in T8: see Q1). The choice shows straight away on the screen's preview tile, and in the library after saving.
- **AC-6** (LIB-5) Every palette colour is a deep shade that meets **WCAG AA contrast with white text** (NFR-7), tested in code like the default shades. **No palette colour is green or red**, or close enough to be mistaken for them, because those are reserved for playing and stopped (CLAUDE.md, scope §6.1).
- **AC-7** (LIB-5, NFR-7) Colour is never the only signal. Each swatch is announced by TalkBack by name, such as "Blue, selected", and the selected one also shows a tick. Each swatch is at least **48 dp** to tap.
- **AC-8** (NFR-6) Colours are stored **by name**, as in spec 002, so a library keeps its colours in both editions. Lite and Pro draw the 7 named colours the same way. Only Default differs. A colour name the app doesn't know, from a newer version, still shows as Default.

**Note (LIB-5)**
- **AC-9** (LIB-5) **Given** the edit screen, **then** I can write a note of up to **200 characters** on one line (Q2). An empty or all-spaces note is stored as no note.
- **AC-10** (LIB-5) **Given** a track has a note, **then** the library shows it under the title on one line, cut short with "…" if it doesn't fit, and TalkBack reads it after the title and duration.

**Saving (LIB-5, LIVE-5)**
- **AC-11** (LIB-5) The edit screen has **Save** and **Cancel** (Q3). **Cancel**, the back gesture or leaving the screen with changes asks "Discard changes?". Without changes, it just closes. Nothing is half-saved: a save writes the title, colour and note together.
- **AC-12** (LIVE-5) Saving and deleting run off the main thread. The screen stays responsive, and a failed save shows "Couldn't save the changes" and keeps your edits on screen.

**Deleting (LIB-6)**
- **AC-13** (LIB-6) **Given** the edit screen, **when** I tap **Delete track**, **then** a confirmation names the track: "Delete "Mr Brightside"? The track and its audio copy will be removed from TrackDeck. The original file isn't affected." I can confirm with **Delete** or back out with **Cancel**, which is the default.
- **AC-14** (LIB-6) **Given** the track is in one or more sets, **then** the confirmation also lists them: "It will also be removed from 2 sets: *Friday gig*, *Wedding*." **Sets don't exist until spec 005**, so until then no set is ever listed. This spec makes deletion ask for the track's sets, so spec 005 only has to supply them.
- **AC-15** (LIB-6) **Given** I confirm, **then** the track disappears from the library, and its private copy is removed from `filesDir/tracks/`, freeing the space. The original file the track was imported from is never touched.
- **AC-16** (LIB-6, NFR-6) Deletion is crash-safe. The track leaves the library first, then its private copy is removed. If the app is killed in between, the leftover copy is removed by the startup cleanup from spec 002. A track is never left in the library without its file because of a delete.
- **AC-17** (LIB-6, LIB-7) A track flagged **"File missing"** or **"File damaged"** can be edited and deleted like any other. Deleting a missing track succeeds even though there's no file to remove.
- **AC-18** (LIB-6) After deleting a track, importing the same file again works normally. It isn't treated as a duplicate (spec 002, AC-4a).

**Data (NFR-6)**
- **AC-19** (NFR-6) The database schema doesn't need to change: spec 002 already stores the title, the colour by name and the note. If the plan finds a change is needed after all, it comes with a migration and a migration test, as CLAUDE.md requires.

## Edge cases & failure modes
- **Title with emoji, accents or another script:** kept exactly as typed. Sorting stays case-insensitive.
- **Title pasted with line breaks:** line breaks become spaces, because the title is one line.
- **The same title on two tracks:** allowed. The list shows both, and the details on the edit screen tell them apart.
- **Note left as spaces:** stored as no note (AC-9).
- **Track deleted while its edit screen is open:** can't happen in this spec, because there's only one way to delete, from the edit screen. Spec 005 must keep it impossible, or close the screen.
- **Delete when the private file is already gone** (flagged missing): the track is removed, and the missing file isn't an error (AC-17).
- **Delete when the file can't be removed** (for example a storage error): the track still leaves the library, and the startup cleanup removes the leftover file next time (AC-16).
- **Edits during an import:** allowed. Import and editing don't block each other, and a track imported meanwhile just appears in the list.
- **Editing a track that's playing:** not possible yet, because nothing plays until spec 004. Spec 004 must make sure saving a title or colour never interrupts playback, and that a playing track can't be deleted mid-song.
- **Rotation or app switch with unsaved edits:** the edits survive, and the screen comes back as you left it.
- **A track imported again after its title was edited:** the duplicate question names it by its current title (spec 002, AC-4a).

## Out of scope
- Playback, and what happens when a playing track is edited or deleted (spec 004).
- Sets themselves. AC-14 only prepares the delete confirmation for them (spec 005).
- **Deleting several tracks at once** (Q4). Planned for later, with spec 006.
- **Undo** after deleting. The confirmation is the safeguard.
- **Replacing a track's audio file** while keeping its title, colour, note and, later, its place in sets. That would be the best fix for a flagged track once sets exist (Q5).
- Reading titles from embedded tags (spec 002, Q2: filename only).
- Custom colours outside the palette, tile images or artwork.
- Longer notes, lyrics or chord charts (Pro, scope §3.2).
- Trim (Pro).

## Open questions
1. ~~**Palette.**~~ **Resolved 2026-12-11: as recommended** (AC-5). **Changed 2026-12-11, in T8 on the tablet:** the two blues (Blue `#1E5AA8` and Indigo `#3949AB`) looked too alike, so the darker one stays, named Blue, and **Orange** (`#B34700`, white text 5.5:1) takes the free place. A bright yellow was considered and left out: white text on it is unreadable, and it would look like Lite's amber accent, which spec 006 uses to highlight the active tile. **Recommended:** 8 colours, Default plus 7 deep shades: Blue, Cyan, Indigo, Purple, Pink, Brown and Slate. All take white text, none is green or red, and Brown and Purple stay distinct from Lite's amber and Pro's violet Default. Fewer than 8 limits grouping; many more get hard to tell apart in a dim room.
2. ~~**Note length.**~~ **Resolved 2026-12-11: as recommended** (AC-9). **Recommended:** one line, up to 200 characters. That's enough for a reminder, and it fits under the title. Lyrics and charts are a Pro feature.
3. ~~**Save button or saving as you type?**~~ **Resolved 2026-12-11: Save and Cancel** (AC-11). **Recommended:** a Save button with Cancel. Saving as you type would put a half-typed title in the library. Sets will save every change straight away (SET-7), but those changes are single actions, such as moving a track.
4. ~~**Deleting several tracks at once.**~~ **Resolved 2026-12-11: later**, recorded against spec 006 in the spec index so it isn't lost. **Recommended:** not in this spec. One at a time is simplest and safest, and multi-select works better once the grid and sets exist. If clearing out a wrong import of many files is a real need now, it could be added here instead.
5. ~~**Replacing a flagged track's file.**~~ **Resolved 2026-12-11: later**, recorded against spec 005 in the spec index. **Recommended:** later, with sets (spec 005 or after). Until then, delete and re-import gives the same result, because there are no sets to keep.
