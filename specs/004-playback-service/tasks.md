# 004 – Playback service: tasks

Status: Approved (2026-12-11)
Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md) · ADR: [0008](../../docs/adr/0008-playback-engine.md)

**Rules for every task:**
- Work on `feature/004-playback-service`, and check the branch before committing, because Android Studio shares this folder.
- Make one commit per task, starting with its ID (`004-T2: …`), only when green, and push it straight away.
- Green means `docker compose run --rm build`, `test` and `lint` pass. Also run `scripts/verify-guardrails.sh` for any task that touches build logic, the manifest's permissions or a guard rail (T2).
- Tests are named after the behaviour, in backticks. JUnit 5 and Kotest for JVM tests, Turbine for Flows. Device tests are JUnit 4.
- Merge only through the PR, after T6's sign-off and your approval.

The rules come first, in the domain, because they carry most of the tests. Then the Media3 adapter, the player bar, the library and app wiring, and the tablet.

## Tasks

- [x] **T1: Playback rules in the domain.**
  In a new package, `com.jetoh.trackdeck.core.domain.playback`:
  - `PlayerStatus`, `PlayerState`, `PlayerProblem`, `TapResult`;
  - the `PlaybackEngine` port, with its `EngineState`;
  - the `Player` class: `tap`, `play`, `pause`, `stop`, `seekTo`, `state`, `isBusy`;
  - the `TrackInPlayback` port (`isBusy`, `release`).

  `DeleteTrack` (library) gains `DeleteResult.InUse`, and releases an idle loaded track first.

  *Tests* (a fake engine and the existing fake repository):
  - a tap loads and nothing plays; another tap replaces it; tapping the loaded track changes nothing;
  - a tap while playing cues Up next; Stop loads Up next, ready and silent; the end loads it too; tapping Up next again changes nothing;
  - play, pause and resume keep the position; Stop returns to 0:00 and stays loaded; the end returns to 0:00 as Stopped and never plays on;
  - a flagged track (missing or damaged) is refused, with its health;
  - an engine error becomes Stopped with *PlaybackFailed*, with nothing thrown;
  - renaming the loaded track, or the Up next one, shows the new title; deleting the Up next track drops it;
  - delete: refused while playing or paused; a loaded idle track is released, then deleted.

  *Done when:* green. *(AC-1 to AC-3, AC-5 to AC-7, AC-22 to AC-24: the rules)*
  *Result:* green: `PlayerTest` 23 tests, `DeleteTrackTest` +2.
  - The engine reports the end and failures as events through a listener, rather than in its state, so the player reacts once to each.
  - `Player.state` is a `Flow`, which the ViewModels hold as state.
  - `TapResult.Refused` carries the title for the message, and a flagged track isn't cued either.
  - Until T2 binds the player, `:core:data` provides a stand-in `TrackInPlayback` that's never busy. Until T4, the edit screen shows *InUse* as the delete-failed message.

- [x] **T2: The Media3 engine and the playback service.**
  - The `media3-session` dependency, at the pinned 1.11.1.
  - `Media3PlaybackEngine` (`@Singleton`): audio focus off, noisy handling off, the local wake mode, prepare on load, the position every 100 ms while playing.
  - `PlaybackService` (`MediaSessionService`): outside controllers limited to play/pause by a pure filter function; `onTaskRemoved` as in the plan; started on the first load.
  - The manifest entries and permissions. Hilt bindings for `PlaybackEngine`, `Player` (one for the app) and `TrackInPlayback`.
  - **ADR-0008**, including the iOS parity table, and the ADR-0006 line.

  *Tests:*
  - JVM: the command filter allows only play/pause and reading state (AC-18);
  - device tests, run in T5:
    - load is ready and silent; plays a generated 3 s WAV to the end; Stop returns to 0; `seekTo` lands within 50 ms;
    - **latency:** 20 plays of a 0.2 s tone, measured to `playoutStartSystemTimeMs`; the worst is under 150 ms, and the median and worst are printed (AC-8);
    - it keeps playing while the test takes audio focus (AC-16);
    - a deleted file reports an error, with no crash (AC-23).

  *Done when:* green, `verify-guardrails.sh` passes, and the merged manifests of both editions are listed in the Result, with no `INTERNET`. *(AC-8, AC-12 to AC-14, AC-16 to AC-18, AC-23)*
  *Result:* green; `verify-guardrails.sh` all passed. The 7 device tests compile, and run in T5.
  - **Merged permissions, both editions:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, and Android's own `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. No `INTERNET`.
  - **Change from the plan:** Media3's player has added `ACCESS_NETWORK_STATE` since spec 002. It's used only to estimate streaming speed, so it's now removed with `tools:node="remove"` (ADR-0008, item 7). T5's device tests confirm playback doesn't need it.
  - Outside controls are limited twice: by the session's available commands, and by a `ForwardingPlayer` that ignores stop, skip and seek.
  - The exported service has lint's `ExportedService` warning suppressed, with a comment: Android's own controllers must reach it.
  - Media3's `@UnstableApi` parts (`Player.Commands.Builder`, `ForwardingPlayer`, `AnalyticsListener`, `setWakeMode`) are opted in with comments.
  - `kotlinx-coroutines-android` was added, at the pinned coroutines version, for `Dispatchers.Main`.
  - The stand-in `TrackInPlayback` in `:core:data` is gone: the `Player` is bound instead.

