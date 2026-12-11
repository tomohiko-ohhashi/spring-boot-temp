-- The audit log: security-relevant actions (logins, account changes, what admins did). Rows are
-- only added, and deleted after app.audit.retention; a trigger refuses any UPDATE, so a record
-- cannot be quietly changed afterwards.
CREATE TABLE audit_events (
    id          uuid         PRIMARY KEY DEFAULT uuidv7(),
    occurred_at timestamptz  NOT NULL DEFAULT now(),
    action      varchar(64)  NOT NULL,
    -- No foreign keys: the record must outlive the user it mentions.
    actor_id    uuid,
    actor_email varchar(254),
    target_type varchar(32),
    target_id   varchar(64),
    client_ip   varchar(45),
    user_agent  varchar(300),
    details     jsonb        NOT NULL DEFAULT '{}'
);

-- Newest first, and continuing after (occurred_at, id) for the next page.
CREATE INDEX audit_events_occurred_at_idx ON audit_events (occurred_at DESC, id DESC);
-- "Everything about this user": as the actor, or as the target.
CREATE INDEX audit_events_actor_id_idx ON audit_events (actor_id, occurred_at DESC);
CREATE INDEX audit_events_target_idx ON audit_events (target_type, target_id, occurred_at DESC);
CREATE INDEX audit_events_actor_email_idx ON audit_events (actor_email varchar_pattern_ops);

CREATE FUNCTION audit_events_no_update() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'audit_events rows cannot be changed';
END
$$;

CREATE TRIGGER audit_events_no_update
    BEFORE UPDATE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION audit_events_no_update();

COMMENT ON TABLE audit_events IS 'Audit log (com.example.app.audit): append-only, expired after app.audit.retention';
COMMENT ON COLUMN audit_events.action IS 'Name of an AuditAction enum constant, e.g. LOGIN_FAILED';
COMMENT ON COLUMN audit_events.actor_id IS 'User who did it; NULL for someone not logged in (a failed login)';
COMMENT ON COLUMN audit_events.actor_email IS 'Email at the time (or as typed, for a failed login), lower-cased';
COMMENT ON COLUMN audit_events.target_type IS 'What it was done to: user, product, ...';
COMMENT ON COLUMN audit_events.details IS 'Facts such as a role before and after; never secrets';

INSERT INTO role_permissions (role, permission) VALUES ('ADMIN', 'AUDIT_READ');
