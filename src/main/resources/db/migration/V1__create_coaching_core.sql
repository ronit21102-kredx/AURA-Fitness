CREATE TABLE organizations (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    slug VARCHAR(80) NOT NULL,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_organizations_slug UNIQUE (slug),
    CONSTRAINT chk_organizations_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ARCHIVED'))
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_users_organization_email UNIQUE (organization_id, email),
    CONSTRAINT chk_users_status CHECK (status IN ('INVITED', 'ACTIVE', 'SUSPENDED', 'ARCHIVED'))
);

CREATE TABLE roles (
    id SMALLINT PRIMARY KEY,
    name VARCHAR(20) NOT NULL,
    CONSTRAINT uq_roles_name UNIQUE (name),
    CONSTRAINT chk_roles_name CHECK (name IN ('OWNER', 'TRAINER', 'CLIENT'))
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id SMALLINT NOT NULL REFERENCES roles(id),
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE trainer_profiles (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    certification VARCHAR(160),
    bio VARCHAR(1000),
    capacity INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_trainer_capacity CHECK (capacity >= 0)
);

CREATE TABLE client_profiles (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    date_of_birth DATE,
    goals VARCHAR(1000),
    medical_notes VARCHAR(2000),
    emergency_contact VARCHAR(255)
);

CREATE TABLE trainer_client_assignments (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    trainer_id UUID NOT NULL REFERENCES trainer_profiles(user_id),
    client_id UUID NOT NULL REFERENCES client_profiles(user_id),
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_assignment_dates CHECK (ends_at IS NULL OR ends_at >= starts_at),
    CONSTRAINT chk_assignment_status CHECK (status IN ('ACTIVE', 'ENDED', 'CANCELLED'))
);

CREATE TABLE membership_plans (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    name VARCHAR(120) NOT NULL,
    duration_days INTEGER NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    features VARCHAR(2000),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_membership_plans_organization_name UNIQUE (organization_id, name),
    CONSTRAINT chk_membership_plan_duration CHECK (duration_days > 0),
    CONSTRAINT chk_membership_plan_price CHECK (price >= 0),
    CONSTRAINT chk_membership_plan_status CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE TABLE memberships (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    client_id UUID NOT NULL REFERENCES client_profiles(user_id),
    plan_id UUID NOT NULL REFERENCES membership_plans(id),
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    payment_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_membership_dates CHECK (ends_on >= starts_on),
    CONSTRAINT chk_membership_status CHECK (status IN ('PENDING', 'ACTIVE', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT chk_membership_payment_status CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED'))
);

CREATE INDEX idx_users_organization ON users(organization_id);
CREATE INDEX idx_assignments_organization_client ON trainer_client_assignments(organization_id, client_id);
CREATE INDEX idx_memberships_organization_client ON memberships(organization_id, client_id);

INSERT INTO roles (id, name) VALUES
    (1, 'OWNER'),
    (2, 'TRAINER'),
    (3, 'CLIENT');
