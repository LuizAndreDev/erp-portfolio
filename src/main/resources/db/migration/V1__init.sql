-- V1__init.sql

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS pg_stat_statements;

DO $$ BEGIN
CREATE TYPE import_job_status AS ENUM ('PENDING','PROCESSING','FAILED','COMPLETED');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

CREATE OR REPLACE FUNCTION current_app_user_id()
RETURNS uuid
LANGUAGE sql
STABLE
AS $$
SELECT nullif(current_setting('app.user_id', true), '')::uuid;
$$;

CREATE TABLE IF NOT EXISTS app_user (
                                        id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email text NOT NULL UNIQUE,
    created_at timestamptz NOT NULL DEFAULT now()
    );

CREATE TABLE IF NOT EXISTS accounts (
                                        id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    name text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
    );

CREATE TABLE IF NOT EXISTS import_job (
                                          id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    account_id uuid NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    status import_job_status NOT NULL DEFAULT 'PENDING',
    stored_path text NOT NULL,
    checksum_sha256 text NOT NULL,
    heartbeat_at timestamptz NULL,
    next_run_at timestamptz NOT NULL DEFAULT now(),
    error_message text NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
    );

CREATE INDEX IF NOT EXISTS idx_import_job_queue
    ON import_job(status, next_run_at, created_at);

-- staging (UNLOGGED)
CREATE UNLOGGED TABLE IF NOT EXISTS raw_transactions_import (
  job_id uuid NOT NULL REFERENCES import_job(id) ON DELETE CASCADE,
  row_no int NOT NULL,
  cols text[] NOT NULL,
  inserted_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY(job_id, row_no)
);

-- RLS
ALTER TABLE accounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE import_job ENABLE ROW LEVEL SECURITY;

-- CRÍTICO: força RLS até para owner
ALTER TABLE accounts FORCE ROW LEVEL SECURITY;
ALTER TABLE import_job FORCE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS p_accounts_tenant ON accounts;
CREATE POLICY p_accounts_tenant ON accounts
USING (user_id = current_app_user_id())
WITH CHECK (user_id = current_app_user_id());

DROP POLICY IF EXISTS p_jobs_tenant ON import_job;
CREATE POLICY p_jobs_tenant ON import_job
USING (user_id = current_app_user_id())
WITH CHECK (user_id = current_app_user_id());