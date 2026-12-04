CREATE TABLE nutrition_plans (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    author_account_id UUID NOT NULL REFERENCES accounts(id),
    relationship_id UUID NOT NULL REFERENCES coaching_relationships(id),
    name VARCHAR(160) NOT NULL, current_revision_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE nutrition_plan_revisions (
    id UUID PRIMARY KEY, plan_id UUID NOT NULL REFERENCES nutrition_plans(id),
    revision_no INTEGER NOT NULL, content_json TEXT NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE NOT NULL, UNIQUE (plan_id, revision_no)
);
CREATE TABLE nutrition_assignments (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    revision_id UUID NOT NULL REFERENCES nutrition_plan_revisions(id),
    starts_on DATE NOT NULL, ends_on DATE, status VARCHAR(20) NOT NULL,
    CHECK (ends_on IS NULL OR ends_on >= starts_on)
);
CREATE TABLE meal_logs (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    eaten_at TIMESTAMP WITH TIME ZONE NOT NULL, local_date DATE NOT NULL,
    timezone_id VARCHAR(50) NOT NULL, meal_type VARCHAR(20) NOT NULL,
    note VARCHAR(2000), items_json TEXT NOT NULL,
    source_type VARCHAR(20) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_meal_logs_client ON meal_logs(client_account_id, local_date);
CREATE TABLE water_intakes (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    consumed_at TIMESTAMP WITH TIME ZONE NOT NULL, local_date DATE NOT NULL,
    timezone_id VARCHAR(50) NOT NULL, volume_ml INTEGER NOT NULL CHECK (volume_ml > 0),
    source_type VARCHAR(20) NOT NULL
);
