-- Failed logins per (email, client IP), used to lock out password guessing.
-- Locking the pair, not the account, means someone who only knows an email address can lock
-- themselves out but not the account owner. Unknown emails are counted too, so the responses
-- do not reveal which addresses are registered.
CREATE TABLE login_attempts (
    email          varchar(254) NOT NULL,
    client_ip      varchar(45)  NOT NULL,
    failed_count   integer      NOT NULL DEFAULT 0,
    locked_until   timestamptz,
    last_failed_at timestamptz  NOT NULL DEFAULT now(),
    PRIMARY KEY (email, client_ip)
);

-- For the hourly cleanup of old rows.
CREATE INDEX login_attempts_last_failed_at_idx ON login_attempts (last_failed_at);

COMMENT ON TABLE login_attempts IS 'Failed logins per (email, client IP) for the lockout';
COMMENT ON COLUMN login_attempts.locked_until IS 'Logins from this pair are refused until then';
