-- Create enum for event type
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'event_type') THEN
        CREATE TYPE flow.event_type AS ENUM (
            'lifecycle',
            'flow'
        );
    END IF;
END$$;

-- Add flow_name to flow_runs table
ALTER TABLE flow_runs
ADD COLUMN IF NOT EXISTS flow_name VARCHAR(255);

-- Add event_type column to flow_run_events (non-nullable)
ALTER TABLE flow_run_events
ADD COLUMN IF NOT EXISTS event_type flow.event_type NOT NULL;

-- Rename event column to event_data for clarity
ALTER TABLE flow_run_events
RENAME COLUMN event TO event_data;

-- Add index for flow_name lookups on flow_runs
CREATE INDEX IF NOT EXISTS idx_flow_runs_flow_name ON flow_runs(flow_name);

-- Add composite index for event type filtering
CREATE INDEX IF NOT EXISTS idx_flow_run_events_run_id_type ON flow_run_events(run_id, event_type);
