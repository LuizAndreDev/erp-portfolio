ALTER TABLE import_job
    ADD COLUMN IF NOT EXISTS attempts int NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS locked_by text NULL,
    ADD COLUMN IF NOT EXISTS locked_at timestamptz NULL;

CREATE INDEX IF NOT EXISTS idx_import_job_processing_hb
    ON import_job(status, heartbeat_at);