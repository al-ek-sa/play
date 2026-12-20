CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE SEQUENCE IF NOT EXISTS area_version_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_username UNIQUE (username)
);

CREATE TABLE area_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version INTEGER NOT NULL,
    offset_x NUMERIC(10, 3) NOT NULL,
    offset_y NUMERIC(10, 3) NOT NULL,
    rotation NUMERIC(10, 3) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,
    CONSTRAINT uk_area_versions_version UNIQUE (version),
    CONSTRAINT fk_area_versions_created_by
        FOREIGN KEY (created_by) REFERENCES users(id)
);

CREATE TABLE hits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    x NUMERIC NOT NULL,
    y NUMERIC NOT NULL,
    r NUMERIC NOT NULL,
    hit BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    user_id UUID NOT NULL,
    area_version_id UUID NOT NULL,
    idempotency_key UUID NOT NULL,
    batch_index INTEGER NOT NULL,
    CONSTRAINT fk_hits_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_hits_area_version FOREIGN KEY (area_version_id) REFERENCES area_versions(id),
    CONSTRAINT uk_hits_idempotency UNIQUE (user_id, idempotency_key, batch_index)
);

CREATE INDEX idx_hits_user_created_at ON hits(user_id, created_at);
CREATE INDEX idx_hits_created_at ON hits(created_at);

CREATE TABLE draft_author (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lock_version BIGINT NOT NULL DEFAULT 0,
    offset_x NUMERIC(10, 3) NOT NULL,
    offset_y NUMERIC(10, 3) NOT NULL,
    offset_r NUMERIC(10, 3) NOT NULL,
    author_id UUID NOT NULL UNIQUE,
    CONSTRAINT fk_draft_author_user FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE draft_editor (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lock_version BIGINT NOT NULL DEFAULT 0,
    offset_x NUMERIC(10, 3) NOT NULL,
    offset_y NUMERIC(10, 3) NOT NULL,
    rotation NUMERIC(10, 3) NOT NULL,
    author_id UUID NOT NULL UNIQUE,
    CONSTRAINT fk_draft_editor_user FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE idempotency_records (
    user_id UUID NOT NULL,
    idempotency_key UUID NOT NULL,
    request_hash CHAR(64) NOT NULL,
    response_status INTEGER,
    response_body TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    CONSTRAINT pk_idempotency_records PRIMARY KEY (user_id, idempotency_key),
    CONSTRAINT fk_idempotency_records_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_idempotency_records_created_at ON idempotency_records(created_at);

CREATE OR REPLACE FUNCTION prevent_published_area_version_mutation()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.version IS DISTINCT FROM OLD.version
       OR NEW.offset_x IS DISTINCT FROM OLD.offset_x
       OR NEW.offset_y IS DISTINCT FROM OLD.offset_y
       OR NEW.rotation IS DISTINCT FROM OLD.rotation
       OR NEW.created_by IS DISTINCT FROM OLD.created_by
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'Published area versions are immutable' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_area_versions_immutable
BEFORE UPDATE ON area_versions
FOR EACH ROW EXECUTE FUNCTION prevent_published_area_version_mutation();

CREATE UNIQUE INDEX uq_area_versions_single_active ON area_versions(active) WHERE active = TRUE;
