-- ============================================================
-- MISSION
-- ============================================================
-- Minimal idempotent specialty catalog required so Reception can create doctors when
-- clinic.seed.enabled=false. Matches the baseline specialty names in DataSeeder without
-- creating demo users, doctors, availability windows, or appointments.
-- Replace or extend with the clinic's actual specialties if needed; existing rows stay untouched.
--
-- Collaborates with:
--   - scripts/postgres-bootstrap.sql (invoked right after schema-postgres.sql)
--   - tn.clinic.service.DataSeeder (shares baseline specialty names)
-- ============================================================

BEGIN;

-- Insert baseline specialties without modifying or failing on existing entries.
INSERT INTO specialty (name)
VALUES ('Cardiology'), ('Pediatrics'), ('Dermatology')
ON CONFLICT (name) DO NOTHING;

COMMIT;
