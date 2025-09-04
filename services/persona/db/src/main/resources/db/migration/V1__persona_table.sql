CREATE SCHEMA IF NOT EXISTS persona;

-- Enum for traits
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'trait') THEN
        CREATE TYPE persona.trait AS ENUM (
            'tech_savvy',
            'novice',
            'curious'
        );
    END IF;
END$$;

-- Main persona table
CREATE TABLE IF NOT EXISTS persona.personas (
    id          SERIAL PRIMARY KEY,
    persona_id  INTEGER UNIQUE NOT NULL,
    name        VARCHAR(255) NOT NULL,
    role        VARCHAR(255) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Join table for repeated traits (with room for future metadata)
CREATE TABLE IF NOT EXISTS persona.persona_traits (
    id          SERIAL PRIMARY KEY,
    persona_id  INTEGER NOT NULL REFERENCES persona.personas(persona_id) ON DELETE CASCADE,
    trait       persona.trait NOT NULL,
    UNIQUE (persona_id, trait)
    -- future metadata fields could go here
);
