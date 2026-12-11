-- Which version of the terms of service and privacy policy each user agreed to, and when. A new
-- version adds a row; the earlier rows stay as the record of what was agreed at the time.
CREATE TABLE terms_acceptances (
    user_id     uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    version     varchar(50) NOT NULL,
    accepted_at timestamptz NOT NULL,
    CONSTRAINT terms_acceptances_pkey PRIMARY KEY (user_id, version)
);

COMMENT ON TABLE terms_acceptances IS 'Agreements to the terms of service and privacy policy';
COMMENT ON COLUMN terms_acceptances.version IS 'Version of the terms (app.terms.version), e.g. 2026-12-01';
COMMENT ON COLUMN terms_acceptances.accepted_at IS 'When the user agreed to this version';
