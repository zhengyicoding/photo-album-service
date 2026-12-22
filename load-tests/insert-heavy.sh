#!/usr/bin/env bash
# M4 before/after: one InsertHeavy run against the running compose stack, plus DB round trips per
# operation from pg_stat_statements (enabled in docker/docker-compose.yml since M1).
#
#   load-tests/insert-heavy.sh <rate> <durationSeconds>
#
# Run from the repo root on a fresh stack started with the IDS_MODE and INSERT_BATCHING under test:
#   docker compose --profile app down -v && IDS_MODE=hilo INSERT_BATCHING=on docker compose --profile app up -d --build --wait
#
# Steps: a 30 s warm-up at the same rate (not measured), then pg_stat_statements_reset() and a
# snapshot of the replicas' album.db.statements / album.insert.batch.size meters, then the measured
# run. Round trips are counted twice: server-side statements (pg_stat_statements) and client
# executions (album.db.statements, where a JDBC batch counts once). Writes load-tests/reports/<UTC id>/: summary.md, summary.json, pg_stat_statements.tsv,
# requests-*.tsv (one row per request, from the simulation) and the Gatling console logs.
set -euo pipefail
RATE=${1:?rate}
DURATION=${2:?durationSeconds}
SIM=com.example.album.load.InsertHeavy
ID=$(date -u +%Y%m%dT%H%M%SZ)
OUT=load-tests/reports/$ID
mkdir -p "$OUT"

psql() { docker compose exec -T postgres psql -U album -d album -At -F $'\t' -c "$1"; }
gatling() {
  ./gradlew -q :load-tests:gatlingRun --simulation "$SIM" -Prate="$RATE" -PdurationSeconds="$1" -PseedAlbums="$2" \
    -ProwsFile="$PWD/$OUT/requests-$3.tsv" > "$OUT/gatling-$3.log" 2>&1
  ls -td load-tests/build/reports/gatling/insertheavy-* | head -1
}

flag() { for r in api-1 api-2; do docker compose --profile app exec -T "$r" printenv "$1" || echo "$2 (unset)"; done | sort -u | tr '\n' ' '; }
MODES=$(flag IDS_MODE identity)
BATCHING=$(flag INSERT_BATCHING off)
echo "IDS_MODE on the replicas: $MODES; INSERT_BATCHING: $BATCHING"

# Client-side meters summed over both replicas, as one JSON object:
# {"statements": {"insert/batch=false": n, ...}, "batches": {"photo": [count, rows], ...}}
meters() {
  for r in api-1 api-2; do
    for t in select insert update delete other; do
      for b in true false; do
        printf 'statements\t%s/batch=%s\t' "$t" "$b"
        docker compose --profile app exec -T "$r" curl -s "http://localhost:8080/actuator/metrics/album.db.statements?tag=type:$t&tag=batch:$b" || true
        echo
      done
    done
    for t in album photo; do
      printf 'batches\t%s\t' "$t"
      docker compose --profile app exec -T "$r" curl -s "http://localhost:8080/actuator/metrics/album.insert.batch.size?tag=table:$t" || true
      echo
    done
  done | python3 -I -c '
import json, sys
out = {"statements": {}, "batches": {}}
for line in sys.stdin:
    kind, key, body = (line.rstrip("\n").split("\t", 2) + [""])[:3]
    try:
        m = {x["statistic"]: x["value"] for x in json.loads(body)["measurements"]}
    except (ValueError, KeyError, TypeError):
        m = {}  # meter not registered yet on this replica
    if kind == "statements":
        out["statements"][key] = out["statements"].get(key, 0) + int(m.get("COUNT", 0))
    else:
        c, rows = out["batches"].get(key, [0, 0])
        out["batches"][key] = [c + int(m.get("COUNT", 0)), rows + int(m.get("TOTAL", 0))]
print(json.dumps(out))'
}

echo "warm-up: ${RATE}/s for 30 s"
gatling 30 100 warmup > /dev/null

