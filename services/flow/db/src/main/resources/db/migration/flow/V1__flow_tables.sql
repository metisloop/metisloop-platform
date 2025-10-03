-- Enum for flow run status
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'flow_run_status') THEN
        CREATE TYPE flow.flow_run_status AS ENUM (
            'queued',
            'running',
            'completed',
            'failed'
        );
    END IF;
END$$;

-- Enum for event type
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'event_type') THEN
        CREATE TYPE flow.event_type AS ENUM (
            'lifecycle',
            'flow'
        );
    END IF;
END$$;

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
    id                SERIAL PRIMARY KEY,
    flow_id           VARCHAR(40) NOT NULL REFERENCES flows(flow_id) ON DELETE CASCADE,
    flow_run_id       VARCHAR(40) UNIQUE NOT NULL,
    flow_name         VARCHAR(255),
    status            flow.flow_run_status NOT NULL DEFAULT 'queued',
    suspend_on_input  BOOLEAN NOT NULL DEFAULT FALSE,
    started_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at      TIMESTAMPTZ,
    external_reference VARCHAR(255)
);

-- Flow run events table to track events during flow execution
CREATE TABLE IF NOT EXISTS flow_run_events (
    id              SERIAL PRIMARY KEY,
    run_id          VARCHAR(40) NOT NULL REFERENCES flow_runs(flow_run_id) ON DELETE CASCADE,
    sequence_number INT NOT NULL,
    event_type      flow.event_type NOT NULL,
    event_data      BYTEA,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Flow run inputs table to track input requests during flow execution
CREATE TABLE IF NOT EXISTS flow_run_inputs (
    id              SERIAL PRIMARY KEY,
    flow_name       VARCHAR(255) NOT NULL,
    flow_id         VARCHAR(40) NOT NULL REFERENCES flows(flow_id) ON DELETE CASCADE,
    flow_run_id     VARCHAR(40) NOT NULL REFERENCES flow_runs(flow_run_id) ON DELETE CASCADE,
    input_id        VARCHAR(255) NOT NULL,
    node_id         VARCHAR(255) NOT NULL,
    pending         BOOLEAN NOT NULL DEFAULT TRUE,
    response_event  BYTEA,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Index for performance on foreign key lookups
CREATE INDEX IF NOT EXISTS idx_flow_runs_flow_id ON flow_runs(flow_id);

-- Index for performance on flow_run_id lookups
CREATE INDEX IF NOT EXISTS idx_flow_runs_flow_run_id ON flow_runs(flow_run_id);

-- Index for performance on external_reference lookups
CREATE INDEX IF NOT EXISTS idx_flow_runs_external_reference ON flow_runs(external_reference);

-- Index for performance on flow_name lookups
CREATE INDEX IF NOT EXISTS idx_flow_runs_flow_name ON flow_runs(flow_name);

-- Index for performance on flow_run_events run_id lookups (will get large)
CREATE INDEX IF NOT EXISTS idx_flow_run_events_run_id ON flow_run_events(run_id);

-- Index for performance on sequence_number ordering within run_id
CREATE INDEX IF NOT EXISTS idx_flow_run_events_run_id_sequence ON flow_run_events(run_id, sequence_number);

-- Index for composite event type filtering
CREATE INDEX IF NOT EXISTS idx_flow_run_events_run_id_type ON flow_run_events(run_id, event_type);

-- Indexes for flow_run_inputs performance
CREATE INDEX IF NOT EXISTS idx_flow_run_inputs_flow_run_id ON flow_run_inputs(flow_run_id);
CREATE INDEX IF NOT EXISTS idx_flow_run_inputs_pending ON flow_run_inputs(pending);
CREATE INDEX IF NOT EXISTS idx_flow_run_inputs_input_id ON flow_run_inputs(flow_run_id, input_id);