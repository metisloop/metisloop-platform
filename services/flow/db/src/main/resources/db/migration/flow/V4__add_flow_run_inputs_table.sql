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

-- Indexes for performance
CREATE INDEX IF NOT EXISTS idx_flow_run_inputs_flow_run_id ON flow_run_inputs(flow_run_id);
CREATE INDEX IF NOT EXISTS idx_flow_run_inputs_pending ON flow_run_inputs(pending);
CREATE INDEX IF NOT EXISTS idx_flow_run_inputs_input_id ON flow_run_inputs(flow_run_id, input_id);
