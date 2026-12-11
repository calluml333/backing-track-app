# 004 – Playback service: plan

Status: Approved (2026-12-11)
Spec: [spec.md](spec.md), approved 2026-12-11.

## Approach
- **Rules in the domain** (ADR-0006): what a tap does (load, cue or refuse), what happens at the end, and when a track can be deleted. These are plain Kotlin in `:core:domain`, in a new `playback` package, tested on the JVM against a fake engine.
- **One thin adapter** in `:core:playback`: a Media3 `ExoPlayer`, created once for the app, behind a domain port, `PlaybackEngine`. The same player is shown to Android through a `MediaSessionService`, which keeps it in a foreground service (LIVE-1) and draws the notification.
- **UI:**
  - `:feature:player` gets the player bar and its ViewModel.
  - `:feature:library` gets tap-to-load and an Edit button on each row.
  - `:app` puts the player bar under the library, because features don't depend on each other.
- **Why this shape, and why no audio focus:** recorded in a new **ADR-0008**.

## Domain (`com.jetoh.trackdeck.core.domain.playback`)

```kotlin
enum class PlayerStatus { READY, PLAYING, PAUSED, STOPPED }

/** What the player bar shows. null fields mean nothing is loaded or cued. */
data class PlayerState(
    val loaded: Track? = null,       // kept up to date from the repository, so a renamed track shows its new title (AC-24)
    val status: PlayerStatus = PlayerStatus.READY,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val upNext: Track? = null,       // AC-3
    val problem: PlayerProblem? = null,
)

sealed interface PlayerProblem {
    data class CantLoad(val title: String, val health: TrackHealth) : PlayerProblem   // AC-22
    data class PlaybackFailed(val title: String) : PlayerProblem                      // AC-23
}

sealed interface TapResult { data object Loaded; data object Cued; data object Unchanged; data class Refused(val health: TrackHealth) }
```

**Port** (implemented in `:core:playback`):

```kotlin
interface PlaybackEngine {
    val events: StateFlow<EngineState>   // status, position, duration, ended, error
    fun load(path: String)               // prepares the file, ready to play, silent (AC-1)
    fun play(); fun pause()
    fun stop()                           // back to 0:00, still loaded (AC-6)
    fun seekTo(positionMs: Long)
    fun unload()
}
```

**`Player`** (a plain class, one per app):
- `tap(id)`:
  - nothing playing → load it, unless it's flagged missing or damaged (`Refused`, AC-22);
  - playing → cue it as Up next (AC-3);
  - the same track → `Unchanged`.
- `play()`, `pause()`, `stop()` and `seekTo()` pass through. `stop()` also loads Up next (AC-3).
- **The track ends** → back to 0:00 as STOPPED, and Up next loads (AC-7). It never plays on.
- **An engine error** → STOPPED with `PlaybackFailed` (AC-23). Nothing is thrown.
- `state: StateFlow<PlayerState>` combines the engine's state with the repository's live track list. So renaming shows straight away, and a track deleted elsewhere is dropped from Up next.
- `isBusy(id)`: true while the track is playing or paused (AC-24).

