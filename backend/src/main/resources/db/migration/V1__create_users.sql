-- Roles and what each may do. Permissions are checked in code (@RequirePermission); this table
-- says which role has which, so the mapping can change without a deploy. Users pick up a change
-- at their next login.
CREATE TABLE roles (
    name        varchar(16)  PRIMARY KEY,
    description varchar(200) NOT NULL
);

CREATE TABLE role_permissions (
    role        varchar(16) NOT NULL REFERENCES roles (name) ON DELETE CASCADE,
    permission  varchar(64) NOT NULL,
    PRIMARY KEY (role, permission)
);

INSERT INTO roles (name, description) VALUES
    ('USER', 'Everyone who signs up'),
    ('SUPPORT', 'Helps users: can look at accounts but not change them'),
    ('ADMIN', 'Manages users and roles');

INSERT INTO role_permissions (role, permission) VALUES
    ('SUPPORT', 'USER_READ'),
    ('ADMIN', 'USER_READ'),
    ('ADMIN', 'USER_WRITE'),
    ('ADMIN', 'PRODUCT_WRITE');

-- Application users.
-- uuidv7() is built into PostgreSQL 18: time-ordered UUIDs keep B-tree indexes compact.
CREATE TABLE users (
    id                    uuid        PRIMARY KEY DEFAULT uuidv7(),
    email                 varchar(254) NOT NULL,
    display_name          varchar(100) NOT NULL,
    -- NULL for an account made with a social login (Google, GitHub...) that never set a password.
    password_hash         varchar(255),
    role                  varchar(16)  NOT NULL DEFAULT 'USER' REFERENCES roles (name),
    enabled               boolean      NOT NULL DEFAULT true,
    locale                varchar(8)   NOT NULL DEFAULT 'en',
    -- NULL until the user opens the confirmation link sent to this address.
    email_verified_at     timestamptz,
    last_login_at         timestamptz,
    created_at            timestamptz  NOT NULL DEFAULT now(),
    updated_at            timestamptz  NOT NULL DEFAULT now(),
    version               bigint       NOT NULL DEFAULT 0
);

-- Emails are compared case-insensitively; the application stores them lower-cased.
CREATE UNIQUE INDEX users_email_key ON users (lower(email));

-- Comments show up in docs/schema (scripts/schema-docs.sh).
COMMENT ON TABLE roles IS 'Roles a user can have (one per user)';
COMMENT ON TABLE role_permissions IS 'Which role has which permission (com.example.app.user.Permission)';
COMMENT ON COLUMN role_permissions.permission IS 'Name of a Permission enum constant, e.g. USER_WRITE';
COMMENT ON TABLE users IS 'Application users (log in with email + password, a passkey or a social login)';
COMMENT ON COLUMN users.email IS 'Stored lower-cased; unique regardless of case';
COMMENT ON COLUMN users.password_hash IS 'DelegatingPasswordEncoder format, e.g. {bcrypt}...; NULL: no password (social login only)';
COMMENT ON COLUMN users.role IS 'One of roles.name';
COMMENT ON COLUMN users.locale IS 'Language of the app and of emails: en or ja (Languages.java)';
COMMENT ON COLUMN users.enabled IS 'false: an admin disabled the account; it cannot log in';
COMMENT ON COLUMN users.email_verified_at IS 'NULL until the confirmation link is opened';
COMMENT ON COLUMN users.last_login_at IS 'Last successful login (any method); NULL if never';
COMMENT ON COLUMN users.version IS 'Optimistic locking counter';
