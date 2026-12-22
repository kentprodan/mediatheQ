#!/usr/bin/env bash
# Records a fixture from the local test server: record.sh <endpoint> <case> [k=v ...] [--anonymous] [--password=PW]
# Writes provider/subsonic/src/test/resources/subsonic/<endpoint_snake>/<case>.json, stripped by strip.py.
set -euo pipefail
cd "$(dirname "$0")"
endpoint=$1 case=$2; shift 2
password=mq-test-pw anonymous=0 params=()
for a in "$@"; do
  case $a in --anonymous) anonymous=1 ;; --password=*) password=${a#--password=} ;; *) params+=(--data-urlencode "$a") ;; esac
done
auth=()
if [ $anonymous = 0 ]; then
  salt=$(openssl rand -hex 8)
  token=$(printf '%s%s' "$password" "$salt" | md5sum | cut -d' ' -f1)
  auth=(--data-urlencode u=mq --data-urlencode "t=$token" --data-urlencode "s=$salt")
fi
snake=$(echo "$endpoint" | sed -E 's/([a-z0-9])([A-Z])/\1_\2/g' | tr 'A-Z' 'a-z')
out=../../provider/subsonic/src/test/resources/subsonic/$snake/$case.json
mkdir -p "$(dirname "$out")"
curl -sSf -G "http://127.0.0.1:4599/rest/$endpoint" --data-urlencode v=1.16.1 --data-urlencode c=mediatheQ \
  --data-urlencode f=json "${auth[@]}" "${params[@]}" | python -I strip.py > "$out"
echo "$out"
