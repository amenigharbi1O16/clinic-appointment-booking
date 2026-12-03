# Entity-Relationship Diagram

This diagram reflects the active JPA model (`tn.clinic.model`) and PostgreSQL schema (`src/main/resources/db/schema-postgres.sql`). Architectural layers and business rules are documented in [design-note.md](design-note.md).

## Diagram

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

## Entities

| Entity | Purpose |
|---|---|
| User | Account of a doctor or a receptionist (login by email, role, active flag) |
| Specialty | Medical specialty (for example cardiology) |
| Doctor | Doctor profile: account, specialty and consultation length |
| AvailabilitySlot | A time range during which a doctor accepts new bookings |
| Appointment | A booking, with patient details, cancellation code, conflict flag, optional `rescheduledTo` link, and lifecycle status |

## Relationships

| Relationship | Type | Foreign key held by | JPA mapping |
|---|---|---|---|
| Specialty to Doctor | One-to-many | Doctor (`specialty_id`) | `@ManyToOne` on Doctor |
| User to Doctor | One-to-one, optional from User side | Doctor (`user_id`) | `@OneToOne` on Doctor |
| Doctor to AvailabilitySlot | One-to-many | AvailabilitySlot (`doctor_id`) | `@OneToMany(mappedBy = "doctor")` on Doctor, `@ManyToOne` on AvailabilitySlot |
| Doctor to Appointment | One-to-many | Appointment (`doctor_id`) | `@OneToMany(mappedBy = "doctor")` on Doctor, `@ManyToOne` on Appointment (owning side) |
| User to Appointment (`bookedBy`) | One-to-many, optional | Appointment (`booked_by_id`, nullable) | `@ManyToOne(optional = true)` on Appointment |
| Appointment to Appointment (`rescheduledTo`) | Many-to-one, optional self-link | Appointment (`rescheduled_to_id`, nullable) | `@ManyToOne(optional = true, fetch = FetchType.LAZY)` on Appointment |

## Design decisions - current business behavior

- **No Reception entity.** A receptionist is a `User` with `role = RECEPTION`.
- **No Patient entity.** Patients are anonymous and have no account. Their details are stored in `Appointment`.
- **Login by email.** `User.email` is unique and replaces a separate username.
- **`bookedBy`** is null when the patient books online and points to a receptionist when reception books on behalf of a patient.
- **Appointments are never deleted.** Cancelling sets `status = CANCELLED`; rescheduling sets `status = RESCHEDULED` and links `rescheduledTo` to the new `BOOKED` replacement.
- **What blocks a slot.** Only `BOOKED` appointments block open slots and appear as active consultations. `CANCELLED`, `RESCHEDULED`, and `RECEPTION_ACTION_REQUIRED` records never block new availability or show as active `BOOKED` bookings.
- **When a slot is bookable.** It must be inside an availability slot and overlap no `BOOKED` appointment.
- **Cancellation deadline & past appointments.** Patients can cancel up to one hour before the start (only while `BOOKED` or `RECEPTION_ACTION_REQUIRED`). The deadline is computed (`startTime - 1 hour`) and not stored; `AppointmentService.cancel()` enforces it. Neither patients nor Reception can cancel or reschedule appointments once their start time has arrived or passed (`!startTime.isAfter(now)` throws HTTP 409). `RESCHEDULED` records cannot be cancelled (HTTP 409).
- **Time model.** All date-times are `LocalDateTime` interpreted in the `Africa/Tunis` zone, with no conversion. Services read an injected `Clock` from `ClinicConfig` for “now.”
- **Availability changes detect conflicts accurately.** `AvailabilityService.recalculateFutureFlags` scans future `BOOKED` and `RECEPTION_ACTION_REQUIRED` appointments in the same transaction: uncovered bookings transition to `status = RECEPTION_ACTION_REQUIRED` (`receptionActionRequired = true`); restored availability returns them to `status = BOOKED` unless an overlapping `BOOKED` appointment already occupies that slot.
- **Doctor deactivation** (`User.active = false`) hides the doctor from public lists and slots and moves future `BOOKED` appointments to `RECEPTION_ACTION_REQUIRED`.
- **Reception handles affected appointments.** `/reception/home`, `/reception/appointments`, and `/reception/reschedule` list conflict bookings so Reception can cancel (`CANCELLED`) or atomically reschedule (`RESCHEDULED` + new `BOOKED` replacement via `rescheduleForReception`).
- **No Notification entity.** The reception conflict workflow is represented directly on `Appointment` (`status = RECEPTION_ACTION_REQUIRED` + `receptionActionRequired`).

