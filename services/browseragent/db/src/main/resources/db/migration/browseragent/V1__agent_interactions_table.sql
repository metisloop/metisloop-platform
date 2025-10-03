DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'agent_interaction_status') THEN
        CREATE TYPE browseragent.agent_interaction_status AS ENUM (
            'success',
            'failure'
        );
    END IF;
END$$;

CREATE TABLE IF NOT EXISTS agent_interactions (
    id SERIAL PRIMARY KEY,
    session_id VARCHAR(255) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ,
    latency_ms INT,
    model_vendor VARCHAR(100),
    model_name VARCHAR(100),
    request_prompt TEXT NOT NULL,
    response_output TEXT,
    prompt_tokens INT,
    completion_tokens INT,
    total_tokens INT,
    status browseragent.agent_interaction_status NOT NULL DEFAULT 'success',
    error_message TEXT,
    extend_step_prompt TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_agent_interactions_session_id ON agent_interactions(session_id);
CREATE INDEX IF NOT EXISTS idx_agent_interactions_created_at ON agent_interactions(created_at);
CREATE INDEX IF NOT EXISTS idx_agent_interactions_status ON agent_interactions(status);
