-- Two-factor authentication with an authenticator app (TOTP, RFC 6238).
-- The secret must be readable to check codes, so it cannot be hashed: it is encrypted with
-- AES-256-GCM under a key that is not in the database (MFA_ENCRYPTION_KEY).
CREATE TABLE user_totp (
    user_id        uuid        PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    secret         bytea       NOT NULL,
    -- NULL while the user is still setting the app up; set once they entered a working code.
    enabled_at     timestamptz,
    -- The newest 30-second step a code was accepted for, so a code works only once.
    last_used_step bigint,
    created_at     timestamptz NOT NULL
);

COMMENT ON TABLE user_totp IS 'Authenticator app (TOTP) of a user';
COMMENT ON COLUMN user_totp.secret IS 'AES-256-GCM encrypted shared secret: 12-byte nonce, then ciphertext and tag';
COMMENT ON COLUMN user_totp.enabled_at IS 'When two-factor authentication was turned on; NULL during setup';
COMMENT ON COLUMN user_totp.last_used_step IS 'Unix time / 30 of the last accepted code (replay protection)';

-- One-time codes for when the authenticator app is lost. Only the SHA-256 hash is stored.
CREATE TABLE user_backup_codes (
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    code_hash  bytea       NOT NULL,
    used_at    timestamptz,
    CONSTRAINT user_backup_codes_pkey PRIMARY KEY (user_id, code_hash)
);

COMMENT ON TABLE user_backup_codes IS 'Backup codes for two-factor authentication';
COMMENT ON COLUMN user_backup_codes.code_hash IS 'SHA-256 of the code (lowercase, without dashes)';
COMMENT ON COLUMN user_backup_codes.used_at IS 'When the code was used; each works once';
