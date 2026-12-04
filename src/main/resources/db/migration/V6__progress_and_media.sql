CREATE TABLE body_measurements (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    measured_on DATE NOT NULL, type VARCHAR(30) NOT NULL,
    measured_value NUMERIC(10,3) NOT NULL CHECK (measured_value > 0), unit VARCHAR(20) NOT NULL,
    source_type VARCHAR(20) NOT NULL, supersedes_id UUID REFERENCES body_measurements(id),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_measurements_client ON body_measurements(client_account_id, measured_on);
CREATE TABLE media_assets (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    object_key VARCHAR(255) NOT NULL UNIQUE, media_type VARCHAR(80) NOT NULL,
    status VARCHAR(20) NOT NULL, size_bytes BIGINT NOT NULL,
    sha256 VARCHAR(64), created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    deleted_at TIMESTAMP WITH TIME ZONE
);
CREATE TABLE progress_photos (
    id UUID PRIMARY KEY, client_account_id UUID NOT NULL REFERENCES accounts(id),
    asset_id UUID NOT NULL UNIQUE REFERENCES media_assets(id),
    taken_on DATE NOT NULL, note VARCHAR(1000)
);