seq_state() { psql "SELECT (SELECT last_value FROM album_id_seq), (SELECT last_value FROM photo_id_seq), (SELECT count(*) FROM album), (SELECT count(*) FROM photo WHERE status = 'COMPLETED'), (SELECT count(*) FROM photo)"; }
BEFORE=$(seq_state)
psql "SELECT pg_stat_statements_reset()" > /dev/null
METERS_BEFORE=$(meters)

echo "measured: ${RATE}/s for ${DURATION} s"
REPORT=$(gatling "$DURATION" 100 measured)

AFTER=$(seq_state)
METERS_AFTER=$(meters)
psql "SELECT s.calls, s.rows, regexp_replace(s.query, '\s+', ' ', 'g') FROM pg_stat_statements s JOIN pg_database d ON d.oid = s.dbid WHERE d.datname = 'album' ORDER BY s.calls DESC" > "$OUT/pg_stat_statements.tsv"

python3 -I - "$OUT" "$RATE" "$DURATION" "$MODES" "$BATCHING" "$METERS_BEFORE" "$METERS_AFTER" "$BEFORE" "$AFTER" "$(git rev-parse HEAD)" "$(git status --porcelain | wc -l | tr -d ' ')" "$REPORT" <<'PY'
import json, sys
out, rate, duration, modes, batching, meters_before, meters_after, before, after, commit, dirty, report = sys.argv[1:]
mb, ma = json.loads(meters_before), json.loads(meters_after)
client = {k: ma["statements"][k] - mb["statements"].get(k, 0) for k in ma["statements"]}
client = {k: v for k, v in client.items() if v}
batches = {}
for t, (c, rows) in ma["batches"].items():
    c0, r0 = mb["batches"].get(t, [0, 0])
    if c - c0:
        batches[t] = {"batches": c - c0, "rows": rows - r0, "rows_per_batch": round((rows - r0) / (c - c0), 3)}
b = [int(x) for x in before.split("\t")]; a = [int(x) for x in after.split("\t")]
album_seq, photo_seq = a[0] - b[0], a[1] - b[1]
albums, completed, photos = a[2] - b[2], a[3] - b[3], a[4] - b[4]

calls = {}
other = []
for line in open(f"{out}/pg_stat_statements.tsv"):
    c, rows, q = line.rstrip("\n").split("\t", 2)
    c = int(c)
    if q.startswith("INSERT INTO album"):
        calls["album_insert"] = calls.get("album_insert", 0) + c
    elif q.startswith("SELECT nextval('photo_id_seq') FROM album"):
        calls["photo_reserve"] = calls.get("photo_reserve", 0) + c
    elif q.startswith("INSERT INTO photo"):
        calls["photo_insert"] = calls.get("photo_insert", 0) + c
    elif q.startswith("UPDATE photo SET status = 'COMPLETED'"):
        calls["photo_complete"] = calls.get("photo_complete", 0) + c
    elif q.startswith("SELECT nextval($1::regclass)"):
        calls["hilo_nextval"] = calls.get("hilo_nextval", 0) + c
    else:
        other.append({"calls": c, "query": q})

hilo = calls.get("hilo_nextval", 0) > 0
# hilo: each block is one nextval round trip; the sequence advanced by 1000 per block.
album_blocks = album_seq // 1000 if hilo else 0
photo_blocks = photo_seq // 1000 if hilo else 0
assert album_blocks + photo_blocks == calls.get("hilo_nextval", 0), (album_blocks, photo_blocks, calls)

album_rt = calls.get("album_insert", 0) + album_blocks
photo_rt = calls.get("photo_reserve", 0) + calls.get("photo_insert", 0) + calls.get("photo_complete", 0) + photo_blocks
import math
reqs = {}
for line in open(f"{out}/requests-measured.tsv"):
    op, start, rt, status = line.rstrip("\n").split("\t")
    reqs.setdefault(op, []).append((int(start), int(rt), int(status)))
def pct(sorted_vals, p):  # nearest rank
    return sorted_vals[max(0, math.ceil(p / 100 * len(sorted_vals)) - 1)] if sorted_vals else None
