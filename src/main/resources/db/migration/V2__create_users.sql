CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(254) NOT NULL,
    -- BCrypt hash; NULL for accounts that only sign in with Google
    password_hash VARCHAR(100),
    nickname      VARCHAR(32)  NOT NULL,
    -- Journalist's full name, shown as the author of the news
    full_name     VARCHAR(120),
    role          VARCHAR(16)  NOT NULL DEFAULT 'USER',
    -- FALSE = blocked by an administrator
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Stable Google account identifier (the "sub" claim); NULL for password-only accounts
    google_id     VARCHAR(64),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'JOURNALIST', 'ADMIN')),
    CONSTRAINT chk_users_nickname CHECK (char_length(nickname) BETWEEN 1 AND 32)
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (lower(email));
CREATE UNIQUE INDEX uq_users_google_id ON users (google_id) WHERE google_id IS NOT NULL;
