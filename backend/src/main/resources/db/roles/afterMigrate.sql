-- Flyway callback: runs after every migrate, as the schema owner (the RDS master user).
-- Only the prod profile includes this location; local development uses a single user.
--
-- Creates the role the application runs as and gives it read/write on tables but no DDL, so a
-- bug or an SQL injection in the app cannot drop or alter the schema. The password comes from
-- the DB_PASSWORD environment variable through a Flyway placeholder, and is set again on every
-- startup, so rotating it only needs a new secret and a redeploy. It must be [A-Za-z0-9] only.

-- Two tasks may start at once; take turns.
SELECT pg_advisory_xact_lock(hashtext('app_runtime_role'));

DO $$
BEGIN
  CREATE ROLE "${app_user}" LOGIN;
EXCEPTION
  WHEN duplicate_object THEN NULL;
END
$$;

ALTER ROLE "${app_user}" WITH LOGIN PASSWORD '${app_password}';

GRANT USAGE ON SCHEMA public TO "${app_user}";
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO "${app_user}";
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO "${app_user}";

-- Tables created by later migrations get the same grants automatically.
ALTER DEFAULT PRIVILEGES IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO "${app_user}";
ALTER DEFAULT PRIVILEGES IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO "${app_user}";

-- Migration history is none of the application's business.
REVOKE ALL ON flyway_schema_history FROM "${app_user}";
