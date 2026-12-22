# Local Navidrome test server

A Navidrome of our own for recording Subsonic fixtures and for manual tests (#248, testing skill section 4). It runs
on the PC, needs no Docker, and holds only generated test audio: never point it at personal music, and never record
fixtures from the owner's server.

## Start

```bash
./tools/navidrome/run.sh
```

- Downloads Navidrome **0.65.0** for Windows into `tools/navidrome/bin/` once (the release's checksum is checked),
  generates the test audio with `make-music.sh` (needs ffmpeg on PATH) and serves on `http://127.0.0.1:4599`.
  Port 4599, so it never collides with a real server on 4533. `bin/`, `data/` and `music/` are git-ignored.
- First start only, create the admin user without the web UI:
  `curl -X POST -H 'Content-Type: application/json' localhost:4599/auth/createAdmin -d '{"username":"mq","password":"mq-test-pw"}'`
- Scan the library: `./tools/navidrome/record.sh startScan x` (then delete the written `start_scan` folder), or the
  web UI's scan button.
- Players page (web UI, Settings -> Players): the "mediatheQ" player must have no forced transcoding or bitrate, or
  stream fixtures record the server's choice instead of the app's.

## Test audio

`make-music.sh` writes 8 CC0 sine-wave files, made-up tags: "First Album" by Test Artist (FLAC 16/44 with embedded
synced lyrics, FLAC 24/96 with a "feat." credit-only artist, MP3 320, Opus, a 6-channel FLAC; genre Ambient, label
Test Label, ReplayGain) and "Second Album" by Second Artist (an E-AC-3 5.1 file, two FLACs; genre Drone).

## Recording a fixture

```bash
./tools/navidrome/record.sh <endpoint> <case> [name=value ...] [--anonymous] [--password=PW]
```

Calls `rest/<endpoint>` with token auth as `mq` (or without credentials), strips credentials, host names and absolute
paths (`strip.py`) and writes `provider/subsonic/src/test/resources/subsonic/<endpoint_in_snake_case>/<case>.json`.
Before committing, this must print nothing:

```bash
grep -rnE '"(t|s|u|p|apiKey)"|mq-test-pw|192\.168|100\.|C:' provider/subsonic/src/test/resources/subsonic
```

`ping/plain_subsonic.json` is hand-written (a server without OpenSubsonic); every other fixture is recorded.
