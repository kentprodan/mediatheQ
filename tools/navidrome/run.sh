#!/usr/bin/env bash
# Local Navidrome for Subsonic fixtures and manual tests (docs/dev/navidrome-test-server.md). Port 4599, never 4533.
set -euo pipefail
cd "$(dirname "$0")"
VERSION=0.65.0
ZIP=navidrome_${VERSION}_windows_amd64.zip
BASE=https://github.com/navidrome/navidrome/releases/download/v${VERSION}
if [ ! -f bin/navidrome.exe ]; then
  mkdir -p bin
  curl -sSfL -o "bin/$ZIP" "$BASE/$ZIP"
  curl -sSfL -o bin/checksums.txt "$BASE/navidrome_checksums.txt"
  (cd bin && grep " $ZIP\$" checksums.txt | sha256sum -c -)
  unzip -oq "bin/$ZIP" -d bin
fi
[ -d music ] || ./make-music.sh
mkdir -p data
ND_SCANNER_SCHEDULE=0 ND_LOGLEVEL=warn exec bin/navidrome.exe --musicfolder music --datafolder data --port 4599 --address 127.0.0.1
