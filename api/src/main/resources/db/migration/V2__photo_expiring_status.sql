-- Sync uploads go through staging (see docs/ARCHITECTURE.md "Sync upload ordering").
-- EXPIRING: the pending-upload sweeper has claimed an abandoned upload and is deleting its final
-- object. It exists so the row can never fall back to PENDING after its object is gone.
ALTER TABLE photo DROP CONSTRAINT photo_status_check;
ALTER TABLE photo ADD CONSTRAINT photo_status_check
    CHECK (status IN ('PENDING', 'EXPIRING', 'COMPLETED', 'FAILED'));

-- Lets the sweeper find stale in-flight rows without scanning the table. Partial: only in-flight or
-- abandoned uploads are indexed, a tiny fraction of rows.
CREATE INDEX photo_inflight_idx ON photo (updated_at) WHERE status IN ('PENDING', 'EXPIRING');
