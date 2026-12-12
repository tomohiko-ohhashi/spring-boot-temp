-- Trigram search (pg_trgm ships with PostgreSQL; a trusted extension, so Amazon RDS allows it):
-- indexes that make ILIKE '%word%' fast and find words typed slightly wrong.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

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

-- Search (NoteMapper.findPageByOwner): words anywhere in the title or body, and titles with a
-- similar word (a typo). PostgreSQL combines these with the owner index above.
CREATE INDEX notes_title_trgm_idx ON notes USING gin (title gin_trgm_ops);
CREATE INDEX notes_body_trgm_idx ON notes USING gin (body gin_trgm_ops);

COMMENT ON TABLE notes IS 'Sample feature: notes, visible only to their owner';
COMMENT ON COLUMN notes.version IS 'Optimistic locking counter (409 on a stale update)';
