# 004 – Playback service

Status: **Implemented** (signed off 2026-12-11). Approved 2026-12-11; AC-8 amended in T5.
Requirements: PLAY-2 to PLAY-5, LIVE-1 to LIVE-5, NFR-1. Also NFR-7 (accessibility), and the start of NFR-2 (no dropouts; the 2-hour soak test is spec 007).
Edition: shared (Lite and Pro)

## Summary
This spec makes TrackDeck **play tracks**, reliably enough for a stage (milestone M2). It works on one track at a time, from the library. Sets, the grid and what happens when a track ends come in specs 005 and 006.

- **Load, then play.** Tapping a track **loads** it into a player bar at the bottom of the screen. Nothing sounds until you press **Play**, so a stray tap never starts audio (PLAY-2).
- **Transport:** Play/Pause and Stop, elapsed and remaining time, and a progress bar you can drag to move through the track (PLAY-3 to PLAY-5).
- **Nothing interrupts it.** Playback runs in a foreground service, so it carries on with the screen off, in another app, or when Android is short of memory. Notifications, other apps, calls and unplugging a cable don't pause it. The screen stays on while TrackDeck is in front (LIVE-1 to LIVE-4).
- **Fast:** typically under 150 ms from pressing Play to sound, measured on your tablet (NFR-1).

Settings for keeping the screen on, stop protection and the unplug behaviour come in spec 007 (SETT-1, PLAY-6). Until then, they're fixed at the safe defaults described here.

## User stories
- As a performer, I want tapping a track to only get it ready, so a mis-tap between songs never starts the wrong song.
- As a performer, I want playback to start the moment I press Play, so I can start a song on the count.
- As a performer, I want to see how long is left, so I know when the song is ending.
- As a performer, I want to pause and carry on, and to jump to a point in the song, for rehearsals and restarts.
- As a performer, I want playback to carry on whatever my tablet does (screen off, a notification, a message, a cable knocked out), so a show is never stopped by the device.

## Acceptance criteria

**Loading (PLAY-2)**
- **AC-1** (PLAY-2) **Given** the library and nothing playing, **when** I tap a track's row, **then** it becomes the **loaded** track, ready to play but silent: the player bar shows its title, its length, a progress bar at 0:00, and a **Play** button. No audio plays. Loading is ready within 1 second, so Play is instant (AC-8).
- **AC-2** (PLAY-2) **Given** a track is loaded or paused, **when** I tap another track, **then** that one is loaded instead. The previous one is unloaded, and nothing plays.
- **AC-3** (PLAY-2, LIVE-3) **Given** a track is **playing**, **when** I tap another track, **then** playback carries on untouched, and the tapped track is shown as **Up next** in the player bar (Q2). When I press Stop, or the playing track ends, the Up next track is loaded, ready, and doesn't play. Tapping the playing track, or the Up next one again, changes nothing.
- **AC-4** (PLAY-2) Editing moves from tapping a row to an **Edit** button on each row (Q1). The edit screen itself is unchanged (spec 003).

**Transport (PLAY-3)**
- **AC-5** (PLAY-3) **Play** starts the loaded track from its current position, and the button becomes **Pause**. **Pause** stops the sound and keeps the position; Play carries on from there.
- **AC-6** (PLAY-3) **Stop** stops the sound, returns to 0:00, and keeps the track loaded. Stop is a plain tap in this spec: stop protection (PLAY-6) comes with spec 007.
- **AC-7** (PLAY-3) **When** a track plays to its end, **then** it stops at the end and returns to 0:00, still loaded, and an Up next track loads (AC-3). It never repeats or starts another track (end actions are spec 006).
- **AC-8** (NFR-1) **Given** a loaded track, **then** the time from pressing Play to sound is **under 150 ms**, as the median of 20 plays. The worst play is reported too. It's measured on the tablet (the plan says how), and the result is recorded in the tasks. *(Amended in T5, with the user's approval: the tablet's worst play was 152 ms, and a smaller audio buffer would risk dropouts.)*
- **AC-9** (NFR-7, CLAUDE.md) The player bar shows the status with an icon and a word, not colour alone: **Playing** in green, **Paused**, **Stopped** in red, and **Ready** for a loaded track that hasn't played. Green and red are used for nothing else. Every control is at least 56 dp and named for TalkBack.

