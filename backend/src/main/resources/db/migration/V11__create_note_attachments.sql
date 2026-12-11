-- Files attached to notes. The bytes live in object storage (S3 or any S3-compatible store) under
-- object_key; this table holds what the app needs to list and serve them.
CREATE TABLE note_attachments (
    id           uuid         PRIMARY KEY DEFAULT uuidv7(),
    note_id      uuid         NOT NULL REFERENCES notes (id) ON DELETE CASCADE,
    owner_id     uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    file_name    varchar(255) NOT NULL,
    content_type varchar(100) NOT NULL,
    size_bytes   bigint       NOT NULL CHECK (size_bytes >= 0),
    object_key   varchar(500) NOT NULL UNIQUE,
    created_at   timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX note_attachments_note_id_idx ON note_attachments (note_id, created_at, id);
CREATE INDEX note_attachments_owner_id_idx ON note_attachments (owner_id);

COMMENT ON TABLE note_attachments IS 'Files attached to notes; the content is in object storage';
COMMENT ON COLUMN note_attachments.owner_id IS 'The note''s owner, so every query can be scoped by user';
COMMENT ON COLUMN note_attachments.file_name IS 'The name the user uploaded it with (shown, never used as a path)';
COMMENT ON COLUMN note_attachments.content_type IS 'Checked against the file''s first bytes on upload';
COMMENT ON COLUMN note_attachments.object_key IS 'users/<owner>/notes/<note>/<attachment id>: no user input in the key';
