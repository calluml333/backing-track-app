# 006 – Grid and ordering

Status: Draft
Requirements: PLAY-1, SET-3, PLAY-7, PLAY-8. Also NFR-6 (the database's next schema version, with a migration), NFR-7 (accessibility), and LIVE-1 and LIVE-3 for what happens at the end of a track.
Edition: shared (Lite and Pro)

## Summary
This spec finishes milestone M3. The active set becomes a **grid of tiles**, the way a performer looks at a show. It adds three things:

- **The grid** (PLAY-1): each track in the active set is a tile showing its position number, title, length and colour. A tap loads the track, exactly as a row does today (spec 004).
- **Reordering** (SET-3): in an **Edit** mode, tiles are dragged into a new order, and tracks are removed. Outside Edit, the grid can't be rearranged by accident.
- **End actions** (PLAY-7): what happens when a track finishes. **Cue next** gets the next song ready, **Play next** starts it after an optional gap, **Repeat** loops the track, and **Stop** stops. Each set has a default, and each track in a set can override it.
- **Active and cued tiles** (PLAY-8): the loaded tile and the Up next tile are marked so they can be told apart at a glance, by more than their fill colour, because a Yellow tile is close to Lite's accent (spec 003, Q6).

End actions run in the playback service, so they work with the screen off and the app in the background, like everything else in playback (spec 004).

## User stories
- As a performer, I want my set laid out as big tiles in running order, so I can find and load the next song at a glance.
- As a performer, I want to drag songs into a new order when the set list changes at soundcheck.
- As a performer, I want a walk-on track to loop until I stop it, and a medley to run straight into the next song, while every other song waits for me.
- As a performer, I want to see which song is loaded and which is up next, from across the stage.
- As a performer, I want nothing I do on the grid mid-song to stop the music.

## Acceptance criteria

**The grid (PLAY-1)**
- **AC-1** (PLAY-1) The main screen shows the active set as a **grid of tiles**, in the set's order, with the set's name and total time above it as today (spec 005). Each tile shows its **position number**, **title**, **length**, its **tile colour** with the colour's text colour (spec 003, AC-24), its **note** if it has one, and its flag if the file is missing or damaged (spec 002).
- **AC-2** (PLAY-1, NFR-7) Tiles are at least **56 dp** in each direction (they'll be much bigger), and the number of columns follows the screen's width, so the tablet shows more columns in landscape than in portrait (Q1). A long title wraps to a second line and is then cut short with "…".
- **AC-3** (PLAY-2) **Tapping a tile** does what tapping a row does today: it loads the track when nothing is playing, cues it as Up next while a song plays, and refuses a flagged track with the reason (spec 004, AC-1 to AC-3, AC-22). Nothing ever starts playing from a tap.
- **AC-4** (NFR-7) TalkBack reads each tile as one item: its position, title, length, note, flag, end action if it isn't Cue next (AC-13), and "Loaded" or "Up next" (AC-16).
- **AC-5** The empty set and "No set chosen" screens are unchanged (spec 005, AC-12). **Add tracks** stays below the last tile.

**Reordering (SET-3)**
- **AC-6** (SET-3) **Given** the grid, **when** I tap **Edit**, **then** the grid enters Edit mode: each tile shows a **drag handle** and a **remove** button, and **Done** ends it (Q2). In Edit mode a tap on a tile does nothing to playback.
- **AC-7** (SET-3) **In Edit mode, when** I drag a tile by its handle and drop it, **then** the other tiles move aside as I drag, the track takes its new place, the position numbers update, and the new order is **saved the moment I drop it** (SET-7). Dragging to the top or bottom of the screen scrolls the grid.
- **AC-8** (SET-3, NFR-7) Each tile in Edit mode also offers **Move earlier** and **Move later** as TalkBack actions, so the order can be changed without dragging.
- **AC-9** (SET-4) Removing a track in Edit mode works as today: it leaves the set straight away, with **Undo** (spec 005, AC-8).
- **AC-10** (SET-8) Reordering and removing **never touch playback** (spec 005, AC-18). Next, Previous and end actions always use the order as it is at that moment.

**End actions (PLAY-7)**
- **AC-11** (PLAY-7) Each set has a **default end action**, chosen from **Cue next**, **Play next**, **Repeat** and **Stop**. A new set starts with Cue next. Play next has a **gap** of 0 to 15 seconds, in whole seconds, 2 s to start with (Q3).
- **AC-12** (PLAY-7) Each track in a set can **override** the set's default with its own end action (and gap), or follow the default. Changing the default changes every track that follows it, and none that overrides it. A duplicated set keeps its default and every override (spec 005, AC-3).
- **AC-13** (PLAY-7, NFR-7) A tile whose end action isn't Cue next shows it as an **icon and a word**, for example "↻ Repeat" or "⏭ Play next · 2 s", so the unusual tracks stand out. Cue next shows nothing, because it's the usual case.
- **AC-14** (PLAY-7) **When** a track from the active set plays to its end, **then** its end action happens, in the service, with the screen off or the app in the background as well (LIVE-1):
  - **Cue next:** the next track is **loaded**, ready, and doesn't play.
  - **Play next:** the next track is loaded and **starts by itself** after the gap. During the gap the player bar counts down: "Next: “[title]” in 2 s". **Stop** or **Pause** during the gap cancels it, leaving the next track loaded; **Play** starts it at once.
  - **Repeat:** the track **starts again from 0:00** and keeps looping until I press Stop or Pause (Q4).
  - **Stop:** the track stops and returns to 0:00, still loaded, and nothing else is loaded.
- **AC-15** (PLAY-7) "The next track" is the **Up next** track if I've chosen one (by tapping a tile or pressing Next mid-song), and otherwise the **next in the set's order**, skipping flagged tracks with a message as Next does (spec 005, AC-22). After the last track, Cue next and Play next behave like Stop. A loaded track that isn't in the active set ends as it does today: it stops, and an Up next track loads (spec 004, AC-7).

**Active and cued tiles (PLAY-8)**
- **AC-16** (PLAY-8, NFR-7) The **loaded** tile has a **thick outline** in the accent colour and a label with the playback status's **icon and word**: "▶ Playing" in green, "⏸ Paused", "Ready", or "■ Stopped" in red. The **Up next** tile has a **dashed outline** and the label "Up next". Both can be told apart without colour, and on every tile colour, Yellow included (spec 003, Q6).
- **AC-17** (PLAY-8) The grid **scrolls to show the loaded tile** when a track is loaded by Next, Previous or an end action, unless I'm in Edit mode or scrolled it myself in the last few seconds.

**Storage (NFR-6)**
- **AC-18** (NFR-6) End actions and gaps are stored in the database's next schema version, 4, with a tested migration from version 3. Existing sets come through with the default Cue next, and their tracks and order are unchanged.

## Edge cases & failure modes
- **The next track is flagged:** it's skipped with a message (AC-15). If every track after it is flagged, the set ends as Stop does.
- **Saving the new order fails** (storage full): the tiles go back to the old order, with "Couldn't save the change", as other set edits do (spec 005). Playback is never affected.
- **The playing track is dragged or removed:** it plays on (AC-10). When it ends, "the next track" is worked out from where it is now; if it was removed, it ends as a track outside the set (AC-15).
- **The active set's default or an entry's end action changes mid-song:** the new action applies when the song ends.
- **Play next's gap is counting down and I tap a tile:** the tapped track is loaded instead, and the countdown is cancelled. Nothing plays.
- **A Repeat track is the last in the set:** it loops like any other.
- **Very short tracks with Repeat** (under a second): they loop without the app getting stuck. Stop and Pause always work.
- **A 200-track set:** the grid scrolls smoothly, and dragging a tile across the whole set works by scrolling (AC-7).
- **Android stops the app mid-gap:** nothing plays when it comes back; nothing is loaded after a restart, as today (spec 004).

## Out of scope
- **Pedal and headphone Next/Previous:** MIDI and Bluetooth pedal control is a Pro feature (scope §3.2). The media buttons stay Play and Pause (spec 004, AC-18).
- **Crossfades and gapless transitions** between tracks: Pro (scope §3.2). Play next with a 0 s gap starts the next track as soon as it can, but isn't promised to be seamless.
- **A list view** as an alternative to the grid: Pro (scope §3.2).
- **The library** stays a list. The grid is the active set only.
- **Deleting several tracks at once** (003 Q4): see Q5.
- **Stop protection** (PLAY-6), settings, and the phone layout: spec 007.

## Open questions

1. **Columns.** **Recommended:** as many columns as fit tiles at least **160 dp** wide, so the tablet shows 4 in portrait and 8 in landscape, and a phone 2. Tiles are about as tall as they are wide, enough for 2 lines of title at the tile's text size. Alternative: a fixed 3 or 4 columns, with bigger tiles.
2. **How Edit mode works.** **Recommended:** an **Edit** button in the set's header, as in AC-6. Dragging only works by a handle in Edit mode, and so does removing, so the grid can't be rearranged by a stray drag on stage. Alternative: a long press on any tile starts a drag, with no mode. That's quicker at soundcheck but easier to do by accident mid-show.
3. **Where end actions are chosen.** **Recommended:** the set's default in the **⋮ menu** on the Sets screen ("End action…"), and a track's own action from its tile in **Edit mode** (a tap on the tile in Edit mode opens it, with "Follow the set's default" first). Alternative: a settings screen for each set.
4. **Leaving a Repeat track.** **Recommended:** a Repeat track **loops until Stop or Pause**, and choosing an Up next doesn't end the loop; Up next loads when I press Stop (spec 004, AC-3). It's the simplest to trust for walk-on music. Alternative: choosing Up next ends the loop at the end of the current pass, and then the end action's next step (cue the next track) happens.
5. **Deleting several tracks at once** (003 Q4). **Recommended: a small spec of its own after 006**, in the library. This spec is about the stage, and it's already the larger half of M3. Alternative: a **Select** mode in the library in this spec.
