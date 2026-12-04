CREATE TABLE password_reset_codes (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- BCrypt hash of the 6-digit code: the code itself is never stored
    code_hash       VARCHAR(100) NOT NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    failed_attempts INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_reset_failed_attempts CHECK (failed_attempts >= 0)
);

-- One active code per user: a new request replaces the old one
CREATE UNIQUE INDEX uq_reset_codes_user ON password_reset_codes (user_id);
