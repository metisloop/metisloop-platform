-- Organizations table
CREATE TABLE IF NOT EXISTS organizations (
    id                      SERIAL PRIMARY KEY,
    organization_id         VARCHAR(40) UNIQUE NOT NULL,
    name                    VARCHAR(255) NOT NULL,
    domain                  VARCHAR(255),
    organization_status     VARCHAR(50) NOT NULL,
    onboarding_status       VARCHAR(50) NOT NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Users table
CREATE TABLE IF NOT EXISTS users (
    id              SERIAL PRIMARY KEY,
    organization_id VARCHAR(40) NOT NULL REFERENCES organizations(organization_id) ON DELETE CASCADE,
    user_id         VARCHAR(40) UNIQUE NOT NULL,
    subject_id      VARCHAR(255) UNIQUE NOT NULL,
    role            VARCHAR(50) NOT NULL,
    status          VARCHAR(50) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes for performance
CREATE INDEX IF NOT EXISTS idx_users_sub_id ON users(subject_id);
CREATE INDEX IF NOT EXISTS idx_users_organization_id ON users(organization_id);
CREATE INDEX IF NOT EXISTS idx_organizations_domain ON organizations(domain);