-- ============================================================
-- MISSION
-- ============================================================
-- Read-only PostgreSQL verification suite auditing database ownership, clinic_app
-- role privileges, public schema tables, specialty catalog rows, constraints,
-- active RECEPTION accounts, and boolean readiness summary flags.
--
-- Collaborates with:
--   - scripts/postgres-bootstrap.sql (runs this script automatically at end)
--   - src/main/resources/db/schema-postgres.sql (asserts exact table/constraint names)
--   - scripts/CreateInitialReception.java (populates active RECEPTION row checked here)
-- ============================================================

-- Stop on any SQL error during audit execution.
\set ON_ERROR_STOP on

-- Confirm current target database name and owning role.
SELECT datname AS database_name,
       pg_get_userbyid(datdba) AS database_owner
FROM pg_database
WHERE datname = current_database();

-- Verify least-privilege login settings on runtime role clinic_app.
SELECT rolname AS application_role,
       rolcanlogin AS can_login,
       rolsuper AS is_superuser
FROM pg_roles
WHERE rolname = 'clinic_app';

-- Verify all public schema tables are owned by clinic_app rather than postgres superuser.
SELECT schemaname AS schema_name,
       tablename AS table_name,
       tableowner AS table_owner
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

-- List all base tables present in public schema via information_schema.
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public' AND table_type = 'BASE TABLE'
ORDER BY table_name;

-- Inspect seeded medical specialty catalog names.
SELECT name AS configured_specialty
FROM specialty
ORDER BY name;

-- Inspect every PRIMARY KEY, FOREIGN KEY, UNIQUE, and CHECK constraint in public schema.
SELECT conrelid::regclass AS table_name,
       conname AS constraint_name,
       CASE contype
           WHEN 'p' THEN 'PRIMARY KEY'
           WHEN 'f' THEN 'FOREIGN KEY'
           WHEN 'u' THEN 'UNIQUE'
           WHEN 'c' THEN 'CHECK'
           ELSE contype::text
       END AS constraint_type,
       pg_get_constraintdef(oid) AS definition
FROM pg_constraint
WHERE connamespace = 'public'::regnamespace
ORDER BY conrelid::regclass::text, conname;

-- Count active RECEPTION accounts available to log in and manage the clinic.
SELECT COUNT(*) AS active_reception_accounts
FROM users
WHERE role = 'RECEPTION' AND active = TRUE;

-- Produce single-row boolean readiness summary across tables, named constraints, catalog, and RECEPTION account.
SELECT to_regclass('public.users') IS NOT NULL
   AND to_regclass('public.specialty') IS NOT NULL
   AND to_regclass('public.doctor') IS NOT NULL
   AND to_regclass('public.availability_slot') IS NOT NULL
   AND to_regclass('public.appointment') IS NOT NULL AS all_five_tables_exist,
       EXISTS (
           SELECT 1 FROM pg_constraint
           WHERE conrelid = to_regclass('public.appointment')
             AND conname = 'fk_appointment_rescheduled_to'
             AND contype = 'f'
       ) AS rescheduled_to_foreign_key_exists,
       EXISTS (
           SELECT 1 FROM pg_constraint
           WHERE conrelid = to_regclass('public.appointment')
             AND conname = 'uq_appointment_code'
             AND contype = 'u'
       ) AS appointment_code_unique_exists,
       EXISTS (
           SELECT 1 FROM pg_constraint
           WHERE conrelid = to_regclass('public.appointment')
             AND conname = 'ck_appointment_status'
             AND contype = 'c'
       ) AS appointment_status_check_exists,
       EXISTS (
           SELECT 1 FROM pg_constraint
           WHERE conrelid = to_regclass('public.availability_slot')
             AND conname = 'ck_availability_interval'
             AND contype = 'c'
       ) AS availability_interval_check_exists,
       EXISTS (
           SELECT 1 FROM pg_constraint
           WHERE conrelid = to_regclass('public.appointment')
             AND conname = 'ck_appointment_interval'
             AND contype = 'c'
       ) AS appointment_interval_check_exists,
       EXISTS (SELECT 1 FROM specialty) AS specialty_catalog_not_empty,
       EXISTS (
           SELECT 1 FROM users WHERE role = 'RECEPTION' AND active = TRUE
       ) AS active_reception_exists;
