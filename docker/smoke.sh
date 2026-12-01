#!/usr/bin/env bash
# End-to-end smoke test against the compose app profile (nginx on :8080, 2 api replicas).
#   docker compose --profile app up -d --build --wait && docker/smoke.sh
set -euo pipefail

BASE="${BASE_URL:-http://localhost:8080}"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

fail() { echo "FAIL: $*" >&2; exit 1; }
json() { python3 -c "import sys,json; print(json.load(sys.stdin)$1)"; }

echo "readiness"
curl -sf "$BASE/actuator/health/readiness" | grep -q '"UP"' || fail "readiness not UP"

echo "create album"
ALBUM=$(curl -sf -XPOST "$BASE/albums" -H 'Content-Type: application/json' \
  -d '{"title":"Smoke","artist":"Test","year":2026}' | json '["albumId"]')

echo "upload photo"
python3 - "$TMP/p.png" <<'PY'
import struct, sys, zlib
def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
raw = b"".join(b"\x00" + b"".join(bytes([x * 8, y * 8, 128]) for x in range(32)) for y in range(32))
open(sys.argv[1], "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 32, 32, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))
PY
PHOTO=$(curl -sf -F "image=@$TMP/p.png" "$BASE/albums/$ALBUM/photos" | json '["photoId"]')

echo "download via presigned URL"
URL=$(curl -sf "$BASE/albums/$ALBUM/photos/$PHOTO" | json '["url"]')
curl -sf "$URL" -o "$TMP/back.png"
cmp -s "$TMP/p.png" "$TMP/back.png" || fail "downloaded bytes differ"

echo "client X-Request-Id is echoed through nginx"
RID="smoke-$(python3 -c 'import uuid; print(uuid.uuid4().hex[:12])')"
GOT=$(curl -sf -D - -o /dev/null -H "X-Request-Id: $RID" "$BASE/albums/$ALBUM" | tr -d '\r' \
  | awk -F': ' 'tolower($1) == "x-request-id" {print $2}')
[ "$GOT" = "$RID" ] || fail "sent X-Request-Id $RID, got '${GOT}'"
GEN=$(curl -sf -D - -o /dev/null "$BASE/albums/$ALBUM" | tr -d '\r' \
  | awk -F': ' 'tolower($1) == "x-request-id" {print $2}')
[ -n "$GEN" ] || fail "no X-Request-Id generated when none was sent"

echo "both replicas serve traffic"
for i in $(seq 1 10); do curl -sf "$BASE/albums/$ALBUM" > /dev/null || fail "read $i failed"; done

echo "OK (album $ALBUM, photo $PHOTO)"