## Model constraints and service rules

| Constraint or rule | What the model/design specifies |
|---|---|
| `User.email`, `Specialty.name`, and `Appointment.code` are unique. | JPA maps these columns as unique. |
| Doctor account link is required and unique; doctor specialty and appointment/slot doctor links are required; `Appointment.bookedBy` and `Appointment.rescheduledTo` are optional. | JPA relationship and nullability mappings describe these foreign keys. |
| `Appointment.status` is `BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED`, or `CANCELLED`; `createdAt` is required. | Status is a string enum; `createdAt` maps to non-null `created_at`; `schema-postgres.sql` enforces the 4-value check constraint. |
| `startTime < endTime` for appointments and availability; a slot stays within one day; `consultationMinutes > 0`. | Validated by the domain/service layer; these rules are not all declared as database check constraints. |
| Overlap uses `existing.startTime < requested.endTime AND existing.endTime > requested.startTime`; only `BOOKED` appointments block. | Enforced by `AppointmentService.book()`, `rescheduleForReception()`, and parameterized repository queries with half-open boundaries. |
| `Appointment.bookedBy` is null for an anonymous patient or references an active `RECEPTION` account; `Doctor.user` is an active doctor. | Checked by services; a foreign key cannot enforce the role value by itself. |
| Patient bookings require `patientName`, `patientPhone`, and `fullname@gmail.com` `patientEmail`; staff emails and new passwords satisfy `InputValidation` rules. | Enforced across Servlets, `AppointmentService`, `UserService`, `AppointmentRequestDto`, and `CreateInitialReception`; column lengths (`VARCHAR(255)`) cover all limits while keeping compatibility with pre-existing `clinic_booking` rows under Hibernate `validate`. |
| Availability changes transition uncovered bookings to `RECEPTION_ACTION_REQUIRED`; reception cancellation ends as `CANCELLED`; rescheduling sets `RESCHEDULED` + `rescheduledTo` -> new `BOOKED`. | Implemented transactionally by `AvailabilityService` and `AppointmentService`; unit and H2-backed tests cover these paths. |

## Currently enforced or verified in this checkout

| Current code guarantee/capability | Evidence and limit |
|---|---|
| Unique/non-null fields and foreign-key relationships are declared in the JPA mappings. | Entity annotations describe the generated schema. H2 integration tests exercise entity persistence and `rescheduledTo` self-links; `schema-postgres.sql` includes `rescheduled_to_id` and the 4-state `ck_appointment_status` constraint. Durable target PostgreSQL execution requires external credentials/configuration. |
| Appointment status is stored with `EnumType.STRING`; `createdAt` maps to required `created_at`. | Implemented on `Appointment`; H2 tests exercise all four enum values. |
| Appointment overlap query counts only `BOOKED` rows using strict interval boundaries. | `AppointmentRepository.countOverlapping()` is used by `AppointmentService.book()` and `rescheduleForReception()`, verified by H2 tests including `OverlapQueryTest` and `ConcurrentBookingTest`. |
| Booking and rescheduling hold pessimistic doctor write locks through the service transaction before checking and inserting. | `AppointmentService.book()`, `AppointmentService.rescheduleForReception()`, and `DoctorRepository.findByIdForUpdate()`; `ConcurrentBookingTest` verifies H2 race handling. |
| Time ranges, cancellation policy, availability conflict transitions, rescheduling, and staff ownership are enforced by services. | `TimeRange`, `AppointmentService`, `AvailabilityService`, `AuthorizationService`, and `UserService`; covered by unit, repository, and WildFly runtime checks. |

## Limits still in the model or project

- The database does not declare check constraints for `startTime < endTime`, same-day availability ranges, or positive consultation duration; current validation is in services and doctor account creation.
- JPA foreign keys do not enforce that `bookedBy` has role `RECEPTION` or `Doctor.user` has role `DOCTOR`; service checks cover the creation/management operations.
- The ERD does not describe `BookingDraft`, `Actor`, records, filters or pages because they are not persistent entities.
- Atomic Reception rescheduling (`/reception/reschedule` -> `AppointmentService.rescheduleForReception`) is implemented and verified on H2 and WildFly; opt-in PostgreSQL integration tests require `CLINIC_PG_URL` + credentials when executed directly against `clinic_booking`.

JPA mappings, service behavior, repository tests, concurrency tests, and server deployment provide complementary levels of proof. See [design-note.md](design-note.md), [request-path.md](request-path.md), and the live evidence captures in [img/sql-log.png](img/sql-log.png) and [img/test-report.png](img/test-report.png).
