-- Minimal idempotent specialty catalog required so Reception can create doctors when
-- clinic.seed.enabled=false. Matches the baseline specialty names in DataSeeder without
-- creating demo users, doctors, availability windows, or appointments.
-- Replace or extend with the clinic's actual specialties if needed; existing rows stay untouched.
BEGIN;

INSERT INTO specialty (name)
VALUES ('Cardiology'), ('Pediatrics'), ('Dermatology')
ON CONFLICT (name) DO NOTHING;

COMMIT;
