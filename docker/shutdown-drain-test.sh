#!/usr/bin/env bash
# Proves graceful shutdown drains in-flight requests: starts a slow (throttled) upload directly
# to api-1, runs `docker compose stop api-1` while it is mid-body, and checks the upload still
# completes with 201 and its photo is readable afterwards.
#
#   docker compose --profile app up -d --build --wait && docker/shutdown-drain-test.sh
#
# Takes ~15 s; kept out of smoke.sh for that reason. Restarts api-1 at the end.
# Negative control: STOP_TIMEOUT=2 overrides the compose stop_grace_period; the upload should then
# be cut off by SIGKILL and the script should FAIL.
set -euo pipefail

BASE="${BASE_URL:-http://localhost:8080}"
SIZE_BYTES="${SIZE_BYTES:-1500000}"   # ~1.5 MB
RATE="${RATE:-150k}"                  # bytes/s => ~10 s upload, inside the 20 s drain window
STOP_AFTER_S="${STOP_AFTER_S:-3}"
NETWORK="${NETWORK:-album-store_default}"
IMAGE="${IMAGE:-album-store/api:local}"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

fail() { echo "FAIL: $*" >&2; exit 1; }
json() { python3 -c "import sys,json; print(json.load(sys.stdin)$1)"; }
now() { python3 -c 'import time; print(f"{time.time():.1f}")'; }

ALBUM=$(curl -sf -XPOST "$BASE/albums" -H 'Content-Type: application/json' \
  -d '{"title":"Drain","artist":"Test","year":2026}' | json '["albumId"]')

# PNG signature + random bytes: passes format detection, large enough to upload slowly.
python3 -c "import os,sys; sys.stdout.buffer.write(b'\x89PNG\r\n\x1a\n' + os.urandom($SIZE_BYTES))" > "$TMP/big.png"

# The client runs in a throwaway container on the compose network so it can target api-1
# directly (bypassing nginx) and survives api-1 stopping. The api image already has curl.
echo "start throttled upload to api-1 ($SIZE_BYTES bytes at $RATE/s)"
docker run --rm --network "$NETWORK" -v "$TMP:/data:ro" --entrypoint curl "$IMAGE" \
  -s -o /dev/stdout -w '\n%{http_code}' --limit-rate "$RATE" \
  -F "image=@/data/big.png" "http://api-1:8080/albums/$ALBUM/photos" > "$TMP/out" &
CLIENT=$!

sleep "$STOP_AFTER_S"
echo "docker compose stop api-1 (upload in flight)"
T0=$(now)
docker compose stop ${STOP_TIMEOUT:+-t "$STOP_TIMEOUT"} api-1 > /dev/null 2>&1
T1=$(now)
STOP_S=$(python3 -c "print(round($T1 - $T0, 1))")

restart() { docker compose start api-1 > /dev/null 2>&1; docker compose up -d --wait api-1 > /dev/null 2>&1; }
wait "$CLIENT" || { restart; fail "client exited non-zero"; }
STATUS=$(tail -n1 "$TMP/out")
BODY=$(sed '$d' "$TMP/out")
echo "upload status: $STATUS; docker stop waited ${STOP_S}s"
[ "$STATUS" = "201" ] || { restart; fail "expected 201, got ${STATUS:-none}: $BODY"; }
python3 -c "import sys; sys.exit(0 if float('$STOP_S') > 1 else 1)" \
  || fail "stop returned in ${STOP_S}s; it should have waited for the in-flight upload"

PHOTO=$(echo "$BODY" | json '["photoId"]')
META=$(curl -sf "$BASE/albums/$ALBUM/photos/$PHOTO")
[ "$(echo "$META" | json '["status"]')" = "COMPLETED" ] || fail "photo not COMPLETED: $META"
[ "$(echo "$META" | json '["sizeBytes"]')" = "$((SIZE_BYTES + 8))" ] || fail "size mismatch: $META"

echo "restart api-1"
restart

echo "OK: in-flight upload completed during graceful shutdown (photo $PHOTO, stop took ${STOP_S}s)"
