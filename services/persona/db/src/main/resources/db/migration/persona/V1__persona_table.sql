-- Enum for created_by attribute
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'created_by_type') THEN
        CREATE TYPE persona.created_by_type AS ENUM (
            'unspecified',
            'system',
            'user'
        );
    END IF;
END$$;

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

-- Main persona table
CREATE TABLE IF NOT EXISTS personas (
    id                 SERIAL PRIMARY KEY,
    org_id             VARCHAR(40) NOT NULL,
    persona_id         VARCHAR(40) UNIQUE NOT NULL,
    name               VARCHAR(255) NOT NULL,
    description        VARCHAR(5000),
    status             persona.persona_status_type NOT NULL DEFAULT 'activated',
    generated_summary  TEXT NOT NULL DEFAULT '',
    extended_summary   TEXT,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Table for persona weights
CREATE TABLE IF NOT EXISTS persona_weights (
    id          SERIAL PRIMARY KEY,
    persona_id  VARCHAR(40) NOT NULL REFERENCES personas(persona_id) ON DELETE CASCADE,
    name        VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    weight      INTEGER NOT NULL CHECK (weight >= 0 AND weight <= 100),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (persona_id, name)
);

-- Table for persona attributes
CREATE TABLE IF NOT EXISTS persona_attributes (
    id           SERIAL PRIMARY KEY,
    persona_id   VARCHAR(40) NOT NULL REFERENCES personas(persona_id) ON DELETE CASCADE,
    attribute_name VARCHAR(255) NOT NULL,
    weight       INTEGER NOT NULL CHECK (weight >= 0 AND weight <= 100),
    created_by   created_by_type NOT NULL DEFAULT 'unspecified',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (persona_id, attribute_name)
);