def http_stats(rows):
    ok = sorted(rt for _, rt, st in rows if st == 201)
    starts = [s for s, _, _ in rows]
    span = (max(starts) - min(starts)) / 1000 if len(starts) > 1 else None
    return {"requests": len(rows), "ok": len(ok), "ko": len(rows) - len(ok),
            "no_response": sum(1 for _, rt, st in rows if st == 0),
            "p50_ms": pct(ok, 50), "p95_ms": pct(ok, 95), "p99_ms": pct(ok, 99), "max_ms": ok[-1] if ok else None,
            "ok_per_s": round(len(ok) / int(duration), 2)}
summary = {
    "id": out.split("/")[-1], "commit": commit, "dirty_files": int(dirty), "ids_mode": modes.strip(), "insert_batching": batching.strip(),
    "offered_rate": float(rate), "duration_s": int(duration), "gatling_report": report,
    "db": {
        "album_rows": albums, "photo_rows": photos, "photo_completed": completed,
        "album_round_trips": album_rt, "photo_round_trips": photo_rt,
        "album_round_trips_per_create": album_rt / albums if albums else None,
        "photo_round_trips_per_upload": photo_rt / photos if photos else None,
        "statement_calls": calls, "album_blocks": album_blocks, "photo_blocks": photo_blocks,
        "other_statements": other,
        # Client executions (album.db.statements): a JDBC batch is one, however many rows and
        # rewritten statements it carries. Includes the app's own background queries (sweeper).
        "client_executions": client,
        "insert_batches": batches,
    },
    "http": {},
}
for name in ["album_create", "photo_upload"]:
    summary["http"][name] = http_stats(reqs.get(name, []))
summary["http"]["all"] = http_stats([r for rs in reqs.values() for r in rs])
json.dump(summary, open(f"{out}/summary.json", "w"), indent=2)
d, h = summary["db"], summary["http"]
md = [f"# InsertHeavy {summary['id']}", "",
      f"- ids.mode: {summary['ids_mode']}; insert.batching: {summary['insert_batching']}; commit `{commit}` ({dirty} dirty files); offered {rate}/s for {duration} s",
      f"- album creates: {d['album_rows']} rows, {d['album_round_trips']} round trips = {d['album_round_trips_per_create']:.4f} per create",
      f"- photo uploads: {d['photo_rows']} rows ({d['photo_completed']} COMPLETED), {d['photo_round_trips']} round trips = {d['photo_round_trips_per_upload']:.4f} per upload",
      f"- statement calls: {d['statement_calls']}; hi-lo blocks: album {d['album_blocks']}, photo {d['photo_blocks']}",
      f"- client executions (album.db.statements, a batch counts once): {d['client_executions']}",
      f"- insert batches (album.insert.batch.size): {d['insert_batches'] or 'none (batching off)'}", "",
      "Latency over 201 responses only (ms, nearest rank); ok/s = 201s / measured duration.", "",
      "| request | n | 201 | not 201 | no response | p50 | p95 | p99 | max | ok/s |", "|---|---|---|---|---|---|---|---|---|---|"]
for name in ["album_create", "photo_upload", "all"]:
    x = h[name]
    md.append(f"| {name} | {x['requests']} | {x['ok']} | {x['ko']} | {x['no_response']} | {x['p50_ms']} | {x['p95_ms']} | {x['p99_ms']} | {x['max_ms']} | {x['ok_per_s']} |")
md += ["", "Other statements in the window (not attributed to an operation):", ""]
# pg_stat_statements.track=all also counts statements run inside another statement, such as the
# foreign-key trigger's "SELECT 1 FROM ONLY album ... FOR KEY SHARE" inside each photo INSERT.
# Those are not client round trips.
md += [f"- {o['calls']} × `{o['query'][:120]}`" + (" (nested: the photo FK check inside the INSERT, not a round trip)" if o['query'].startswith('SELECT 1 FROM ONLY') else "") for o in other]
open(f"{out}/summary.md", "w").write("\n".join(md) + "\n")
print("\n".join(md))
PY
echo "Report: $OUT"
