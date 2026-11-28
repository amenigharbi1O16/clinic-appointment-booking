# Clinic Appointment Booking: Design Note

## 1. Problem

A small clinic currently manages appointments by phone and writes patient names in a paper diary. This manual process makes it difficult to keep track of the doctors' real availability and existing appointments. Double bookings can occur when two patients are given the same time slot, and appointments can be forgotten or recorded incorrectly. When a doctor's availability changes, it is also difficult to identify which existing appointments are affected and which patients need to be contacted.

## 2. Users and roles

- **Patient**: anonymous, no account. Books through a form and cancels with a cancellation code.
- **Doctor**: has an account created by reception. Manages their own availability and views their own schedule only.
- **Reception**: views all doctors' availability and schedules, books on behalf of a patient, manages doctor and receptionist accounts (create, edit, deactivate), and handles appointments affected by availability changes.

The first reception account comes from seed data (development only).

## 3. User stories

1. As a patient, I want to view the list of doctors with their specialty and consultation length.
2. As a patient, I want to view a doctor's open slots for a given date.
3. As a patient, I want to book an appointment without an account and receive a cancellation code.
4. As a patient, I want to cancel my appointment with my code up to one hour before it starts.
5. As a doctor, I want to enter and edit my availability without going through reception.
6. As a doctor, I want to view my daily schedule with patient details.
7. As reception, I want to book on behalf of a patient from a centralized view of availability.
8. As reception, I want to create, edit and deactivate doctor and receptionist accounts.
9. As reception, I want to see the list of appointments affected by an availability change or a doctor deactivation, so I can contact the patients and reschedule or cancel.

## 4. Data model

```mermaid
erDiagram
    SPECIALTY ||--o{ DOCTOR : "has"
    USER ||--o| DOCTOR : "account of"
    DOCTOR ||--o{ AVAILABILITY_SLOT : "defines"
    DOCTOR ||--o{ APPOINTMENT : "receives"
    USER |o--o{ APPOINTMENT : "bookedBy (optional)"
    APPOINTMENT |o--o{ APPOINTMENT : "rescheduledTo (optional)"

    USER {
        long id PK
        string email UK
        string passwordHash
        string fullName
        string role "DOCTOR or RECEPTION"
        boolean active
    }
    SPECIALTY {
        long id PK
        string name UK
    }
    DOCTOR {
        long id PK
        long user_id FK
        long specialty_id FK
        int consultationMinutes
    }
    AVAILABILITY_SLOT {
        long id PK
        long doctor_id FK
        datetime startTime
        datetime endTime
    }
    APPOINTMENT {
        long id PK
        long doctor_id FK
        long booked_by_id FK "nullable"
        long rescheduled_to_id FK "nullable"
        string code UK
        datetime startTime
        datetime endTime
        string patientName
        string patientPhone
        string patientEmail
        string status "BOOKED, RECEPTION_ACTION_REQUIRED, RESCHEDULED, or CANCELLED"
        datetime createdAt
        boolean receptionActionRequired
    }
```

- No Reception entity: a receptionist is a `User` with `role = RECEPTION`.
- No Patient entity: patients have no account and are not reused between bookings, so their details live in `Appointment`. `PATIENT` is never a value of `User.role`.
- `User` logs in with `email` (unique) instead of a separate username: one fewer field, and it is already unique and meaningful for staff.
- `bookedBy` is null when the patient books through the form, and points to a receptionist when reception books on their behalf.
- `status = RECEPTION_ACTION_REQUIRED` (paired with `receptionActionRequired = true`) marks a previously booked appointment no longer covered by the doctor's availability (or belonging to a deactivated doctor). It is hidden from active `BOOKED` schedules and must be cancelled or rescheduled explicitly by Reception.
- `rescheduledTo` links a superseded `RESCHEDULED` appointment directly to its new active `BOOKED` replacement so audit history and patient status lookups remain consistent.

## 5. The hard part: time

Two appointments for the same doctor must never overlap. With half-open intervals `[start, end)`, the overlap condition is:

`existing.startTime < requested.endTime AND existing.endTime > requested.startTime`

An appointment ending at 09:30 and another starting at 09:30 do not overlap. One ending at 10:00 and another starting at 09:30 do.

