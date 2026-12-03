# Clinic Appointment Booking: Design Note

## 1. Problem

A small clinic currently manages appointments by phone and writes patient names in a paper diary. This manual process makes it difficult to keep track of the doctors' real availability and existing appointments. Double bookings can occur when two patients are given the same time slot, and appointments can be forgotten or recorded incorrectly. When a doctor's availability changes, it is also difficult to identify which existing appointments are affected and which patients need to be contacted.

## 2. Users and roles

- **Patient**: anonymous, no account. Books through a form supplying full name, mandatory phone number, and mandatory Gmail address (`fullname@gmail.com`), and cancels with a 20-character cancellation code.
- **Doctor**: has an account created by reception. Manages their own availability and views their own schedule only, without seeing patient cancellation codes.
- **Reception**: views all doctors' availability and schedules, books on behalf of a patient, manages doctor and receptionist accounts (create, edit, deactivate, enforcing `fullname@gmail.com` and strong `8–72` character passwords via `InputValidation`), and handles appointments affected by availability changes.

The first reception account comes from seed data in development (`DataSeeder` when `clinic.seed.enabled=true`) or via [`scripts/CreateInitialReception.java`](../scripts/CreateInitialReception.java) in production (`clinic.seed.enabled=false`).

## 3. User stories

1. As a patient, I want to view the list of doctors with their specialty and consultation length.
2. As a patient, I want to view a doctor's open slots for a given date.
3. As a patient, I want to book an appointment without an account (supplying name, mandatory phone, and mandatory Gmail) and receive a cancellation code.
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
- No Patient entity: patients have no account and are not reused between bookings, so their contact details (`patientName`, mandatory `patientPhone`, mandatory `fullname@gmail.com` `patientEmail`) live directly in `Appointment` (`VARCHAR(255)` columns preserve compatibility with pre-existing `clinic_booking` rows under Hibernate `validate`). `PATIENT` is never a value of `User.role`.
- `User` logs in with `email` (unique) instead of a separate username: one fewer field, and it is already unique and meaningful for staff. `InputValidation` enforces normalized `fullname@gmail.com` and `8–72` password complexity (`>=1` uppercase, `>=1` digit, `>=1` special character) on newly created accounts before BCrypt (`COST = 12`) hashing, while `AuthService` preserves login compatibility for previously created accounts.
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
- **Handling an affected appointment.** Reception contacts the patient, then either cancels the appointment (`CANCELLED`, `receptionActionRequired = false`) or reschedules it via `AppointmentService.rescheduleForReception(...)`. Once an appointment's start time has arrived or passed (`!startTime.isAfter(now)`), neither the patient nor Reception can cancel or reschedule it (`cancel`, `cancelForReception`, `rescheduleForReception` reject with conflict errors, and Web action buttons are hidden).
- **Rescheduling** locks the doctor(s) deterministically, marks the original record `status = RESCHEDULED` (`receptionActionRequired = false`), persists a new `BOOKED` replacement appointment at the selected open slot, and sets `rescheduledTo` on the original record. Patient lookups via `/cancel?code=...` display the `RECEPTION_ACTION_REQUIRED` / `RESCHEDULED` / `CANCELLED` status accurately.
- A deactivated doctor no longer appears in the public doctor list or open slots.
- **Role-isolated navigation.** Once authenticated, `DOCTOR` and `RECEPTION` users see only their own internal portal menus (`header.jspf`, `footer.jspf`, `doctor/profile.jsp`) with all public patient links removed; Reception `/reception/users` provides dedicated Doctor and Reception account creation forms and separated lists.

## 7. The two risks I worry about most

**Risk 1: simultaneous bookings / overlap.**
Two patients may book the same slot at the same moment, and both overlap checks could pass before either insert if the operations were not serialized. A uniqueness constraint on `(doctor, startTime)` is not enough because it misses partial overlaps. `AppointmentService.book()` takes a pessimistic-write lock (`5000ms` timeout) on the doctor row before checking availability and overlap, all in one transaction (`ConcurrentBookingTest` verifies race serialization on H2; real captured SQL execution and bind parameters are shown in [sql-log.png](img/sql-log.png), and `PostgreSqlConcurrentBookingTest` provides opt-in PostgreSQL verification via `CLINIC_PG_URL`). Under Hibernate 7.4 on PostgreSQL + WildFly JTA, `persistence.xml` configures `hibernate.connection.handling_mode = DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION` so lock-timeout post-actions (`SET LOCAL lock_timeout`) run on an active JTA-enlisted connection without failing with `IJ031040`.

**Risk 2: PostgreSQL deployment on the durable target server.**
The application can pass in H2 development yet fail in production if datasource bindings, driver modules, external credentials, HTTPS cookies, or Hibernate `validate` drift. WildFly `42.0.0.Final` now runs `-Pprod` with external `org.postgresql` `42.7.14`, `ClinicDS` (`127.0.0.1:5432/clinic_booking`, `${env.CLINIC_DB_PASSWORD}`), HTTPS `8443` (`Secure; HttpOnly` cookies), `hibernate.hbm2ddl.auto=validate`, `clinic.seed.enabled=false`, and verified live patient REST/browser flows against populated specialties and doctors. Re-running the opt-in PostgreSQL Surefire tests, executing the `pg_dump`/`pg_restore` rehearsal in a credentialed operator shell, testing `DOCTOR`/`RECEPTION` portals with live production credentials, replacing the self-signed keystore for external hosting, and comparing on a `JDK 21` runtime remain tracked explicitly in [`PRODUCTION_CHECKLIST.md`](../PRODUCTION_CHECKLIST.md).

## 8. Layered architecture, CDI/EJB scopes & configuration profiles

The runtime code separates responsibilities strictly across five layers (see detailed traces in [request-path.md](request-path.md), [api.md](api.md), and [security.md](security.md)):

```text
Browser / REST Client
        │
        ▼
Web Layer (Servlets + JSP/JSTL/EL)  │  REST Layer (JAX-RS Resources + DTOs)
        │                           │
        └───────────┬───────────────┘
                    ▼
Security & Filter Pipeline
(EncodingFilter -> SecurityFilter -> CsrfFilter [+ RestSecurityFilter for /api/*])
                    │
                    ▼
Service Layer (@ApplicationScoped + @Transactional / @Stateless EJBs / @Singleton)
                    │
                    ▼
Repository Layer (@ApplicationScoped, EntityManager + Named JPQL / Criteria)
                    │
                    ▼
Entity Layer (5 JPA Entities) ──► Database (H2 ExampleDS dev / PostgreSQL ClinicDS prod)
```

- **CDI / EJB scopes:** `AuthService`, `DoctorService`, and `SlotService` are `@Stateless` EJBs; `AppointmentService`, `AvailabilityService`, and `UserService` are `@ApplicationScoped` + `@Transactional`; `ClinicConfig` and `@Startup` `DataSeeder` are `@Singleton`; `BookingDraft` is `@SessionScoped`; `BusinessException` carries `@ApplicationException(rollback = true)` with `EJBException` unwrapping in `WebErrors` and `ApiExceptionMapper`.
- **Profiles & test evidence:** Default `dev` targets H2 `ExampleDS`, `create-drop`, `show_sql=true`, `seed=true`, `demo.visible=true`, and `<secure>false</secure>`; `-Pprod` filters `ClinicDS`, `validate`, `show_sql=false`, `seed=false`, `demo.visible=false`, and `<secure>true</secure>`, excluding all test/JDBC JARs from `WEB-INF/lib`. See [test-report.png](img/test-report.png) for the Maven Surefire report across all `30` test classes (`183` tests total).