**Time and seeking (PLAY-4, PLAY-5)**
- **AC-10** (PLAY-4) The player bar shows **elapsed** and **remaining** time (`m:ss`, or `h:mm:ss` from an hour, like the library) and a progress bar, updated at least 4 times a second while playing.
- **AC-11** (PLAY-5) **When** I drag along the progress bar, **then** the times follow my finger, and playback **moves when I let go**, not while dragging, so seeking never stutters the sound. While playing, it carries on playing from the new point. A single tap on the bar doesn't seek (Q3).

**Staying on (LIVE-1, LIVE-2)**
- **AC-12** (LIVE-1) Playback runs in a **foreground service** with a notification showing the track's title and status. It carries on when the screen turns off, when I switch to another app, and when I swipe TrackDeck away from the recent apps.
- **AC-13** (LIVE-1) **When** I come back to TrackDeck while it's playing, from the notification, the launcher, or after the screen was off, **then** the player bar shows the same track, status and position.
- **AC-14** (LIVE-1) The service stops, and the notification goes, once nothing is playing **and** TrackDeck isn't open.
- **AC-15** (LIVE-2) The screen **stays on** while TrackDeck is in front, whether or not anything is playing (a setting in spec 007; on until then).

**Never interrupted (LIVE-3, LIVE-4)**
- **AC-16** (LIVE-3) Another app playing sound, a notification, an alarm or an incoming call **doesn't pause or lower** TrackDeck. TrackDeck doesn't ask other apps to stop either (Q4).
- **AC-17** (LIVE-4) **Unplugging** headphones or an audio interface, or a Bluetooth device disconnecting, **doesn't pause** playback. The sound carries on through whatever Android switches to (a setting in spec 007; off until then).
- **AC-18** (LIVE-3) **Media buttons** (on headphones, a Bluetooth device, the lock screen or the notification) can **play** and **pause**, but never stop or skip (Q5).
- **AC-19** (LIVE-3) The phone's **volume buttons** change TrackDeck's volume whenever it's in front.

**Off the main thread (LIVE-5, NFR-2)**
- **AC-20** (LIVE-5, NFR-2) Importing tracks, editing them and the startup file check carry on while a track plays, with **no audible dropout**. Checked on the tablet by importing 200 tracks during playback.
- **AC-21** (LIVE-5) Loading, seeking and stopping never freeze the screen.

**Problems (LIVE-1)**
- **AC-22** **Given** a track flagged "File missing" or "File damaged" (spec 002), **when** I tap it, **then** it doesn't load, and the screen says why: "Can't play “[title]”: file missing".
- **AC-23** **Given** a playing track, **when** its file can't be read part-way through, **then** playback stops cleanly, the player bar says "Couldn't play “[title]”", and the app doesn't crash.
- **AC-24** (spec 003) **Given** a playing or paused track, **then** saving its title, colour or note **never interrupts** it, and the player bar shows the new title. A track that's playing or paused **can't be deleted**: Delete says "Stop the track before deleting it". A loaded track that isn't playing can be deleted, and it's unloaded first.

