-- Add hibernation flag to flow_runs table
ALTER TABLE flow_runs
ADD COLUMN IF NOT EXISTS enable_hibernation BOOLEAN NOT NULL DEFAULT FALSE;
