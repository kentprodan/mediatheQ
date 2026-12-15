#!/usr/bin/env bash
# Generated CC0 test audio (sine waves with made-up tags): no personal music ever goes into fixtures.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf music && mkdir -p "music/Test Artist/First Album" "music/Second Artist/Second Album"
tone() { ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=$1:duration=$2:sample_rate=$3" "${@:4}"; }
A="music/Test Artist/First Album"
B="music/Second Artist/Second Album"
common=(-metadata album_artist="Test Artist" -metadata album="First Album" -metadata date=2020 -metadata genre="Ambient" -metadata label="Test Label" -metadata REPLAYGAIN_TRACK_GAIN="-6.50 dB")
tone 440 12 44100 -ac 2 -sample_fmt s16 "${common[@]}" -metadata title="Sine One" -metadata artist="Test Artist" -metadata track=1 \
  -metadata LYRICS="[00:00.00]First line
[00:05.00]Second line" "$A/01 Sine One.flac"
tone 523 12 96000 -ac 2 -sample_fmt s32 -bits_per_raw_sample 24 "${common[@]}" -metadata title="Sine Two" -metadata artist="Test Artist feat. Guest Singer" -metadata track=2 "$A/02 Sine Two.flac"
tone 587 12 44100 -ac 2 -b:a 320k "${common[@]}" -metadata title="Sine Three" -metadata artist="Test Artist" -metadata track=3 "$A/03 Sine Three.mp3"
tone 659 12 48000 -ac 2 -c:a libopus -b:a 128k "${common[@]}" -metadata title="Sine Four" -metadata artist="Test Artist" -metadata track=4 "$A/04 Sine Four.opus"
tone 698 12 48000 -af "pan=5.1|c0=c0|c1=c0|c2=c0|c3=c0|c4=c0|c5=c0" -sample_fmt s16 "${common[@]}" -metadata title="Sine Surround" -metadata artist="Test Artist" -metadata track=5 "$A/05 Sine Surround.flac"
second=(-metadata album_artist="Second Artist" -metadata album="Second Album" -metadata date=2023 -metadata genre="Drone")
tone 784 12 48000 -af "pan=5.1|c0=c0|c1=c0|c2=c0|c3=c0|c4=c0|c5=c0" -c:a eac3 -b:a 640k -f mp4 "${second[@]}" -metadata title="Sine Eac3" -metadata artist="Second Artist" -metadata track=1 "$B/01 Sine Eac3.m4a"
tone 880 12 44100 -ac 2 -sample_fmt s16 "${second[@]}" -metadata title="Sine Six" -metadata artist="Second Artist" -metadata track=2 "$B/02 Sine Six.flac"
tone 988 12 44100 -ac 2 -sample_fmt s16 "${second[@]}" -metadata title="Sine Seven" -metadata artist="Second Artist" -metadata track=3 "$B/03 Sine Seven.flac"