**Delete** (spec 003's `DeleteTrack`):
- gains `DeleteResult.InUse` when `isBusy`, shown as "Stop the track before deleting it";
- unloads a loaded but idle track before deleting it.

It reaches the player through a small port, `TrackInPlayback { fun isBusy(id); fun release(id) }`, so delete doesn't depend on the whole player.

## Adapter (`:core:playback`)
**`Media3PlaybackEngine`** (`@Singleton`) owns one `ExoPlayer`, built on the main thread when first needed:
- `setAudioAttributes(music, handleAudioFocus = false)`: never pauses, lowers or asks other apps to stop (AC-16, ADR-0008).
- `setHandleAudioBecomingNoisy(false)`: unplugging doesn't pause (AC-17).
- `setWakeMode(C.WAKE_MODE_LOCAL)`: the CPU stays awake with the screen off (AC-12).
- `load()` calls `setMediaItem` and `prepare()` with `playWhenReady = false`, so Play only has to start the audio (AC-8).
- **Position:** read every 100 ms while playing, from a coroutine on the main thread (AC-10). `ExoPlayer` decodes and plays on its own thread, so the screen's work never touches the audio.

**`PlaybackService`** (`MediaSessionService`, `@AndroidEntryPoint`):
- Wraps the same player in a `MediaSession`. Media3 then promotes the service to the foreground while playing, and draws the media notification (AC-12).
- `onConnect` limits every outside controller (notification, lock screen, Bluetooth, headphones) to **play/pause and reading state** (AC-18).
- `onTaskRemoved`: stops the service if nothing is playing; otherwise playback carries on (AC-12, AC-14).
- **Started** with `startService` when a track is first loaded, while the app is in front, so the session exists before Play.

**Manifest** (`:core:playback`, merged):
- the service, with `foregroundServiceType="mediaPlayback"`;
- the permissions `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and `WAKE_LOCK`;
- **no `INTERNET`**: `verifyNoInternetPermission` checks the merged manifest of both editions.
- The media notification doesn't need `POST_NOTIFICATIONS` on Android 13 and later, because media session notifications are exempt.

**New dependency:** `androidx.media3:media3-session`, the same pinned 1.11.1 (ADR-0003, no version change).

## UI
**Library (`:feature:library`):**
- Tapping a row calls `LibraryViewModel.load(id)` → `Player.tap(id)` (AC-1, AC-2, AC-3).
- A refused tap shows a snackbar: "Can't play “…”: file missing" (AC-22).
- Each row gets a 56 dp **Edit** icon button, named "Edit “…”" for TalkBack, which opens spec 003's edit screen (AC-4).
- The row's TalkBack action becomes "Load".
- `LibraryScreen` gains a `bottomBar` slot for the player bar.

**Player bar (`:feature:player`):** `PlayerBar(state, actions)` and `PlayerViewModel`.
- Shows the title, the status icon and word (AC-9), Play/Pause and Stop (56 dp), elapsed and remaining time (`formatDuration`), and a slider for position.
- **Slider:** the times follow your finger while you drag, and `seekTo` runs only on release (`onValueChangeFinished`). A tap without a drag does nothing (AC-11). That needs a small custom gesture on top of Material's `Slider`, which seeks on tap.
- Shows "Up next: …" when a track is cued.
- Shows the problem line for AC-22 and AC-23, in plain colours, never red.
- **Green** is used only for the Playing status, and **red** only for Stopped. They're named constants in the player module, so they're never the accent.

**App (`:app`):**
- `MainActivity` passes `PlayerBarRoute()` as the library's `bottomBar`.
- `window` gets `FLAG_KEEP_SCREEN_ON` while the activity is resumed (AC-15).
- `volumeControlStream = STREAM_MUSIC`, so the volume buttons control TrackDeck (AC-19).

## How each acceptance criterion is tested
| AC | JVM tests | Device tests | Manual, on the tablet |
|---|---|---|---|
| AC-1, AC-2 | `Player`: tap loads; another tap replaces it; nothing plays | Engine: `load` makes it ready, silent | Tap rows |
| AC-3 | `Player`: tap while playing cues; Stop or the end loads Up next; repeat taps change nothing | | Tap during a song |
| AC-4 | Library VM: tap loads, Edit opens the editor | | ✓ |
| AC-5, AC-6, AC-7 | `Player`: play, pause, stop, the end | Engine: plays a generated WAV to the end; stop returns to 0 | ✓ |
| AC-8 | | **Latency test:** loads a WAV, then 20 × `play()` and measures to Media3's `onAudioPositionAdvancing` (`playoutStartSystemTimeMs`). Median and worst are recorded, and the worst must be under 150 ms | Also by ear |
| AC-9 | Player VM: status word per state | | TalkBack text from the accessibility tree |
| AC-10, AC-11 | Player VM: times; a seek only on release | Engine: `seekTo` lands within 50 ms | Drag; tap the bar |
| AC-12 to AC-14 | | Service starts and stops | Screen off, switch apps, swipe away, reopen |
| AC-15, AC-19 | | | ✓ |
| AC-16 | | Engine keeps playing while the test takes audio focus | Another app's sound; `cmd notification post` |
| AC-17 | | Engine built with noisy handling off | Unplug a cable or Bluetooth |
| AC-18 | `PlaybackService` command filter as a pure function: only play/pause allowed | | `adb shell input keyevent` MEDIA_STOP, MEDIA_NEXT, MEDIA_PLAY_PAUSE |
| AC-20, AC-21 | | | Import 200 tracks during a long track, listening for dropouts |
| AC-22, AC-23 | `Player`: flagged tracks refused; an engine error becomes STOPPED with a message | Engine: a deleted file reports an error, no crash | Delete a private file over `adb` mid-song |
| AC-24 | `DeleteTrack`: refused while busy, unloads when idle; `Player` shows renamed titles | | Rename and delete while playing |

**Test audio:** device tests generate their own WAVs, as spec 002 does: a 0.2 s tone for latency, and 3 s for end and seek. The tablet checks need a **long track** (a few minutes) for listening. I'll generate a 5-minute WAV and push it to Downloads.

## Risks
| Risk | Mitigation |
|---|---|
| **Ignoring audio focus goes against Android's guidance**, and a call may ring over a song. | Recorded in ADR-0008. It's what the scope asks for (LIVE-3). The README recommends Do Not Disturb for shows. |
| **Foreground start rules** (Android 12+) refuse to start a foreground service from the background. | The service is started while the app is in front (on load), and Media3 promotes it when playing. Checked on the tablet with the screen off and from another app. |
| Media3's session library declares a permission we don't want. | `verifyNoInternetPermission` checks the merged manifest. The merged permissions are listed in T1's result. |
| **Latency** includes the device's own output delay, which Media3 can't see. | The device test measures to playout start, and the tablet check confirms by ear with a sharp click. If it's over 150 ms, the plan tries a smaller audio buffer before anything else. |
| The custom slider gesture fights Material's `Slider`. | It's a thin `pointerInput` layer, with a fallback: a plain `Slider` that ignores taps by checking the drag distance. |
| `onTaskRemoved`'s default differs between Media3 versions. | Overridden explicitly, and checked on the tablet. |

## iOS parity (for the later iOS port; nothing built now)
The aim is the **same behaviour on both platforms**, wherever iOS allows it. This is from Apple's AVFoundation documentation as I know it. The iOS spec must confirm each point on a real device.

**Shared by design:**
- The **rules** (`Player`, tap → load, cue or refuse, the end, delete while busy) are plain Kotlin in `:core:domain`, so an iOS app reuses them unchanged (scope §1, *portable core*).
- `PlaybackEngine` uses only domain types and a file path, with no Media3 types. So an AVFoundation engine (`AVAudioPlayer` or `AVAudioEngine`) can implement it.

| Spec 004 | Android | iOS | Same? |
|---|---|---|---|
| Load, then play; under 150 ms (AC-1, AC-8) | `prepare()`, then `play()` | `prepareToPlay()`, then `play()` | ✅ |
| Plays with the screen off or in another app (AC-12) | Foreground service | The `audio` background mode | ✅ |
| **Swiping the app away** keeps playing (AC-12) | Yes | **No:** iOS ends the app, and the sound stops | ❌ iOS can't |
| Screen stays on (AC-15) | `FLAG_KEEP_SCREEN_ON` | `isIdleTimerDisabled` | ✅ |
| Volume buttons (AC-19) | `STREAM_MUSIC` | Always the media volume | ✅ |
| **Other apps' sound** doesn't pause it (AC-16) | Audio focus ignored | The `.playback` session with `.mixWithOthers` | ✅, with a catch (below) |
| **A phone call** doesn't pause it (AC-16) | Carries on | **No:** iOS always interrupts audio for a call, and Siri too | ❌ iOS can't |
| Unplugging doesn't pause (AC-17) | Noisy handling off | iOS pauses on unplug, but the app can resume straight away on the route change | ≈ a brief gap, possibly |
| Media buttons: play/pause only (AC-18) | Session command filter | `MPRemoteCommandCenter`: only play and pause enabled | ✅, but see the catch |
| Lock-screen controls and notification (AC-12) | Media notification | *Now Playing* on the lock screen | ✅, but see the catch |

**The catch on iOS.** With `.mixWithOthers`, other apps can't interrupt TrackDeck, but iOS then **doesn't show it on the lock screen and ignores media buttons**. So iOS has to choose between:
- **never interrupted by other apps**, with no lock-screen or headphone controls; or
- **lock-screen and headphone controls**, accepting that another app starting audio interrupts TrackDeck.

On stage I'd choose the first, which matches Android's priority (LIVE-3). The iOS spec decides.

**What iOS will need from the shared rules:** an **interrupted** event, for when a call or Siri stops the sound. The `Player` would show it as Paused, with "Interrupted by a call", and **wouldn't resume by itself**, so you decide when the song continues. That's a small addition to `PlaybackEngine`, made with the iOS spec. It isn't added now, because Android never needs it (CLAUDE.md: *nothing speculative*).

**Recorded in the scope:** §3.1 gets a note that, on iOS, phone calls and swiping the app away stop playback, which the platform doesn't allow apps to prevent.

## ADRs
- **ADR-0008 (new): Playback engine.** One app-wide `ExoPlayer` behind the `PlaybackEngine` port, shown to Android through a `MediaSessionService`. It ignores audio focus and becoming-noisy, and outside controllers are limited to play/pause. It includes the iOS parity table above, so the iOS port starts from the same decisions.
- **ADR-0006:** one line saying delete now asks the player first (AC-24).
