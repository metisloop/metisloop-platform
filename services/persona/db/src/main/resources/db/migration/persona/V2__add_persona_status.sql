-- Enum for persona status
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'persona_status_type') THEN
        CREATE TYPE persona.persona_status_type AS ENUM (
            'activated',
            'deactivated'
        );
    END IF;
END$$;

-- Add status column to personas table
ALTER TABLE personas
ADD COLUMN IF NOT EXISTS status persona.persona_status_type NOT NULL DEFAULT 'activated';
