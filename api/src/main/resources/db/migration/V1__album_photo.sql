-- Album store schema (SPEC §4.2).
--
-- ID sequences increment by 1000: one nextval() reserves a block of 1000 IDs for the hi-lo
-- allocator (M4). Rows inserted without an explicit id (ids.mode=identity) take the column default,
-- i.e. the first value of a fresh block, so both modes can share the sequence without collisions.

CREATE SEQUENCE album_id_seq START WITH 1 INCREMENT BY 1000;
CREATE SEQUENCE photo_id_seq START WITH 1 INCREMENT BY 1000;

CREATE TABLE album (
    id          BIGINT PRIMARY KEY DEFAULT nextval('album_id_seq'),
    title       VARCHAR(200)  NOT NULL,
    artist      VARCHAR(200)  NOT NULL,
    year        INTEGER       NOT NULL,
    description VARCHAR(2000),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
ALTER SEQUENCE album_id_seq OWNED BY album.id;

CREATE TABLE photo (
    id           BIGINT PRIMARY KEY DEFAULT nextval('photo_id_seq'),
    -- No ON DELETE CASCADE: deleting an album with photos would orphan their S3 objects.
    album_id     BIGINT        NOT NULL REFERENCES album (id),
    s3_key       VARCHAR(512)  NOT NULL,
    size_bytes   BIGINT        NOT NULL CHECK (size_bytes >= 0),
    content_type VARCHAR(100)  NOT NULL,
    status       VARCHAR(16)   NOT NULL CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);
ALTER SEQUENCE photo_id_seq OWNED BY photo.id;

CREATE INDEX photo_album_id_idx ON photo (album_id);
