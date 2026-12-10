#!/usr/bin/env bash
# Generates the small audio files the audio-probe device tests read (spec 002, T6; AC-8, AC-9).
# The output is committed, so this only needs to run again to change the fixtures.
# ffmpeg comes from an image pinned by digest (ADR-0003); runs on macOS bash 3.2 and Linux.
set -euo pipefail

FFMPEG_IMAGE="linuxserver/ffmpeg:9.0.2-cli-ls92@sha256:e8310ad08911ce7adada3a4d84f25050ded91fbe28beb58a6dff4338d824f809"
cd "$(dirname "$0")/.." || exit 2
OUT="core/playback/src/androidTest/assets/fixtures"
mkdir -p "$OUT"

ffmpeg() {
  docker run --rm -v "$PWD/$OUT:/out" -w /out "$FFMPEG_IMAGE" -hide_banner -loglevel error -y "$@"
}

# One second of a 440 Hz tone, mono, low rate: each file is a few KB.
TONE=(-f lavfi -i "sine=frequency=440:duration=1" -ac 1 -map_metadata -1)
ffmpeg "${TONE[@]}" -ar 8000 -c:a pcm_s16le tone.wav
ffmpeg "${TONE[@]}" -ar 22050 -c:a libmp3lame -b:a 32k tone.mp3
ffmpeg "${TONE[@]}" -ar 22050 -c:a aac -b:a 32k tone.m4a
ffmpeg "${TONE[@]}" -ar 8000 -c:a flac tone.flac
ffmpeg "${TONE[@]}" -ar 22050 -c:a libvorbis -q:a 0 tone-vorbis.ogg
ffmpeg "${TONE[@]}" -ar 48000 -c:a libopus -b:a 16k tone-opus.ogg

# Files that must not import (AC-9), and one that must despite its name.
printf 'These are rehearsal notes, not audio.\n' > "$OUT/text-as.mp3"
head -c 24 "$OUT/tone.wav" > "$OUT/truncated.wav" # cut inside the header: looks like WAV, can't be read
: > "$OUT/empty.mp3"
cp "$OUT/tone.mp3" "$OUT/misnamed.wav" # MP3 data with a .wav name: identified by content
# A minimal standard MIDI file (header, one track holding only "end of track"): not a supported format.
printf 'MThd\000\000\000\006\000\000\000\001\000\140MTrk\000\000\000\004\000\377\057\000' > "$OUT/tune.mid"

ls -l "$OUT"
