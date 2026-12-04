CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL,
    verification_token VARCHAR(100) UNIQUE,
    verification_expires_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE organization_memberships (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES accounts(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    legacy_user_id UUID UNIQUE REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (account_id, organization_id, role)
);
CREATE TABLE platform_trainer_profiles (
    account_id UUID PRIMARY KEY REFERENCES accounts(id),
    bio VARCHAR(1000),
    certification VARCHAR(160),
    capacity INTEGER NOT NULL CHECK (capacity >= 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE personal_fitness_profiles (
    account_id UUID PRIMARY KEY REFERENCES accounts(id),
    height_cm NUMERIC(5,1),
    fitness_level VARCHAR(20),
    equipment VARCHAR(1000),
    preferences VARCHAR(1000),
    limitations_private VARCHAR(2000),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE coaching_relationships (
    id UUID PRIMARY KEY,
    client_account_id UUID NOT NULL REFERENCES accounts(id),
    trainer_account_id UUID NOT NULL REFERENCES platform_trainer_profiles(account_id),
    organization_id UUID REFERENCES organizations(id),
    status VARCHAR(20) NOT NULL,
    grant_scopes VARCHAR(1000) NOT NULL,
    invited_by UUID NOT NULL REFERENCES accounts(id),
    invited_at TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE,
    ended_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CHECK (client_account_id <> trainer_account_id)
);
CREATE INDEX idx_relationship_client ON coaching_relationships(client_account_id, status);
CREATE INDEX idx_relationship_trainer ON coaching_relationships(trainer_account_id, status);
CREATE TABLE member_invitations (
    id UUID PRIMARY KEY, account_id UUID NOT NULL REFERENCES accounts(id),
    organization_id UUID NOT NULL REFERENCES organizations(id),
    role VARCHAR(20) NOT NULL, status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE audit_events (
    id UUID PRIMARY KEY,
    actor_account_id UUID REFERENCES accounts(id),
    action VARCHAR(80) NOT NULL,
    subject_type VARCHAR(50) NOT NULL,
    subject_id UUID NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);
