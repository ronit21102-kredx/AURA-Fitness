CREATE TABLE fitness_goals (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    type VARCHAR(30) NOT NULL, target_value NUMERIC(12,3) NOT NULL,
    unit VARCHAR(20) NOT NULL, baseline_value NUMERIC(12,3),
    starts_on DATE NOT NULL, target_on DATE, status VARCHAR(20) NOT NULL,
    created_by UUID NOT NULL REFERENCES accounts(id), version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CHECK (target_on IS NULL OR target_on >= starts_on)
);
CREATE INDEX idx_goals_client ON fitness_goals(client_account_id, status);
CREATE TABLE goal_progress (
    id UUID PRIMARY KEY, goal_id UUID NOT NULL REFERENCES fitness_goals(id),
    progress_value NUMERIC(12,3) NOT NULL, recorded_on DATE NOT NULL,
    source_type VARCHAR(20) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE exercises (
    id UUID PRIMARY KEY, scope VARCHAR(20) NOT NULL,
    organization_id UUID REFERENCES organizations(id),
    creator_account_id UUID REFERENCES accounts(id),
    name VARCHAR(160) NOT NULL, movement_type VARCHAR(30) NOT NULL,
    equipment VARCHAR(100), instructions VARCHAR(2000), status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE workout_templates (
    id UUID PRIMARY KEY, owner_account_id UUID NOT NULL REFERENCES accounts(id),
    name VARCHAR(160) NOT NULL, description VARCHAR(2000),
    content_json TEXT NOT NULL, version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE workout_plans (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    author_account_id UUID NOT NULL REFERENCES accounts(id),
    relationship_id UUID NOT NULL REFERENCES coaching_relationships(id),
    name VARCHAR(160) NOT NULL, current_revision_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE workout_plan_revisions (
    id UUID PRIMARY KEY, plan_id UUID NOT NULL REFERENCES workout_plans(id),
    revision_no INTEGER NOT NULL, content_json TEXT NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (plan_id, revision_no)
);
CREATE TABLE workout_assignments (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    plan_revision_id UUID NOT NULL REFERENCES workout_plan_revisions(id),
    workout_day_id VARCHAR(80) NOT NULL, scheduled_on DATE NOT NULL,
    timezone_id VARCHAR(50) NOT NULL, status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (client_account_id, workout_day_id, scheduled_on)
);
CREATE INDEX idx_workout_assignments_client ON workout_assignments(client_account_id, scheduled_on);