**Which appointments block a slot:**
- `CANCELLED`, `RESCHEDULED`, and `RECEPTION_ACTION_REQUIRED` appointments never block open slots and never remain displayed as active `BOOKED` consultations.
- Only active `BOOKED` appointments reserve a slot on a doctor's calendar.

**When is a slot bookable?** Only if both conditions hold: it is inside one of the doctor's availability slots, **and** it overlaps no `BOOKED` appointment.

**Time model:** `LocalDateTime` in the `Africa/Tunis` zone, with no conversion. "Now" comes from an injected `Clock` so that tests can fix the time. The one-hour cancellation rule uses the same zone. The cancellation deadline is computed as `startTime - 1 hour` and is not stored. `AppointmentService.cancel()` enforces the rule; the form alone does not decide whether cancellation is allowed.

**Availability slots** must have `start < end` and fit inside a single day (no slot crossing midnight).

## 6. Availability changes and affected appointments

Availability only decides whether **new** bookings are accepted and whether existing bookings still have valid schedule coverage.

- A doctor or reception may remove or modify an availability slot, or deactivate a doctor.
- Existing bookings are never silently deleted.
- **Recalculation rule.** After every availability change (or doctor deactivation), `AvailabilityService.recalculateFutureFlags` updates uncovered future `BOOKED` appointments in the same transaction to `status = RECEPTION_ACTION_REQUIRED` and `receptionActionRequired = true`. Because only `BOOKED` rows count as active, conflicted bookings immediately stop showing as `BOOKED` on schedules and stop blocking open slots.
- **Restoring availability.** If covering availability is restored before Reception cancels or reschedules the appointment — and no new `BOOKED` appointment overlaps that time — it automatically returns to `status = BOOKED` and `receptionActionRequired = false`.
- **Handling an affected appointment.** Reception contacts the patient, then either cancels the appointment (`CANCELLED`, `receptionActionRequired = false`) or reschedules it via `AppointmentService.rescheduleForReception(...)`.
- **Rescheduling** locks the doctor(s) deterministically, marks the original record `status = RESCHEDULED` (`receptionActionRequired = false`), persists a new `BOOKED` replacement appointment at the selected open slot, and sets `rescheduledTo` on the original record. Patient lookups via `/cancel?code=...` display the `RECEPTION_ACTION_REQUIRED` / `RESCHEDULED` / `CANCELLED` status accurately.
- A deactivated doctor no longer appears in the public doctor list or open slots.
- **Role-isolated navigation.** Once authenticated, `DOCTOR` and `RECEPTION` users see only their own internal portal menus (`header.jspf`, `footer.jspf`, `doctor/profile.jsp`) with all public patient links removed; Reception `/reception/users` provides dedicated Doctor and Reception account creation forms and separated lists.

## 7. The two risks I worry about most

**Risk 1: simultaneous bookings / overlap.**
Two patients may book the same slot at the same moment, and both overlap checks could pass before either insert if the operations were not serialized. A uniqueness constraint on `(doctor, startTime)` is not enough because it misses partial overlaps. `AppointmentService.book()` now takes a pessimistic-write lock on the doctor before checking and inserting, all in one transaction. `ConcurrentBookingTest` runs two threads with separate JPA contexts against H2 and verifies one booking succeeds while the other sees an overlap. I also temporarily removed the lock: the test failed with two successful bookings, then passed again after restoring the lock. The result has not yet been repeated on PostgreSQL/WildFly.

**Risk 2: PostgreSQL deployment on the durable target server.**
The application may work locally but fail on the instructor's or production server because of datasource settings, driver deployment, credentials, TLS or schema drift. A local integration has now succeeded: the PostgreSQL 17.9 script and JPA/JPQL test passed; pgJDBC and `ClinicDS` worked in an isolated WildFly 42 base; and the `prod` WAR started under JDK 25 with Hibernate `validate`. The test used a disposable loopback-only database and does not configure the durable target. The earlier `XNIO001001: No XNIO provider found` was not reproduced. Production credentials, HTTPS, backup/restore, JDK 21 comparison and PostgreSQL concurrency validation remain open; record them after testing the target environment.
