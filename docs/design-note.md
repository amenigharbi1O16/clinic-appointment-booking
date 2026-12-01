# Clinic Appointment Booking — Design Note

**Platform:** Jakarta EE 11 · Java 21 · WildFly 42 · PostgreSQL 17.9

## 1. Problem

The clinic currently manages appointments manually by phone and paper records. This makes it difficult to track doctors' availability, identify existing appointments, and prevent two patients from booking the same time slot. Changes in doctors' availability can also affect existing appointments, requiring reliable follow-up with patients.

The application provides a centralized system for appointment booking, availability management, and appointment follow-up.

## 2. Users and Roles

- **Patient:** Anonymous visitor who browses specialties, doctors, and available slots. Books with a full name, mandatory phone number, and mandatory Gmail address. Receives a private cancellation code and can cancel up to one hour before the appointment.
- **Doctor:** Authenticated staff member who manages their own availability and views their own schedule and appointments. Cannot access other doctors' schedules or patient cancellation codes.
- **Reception:** Authenticated staff member who manages doctor and receptionist accounts, views all doctors' schedules, books appointments for patients, and handles appointments affected by availability changes.

## 3. User Stories

```
1. As a patient, I want to view the list of active doctors with their specialty and consultation length.
2. As a patient, I want to view a doctor's open slots for a given local date.
3. As a patient, I want to book an appointment without an account (supplying name, mandatory phone, and mandatory Gmail) and receive a private cancellation code.
4. As a patient, I want to cancel my appointment with my code up to one hour before it starts.
5. As a doctor, I want to enter, edit, and remove my availability periods without going through reception.
6. As a doctor, I want to view my daily schedule and timeline with patient details for my own profile only.
7. As reception, I want to book on behalf of a patient from a centralized view of all active doctors' availability.
8. As reception, I want to create, edit, and activate/deactivate doctor and receptionist accounts (enforcing Gmail addresses and strong password complexity).
9. As reception, I want to see appointments moved to `RECEPTION_ACTION_REQUIRED` after an availability change or doctor deactivation, so I can contact the patients and cancel or atomically reschedule them.
```

## 4. Entity-Relationship Diagram

The application uses five main entities. Patients do not have separate accounts or a `Patient` entity: their contact information is stored directly in `Appointment`.

```mermaid
erDiagram
    User ||--o| Doctor : "has profile"
    Specialty ||--o{ Doctor : classifies
    Doctor ||--o{ AvailabilitySlot : defines
    Doctor ||--o{ Appointment : receives
    User o|--o{ Appointment : "booked by"
    Appointment o|--o| Appointment : "rescheduled to"

    User {
        long id PK
        string email UK
        string passwordHash
        string role
        boolean active
    }

    Specialty {
        long id PK
        string name
    }

    Doctor {
        long id PK
        long user_id FK
        long specialty_id FK
        int consultationDuration
    }

    AvailabilitySlot {
        long id PK
        long doctor_id FK
        datetime startTime
        datetime endTime
    }

    Appointment {
        long id PK
        long doctor_id FK
        long bookedBy_id FK
        long rescheduledTo_id FK
        string patientName
        string patientPhone
        string patientEmail
        string cancellationCode
        string status
        datetime startTime
        datetime endTime
    }
```

## 5. Most Difficult Part

The most difficult part is preventing double bookings while handling concurrent requests and changes to doctors' availability.

When two patients try to book the same slot simultaneously, checking availability alone is not sufficient. The application uses a pessimistic lock on the doctor record, checks the availability and overlapping appointments inside a transaction, and only then saves the booking.

Availability changes also require careful handling: existing appointments must not be silently deleted. Affected appointments are marked `RECEPTION_ACTION_REQUIRED` so reception can cancel or reschedule them.

## 6. Two Main Risks

**Risk 1 — Concurrent bookings and double booking**

Two requests may attempt to reserve the same time slot at the same time.

*Mitigation:* Pessimistic database locking, transactional validation, and concurrency tests with H2 and PostgreSQL.

**Risk 2 — Doctor availability changes affecting existing appointments**

A doctor may become inactive or remove an availability period after appointments have already been booked.

*Mitigation:* Preserve existing appointment records, flag affected appointments for reception, and provide cancellation or atomic rescheduling workflows.

---

**Main design principle:** Keep appointment and availability rules in the service layer, protect database consistency with transactions and locking, and enforce access permissions for each user role.
