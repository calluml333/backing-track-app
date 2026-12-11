# ADR-0008: Playback engine

Status: Accepted (2026-12-11, spec 004)

## Context
TrackDeck plays backing tracks on stage, where a stopped or paused song is the worst failure there is (scope §1, LIVE-1 to LIVE-5). Android's defaults are built for listening on a phone instead: a music app pauses or lowers itself when another app plays sound or a call comes in, and pauses when headphones are unplugged. The rules for what TrackDeck does should also carry over to iOS later (scope §1, *portable core*).

## Decision
1. **One `ExoPlayer` for the whole app** (`Media3PlaybackEngine`, a singleton in `:core:playback`), behind the domain port `PlaybackEngine`. The rules (load, Up next, the end, failures, deleting while busy) live in the domain's `Player`, tested on the JVM against a fake engine (ADR-0006's ports and adapters).
2. **A `MediaSessionService` shows the same player to Android** (`PlaybackService`). Media3 moves it to the foreground while playing, with the media notification, so the OS doesn't stop it with the screen off or in another app. The service is started on load, while the app is in front, as Android 12's foreground rules require, and hands its session to Media3 with `addSession` straight away. Otherwise Media3 waits for another app to connect, and the service never goes to the foreground (found on the tablet in spec 004's T5). When the app is swiped away, a song carries on; otherwise the service stops.
3. **Audio focus is ignored** (`handleAudioFocus = false`). TrackDeck never pauses or lowers itself for other sounds, and never asks other apps to stop. This goes against Android's guidance on purpose (LIVE-3). Other sounds on stage are prevented by Do Not Disturb, which the README recommends, not by TrackDeck pausing.
4. **Unplugging doesn't pause** (`setHandleAudioBecomingNoisy(false)`, LIVE-4). A setting comes with spec 007.
5. **Outside controls are limited to play and pause** (the notification, lock screen, headphones, Bluetooth, pedals). Never stop, skip or seek, because a knocked button mid-song must not lose your place. This is enforced twice: by the session's available commands, and by a `ForwardingPlayer` that ignores the rest.
6. **Loading prepares the file**, and Stop is pause plus seek to 0:00, not `ExoPlayer.stop()`. So the player keeps its decoder ready, and Play only has to start the sound (NFR-1, under 150 ms).
7. **`ACCESS_NETWORK_STATE` is removed** from the merged manifest. Media3 asks for it to estimate streaming bandwidth, and TrackDeck plays only its own files, offline (NFR-8).
8. **Sound that ends early is a failure.** A file that gets shorter while loaded doesn't raise an error in Media3: the sound stops, and the clock runs on in silence to the old length. The audio goes through a `ForwardingAudioSink` that notes when the last sound is handed over. If that comes more than 2 s before the track's length, the engine reports a failure, and the player bar says so (AC-23). On iOS, `AVPlayer` reports a failed or stalled item, and the same rule applies.

## iOS parity
The rules are shared Kotlin, and the port uses only domain types and a file path, so an AVFoundation engine can implement it. iOS can't match two behaviours: it always interrupts audio for **phone calls and Siri**, and **swiping an app away ends it**. Also, an iOS audio session that mixes with other apps (so they can't interrupt it) gets no lock-screen or headphone controls. The full table is in [spec 004's plan](../../specs/004-playback-service/plan.md#ios-parity-for-the-later-ios-port-nothing-built-now). When the iOS port comes, the engine port gains an *interrupted* event, shown as Paused and never resumed by itself.

## Consequences
- A call can ring over a song on Android unless Do Not Disturb is on.
- Two TrackDeck editions playing at once both sound, because neither yields.
- The player outlives the service: it belongs to the app, so the service only releases its session.
