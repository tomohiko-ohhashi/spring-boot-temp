-- In-app notifications: what each user sees under the bell. The app writes them (security notices,
-- welcome) and admins with NOTICE_SEND can send one to every user.
CREATE TABLE notifications (
    id         uuid         PRIMARY KEY DEFAULT uuidv7(),
    user_id    uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      varchar(200) NOT NULL,
    body       text         NOT NULL DEFAULT '',
    link       varchar(500),
    created_at timestamptz  NOT NULL DEFAULT now(),
    read_at    timestamptz
);

-- Serves the newest-first list and its cursor (created_at, id).
CREATE INDEX notifications_user_id_created_at_idx
    ON notifications (user_id, created_at DESC, id DESC);
-- Serves the unread badge, which is asked for on every page.
CREATE INDEX notifications_unread_idx ON notifications (user_id) WHERE read_at IS NULL;

COMMENT ON TABLE notifications IS 'In-app notifications, visible only to their user';
COMMENT ON COLUMN notifications.link IS 'Path inside the app to open (starts with /), or NULL';
COMMENT ON COLUMN notifications.read_at IS 'When the user read it; NULL while unread';

INSERT INTO role_permissions (role, permission) VALUES ('ADMIN', 'NOTICE_SEND');
