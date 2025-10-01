-- Main interview sessions table
CREATE TABLE IF NOT EXISTS interview_sessions (
    id              SERIAL PRIMARY KEY,
    org_id          VARCHAR(255) NOT NULL,
    session_id      VARCHAR(40) UNIQUE NOT NULL,
    flow_id         VARCHAR(40) NOT NULL,
    flow_run_id     VARCHAR(40) NOT NULL,
    moderator_id    VARCHAR(40) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for performance on org_id lookups
CREATE INDEX IF NOT EXISTS idx_interview_sessions_org_id ON interview_sessions(org_id);

-- Index for performance on moderator_id lookups
CREATE INDEX IF NOT EXISTS idx_interview_sessions_moderator_id ON interview_sessions(moderator_id);

-- Personas associated with interview sessions
CREATE TABLE IF NOT EXISTS interview_session_personas (
    id              SERIAL PRIMARY KEY,
    session_id      VARCHAR(40) NOT NULL REFERENCES interview_sessions(session_id) ON DELETE CASCADE,
    persona_id      VARCHAR(40) NOT NULL,
    context_data    JSONB NOT NULL,
    added_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for performance on session_id lookups
CREATE INDEX IF NOT EXISTS idx_interview_session_personas_session_id ON interview_session_personas(session_id);

-- Index for performance on persona_id lookups
CREATE INDEX IF NOT EXISTS idx_interview_session_personas_persona_id ON interview_session_personas(persona_id);

-- Messages in interview sessions
CREATE TABLE IF NOT EXISTS interview_session_messages (
    id              SERIAL PRIMARY KEY,
    session_id      VARCHAR(40) NOT NULL REFERENCES interview_sessions(session_id) ON DELETE CASCADE,
    sender_type     VARCHAR(20) NOT NULL, -- 'user' or 'persona'
    sender_id       VARCHAR(40) NOT NULL,
    message         TEXT NOT NULL,
    sent_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for performance on session_id lookups
CREATE INDEX IF NOT EXISTS idx_interview_session_messages_session_id ON interview_session_messages(session_id);

-- Index for performance on sent_at ordering
CREATE INDEX IF NOT EXISTS idx_interview_session_messages_sent_at ON interview_session_messages(session_id, sent_at);
