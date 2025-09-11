-- Flow table to persist flow definitions
CREATE TABLE IF NOT EXISTS flows (
    id              SERIAL PRIMARY KEY,
    flow_id         VARCHAR(40) UNIQUE NOT NULL,
    flow_name       VARCHAR(255) NOT NULL,
    flow_input      BYTEA,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Flow runs table to track execution instances
CREATE TABLE IF NOT EXISTS flow_runs (
    id              SERIAL PRIMARY KEY,
    flow_id         VARCHAR(40) NOT NULL REFERENCES flows(flow_id) ON DELETE CASCADE,
    flow_run_id     VARCHAR(40) UNIQUE NOT NULL,
    started_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at    TIMESTAMPTZ
);

-- Flow run events table to track events during flow execution
CREATE TABLE IF NOT EXISTS flow_run_events (
    id              SERIAL PRIMARY KEY,
    run_id          VARCHAR(40) NOT NULL REFERENCES flow_runs(flow_run_id) ON DELETE CASCADE,
    sequence_number INT NOT NULL,
    event           BYTEA,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Index for performance on foreign key lookups
CREATE INDEX IF NOT EXISTS idx_flow_runs_flow_id ON flow_runs(flow_id);

-- Index for performance on flow_run_id lookups
CREATE INDEX IF NOT EXISTS idx_flow_runs_flow_run_id ON flow_runs(flow_run_id);

-- Index for performance on flow_run_events run_id lookups (will get large)
CREATE INDEX IF NOT EXISTS idx_flow_run_events_run_id ON flow_run_events(run_id);

-- Index for performance on sequence_number ordering within run_id
CREATE INDEX IF NOT EXISTS idx_flow_run_events_run_id_sequence ON flow_run_events(run_id, sequence_number);