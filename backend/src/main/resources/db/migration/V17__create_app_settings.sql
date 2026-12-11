-- Settings admins change while the app runs (com.example.app.settings). Only values that differ
-- from the defaults in Setting.java are stored, so a new setting needs no migration.
CREATE TABLE app_settings (
    key        varchar(64)   PRIMARY KEY,
    value      varchar(2000) NOT NULL,
    updated_at timestamptz   NOT NULL DEFAULT now(),
    updated_by uuid          REFERENCES users (id) ON DELETE SET NULL,
    version    bigint        NOT NULL DEFAULT 0
);

COMMENT ON TABLE app_settings IS 'Settings changed on the admin screen; a missing row means the default in Setting.java';
COMMENT ON COLUMN app_settings.key IS 'Setting key, e.g. sign-up.open';
COMMENT ON COLUMN app_settings.value IS 'Stored as text for every type: true/false, a number, one line of text';
COMMENT ON COLUMN app_settings.updated_by IS 'Admin who changed it last';
COMMENT ON COLUMN app_settings.version IS 'Optimistic locking counter';

INSERT INTO role_permissions (role, permission) VALUES ('ADMIN', 'SETTINGS_WRITE');
