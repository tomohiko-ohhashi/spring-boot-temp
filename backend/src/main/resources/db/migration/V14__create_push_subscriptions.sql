-- Web Push: the browsers (one row per browser profile) that asked to get the user's notifications
-- even when the app is closed. The browser hands out the endpoint and keys; the app encrypts each
-- message for that browser alone (RFC 8291), so the push service in between cannot read it.
CREATE TABLE push_subscriptions (
    id               uuid          PRIMARY KEY DEFAULT uuidv7(),
    user_id          uuid          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    endpoint         varchar(1000) NOT NULL UNIQUE,
    p256dh           varchar(100)  NOT NULL,
    auth             varchar(50)   NOT NULL,
    vapid_public_key varchar(100)  NOT NULL,
    session_handle   varchar(32),
    user_agent       varchar(500),
    created_at       timestamptz   NOT NULL DEFAULT now(),
    last_seen_at     timestamptz   NOT NULL DEFAULT now()
);

CREATE INDEX push_subscriptions_user_id_idx ON push_subscriptions (user_id);
CREATE INDEX push_subscriptions_session_handle_idx ON push_subscriptions (session_handle);

COMMENT ON TABLE push_subscriptions IS 'Browsers that get Web Push notifications for a user';
COMMENT ON COLUMN push_subscriptions.endpoint IS 'URL at the browser''s push service to send to (secret: anyone with it can send)';
COMMENT ON COLUMN push_subscriptions.p256dh IS 'Browser''s public key (P-256, base64url) that messages are encrypted for';
COMMENT ON COLUMN push_subscriptions.auth IS 'Browser''s authentication secret (base64url)';
COMMENT ON COLUMN push_subscriptions.vapid_public_key IS 'The server key it was made for; rows for an older key are not sent to';
COMMENT ON COLUMN push_subscriptions.session_handle IS 'Login session it was saved in (hash of the id); ending that session on purpose removes the row';
COMMENT ON COLUMN push_subscriptions.last_seen_at IS 'Last time the browser confirmed it (each visit)';
