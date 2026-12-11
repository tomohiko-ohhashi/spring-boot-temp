-- One-time links sent by email (email confirmation, password reset, email change).
-- Only the SHA-256 hash is stored, so a database leak does not reveal usable links.
-- One live token per user and purpose: issuing a new one replaces the old one.
CREATE TABLE email_tokens (
    token_hash  bytea       PRIMARY KEY,
    user_id     uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    purpose     varchar(32) NOT NULL
                CONSTRAINT email_tokens_purpose_check
                CHECK (purpose IN ('VERIFY_EMAIL', 'RESET_PASSWORD', 'CHANGE_EMAIL')),
    -- The address being confirmed; only for CHANGE_EMAIL.
    new_email   varchar(254)
                CONSTRAINT email_tokens_new_email_check
                CHECK ((purpose = 'CHANGE_EMAIL') = (new_email IS NOT NULL)),
    expires_at  timestamptz NOT NULL,
    created_at  timestamptz NOT NULL,
    CONSTRAINT email_tokens_user_purpose_key UNIQUE (user_id, purpose)
);

CREATE INDEX email_tokens_expires_at_idx ON email_tokens (expires_at);

COMMENT ON TABLE email_tokens IS 'One-time links sent by email';
COMMENT ON COLUMN email_tokens.token_hash IS 'SHA-256 of the token in the link';
COMMENT ON COLUMN email_tokens.purpose IS 'VERIFY_EMAIL, RESET_PASSWORD or CHANGE_EMAIL';
COMMENT ON COLUMN email_tokens.new_email IS 'CHANGE_EMAIL only: the address the link was sent to';
