# 002 – Track import

Status: Draft
Requirements: LIB-1, LIB-2, LIB-3, LIB-4, LIB-7. Also NFR-3 (cold start), NFR-6 (data survives updates), NFR-8 (no network), LIVE-5 (nothing heavy on the main thread).
Edition: shared (Lite and Pro)

## Summary
This is TrackDeck's first real feature: getting backing tracks **into the app**.
- **Import:** you pick one or more audio files with the system file picker. TrackDeck copies each into its own private storage, and reads its duration and a title.
- **Library:** imported tracks are listed, and they keep working if the original file is moved, renamed or deleted.
- **Health check:** every time the app starts, it checks that each track's file is still there and still readable. A broken track is flagged in the library, so you find it at soundcheck, not mid-song.

Nothing plays yet: playback is spec 004. Editing a track's title, colour or note, and deleting tracks, are spec 003. This spec shows the library as a simple list. The tile grid comes with sets in spec 006.

## User stories
- As a performer, I want to import several backing tracks at once from my tablet's storage, so I can set up a gig's worth of songs in one go.
- As a performer, I want imported tracks to keep working after I tidy up or delete the originals, so a cleanup in my Downloads folder never breaks a show.
- As a performer, I want each track to show its title and length straight after import, so I can tell the tracks apart and plan a set.
- As a performer, I want to be told clearly when a file can't be imported, and why, so I can fix it before the gig rather than discover a gap.
- As a performer, I want the app to check every track when it starts and flag any broken one, so problems appear in soundcheck, not mid-show.
- As a performer, I want the app to stay responsive while a large import is running, so I'm never stuck waiting on a frozen screen.

## Acceptance criteria

**Importing (LIB-1)**
- **AC-1** (LIB-1) **Given** the library screen, **when** I tap **Import**, **then** the system file picker opens (Storage Access Framework), filtered to audio files, and lets me choose **one or several** files. No storage permission is requested.
- **AC-2** (LIB-1) **Given** I pick files and confirm, **when** the import runs, **then** each file appears in the library once it has been copied and checked. I can see progress (for example "Importing 3 of 8"), and the rest of the screen stays usable (LIVE-5).
- **AC-3** (LIB-1) **Given** I cancel the file picker, **then** nothing changes.
- **AC-4** (LIB-1) **Given** an import of several files where some fail, **when** it finishes, **then** the successful ones are in the library, and a summary names each failed file with a plain-language reason: "not a supported audio format", "file is damaged or unreadable", "not enough storage space" or "couldn't read the file". One failure never cancels the rest.

**Private copy (LIB-2)**
- **AC-5** (LIB-2) **Given** a track has been imported, **when** the original file is moved, renamed or deleted, **then** the track is unaffected: the app only uses its own copy, in app-private storage (`filesDir/tracks/`).
- **AC-6** (LIB-2) **Given** an import is interrupted, because the app is killed, the device restarts or storage runs out, **then** no half-copied file is left behind, and no track appears in the library whose file is incomplete. The interrupted file is simply not imported, and the next start cleans up anything left over.
- **AC-7** (LIB-2) **Given** there isn't enough free space for a file, **then** that file fails with "not enough storage space" before the copy starts, where Android can tell in advance, and otherwise cleanly when the copy fails. Tracks already in the library are never touched.

**Formats and reading the file (LIB-3, LIB-4)**
- **AC-8** (LIB-3) Files in **WAV, MP3, M4A/AAC, FLAC and OGG (Vorbis and Opus)** import successfully. The test suite has a sample of each format.
- **AC-9** (LIB-3) A file that isn't audio, or is an unsupported audio format (for example MIDI), is rejected with "not a supported audio format". This is decided by **reading the file**, not by trusting its name or the type the picker reports. So a `.mp3` that is really a text file is rejected, and a correctly encoded file with the wrong extension is accepted.
- **AC-10** (LIB-4) **Given** a successful import, **then** the track's **duration** is read from the file, and its **title** is the original filename without its extension: `Mr Brightside (backing).mp3` becomes "Mr Brightside (backing)". Embedded tags are not used for the title (see Q2).
- **AC-11** (LIB-4) The library lists each track with its **title** and **duration** in `m:ss` (or `h:mm:ss` for an hour or more). Durations are formatted the same way regardless of the device's language and region, with the existing `formatDuration`.
- **AC-12** The track is stored with the fields from the domain model (scope §5): `id`, `title`, `fileName`, `originalName`, `durationMs`, `trimStartMs = 0`, `trimEndMs = null`, `colour` (the default colour, see Q1), `note = null` and `importedAt`. Trim and note aren't used yet, but they exist now so later specs need no migration for them.

