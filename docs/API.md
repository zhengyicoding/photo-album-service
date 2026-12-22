# Album Store API

This document describes the API **as implemented** on `main`. Sources: `api/.../web/*Controller.java`, the DTOs, `ProblemAdvice`, `RequestIdFilter`, `application.yml`, and the integration tests. Examples are real responses from the local stack, with ids and signatures shortened. Where this differs from SPEC.md, see [Differences from SPEC.md](#differences-from-specmd).

> **Rule:** any PR that changes API behavior must update this file (see CLAUDE.md).

## Contents
- [Conventions](#conventions)
- [Albums](#albums)
- [Photos](#photos)
- [Photo status lifecycle](#photo-status-lifecycle)
- [Operational endpoints](#operational-endpoints)
- [Limits](#limits)
- [Errors](#errors)
- [Retries and Retry-After](#retries-and-retry-after)
- [Guarantees](#guarantees)
- [Planned (M5)](#planned-m5)
- [Known gaps and quirks](#known-gaps-and-quirks)
- [Differences from SPEC.md](#differences-from-specmd)

---

## Conventions

| Topic | Behavior |
|---|---|
| Base URL | Local: `http://localhost:8080` (nginx in front of 2 replicas with `docker compose --profile app`, or a single `bootRun`). AWS: the ALB URL (M8). |
| Auth | None (SPEC §7 non-goal). Every endpoint is public. |
| Request bodies | `application/json` for albums, `multipart/form-data` for photo uploads. Anything else gets `415`. |
| Responses | `application/json` on success; `application/problem+json` (RFC 7807) on every error. An `Accept` header that excludes JSON gets `406`. |
| IDs | JSON integers (64-bit). Unique across all api replicas, but **not contiguous and not ordered by creation time**. Under the default `ids.mode=identity` they step by 1000 (1, 1001, 2001, …). Under `ids.mode=hilo` each replica hands out consecutive ids from its own block of 1000, so ids from different replicas interleave. Treat them as opaque. Values stay below 2^53 for the foreseeable future, so JavaScript can hold them safely. |
| Timestamps | ISO-8601 in UTC with microsecond precision, e.g. `"2026-12-01T18:04:29.039262Z"`. |
| `Location` header | Relative path on every `201`, e.g. `/albums/1001`. |
| Request id | Every response carries `X-Request-Id`. A well-formed incoming `X-Request-Id` (1–64 chars of `A-Z a-z 0-9 . _ : -`) is echoed back; a malformed one is replaced with a new UUID. If none is sent, one is generated (by nginx when going through it, otherwise by the api). Clients' ids pass through nginx unchanged. The same id appears as `requestId` in the server's logs. |
| Unknown JSON fields | Ignored. |
| JSON types are strict | No scalar coercion: each value must already have its field's JSON type. Integer fields reject strings (`"1999"`), floats (`1999.9`, even `1999.0`), booleans and `""`. String fields reject numbers and booleans. A mismatch gets `400 MALFORMED_BODY`. `null` is accepted where a field is optional. |

---

## Albums

### Album object
```json
{
  "albumId": 1001,
  "title": "Kind of Blue",
  "artist": "Miles Davis",
  "year": 1959,
  "description": "Modal jazz",
  "createdAt": "2026-12-01T18:04:29.039262Z"
}
```

| Field | Type | Rules (create and update) |
|---|---|---|
| `title` | string | required, not blank, ≤ 200 chars; stored as sent (not trimmed) |
| `artist` | string | required, not blank, ≤ 200 chars; stored as sent |
| `year` | integer | required, 1800–2100. Must be a JSON integer: `"1999"` or `1999.9` gets `400 MALFORMED_BODY`. |
| `description` | string or null | optional, ≤ 2000 chars |

A JSON value of the wrong type (for example `"year": "1999"` or `"title": 123`) gets `400 MALFORMED_BODY`, not `VALIDATION_FAILED`: the body can't be read before validation runs.
| `albumId`, `createdAt` | — | response only; ignored if sent |

### `POST /albums`: create an album
```http
POST /albums
Content-Type: application/json

{"title":"Kind of Blue","artist":"Miles Davis","year":1959,"description":"Modal jazz"}
```
```http
HTTP/1.1 201
Location: /albums/1001
Content-Type: application/json

{"albumId":1001}
```

| Status | `code` | When |
|---|---|---|
| 201 | — | Created |
| 400 | `VALIDATION_FAILED` | A field breaks the rules above; `errors` lists every bad field |
| 400 | `MALFORMED_BODY` | Body missing, not JSON, or a field has the wrong JSON type (no coercion) |
| 406 | `NOT_ACCEPTABLE` | `Accept` excludes JSON |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | `Content-Type` is not `application/json` |
| 500 | `INTERNAL_ERROR` | Unexpected server error |
| 503 | `DATABASE_UNAVAILABLE` | DB unreachable, pool exhausted, or query timed out; with `insert.batching=on`, also when the INSERT queue is full or the batch did not commit within 32 s (`Retry-After: 1`) |

Validation error example:
```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid",
  "instance": "/albums",
  "code": "VALIDATION_FAILED",
  "errors": [
    {"field": "title",  "message": "must not be blank"},
    {"field": "artist", "message": "must not be blank"},
    {"field": "year",   "message": "must be greater than or equal to 1800"}
  ]
}
```
The RFC 7807 `type` member is omitted, which by the RFC means `about:blank`. Use `code` to tell problems apart.

### `GET /albums/{albumId}`: get an album
```http
HTTP/1.1 200
Content-Type: application/json

{"albumId":1001,"title":"Kind of Blue","artist":"Miles Davis","year":1959,"description":"Modal jazz","createdAt":"2026-12-01T18:04:29.039262Z"}
```

| Status | `code` | When |
|---|---|---|
| 200 | — | Found |
| 400 | `BAD_REQUEST` | `albumId` is not an integer (`"Failed to convert 'id' with value: 'abc'"`) |
| 404 | `ALBUM_NOT_FOUND` | No such album |
| 406, 500, 503 | as above | |

### `GET /albums?page=&size=`: list albums
Albums ordered by `albumId` ascending, using offset paging.

| Param | Default | Rules |
|---|---|---|
| `page` | `0` | integer ≥ 0 |
| `size` | `20` | integer 1–100 |

```http
GET /albums?page=0&size=2
```
```json
{
  "items": [
    {"albumId":1,"title":"T","artist":"A","year":1999,"description":null,"createdAt":"2026-12-01T06:34:40.008003Z"},
    {"albumId":1001,"title":"T","artist":"A","year":1999,"description":null,"createdAt":"2026-12-01T06:34:46.364987Z"}
  ],
  "page": 0,
  "size": 2,
  "hasNext": true
}
```
- There is **no total count**, by design (a `COUNT(*)` per list call would be the most expensive query on the read path). `hasNext` is true when at least one album exists past this page.
- A page past the end returns `200` with `"items": []` and `"hasNext": false`.
- Pages are not a snapshot. Inserts and deletes between calls can shift items, and under `ids.mode=hilo` a new album can land on an earlier page.

| Status | `code` | When |
|---|---|---|
| 200 | — | Always, including empty pages |
| 400 | `VALIDATION_FAILED` | `page < 0`, `size < 1`, or `size > 100`; `errors[].field` is `page` or `size` |
| 400 | `BAD_REQUEST` | Non-integer `page` or `size` |
| 406, 500, 503 | as above | |

### `PUT /albums/{albumId}`: replace an album
This is a full replacement with the same body and rules as create. An omitted `description` becomes `null`. `createdAt` is unchanged.

```http
PUT /albums/1001
Content-Type: application/json

{"title":"Kind of Blue (Legacy)","artist":"Miles Davis","year":1959}
```
```http
HTTP/1.1 200

{"albumId":1001,"title":"Kind of Blue (Legacy)","artist":"Miles Davis","year":1959,"description":null,"createdAt":"2026-12-01T18:04:29.039262Z"}
```

| Status | `code` | When |
|---|---|---|
| 200 | — | Replaced; body is the new state |
| 400 | `VALIDATION_FAILED` / `MALFORMED_BODY` / `BAD_REQUEST` | As for create; a bad id gives `BAD_REQUEST`. The body is validated before the album is looked up, so an invalid body for an unknown id gets `400`, not `404`. |
| 404 | `ALBUM_NOT_FOUND` | No such album |
| 406, 415, 500, 503 | as above | |

There is no optimistic concurrency (no ETag or version). Concurrent PUTs: last write wins.

### `DELETE /albums/{albumId}`: delete an album
```http
HTTP/1.1 204
```

The album and its `FAILED` photo rows are deleted together in one transaction. `FAILED` photos never have a stored object. Photos in any other status block the delete:

```http
HTTP/1.1 409
Content-Type: application/problem+json

{"detail":"Album 1001 has stored or in-progress photos and cannot be deleted","instance":"/albums/1001","status":409,"title":"Album has photos","code":"ALBUM_HAS_PHOTOS"}
```

| Photo statuses in the album | Result |
|---|---|
| none, or only `FAILED` | `204`; the `FAILED` rows are removed too |
| any `PENDING` or `EXPIRING` (upload in progress or being cleaned up) | `409`. Transient: these resolve to `COMPLETED` or `FAILED` within about 45 s, so a retry can then succeed if they ended `FAILED`. |
| any `COMPLETED` | `409`. Permanent for now: there is no photo delete endpoint ([Known gaps](#known-gaps-and-quirks)). |

| Status | `code` | When |
|---|---|---|
| 204 | — | Deleted (no body) |
| 400 | `BAD_REQUEST` | Non-integer id |
| 404 | `ALBUM_NOT_FOUND` | No such album (including a second DELETE) |
| 409 | `ALBUM_HAS_PHOTOS` | Some photo is `PENDING`, `EXPIRING`, or `COMPLETED` (see above). Nothing is deleted. |
| 500, 503 | as above | |

An upload racing with a delete either finishes first (its photo then blocks the delete → `409`) or loses and gets `404 ALBUM_NOT_FOUND`.

Any other method on `/albums` or `/albums/{id}` returns `405 METHOD_NOT_ALLOWED`, with an `Allow` header (for example `Allow: DELETE, PUT, GET`).

---

## Photos

### `POST /albums/{albumId}/photos`: upload a photo
Multipart form with one file part named **`image`**. Every upload is currently handled synchronously; the async path is [planned for M5](#planned-m5).

```bash
curl -F "image=@cat.png" http://localhost:8080/albums/1001/photos
```
```http
HTTP/1.1 201
Location: /albums/1001/photos/2001
Content-Type: application/json

{"photoId":2001,"url":"http://localhost:4566/album-photos/photos/1001/2001?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Expires=900&…&X-Amz-Signature=…"}
```

- **Format** comes from the file's leading bytes, not the declared part `Content-Type` or filename. Accepted formats are JPEG, PNG, GIF (87a/89a) and WebP. A PNG sent as `application/octet-stream` is accepted and stored as `image/png`; a text file sent as `image/png` is rejected with `415`.
- **`url`** is a presigned S3 GET URL. It works without credentials, expires after 15 minutes, and is valid only at the exact host it was signed for. See [Limits](#limits).

**Order of checks**, which decides the status when several things are wrong:
1. request size: `413`
2. multipart parsing and presence of the `image` part: `415` or `400`
3. empty file: `400`
4. image format: `415`
5. album exists: `404`

So a text file sent to an unknown album gets `415`, not `404`.

Under `ids.mode=hilo` (off by default), the album check happens **after the file has been stored in staging**, as part of the database INSERT. The status for an unknown album is still `404 ALBUM_NOT_FOUND`, but:
- The client has already sent the whole file. The staging object is deleted best effort.
- If S3 is unavailable, an upload to an unknown album gets `503 STORAGE_UNAVAILABLE` instead of `404`. Under `identity`, the check comes before any S3 call.

`insert.batching=on` (off by default, requires `ids.mode=hilo`) changes no status code or guarantee for album creates and uploads. A `201` still means the row has committed, and an upload to an unknown album still fails alone with `404`. The INSERT may wait up to 5 ms to share a batch with concurrent requests. A full INSERT queue, or a batch that hasn't committed within 32 s, gives `503 DATABASE_UNAVAILABLE`; the outcome is then unknown, exactly as for a DB timeout without batching (see [Guarantees](#guarantees)).

| Status | `code` | When |
|---|---|---|
| 201 | — | Stored and COMPLETED; see [Guarantees](#guarantees) |
| 400 | `BAD_REQUEST` | No `image` part (`"Required part 'image' is not present."`), or non-integer `albumId` |
| 400 | `EMPTY_IMAGE` | The `image` part has 0 bytes |
| 404 | `ALBUM_NOT_FOUND` | No such album; also returned if the album is deleted mid-upload |
| 406 | `NOT_ACCEPTABLE` | `Accept` excludes JSON |
| 413 | `PAYLOAD_TOO_LARGE` | File > 25 MiB or request > 26 MiB |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Request is not `multipart/form-data` |
| 415 | `UNSUPPORTED_IMAGE_TYPE` | File is not JPEG/PNG/GIF/WebP |
| 500 | `INTERNAL_ERROR` | Unexpected server error |
| 503 | `STORAGE_UNAVAILABLE` | S3 failed or timed out after SDK retries (`Retry-After: 1`) |
| 503 | `DATABASE_UNAVAILABLE` | DB unreachable, pool exhausted, or query timed out; with `insert.batching=on`, also when the INSERT queue is full or the batch did not commit within 32 s (`Retry-After: 1`) |
| 503 | `UPLOAD_EXPIRED` | The upload stalled long enough that the server abandoned it (`Retry-After: 1`) |

An upload that loses a race with `DELETE /albums/{albumId}` returns `404 ALBUM_NOT_FOUND` and may leave a `staging/<photoId>` object behind. This is expected: staging objects are never served, and the staging lifecycle rule deletes them.

How the server stores uploads (staging object → PENDING row → copy → COMPLETED) is described in [ARCHITECTURE.md "Sync upload ordering"](ARCHITECTURE.md). Clients only need the guarantees below.

### `GET /albums/{albumId}/photos/{photoId}`: photo metadata
```json
{
  "photoId": 2001,
  "albumId": 1001,
  "status": "COMPLETED",
  "contentType": "image/png",
  "sizeBytes": 4008,
  "createdAt": "2026-12-01T18:04:52.049493Z",
  "updatedAt": "2026-12-01T18:04:52.089490Z",
  "url": "http://localhost:4566/album-photos/photos/1001/2001?X-Amz-…"
}
```
- `url` is non-null **only** when `status` is `COMPLETED`. Each GET returns a freshly signed URL, valid for 15 minutes from that GET.
- A photo is only visible through its own album: `GET /albums/{otherAlbum}/photos/{photoId}` returns `404`.

| Status | `code` | When |
|---|---|---|
| 200 | — | Found, in any status (see below) |
| 400 | `BAD_REQUEST` | Non-integer `albumId` or `photoId` |
| 404 | `PHOTO_NOT_FOUND` | No such photo in this album. This is returned whether or not the album exists. |
| 406, 500, 503 (`DATABASE_UNAVAILABLE`) | as above | |

`GET /albums/{albumId}/photos` (listing an album's photos) is **not implemented** and returns `405` with `Allow: POST`.

---

## Photo status lifecycle

```
PENDING ──(upload finished)──► COMPLETED
   │
   └──(abandoned: request failed or died after the row was written)──► EXPIRING ──► FAILED
```

| `status` | Meaning | `GET` returns | Lasts |
|---|---|---|---|
| `PENDING` | Upload in progress, or abandoned and waiting for cleanup | `200`, `url: null` | Normally milliseconds. If the upload was abandoned, at most ~45 s after its last update once S3 and the DB are reachable. |
| `EXPIRING` | The server is cleaning up an abandoned upload | `200`, `url: null` | Transient: until the next cleanup pass succeeds |
| `COMPLETED` | Stored; the object exists | `200`, with a presigned `url` | Permanent (no delete endpoint yet) |
| `FAILED` | Abandoned and cleaned up; no object exists | `200`, `url: null` | Permanent |

- Every `photoId` returned in a `201` is `COMPLETED` from that moment on.
- A sync upload that got an error response never revealed its `photoId`. Clients can only see its `PENDING`, `EXPIRING` or `FAILED` row by guessing ids. With M5's async uploads, clients will see `PENDING` legitimately.
- Rare case: an upload that answered `503` (or a dropped connection) may still end up `COMPLETED` if the final database commit succeeded but its response was lost. See [Guarantees](#guarantees).

---

## Operational endpoints

These are for load balancers and operators; they are not part of the client API.

| Endpoint | Returns |
|---|---|
| `GET /actuator/health/liveness` | `200 {"status":"UP"}` while the process is running. Stays `UP` when dependencies are down. |
| `GET /actuator/health/readiness` | `200` when the app can serve traffic, i.e. the **DB** is reachable; `503` otherwise. S3 and SQS are deliberately not part of readiness: their outages degrade uploads (fast `503`s) rather than pulling replicas out of the load balancer. |
| `GET /actuator/health` | Overall status plus per-component status (`db`, `s3`, `sqs`, `diskSpace`, `ping`, `ssl`, `livenessState`, `readinessState`). Details are hidden except under the `local` profile. |
| `GET /actuator/health/{db,s3,sqs}` | Status of a single dependency |
| `GET /actuator/info`, `GET /actuator/metrics[/{name}]` | Spring Boot actuator defaults. These are publicly exposed (no auth, by SPEC). |

---

## Limits

| Limit | Value | Config |
|---|---|---|
| Upload file size | 25 MiB (26,214,400 bytes); a file of exactly this size is accepted | `PHOTO_MAX_SIZE` |
| Upload request size | 26 MiB including multipart overhead. Bodies up to this size are read and answered with `413`; much larger bodies may also get `413`, but the connection can be reset instead. | `PHOTO_MAX_REQUEST_SIZE` |
| Image formats | JPEG, PNG, GIF, WebP (detected from bytes) | code |
| Presigned URL expiry | 15 minutes from issue. On AWS it can be shorter: a URL also stops working when the server's temporary task-role credentials expire. | `album.aws.s3.presign-ttl` |
| Presigned URL host | Valid only at the host it was signed for (`localhost:4566` locally; the regional S3 host on AWS). Rewriting the host breaks the signature (`403`). | `album.aws.s3.public-endpoint` |
| Album text fields | `title`, `artist` ≤ 200 chars; `description` ≤ 2000 chars | code + DB columns |
| `year` | 1800–2100 | code |
| Page size | 1–100 (default 20) | code |
| Server idle timeout | 10 s waiting for request headers, or between reads of the body | `server.tomcat.connection-timeout` |
| Through the local nginx | 30 s to send or receive data from the api; uploads are streamed, not buffered | `docker/nginx/nginx.conf` |

---

## Errors

Every error is `application/problem+json`:

```json
{
  "title": "Album not found",
  "status": 404,
  "detail": "Album 987654321 not found",
  "instance": "/albums/987654321",
  "code": "ALBUM_NOT_FOUND"
}
```

- **`code` is the stable, machine-readable field; branch on it.** `title` and `detail` are human-readable and may change.
- Responses never include stack traces, exception class names, or JSON parser messages.
- `instance` is the request path.
- `errors` (an array of `{field, message}`) appears only on `VALIDATION_FAILED`.

### Error code catalog

"Retry?" assumes the client changes nothing about the request.

| `code` | Status | Meaning | Retry? |
|---|---|---|---|
| `VALIDATION_FAILED` | 400 | Body field or query parameter breaks a rule; see `errors` | No. Fix the input. |
| `MALFORMED_BODY` | 400 | Body missing, not JSON, or wrong JSON type for a field (no coercion) | No |
| `BAD_REQUEST` | 400 | Path or query value is not an integer, or the multipart `image` part is missing | No |
| `EMPTY_IMAGE` | 400 | Uploaded file has 0 bytes | No |
| `ALBUM_NOT_FOUND` | 404 | Album doesn't exist | No |
| `PHOTO_NOT_FOUND` | 404 | Photo doesn't exist in this album | No |
| `NOT_FOUND` | 404 | No such path | No |
| `METHOD_NOT_ALLOWED` | 405 | Method not supported on this path; see `Allow` | No |
| `NOT_ACCEPTABLE` | 406 | `Accept` header excludes `application/json` | No |
| `ALBUM_HAS_PHOTOS` | 409 | Album has `PENDING`, `EXPIRING`, or `COMPLETED` photos | Only helps if the blockers were in-progress uploads: retry after about 45 s. With `COMPLETED` photos there's nothing a client can do today ([gap](#known-gaps-and-quirks)). |
| `PAYLOAD_TOO_LARGE` | 413 | Upload over 25 MiB (or request over 26 MiB) | No |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Request `Content-Type` not accepted by this endpoint | No |
| `UNSUPPORTED_IMAGE_TYPE` | 415 | File isn't JPEG/PNG/GIF/WebP | No |
| `INTERNAL_ERROR` | 500 | Unexpected server error (logged with the request id) | At most once, with backoff. Report the `X-Request-Id` if it persists. The outcome of a write is unknown. |
| `DATABASE_UNAVAILABLE` | 503 | DB unreachable, pool exhausted, or query timed out; with `insert.batching=on`, also a full INSERT queue or a batch that did not commit in time | Yes, after `Retry-After`, with backoff. For writes, see [outcome unknown](#guarantees). |
| `STORAGE_UNAVAILABLE` | 503 | S3 failed or timed out | Yes, after `Retry-After`, with backoff. Reads of albums and photo metadata keep working meanwhile. |
| `UPLOAD_EXPIRED` | 503 | The upload stalled and the server abandoned it; nothing was kept | Yes, after `Retry-After` |
| `SERVICE_UNAVAILABLE` | 503 | Generic framework 503 (not produced by any current code path) | Yes, with backoff |
| `HTTP_<status>` | any | Fallback for a framework error without a specific code | Depends on status |

Errors produced by infrastructure in front of the app, such as nginx or the ALB returning `502`/`504`, are not problem JSON and carry no `code`. Treat them like a dropped connection: the outcome is unknown.

---

## Retries and Retry-After

- **`Retry-After: 1`** (delta-seconds) is sent on every 503 the app produces: `DATABASE_UNAVAILABLE`, `STORAGE_UNAVAILABLE` and `UPLOAD_EXPIRED`. It means "this replica could not reach a dependency just now; try again in about 1 s". It is a minimum, not a promise of recovery. The value is currently fixed at 1 s.
- 503s from the app are fast by design. They arrive within about 2 s while the DB is down (the connection-pool timeout), and within milliseconds when S3 refuses connections, rather than hanging. Measured locally: DB down, about 2.0 s; S3 down, about 0.08 s.
- **Recommended client policy:**
  1. Wait at least `Retry-After`.
  2. Then use exponential backoff with jitter, for example 1 s, 2 s, 4 s.
  3. Give up after 3–5 attempts.
  4. Retry `4xx` responses only after changing the request.
- **Turn off automatic retries in HTTP client libraries.** Some libraries re-send *non-idempotent* requests on their own. Apache HttpClient 5's default strategy re-sends a POST after a 503 with `Retry-After`, which here means duplicate albums or photos without the caller knowing.
- **Idempotency:**
  - `GET`, `PUT` (full replace) and `DELETE` are safe to retry. A retried DELETE that already succeeded returns `404`.
  - `POST /albums` and `POST /albums/{id}/photos` are **not idempotent**: a retry after an unknown outcome can create a duplicate. There are no idempotency keys yet.

---

## Guarantees

### What each success implies
| Response | Guarantee |
|---|---|
| `201 POST /albums` | The album is committed to the primary database. An immediate `GET /albums/{albumId}` from any replica returns it. The id is unique across replicas. |
| `200 GET /albums/{id}` / list | Reflects committed data at the time of the read. |
| `200 PUT /albums/{id}` | The replacement is committed; the body is the stored state. |
| `204 DELETE /albums/{id}` | The album and its `FAILED` photo rows are gone (one transaction); later GETs return `404`. No stored photo object was affected (only `FAILED` rows, which have none, can be deleted). |
| `201 POST /albums/{id}/photos` | The photo row is `COMPLETED` and committed, and the object is stored at its final location with exactly the uploaded bytes. `GET` will return `COMPLETED` with a working URL (no delete endpoint exists). The returned `url` works for 15 minutes. |
| `200 GET …/photos/{photoId}` with `COMPLETED` | The object exists; the URL works until it expires. A row never points a client at a missing object. |

### What each failure implies
| Response | Effect |
|---|---|
| `400`, `404`, `405`, `406`, `409`, `413`, `415` | **Nothing changed.** The request was rejected before any visible write. A rejected upload may leave a temporary object in the server's private staging area; it is never visible and is deleted automatically. |
| `503 DATABASE_UNAVAILABLE` on `POST /albums` or `PUT` | **Outcome unknown.** Usually nothing was written, but if the DB committed and the response was lost (a timeout), the change happened. For `POST`, retrying may create a duplicate album. |
| `503` on `POST …/photos` | **Usually nothing kept.** Any partial state is cleaned up automatically, so no object or partial photo is ever served. In one rare case the photo still ends up `COMPLETED`: the final commit succeeded but its response was lost. The client never learned that `photoId`, and a retry creates a second photo. |
| `503 STORAGE_UNAVAILABLE` / `UPLOAD_EXPIRED` | Nothing kept, except in the rare `COMPLETED` case above, which applies only to DB-side failures. |
| `500 INTERNAL_ERROR`, connection reset, proxy `502`/`504` | Outcome unknown for writes. For uploads, the cleanup guarantee above still holds: no partial photo is ever served. |

---

## Planned (M5)

**This section describes behavior that is not implemented yet.** It follows SPEC §4.5; the details will be settled in M5, and this section will then move into the main reference.

- **Routing by size.** `photos.routing=sync-only|threshold` and `photos.sync-threshold-bytes` (default 1 MB). Uploads at or under the threshold behave as above (`201`). Larger uploads, or uploads with no `Content-Length` once they cross the threshold, are streamed to S3 and return:
  ```http
  HTTP/1.1 202
  {"photoId": 3001, "status": "PENDING", "statusUrl": "/albums/1001/photos/3001"}
  ```
  The client then polls `statusUrl` (the existing `GET …/photos/{photoId}`) until `status` is `COMPLETED` (with `url`) or `FAILED`.
- **One status vocabulary.** The 202 body and `GET` use the same names (`PENDING`, `EXPIRING`, `COMPLETED`, `FAILED`). There is no separate "PROCESSING" state.
- **Worker.** A background worker validates the image, generates a thumbnail, copies it to the final key, and marks the photo `COMPLETED`. After repeated failures the message goes to the DLQ and the photo is marked `FAILED`. A 202'd photo should reach `COMPLETED` or `FAILED` within about 60 s under normal conditions.
- **Bulkhead.** A per-replica cap on concurrent large uploads. When it's full: `503` with `Retry-After` (code to be defined, e.g. `UPLOADS_BUSY`).
- **SQS unavailable.** A large upload returns `503`, and no `PENDING` row is left without a queued message.
- The size limits in [Limits](#limits) may change for the async path.

---

## Known gaps and quirks

- **No photo deletion and no photo listing.** An album with any `COMPLETED` photo can't be deleted today (`409 ALBUM_HAS_PHOTOS`). `GET /albums/{id}/photos` returns `405`.
- **Strings are not trimmed.** `"  Kind of Blue  "` is stored with its spaces; only all-whitespace values are rejected.
- **No idempotency keys and no optimistic concurrency** (see [Retries](#retries-and-retry-after)).
- **IDs** step by 1000 under `ids.mode=identity` (the default), and are non-monotonic across replicas under `ids.mode=hilo`.
- **Offset paging** gets slower on deep pages and is not snapshot-consistent.
- **Album `GET` does not include photos.** There's no embedded photo list or count.

---

## Differences from SPEC.md

| Area | SPEC.md | Implemented |
|---|---|---|
| Async uploads | `POST …/photos` returns `202 {photoId, status:"PENDING", statusUrl}` for large files (§4.1, §4.5) | Not yet. **Every** upload up to 25 MiB is synchronous and returns `201`. Planned for M5. |
| Photo statuses | `PENDING`, `COMPLETED`, `FAILED` (§4.2, §4.5) | Adds `EXPIRING`, a transient cleanup state from the staging upload flow. |
| Album response | Only `POST` → `{albumId}` is specified | GET/PUT return the full album with `albumId` and `createdAt`. |
| List response | `GET /albums?page=&size=` with no response shape | `{items, page, size, hasNext}`, no total count; defaults `page=0`, `size=20`, max `size=100`. |
| Error body | RFC 7807 problem JSON | RFC 7807, plus a stable `code` extension and an `errors` array for validation failures. |
| 503 + `Retry-After` | Specified only for a full bulkhead (§4.6) | Also returned for DB, S3 and abandoned-upload failures. The bulkhead itself isn't implemented yet (M5). |
| Album delete | Not specified when photos exist | Deletes `FAILED` photo rows along with the album; `409 ALBUM_HAS_PHOTOS` if any photo is `PENDING`, `EXPIRING` or `COMPLETED`; no photo delete endpoint exists. |
| JSON input | Not specified | Strict: no scalar coercion (`"1999"` for an integer → `400`). |
| Upload validation | Not specified for sync uploads (the worker validates async ones, §4.5) | Format detected from magic bytes (JPEG/PNG/GIF/WebP) → `415`; empty → `400`; > 25 MiB → `413`. |
| Album fields | `{title, artist, year, description}`, no rules | Rules as in [Album object](#album-object): lengths, `year` 1800–2100, `description` optional. |
| Health | `liveness`, `readiness` (readiness checks the DB) | As specified, plus `/actuator/health/{db,s3,sqs}`, `/actuator/info` and `/actuator/metrics`. |
| Request ids | "Structured JSON logs with request ID" (§4.6) | Also exposed to clients as the `X-Request-Id` response header, and accepted from clients. |
