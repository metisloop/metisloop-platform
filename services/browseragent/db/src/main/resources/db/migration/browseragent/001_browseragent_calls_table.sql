DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'browseragent_call_status') THEN
        CREATE TYPE browseragent.browseragent_call_status AS ENUM (
            'success',
            'failure'
        );
    END IF;
END$$;

CREATE TABLE IF NOT EXISTS browseragent.browseragent_llm_calls (
    id SERIAL PRIMARY KEY,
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
    status browseragent.browseragent_call_status NOT NULL DEFAULT 'success',
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
