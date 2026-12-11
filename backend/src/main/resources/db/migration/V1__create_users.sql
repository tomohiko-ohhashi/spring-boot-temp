-- Application users.
-- uuidv7() is built into PostgreSQL 18: time-ordered UUIDs keep B-tree indexes compact.
CREATE TABLE users (
    id                    uuid        PRIMARY KEY DEFAULT uuidv7(),
    email                 varchar(254) NOT NULL,
    display_name          varchar(100) NOT NULL,
    password_hash         varchar(255) NOT NULL,
    role                  varchar(16)  NOT NULL DEFAULT 'USER'
                          CONSTRAINT users_role_check CHECK (role IN ('USER', 'ADMIN')),
    enabled               boolean      NOT NULL DEFAULT true,
    -- NULL until the user opens the confirmation link sent to this address.
    email_verified_at     timestamptz,
    created_at            timestamptz  NOT NULL DEFAULT now(),
    updated_at            timestamptz  NOT NULL DEFAULT now(),
    version               bigint       NOT NULL DEFAULT 0
);

-- Emails are compared case-insensitively; the application stores them lower-cased.
CREATE UNIQUE INDEX users_email_key ON users (lower(email));