**Startup health check (LIB-7)**
- **AC-13** (LIB-7) **Given** the app starts, **when** the library is shown, **then** every track is checked in the background: its file exists, has the size recorded at import, and still opens as audio with a readable duration. A track that fails shows a clear **"File missing"** or **"File damaged"** flag in the library, with an icon and words, not colour alone (NFR-7). It is announced by TalkBack.
- **AC-14** (LIB-7, NFR-3) The check never delays the app: the library is shown and usable straight away, and flags appear as the check finishes. With 200 tracks, the app still reaches an interactive screen in under 2 s, and the check completes in the background.
- **AC-15** (LIB-7) A flagged track stays in the library and isn't deleted automatically. Removing it is your choice (spec 003). If the problem goes away, the flag is cleared at the next start.

**Data safety (NFR-6, NFR-8)**
- **AC-16** (NFR-6) The library is stored in a Room database starting at schema version 1, with the schema exported to the repo. Every later schema change must come with a tested migration. This is set up now, so the first migration (likely spec 003) has something to test against.
- **AC-17** (NFR-8) Import adds no network access. The existing `verifyNoInternetPermission` check stays green for every variant.

## Edge cases & failure modes
- **Huge files**, such as a 20-minute WAV of 200 MB or more: the copy is streamed rather than loaded into memory, shows progress, and doesn't freeze the UI. Q3 asks whether large imports need a Cancel button.
- **The same file imported twice:** it becomes two separate tracks, with two copies. See Q4.
- **Two files with the same name** from different folders: both import. Their private copies get unique names (`<id>.<ext>`), so they can't overwrite each other. Both titles are the same until edited (spec 003).
- **Filenames** with emoji, accents, very long names or no extension: the title is the name without its last extension, or the whole name if there is none. Nothing is lost or garbled.
- **Picker returns a cloud file** (for example Google Drive) that isn't on the device: if it can be read, it imports; if not, it fails with "couldn't read the file". The app itself never goes online (NFR-8). Android's own provider fetches the file.
- **Permission to the picked file is revoked** mid-import: that file fails with "couldn't read the file", and the rest continue.
- **App killed mid-import:** see AC-6. Files already finished are kept, and the interrupted one is cleaned up.
- **Zero-length or truncated audio:** rejected as "file is damaged or unreadable" if no duration can be read.
- **Very short tracks** (under 1 s) are allowed, because a click or a sting can be very short.
- **Device storage moved or app data cleared:** the library is empty, so there's nothing to flag. That's the honest state.
- **Health check finds a track whose file is fine but not where expected:** it's flagged "File missing". The check never guesses or relinks files.
- **Storage fills up between import and a later start:** existing tracks are unaffected, because the check only reads.

## Out of scope
- Playing tracks, or any audio output (spec 004).
- Editing title, tile colour or note, and deleting tracks (spec 003). There's no way to remove a track yet. Removing a test import means clearing the app's data.
- Sets, the tile grid, ordering and the active track (specs 005 and 006).
- Reading embedded tags (ID3, Vorbis comments) for titles, artists or artwork.
- Waveforms, BPM detection and trim. Trim's fields exist (AC-12), but nothing uses them.
- Import over Wi-Fi, from a browser or from other apps through "Share" (Pro, §3.2).
- Export or backup (scope §9 Q8).
- Changing or re-encoding the audio. Files are copied byte for byte.

## Open questions
1. **Default tile colour.** The palette is spec 003's job (LIB-5), but every imported track needs a `colour` now. **Recommended:** a single neutral default, a dark grey that's neither amber, violet, green nor red. Spec 003 defines the palette with that grey as its first entry, and adds the colour picker.
2. **Title from tags?** LIB-4 says the title defaults to the filename. Many backing tracks have better titles in their tags, but also junk ("Track 01", or a store's name). **Recommended:** filename only in this spec, as the scope says. Revisit with spec 003's editing.
3. **Cancel during import?** **Recommended:** yes, one **Cancel** button while importing. It stops after the current file, keeps what has finished, and cleans up the partial one. It's cheap, and useful when you pick the wrong folder of large WAVs.
4. **Duplicates.** **Recommended:** allow them, as two separate tracks, because you may want the same song with two different end actions or notes later. Detecting duplicates by content can come later if it turns out to be a problem.
5. **Library sort order.** **Recommended:** alphabetical by title, case-insensitive. That's easiest to scan, and stable as titles are edited in spec 003. The alternative is import order, newest last.
6. **How deep is "still plays" (LIB-7)?** A full decode of 200 tracks at every start would take far too long. **Recommended:** check that the file exists, its size matches, its container opens with an audio track, and its duration can be read. That catches deleted, truncated and replaced files. Damage deep inside a file is out of reach without a full decode. Spec 004 (playback) will also report a playback error loudly if one happens.
