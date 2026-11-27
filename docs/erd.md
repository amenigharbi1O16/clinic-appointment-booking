# Entity-Relationship Diagram

This diagram is based on the current JPA model. The ERD describes persistent entities and relations; service rules are implemented in the business layer and explained in [the Steps 3–5 guide](../docs_explanations/step-2-jpa.md).

## Diagram

```mermaid
erDiagram
  SPECIALTY ||--o{ DOCTOR : "has"
  USER ||--o| DOCTOR : "account of"
  DOCTOR ||--o{ AVAILABILITY_SLOT : "defines"
  DOCTOR ||--o{ APPOINTMENT : "receives"
  USER |o--o{ APPOINTMENT : "bookedBy (optional)"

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
    string code UK
    datetime startTime
    datetime endTime
    string patientName
    string patientPhone
    string patientEmail
    string status "BOOKED or CANCELLED"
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
| Appointment | A booking, with the patient's details, cancellation code, and the reception-handling flag |

## Relationships

| Relationship | Type | Foreign key held by | JPA mapping |
|---|---|---|---|
| Specialty to Doctor | One-to-many | Doctor (`specialty_id`) | `@ManyToOne` on Doctor |
| User to Doctor | One-to-one, optional from User side | Doctor (`user_id`) | `@OneToOne` on Doctor |
| Doctor to AvailabilitySlot | One-to-many | AvailabilitySlot (`doctor_id`) | `@OneToMany(mappedBy = "doctor")` on Doctor, `@ManyToOne` on AvailabilitySlot |
| Doctor to Appointment | One-to-many | Appointment (`doctor_id`) | `@OneToMany(mappedBy = "doctor")` on Doctor, `@ManyToOne` on Appointment (owning side) |
| User to Appointment (`bookedBy`) | One-to-many, optional | Appointment (`booked_by_id`, nullable) | `@ManyToOne(optional = true)` on Appointment |

## Design decisions - current business behavior

- **No Reception entity.** A receptionist is a `User` with `role = RECEPTION`.
- **No Patient entity.** Patients are anonymous and have no account. Their details are stored in `Appointment`.
- **Login by email.** `User.email` is unique and replaces a separate username.
- **`bookedBy`** is null when the patient books online and points to a receptionist when reception books on behalf of a patient.
- **Appointments are never deleted.** Cancelling sets `status = CANCELLED`, which keeps the history.
- **What blocks a slot.** `CANCELLED` appointments never block, whoever cancelled them. `BOOKED` appointments always block, including those with `receptionActionRequired = true`.
- **When a slot is bookable.** It must be inside an availability slot and overlap no `BOOKED` appointment.
- **Cancellation deadline.** Patients can cancel up to one hour before the start. The deadline is computed (`startTime - 1 hour`) and not stored; `AppointmentService.cancel()` enforces it.
- **Time model.** All date-times are `LocalDateTime` interpreted in the `Africa/Tunis` zone, with no conversion. Services read an injected `Clock` from `ClinicConfig` for “now.”
- **Availability changes do not delete or cancel appointments.** `AvailabilityService` recalculates `receptionActionRequired` for the doctor's future `BOOKED` appointments after every availability change, in the same transaction: covered gives `false`, not covered gives `true`.
- **Restored availability.** If availability is restored before reception handles the appointment, the flag returns to `false` automatically and the appointment stays `BOOKED`.
- **Doctor deactivation** (`User.active = false`) hides the doctor from public lists and slots. Future bookings stay `BOOKED` and are flagged for reception.
- **Reception handles affected appointments.** The reception dashboard lists flagged appointments and can cancel them; contacting the patient remains a human task, and rescheduling is not implemented.
- **Rescheduling keeps history.** The original appointment becomes `CANCELLED` and a new appointment is created for the new time.
- **No Notification entity.** The reception workflow is represented by `receptionActionRequired` and the list built from it.

## Model constraints and service rules

| Constraint or rule | What the model/design specifies |
|---|---|
| `User.email`, `Specialty.name`, and `Appointment.code` are unique. | JPA maps these columns as unique. |
| Doctor account link is required and unique; doctor specialty and appointment/slot doctor links are required; `Appointment.bookedBy` is optional. | JPA relationship and nullability mappings describe these foreign keys. |
| `Appointment.status` is `BOOKED` or `CANCELLED`; `createdAt` is required. | Status is a string enum; `createdAt` maps to non-null `created_at`. |
| `startTime < endTime` for appointments and availability; a slot stays within one day; `consultationMinutes > 0`. | Validated by the domain/service layer; these rules are not all declared as database check constraints. |
| Overlap uses `existing.startTime < requested.endTime AND existing.endTime > requested.startTime`; only `BOOKED` appointments block. | Enforced by `AppointmentService.book()` and the parameterized repository query, with half-open boundaries. |
| `Appointment.bookedBy` is null for an anonymous patient or references an active `RECEPTION` account; `Doctor.user` is an active doctor. | Checked by the service; a foreign key cannot enforce the role value by itself. |
| Availability changes preserve appointment status and recalculate `receptionActionRequired`; reception cancellation ends as `CANCELLED` with the flag false. | Implemented transactionally by `AvailabilityService` and `AppointmentService`; unit and H2-backed tests cover these paths. |

## Currently enforced or verified in this checkout

| Current code guarantee/capability | Evidence and limit |
|---|---|
| Unique/non-null fields and foreign-key relationships are declared in the JPA mappings. | Entity annotations describe the generated schema. H2 integration tests exercise entity persistence; the separate PostgreSQL 17.9 schema/JPQL test passed, and Hibernate `validate` succeeded when the `prod` WAR started on isolated WildFly. The durable target database is not configured here. |
| Appointment status is stored with `EnumType.STRING`; `createdAt` maps to required `created_at`. | Implemented on `Appointment`; H2 tests exercise the mapping. |
| Appointment overlap query counts only `BOOKED` rows using strict interval boundaries. | `AppointmentRepository.countOverlapping()` is used by `AppointmentService.book()` and exercised by H2 tests, including the concurrent booking test. |
| Booking holds a doctor pessimistic lock through the service transaction before checking and inserting. | `AppointmentService.book()` and `DoctorRepository.findByIdForUpdate()`; `ConcurrentBookingTest` obtains one success and one overlap result with H2. PostgreSQL schema/query and WildFly integration are verified separately, but concurrent booking has not been rerun on PostgreSQL. |
| Time ranges, cancellation policy, availability changes and staff ownership are enforced by services. | `TimeRange`, `AppointmentService`, `AvailabilityService`, `AuthorizationService`, and `UserService`; consult the Step 3–5 explanation and test report. |

## Limits still in the model or project

- The database does not declare check constraints for `startTime < endTime`, same-day availability ranges, or positive consultation duration; current validation is in services and doctor account creation.
- JPA foreign keys do not enforce that `bookedBy` has role `RECEPTION` or `Doctor.user` has role `DOCTOR`; service checks cover the creation/management operations.
- The ERD does not describe `BookingDraft`, `Actor`, records, filters or pages because they are not persistent entities.
- Rescheduling as a combined cancel-plus-new-booking flow is not implemented here. A PostgreSQL schema script exists and was applied to a disposable PostgreSQL 17.9 database; the durable production database and deployment remain external. The REST API exists and is documented separately in `docs/api.md`.

JPA mappings, service behavior, repository tests, concurrency tests and server deployment are different levels of proof. H2 tests cover the concurrency scenario; PostgreSQL tests and a WildFly `prod` startup now verify schema/query compatibility and local integration. The production target environment, HTTPS and PostgreSQL concurrency remain unverified.
