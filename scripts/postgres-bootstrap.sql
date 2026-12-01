\set ON_ERROR_STOP on

-- Create a least-privilege runtime role only when it does not already exist.
SELECT NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'clinic_app') AS create_clinic_app \gset
\if :create_clinic_app
CREATE ROLE clinic_app WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT;
\else
\echo Existing clinic_app role retained; its password was not changed.
\endif

-- Prompt only when the role has no password; never overwrite an existing one.
SELECT COALESCE(
    (SELECT rolpassword IS NULL FROM pg_authid WHERE rolname = 'clinic_app'),
    TRUE
) AS set_clinic_app_password \gset
\if :set_clinic_app_password
\password clinic_app
\endif

-- Never drop or replace an existing database (default: clinic_booking).
\if :{?db_name}
\else
\set db_name clinic_booking
\endif

SELECT NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db_name') AS create_clinic_db \gset
\if :create_clinic_db
CREATE DATABASE :db_name OWNER clinic_app;
\else
\echo Existing database retained; ownership and schema are checked below.
\endif

\connect :db_name

-- schema-postgres.sql is only applied to an empty public schema. Existing tables
-- are left untouched and must be checked with verify-postgres-schema.sql.
SELECT NOT EXISTS (
    SELECT 1 FROM pg_class c
    JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p', 'v', 'm', 'S', 'f')
) AS clinic_schema_empty \gset
\if :clinic_schema_empty
-- Own the application objects as clinic_app so the runtime role can use them.
SET ROLE clinic_app;
\i src/main/resources/db/schema-postgres.sql
\i scripts/production-catalog.sql
RESET ROLE;
\else
\echo Public schema already has objects; refusing to reapply the bootstrap schema.
\quit 3
\endif

\i scripts/verify-postgres-schema.sql