- [x] **T3: The player bar.**
  In `:feature:player`, replacing `ModulePlaceholder.kt`:
  - `PlayerViewModel`;
  - `PlayerBar(state, actions)`: the title; the status icon and word; Play/Pause and Stop at 56 dp; elapsed and remaining time; the position slider (drag only, seek on release); "Up next: …"; the problem line;
  - the green Playing and red Stopped constants, used for nothing else.
  - Previews in `:app` for Lite and Pro: Ready, Playing with Up next, Paused, Stopped, and a problem.

  *Tests:*
  - ViewModel: the status word for each state; elapsed and remaining from the position;
  - while dragging, the times follow and nothing seeks, and on release it seeks once; a tap without a drag doesn't seek;
  - every control has a TalkBack name.

  *Done when:* green. *(AC-9 to AC-11)*
  *Result:* green: `PlayerBarStateTest` (13) and `SeekDragTest` (6).
  - The drag rule is plain data (`SeekDrag`), tested on the JVM. The bar starts a drag only on Compose's `DragInteraction.Start`, and keeps the thumb where the rule says, so a tap neither moves it nor seeks. Whether the tablet's touches match is checked in T5.
  - The ViewModel is a thin pass-through. Its mapping (`toBar`), the status words and the button names are tested as plain functions, because the module has no Compose UI tests (none until a spec needs them).
  - Material 3's `Slider(value, …)` is deprecated here, so it uses the `SliderState` version, whose range parameter is called `trackRange`.
  - **Colours:** green `#4CAF50` and red `#FF6E6E`, 5.2:1 and 5.3:1 on the bar's background. `#EF5350` was tried first, but was only 4.1:1.

- [x] **T4: The library and the app.**
  - **Library:** tapping a row loads the track; a 56 dp **Edit** button on each row opens the edit screen; a refused tap shows "Can't play “…”: file missing" or "…: file damaged"; delete while busy shows "Stop the track before deleting it"; the `bottomBar` slot; the row's TalkBack action is "Load".
  - **App:** the player bar under the library; keep the screen on while resumed; the volume buttons control TrackDeck.
  - **README:** playing tracks, and the Do Not Disturb advice for shows.

  *Tests:*
  - Library ViewModel: a tap calls the player; a refused tap gives the message; Edit opens the editor for the right track;
  - Edit ViewModel: *InUse* gives the message and keeps the screen open.

  *Done when:* green. *(AC-1 to AC-4, AC-15, AC-19, AC-22, AC-24)*
  *Result:* green. `LibraryViewModelTest` +3, `EditTrackViewModelTest` +1.
  - **Change from the plan:** the library reaches the player through a one-method port, `TrackLoader` (`tap`), which `Player` implements, rather than the whole `Player`. This keeps the library's tests free of an engine and file store.
  - The row is now two targets: the row itself loads, with the TalkBack action "Load", and a 56 dp pencil button reads "Edit “…”".
  - The screen stays on through `FLAG_KEEP_SCREEN_ON` on the activity's window, which only applies while the activity is visible.

- [ ] **T5: On the tablet.** ⏸
  1. Update both editions in place, so the library is kept.
  2. **Device tests:** all pass. Record the latency median and worst.
  3. **Test audio:** generate a 5-minute WAV and a short click track, and push them to Downloads for you to import.
  4. **Manual checks, both editions:**
     - tap loads silently; Play; Pause; Stop; the end; Up next; seeking by dragging, and a tap on the bar that doesn't seek;
     - screen off, another app, swiping away, the notification, reopening;
     - another app's sound; a posted notification (`cmd notification post`); unplugging;
     - media keys over `adb` (MEDIA_STOP and MEDIA_NEXT do nothing; MEDIA_PLAY_PAUSE pauses and resumes);
     - the volume buttons; the screen staying on;
     - **importing 200 tracks during the 5-minute track**, listening for any dropout;
     - a flagged track refused; a file deleted mid-song stops cleanly;
     - renaming while playing; delete refused while playing;
     - Play latency by ear, with the click track.
  5. Screenshots in `screenshots/`, and TalkBack's text from the accessibility tree.

  *Done when:* every check passes, and the results are recorded here. *(AC-1 to AC-24 on the device)*

- [ ] **T6: PR, sign-off and merge.** ⏸
  The PR is labelled `spec:004`, `type:feature` and `edition:shared`, with all checks green. Fill in the checklist below, set the spec to Implemented, and merge after your approval.

## Acceptance checklist

| AC | Covered by | Met |
|---|---|---|
| AC-1 Tap loads, silent | T1, T4, T5 | |
| AC-2 Another tap replaces | T1, T5 | |
| AC-3 Up next while playing | T1, T5 | |
| AC-4 Edit button | T4, T5 | |
| AC-5 Play and Pause | T1, T2, T5 | |
| AC-6 Stop | T1, T2, T5 | |
| AC-7 The end | T1, T2, T5 | |
| AC-8 Under 150 ms | T2, T5 | |
| AC-9 Status with icon and word | T3, T5 | |
| AC-10 Elapsed and remaining | T3, T5 | |
| AC-11 Seek by dragging | T3, T5 | |
| AC-12 Foreground service | T2, T5 | |
| AC-13 Coming back | T5 | |
| AC-14 Service stops when idle | T2, T5 | |
| AC-15 Screen stays on | T4, T5 | |
| AC-16 Other sounds don't pause | T2, T5 | |
| AC-17 Unplugging doesn't pause | T2, T5 | |
| AC-18 Media buttons: play/pause only | T2, T5 | |
| AC-19 Volume buttons | T4, T5 | |
| AC-20 No dropouts during import | T5 | |
| AC-21 Never freezes | T5 | |
| AC-22 Flagged tracks refused | T1, T4, T5 | |
| AC-23 Failure mid-song | T1, T2, T5 | |
| AC-24 Edits and delete while playing | T1, T4, T5 | |
