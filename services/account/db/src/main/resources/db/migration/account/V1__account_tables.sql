-- Organizations table
CREATE TABLE IF NOT EXISTS organizations (
    id                      SERIAL PRIMARY KEY,
    organization_id         VARCHAR(40) UNIQUE NOT NULL,
    name                    VARCHAR(255) NOT NULL,
    domain                  VARCHAR(255),
    organization_status     VARCHAR(50) NOT NULL DEFAULT 'ORGANIZATION_STATUS_ACTIVATED',
    onboarding_status       VARCHAR(50) NOT NULL DEFAULT 'ONBOARDING_STATUS_NOT_STARTED',
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Users table
CREATE TABLE IF NOT EXISTS users (
    id              SERIAL PRIMARY KEY,
    user_id         VARCHAR(40) UNIQUE NOT NULL,
    sub_id          VARCHAR(255) UNIQUE NOT NULL,
    email           VARCHAR(255),
    first_name      VARCHAR(255),
    last_name       VARCHAR(255),
    role            VARCHAR(50) NOT NULL DEFAULT 'USER_ROLE_MEMBER',
    status          VARCHAR(50) NOT NULL DEFAULT 'USER_STATUS_MEMBER',
    organization_id VARCHAR(40) NOT NULL REFERENCES organizations(organization_id) ON DELETE CASCADE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes for performance
CREATE INDEX IF NOT EXISTS idx_users_sub_id ON users(sub_id);
CREATE INDEX IF NOT EXISTS idx_users_organization_id ON users(organization_id);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_organizations_domain ON organizations(domain);