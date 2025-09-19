-- Enum for scenario types
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'scenario_type') THEN
        CREATE TYPE scenario.scenario_type AS ENUM (
            'exploratory',
            'regression'
        );
    END IF;
END$$;

-- Main scenario table
CREATE TABLE IF NOT EXISTS scenarios (
    id          SERIAL PRIMARY KEY,
    org_id        VARCHAR(255) NOT NULL,
    scenario_id VARCHAR(40) UNIQUE NOT NULL,
    flow_id VARCHAR(40) UNIQUE NOT NULL,
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    persona_id  VARCHAR(40) NOT NULL,
    scenario_type scenario_type NOT NULL,
    initial_url VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Objectives table with foreign key to scenarios
CREATE TABLE IF NOT EXISTS objectives (
    id          SERIAL PRIMARY KEY,
    objective_id VARCHAR(40) UNIQUE NOT NULL,
    scenario_id VARCHAR(40) NOT NULL REFERENCES scenarios(scenario_id) ON DELETE CASCADE,
    objective_goal        TEXT NOT NULL,
    objective_assertion   TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for performance on foreign key lookups
CREATE INDEX IF NOT EXISTS idx_objectives_scenario_id ON objectives(scenario_id);

-- Regression steps table with foreign key to objectives
CREATE TABLE IF NOT EXISTS regression_steps (
    id              SERIAL PRIMARY KEY,
    objective_id    VARCHAR(40) NOT NULL REFERENCES objectives(objective_id) ON DELETE CASCADE,
    step_id         VARCHAR(40) NOT NULL,
    step_name       VARCHAR(255) NOT NULL,
    step_description TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for performance on foreign key lookups
CREATE INDEX IF NOT EXISTS idx_regression_steps_objective_id ON regression_steps(objective_id);

-- Scenario runs table with foreign key to scenarios
CREATE TABLE IF NOT EXISTS scenario_runs (
    id              SERIAL PRIMARY KEY,
    scenario_id     VARCHAR(40) NOT NULL REFERENCES scenarios(scenario_id) ON DELETE CASCADE,
    scenario_run_id VARCHAR(40) UNIQUE NOT NULL,
    flow_run_id     VARCHAR(40) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for performance on foreign key lookups
CREATE INDEX IF NOT EXISTS idx_scenario_runs_scenario_id ON scenario_runs(scenario_id);