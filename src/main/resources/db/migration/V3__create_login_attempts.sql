CREATE TABLE login_attempts (
    -- lower-cased email that was used to sign in; it may belong to no account
    email           VARCHAR(254) PRIMARY KEY,
    failed_attempts INTEGER     NOT NULL DEFAULT 0,
    blocked_until   TIMESTAMPTZ,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_login_attempts_count CHECK (failed_attempts >= 0)
);