## Edge cases & failure modes
- **Very short tracks** (under a second, like the test files): play, end and reload like any other.
- **Very long tracks** (over an hour): times show `h:mm:ss`, and seeking works across the whole length.
- **Pressing Play twice quickly:** plays once. Play and Pause never stack up.
- **Android stops the app** while nothing is playing: next time nothing is loaded. Loading isn't remembered across restarts (Q6).
- **Android stops the app while playing:** a foreground service is almost never stopped. If it is, playback ends and the next start shows nothing loaded, with no crash. The 2-hour soak test is spec 007.
- **Battery saver or the screen locking:** don't stop playback (foreground service).
- **Do Not Disturb:** TrackDeck works the same with it on or off. Turning it on for a show is your choice, and recommended, so notification sounds don't play over the PA. The README says so.
- **A call comes in during a song:** the song carries on (AC-16). The ringtone may play over it; Do Not Disturb prevents that.
- **The audio output changes** (Bluetooth connects, a cable goes in): the sound moves to the new output without pausing.
- **The loaded track's file goes missing** before Play: Play fails with the message in AC-23, and nothing crashes.
- **Rotation while playing:** playback is unaffected; the screen comes back as it was.
- **Both editions installed and both playing:** each has its own service. They don't pause each other (AC-16), so both would sound. That's your choice.

## Out of scope
- Sets, the grid, Next and Previous (Q7): specs 005 and 006.
- **End actions** (Cue next, Play next, Repeat, Stop) and gaps: spec 006 (PLAY-7). This spec always stops at the end.
- **Stop protection** (PLAY-6) and the settings for screen-on and unplug behaviour (SETT-1): spec 007.
- The 2-hour soak test (NFR-2): spec 007.
- Remembering the loaded track or position across restarts (Q6).
- Trim, a waveform, tempo or pitch, and channel routing (Pro).
- Fades, crossfades and a volume per track.
- Choosing the audio output in the app: Android decides.

## Open questions
1. ~~**What does tapping a track do, now that it can load?**~~ **Resolved 2026-12-11: a tap loads the track; each row gets an Edit button** (AC-1, AC-4). Spec 003 made a tap open the edit screen. **Recommended:** a tap **loads** the track (PLAY-2, and what the grid will do in spec 006), and each row gets a 56 dp **Edit** button for the edit screen. The other way round, tap to edit plus a Load button, keeps spec 003 as it is, but spec 006's grid will load on tap anyway, so the library would behave differently from the grid.
2. ~~**Tapping another track while one is playing.**~~ **Resolved 2026-12-11: cue it, as recommended** (AC-3). A double tap to play straight away was considered and dropped: with nothing playing it would loosen PLAY-2, and mid-song it could cut the song off. **Recommended: cue it** as "Up next" (AC-3): playback is untouched, and the next song is ready the moment this one stops. That's how spec 006's default end action, Cue next, will work. Alternatives: ignore the tap with a hint "Stop the current track first", or ask "Stop and load …?" (a dialog mid-song is risky on stage).
3. ~~**Can a single tap on the progress bar seek?**~~ **Resolved 2026-12-11: no, only dragging** (AC-11). **Recommended: no, only dragging** (AC-11). A stray touch on the bar mid-song would jump the track. Dragging is a deliberate action.
4. ~~**Other apps' sound.**~~ **Resolved 2026-12-11: as recommended** (AC-16). Android expects a music app to pause or lower itself for other sounds, and to ask other apps to stop. **Recommended: neither** (AC-16): TrackDeck never pauses for others, and doesn't stop them. On stage, the device should do nothing but TrackDeck; another app making sound is solved by Do Not Disturb, not by TrackDeck pausing.
5. ~~**Media buttons.**~~ **Resolved 2026-12-11: Play and Pause only, for now** (AC-18). Revisit a pedal's Next button in spec 006, once sets give it something to cue. **Recommended: Play and Pause only** (AC-18). A Bluetooth pedal or headphones can start and pause, which is useful, but a knocked button never stops the track or skips. Alternative: ignore media buttons entirely, the safest, but no hands-free control.
6. ~~**Remember the loaded track across restarts?**~~ **Resolved 2026-12-11: not for now**; may change later. **Recommended: not now.** After a restart nothing is loaded. With sets (spec 005), "where was I" belongs to the set.
7. ~~**Next and Previous**~~ (PLAY-3) **Resolved 2026-12-11: wait for sets.** **Recommended: wait for sets** (specs 005 and 006), so they move through the set. In the library they'd move through the alphabetical list, which isn't how anyone plays a show.
