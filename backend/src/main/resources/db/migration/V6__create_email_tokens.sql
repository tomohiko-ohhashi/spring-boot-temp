-- One-time links sent by email (email confirmation, password reset).
-- Only the SHA-256 hash is stored, so a database leak does not reveal usable links.
-- One live token per user and purpose: issuing a new one replaces the old one.
CREATE TABLE email_tokens (
    token_hash  bytea       PRIMARY KEY,
    user_id     uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    purpose     varchar(32) NOT NULL
                CONSTRAINT email_tokens_purpose_check
                CHECK (purpose IN ('VERIFY_EMAIL', 'RESET_PASSWORD')),
    expires_at  timestamptz NOT NULL,
    created_at  timestamptz NOT NULL,
    CONSTRAINT email_tokens_user_purpose_key UNIQUE (user_id, purpose)
);

CREATE INDEX email_tokens_expires_at_idx ON email_tokens (expires_at);
