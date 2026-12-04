CREATE TABLE workout_logs (
    id UUID PRIMARY KEY, assignment_id UUID NOT NULL UNIQUE REFERENCES workout_assignments(id),
    client_account_id UUID NOT NULL REFERENCES accounts(id),
    plan_revision_id UUID NOT NULL REFERENCES workout_plan_revisions(id),
    performed_on DATE NOT NULL, status VARCHAR(20) NOT NULL,
    client_feedback VARCHAR(2000), actual_json TEXT NOT NULL,
    idempotency_key VARCHAR(100), created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    UNIQUE (client_account_id, idempotency_key)
);
CREATE INDEX idx_workout_logs_client ON workout_logs(client_account_id, performed_on);
CREATE TABLE workout_log_corrections (
    id UUID PRIMARY KEY, log_id UUID NOT NULL REFERENCES workout_logs(id),
    client_account_id UUID NOT NULL REFERENCES accounts(id),
    reason VARCHAR(1000) NOT NULL, actual_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE workout_feedback (
    id UUID PRIMARY KEY, log_id UUID NOT NULL REFERENCES workout_logs(id),
    author_account_id UUID NOT NULL REFERENCES accounts(id),
    client_account_id UUID NOT NULL REFERENCES accounts(id),
    text VARCHAR(2000) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE workout_reviews (
    log_id UUID PRIMARY KEY REFERENCES workout_logs(id),
    trainer_account_id UUID NOT NULL REFERENCES accounts(id),
    status VARCHAR(20) NOT NULL, reviewed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
