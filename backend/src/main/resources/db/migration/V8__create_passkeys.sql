-- Passkeys (WebAuthn): log in with the phone's or computer's screen lock instead of a password.

-- The WebAuthn "user handle" of each user who registered a passkey: random bytes the
-- authenticator stores with the passkey. Random rather than users.id, so passkeys do not carry an
-- id that the application uses elsewhere.
CREATE TABLE passkey_users (
    user_id     uuid  PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    user_handle bytea NOT NULL CONSTRAINT passkey_users_user_handle_key UNIQUE
);

COMMENT ON TABLE passkey_users IS 'WebAuthn user handle of a user with passkeys';
COMMENT ON COLUMN passkey_users.user_handle IS 'Random id stored on the authenticator (user.id in WebAuthn)';

CREATE TABLE passkeys (
    credential_id                bytea        PRIMARY KEY,
    user_id                      uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    public_key                   bytea        NOT NULL,
    signature_count              bigint       NOT NULL,
    uv_initialized               boolean      NOT NULL,
    backup_eligible              boolean      NOT NULL,
    backup_state                 boolean      NOT NULL,
    -- Comma-separated: internal, hybrid, usb, nfc, ble.
    transports                   varchar(200) NOT NULL,
    credential_type              varchar(32),
    attestation_object           bytea,
    attestation_client_data_json bytea,
    label                        varchar(100) NOT NULL,
    created_at                   timestamptz  NOT NULL,
    last_used_at                 timestamptz  NOT NULL
);

CREATE INDEX passkeys_user_id_idx ON passkeys (user_id);

COMMENT ON TABLE passkeys IS 'Passkeys (WebAuthn credentials) users log in with';
COMMENT ON COLUMN passkeys.public_key IS 'COSE public key; the private key never leaves the authenticator';
COMMENT ON COLUMN passkeys.signature_count IS 'Counter from the authenticator (0 for synced passkeys)';
COMMENT ON COLUMN passkeys.backup_state IS 'Whether the passkey is synced to other devices (iCloud Keychain, Google Password Manager...)';
COMMENT ON COLUMN passkeys.label IS 'Name the user gave it';
