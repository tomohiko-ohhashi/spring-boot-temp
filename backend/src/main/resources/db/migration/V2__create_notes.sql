-- Sample domain: notes owned by a user.
CREATE TABLE notes (
    id         uuid         PRIMARY KEY DEFAULT uuidv7(),
    owner_id   uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      varchar(200) NOT NULL,
    body       text         NOT NULL DEFAULT '',
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    version    bigint       NOT NULL DEFAULT 0
);

-- Serves the newest-first list and its cursor (updated_at, id).
CREATE INDEX notes_owner_id_updated_at_idx ON notes (owner_id, updated_at DESC, id DESC);

COMMENT ON TABLE notes IS 'Sample feature: notes, visible only to their owner';
COMMENT ON COLUMN notes.version IS 'Optimistic locking counter (409 on a stale update)';
