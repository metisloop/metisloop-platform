-- Add summary columns to personas table
ALTER TABLE personas
ADD COLUMN IF NOT EXISTS generated_summary TEXT NOT NULL DEFAULT '';

ALTER TABLE personas
ADD COLUMN IF NOT EXISTS extended_summary TEXT;
