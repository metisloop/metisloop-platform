-- Create enum types
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'user_role') THEN
        CREATE TYPE account.user_role AS ENUM ('admin', 'member');
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'user_status') THEN
        CREATE TYPE account.user_status AS ENUM ('invited', 'activated', 'deactivated');
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'organization_status') THEN
        CREATE TYPE account.organization_status AS ENUM ('activated', 'deactivated');
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'onboarding_status') THEN
        CREATE TYPE account.onboarding_status AS ENUM ('not_started', 'in_progress', 'completed');
    END IF;
END$$;

-- Organizations table
CREATE TABLE IF NOT EXISTS account_organizations (
    id                      SERIAL PRIMARY KEY,
    organization_id         VARCHAR(40) UNIQUE NOT NULL,
    name                    VARCHAR(255) NOT NULL,
    domain                  VARCHAR(255),
    organization_status     account.organization_status NOT NULL,
    onboarding_status       account.onboarding_status NOT NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Users table
CREATE TABLE IF NOT EXISTS account_users (
    id              SERIAL PRIMARY KEY,
    organization_id VARCHAR(40) NOT NULL REFERENCES account_organizations(organization_id) ON DELETE CASCADE,
    user_id         VARCHAR(40) UNIQUE NOT NULL,
    subject_id      VARCHAR(255) UNIQUE NOT NULL,
    role            account.user_role NOT NULL,
    status          account.user_status NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes for performance
CREATE INDEX IF NOT EXISTS idx_account_users_subject_id ON account_users(subject_id);
CREATE INDEX IF NOT EXISTS idx_account_users_organization_id ON account_users(organization_id);
CREATE INDEX IF NOT EXISTS idx_account_organizations_domain ON account_organizations(domain);