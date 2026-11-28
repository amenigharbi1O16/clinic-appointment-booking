# Clinic Appointment Booking — Architecture Reference

**Runtime Platform:** Jakarta EE 11 (`war`, `clinic-booking.war`), Java compiler release 21, WildFly 42 (tested under JDK 25 with `dev` H2 `ExampleDS`).

---

## 1. Layered Architecture

The application enforces strict separation of responsibilities across five runtime layers:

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

### Layer Rules Enforced in Code

- **Web layer (`tn.clinic.web.servlet`, `WEB-INF/views/**`)**: Extracts HTTP parameters via `Forms`, stores session draft/flash state (`BookingDraft`, `Flash`), calls services, applies Post/Redirect/Get (`302`), and forwards to hidden JSP views under `/WEB-INF/views/`. JSPs contain **zero** Java scriptlets (`<% %>`), **zero** business rules, **zero** database access, and escape output via `<c:out>`.
- **REST layer (`tn.clinic.rest`, `tn.clinic.rest.dto`)**: Exposes `/api/*` via `RestApplication` (`@ApplicationPath("/api")`), converts payloads through explicit DTOs, never returns JPA entities, delegates exclusively to services, and maps exceptions cleanly through `ApiExceptionMapper`.
- **Security layer (`tn.clinic.web.filter`, `tn.clinic.web.util`, `tn.clinic.security`, `AuthorizationService`)**: Combines filter-level URL/CSRF guards with service-level role and doctor-ownership enforcement (`Actor`, `StaffSessions`, `CsrfTokens`, `PasswordHasher`).
- **Service layer (`tn.clinic.service`)**: Owns business validation, timezone calculations (`Africa/Tunis`), half-open slot arithmetic (`TimeRange`), transaction boundaries, pessimistic doctor locking (`AppointmentService.book`), and business exception hierarchy (`tn.clinic.service.exception.*`).
- **Repository & Entity layer (`tn.clinic.repository`, `tn.clinic.model`)**: `EntityManager` is confined strictly to repository classes using named JPQL queries with bound parameters and parameterized JPA Criteria queries (`AppointmentRepository.findByDoctorWithFilters`, `findForReception`).

---

## 2. Package & Component Inventory

| Package | Responsibility | Actual Types |
|---|---|---|
| `tn.clinic.model` | JPA entities & string enums | `User`, `Specialty`, `Doctor`, `AvailabilitySlot`, `Appointment`, `Role` (`DOCTOR`, `RECEPTION`), `AppointmentStatus` (`BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED`, `CANCELLED`) |
| `tn.clinic.domain` | Immutable domain records & stats/view objects | `TimeRange`, `AppointmentRequest`, `BookingConfirmation`, `RescheduleResult`, `AvailableSlot`, `AvailabilityPeriod`, `CancellationPreview`, `DailyTimelineItem`, `DoctorDirectoryItem`, `DoctorSummary`, `DoctorProfileSummary`, `DoctorDashboardStats`, `ReceptionDashboardStats`, `ReceptionDoctorOverview`, `ReceptionFollowUp`, `ScheduleEntry`, `SlotOption`, `SpecialtyCard`, `SpecialtySummary`, `StaffUserSummary`, `ClinicDates.DayTab` (in `web.util`) |
| `tn.clinic.repository` | Database access (`EntityManager`) | `UserRepository`, `SpecialtyRepository`, `DoctorRepository`, `AvailabilitySlotRepository`, `AppointmentRepository` |
| `tn.clinic.service` | Transactional business logic & configuration | `AppointmentService`, `AvailabilityService`, `AuthService`, `AuthorizationService`, `DoctorService`, `SlotService`, `UserService`, `BookingDraft`, `ClinicConfig`, `CodeGenerator`, `DataSeeder` |
| `tn.clinic.service.exception` | Application exceptions (`@ApplicationException(rollback = true)` on `BusinessException`) | `BusinessException`, `ApiValidationException`, `AppointmentConflictException`, `AuthenticationRequiredException`, `AvailabilityConflictException`, `CancellationWindowClosedException`, `ForbiddenOperationException`, `InvalidTimeRangeException`, `LockTimeoutException`, `OutsideAvailabilityException`, `OverlapException`, `ResourceNotFoundException`, `UserConflictException` |
| `tn.clinic.security` | Identity & password hashing | `Actor`, `PasswordHasher` |
| `tn.clinic.web.filter` | HTTP & JAX-RS security filters | `EncodingFilter`, `SecurityFilter`, `CsrfFilter`, `RestSecurityFilter` |
| `tn.clinic.web.servlet` | MVC controllers & portal routes | `HomeServlet`, `DoctorListServlet`, `SpecialtyListServlet`, `DoctorProfileServlet`, `SlotListServlet`, `BookingServlet`, `BookingDoneServlet`, `CancelServlet`, `CancelDoneServlet`, `LoginServlet`, `LogoutServlet`, `PingServlet`, `DoctorDashboardServlet`, `DoctorOwnProfileServlet`, `DoctorAppointmentsServlet`, `AvailabilityServlet`, `ScheduleServlet`, `StaffAppointmentDetailServlet`, `ReceptionHomeServlet`, `ReceptionAppointmentsServlet`, `ReceptionBookingServlet`, `ReceptionRescheduleServlet`, `ReceptionDoctorsServlet`, `UserAdminServlet` |
| `tn.clinic.web.util` | Web helpers (CSRF, sessions, dates, errors, PRG) | `ClinicDates`, `CsrfTokens`, `DemoSettings`, `Flash`, `Forms`, `StaffSessions`, `WebErrors` |
| `tn.clinic.rest` & `tn.clinic.rest.dto` & `tn.clinic.rest.security` | JAX-RS resources, DTOs, mapper & principal | `RestApplication`, `DoctorResource`, `AppointmentResource`, `AuthResource`, `CsrfResource`, `ApiExceptionMapper`, `ActorPrincipal`, DTOs (`DoctorDto`, `SlotDto`, `ScheduleItemDto`, `AppointmentRequestDto`, `AppointmentResponseDto`, `LoginRequestDto`, `StaffSessionDto`, `CsrfTokenDto`, `ErrorResponseDto`) |

---

## 3. CDI, EJB Scopes & Transaction Design

| Component(s) | Scope / Stereotype | Rationale |
|---|---|---|
| `AuthService`, `DoctorService`, `SlotService` | `@Stateless` EJB | Container-managed stateless business services; cleanly satisfy EJB layer requirements while throwing `@ApplicationException(rollback = true)` `BusinessException` subtypes so expected 4xx errors stay clean across EJB boundaries (`WebErrors` and `ApiExceptionMapper` also unwrap `EJBException`). |
| `AppointmentService`, `AvailabilityService`, `UserService` | `@ApplicationScoped` + `@Transactional` | Shared CDI single-instance services invoked by both Servlets and JAX-RS resources, using JTA declarative transactions on write and consistent read operations. |
| `ClinicConfig` | `@Singleton` | Centralizes clinic timezone (`Africa/Tunis`), lock timeout (`5000ms`), and injectable `Clock` (allowing deterministic tests). |
| `DataSeeder` | `@Singleton` + `@Startup` + `@TransactionAttribute(REQUIRED)` | Seeds demo staff, specialties, doctors, availability, and sample bookings idempotently on startup only when `clinic.seed.enabled=true` (`dev` profile). |
| `BookingDraft` | `@SessionScoped` (`Serializable`) | Holds transient slot selection and patient form fields between `GET /slots`, `GET /book`, and `POST /book`; cleared upon completion or logout. |
| `AuthorizationService`, `CodeGenerator`, `PasswordHasher`, Repositories | `@ApplicationScoped` | Stateless single-instance collaborators injected with `@Inject`. |

---

## 4. Core Business Rules & Concurrency Model

1. **Half-open intervals (`TimeRange`)**: Every interval uses `[startTime, endTime)`. Two intervals overlap iff `existing.start < requested.end AND existing.end > requested.start`. Adjacent intervals (`09:00–09:30` and `09:30–10:00`) do not overlap.
2. **Pessimistic booking lock (`AppointmentService.book`)**: Runs inside `@Transactional`. Validates input, fetches the doctor via `DoctorRepository.findByIdForUpdate(doctorId, clinicConfig.doctorLockTimeoutMillis())` (`LockModeType.PESSIMISTIC_WRITE`), verifies `Doctor.user.active`, verifies the slot fits an `AvailabilitySlot` via `AvailabilitySlotRepository.existsCoveringInterval`, verifies zero overlapping `BOOKED` rows via `AppointmentRepository.countOverlapping` (`CANCELLED`, `RESCHEDULED`, and `RECEPTION_ACTION_REQUIRED` never block slots), generates a 20-character `SecureRandom` code (`CodeGenerator`), and persists `Appointment`.
3. **Conflict transition on availability changes (`AvailabilityService.recalculateFutureFlags`)**: Adding/removing availability or deactivating a doctor never silently deletes bookings. Future `BOOKED` / `RECEPTION_ACTION_REQUIRED` rows are checked in the same transaction: uncovered bookings transition immediately to `status = RECEPTION_ACTION_REQUIRED` (`receptionActionRequired = true`) so they vanish from active `BOOKED` schedules and open-slot checks. If covering availability returns before Reception acts and no overlapping `BOOKED` appointment occupies the time, the appointment heals automatically to `status = BOOKED` (`receptionActionRequired = false`).
4. **Cancellation & atomic rescheduling (`AppointmentService.cancel`, `cancelForReception`, `rescheduleForReception`)**: Anonymous patients may cancel `BOOKED` or `RECEPTION_ACTION_REQUIRED` bookings up to **1 hour** before `startTime` using the 20-character code. `Reception` may cancel regardless via `cancelForReception` or atomically reschedule via `rescheduleForReception` (sorted deadlock-free doctor lock, marks superseded row `RESCHEDULED` + `receptionActionRequired = false`, creates replacement `BOOKED` booking, and links `rescheduledTo`). Attempting to cancel an already `RESCHEDULED` booking throws `AppointmentConflictException` (`409`).
5. **Doctor ownership & IDOR protection (`AuthorizationService`)**: For `DOCTOR` actors, doctor identity comes solely from the authenticated session `Actor.userId()` (`DoctorRepository.findByUserIdWithDetails`). Supplying a mismatched `doctorId` parameter throws `ForbiddenOperationException` (`403`). Viewing a single appointment (`/doctor/appointment?id=...`) uses `requireDoctorOwnerOrReception` and hides the patient's secret cancellation `code` from `DOCTOR`.

---

## 5. Web UI & Portal Structure

- **Shared design system & layout fragments (`/WEB-INF/views/layout/`)**: `header.jspf`, `footer.jspf` (including accessible `[data-confirm-modal]` confirmation dialog), `doctor-sidebar.jspf`, `reception-sidebar.jspf`, backed by `/assets/style.css` and progressive enhancement `/assets/app.js`. Navigation enforces strict role isolation: authenticated `DOCTOR` and `RECEPTION` views omit all public patient menu links (`Home`, `Find a Doctor`, `Specialties`, `Cancel Appointment`, `Book an Appointment`, `Staff Login`), displaying only the signed-in role's links and actions.
- **Public experience (`/`, `/home`, `/doctors`, `/specialties`, `/doctor-profile`, `/slots`, `/book`, `/book/done`, `/cancel`, `/cancel/done`, `/login`)**: Anonymous patient discovery (no patient login/account), Hero Quick Booking Search, specialty cards (`SpecialtyCard`), enriched doctor cards (`DoctorDirectoryItem`), horizontal 7-day tabs (`ClinicDates.DayTab`), Morning/Afternoon open vs. disabled slots (`SlotOption`), booking receipt + 20-char cancellation code, and code lookup preview (`CancellationPreview` with masked patient name, 4-status display, and rescheduled target summary).
- **Doctor Portal (`/doctor/dashboard`, `/doctor/profile`, `/doctor/availability`, `/doctor/schedule`, `/doctor/appointments`, `/doctor/appointment`)**: Authenticated `DOCTOR` workspace displaying greeting, 4 KPI stat cards (plus active conflict warning alert when `conflictAppointmentsCount > 0`), chronological daily timeline (`DailyTimelineItem`: booked, available, break), add/edit (`AvailabilityService.updatePeriod`)/remove availability periods, day-stepper schedule, filtered appointments, internal profile (no external patient links), and structured Appointment/Patient detail views (hiding patient bearer cancellation codes).
- **Reception Portal (`/reception/home`, `/reception/appointments`, `/reception/appointment`, `/reception/reschedule`, `/reception/book`, `/reception/doctors`, `/reception/availability`, `/reception/schedule`, `/reception/users`, `/reception/cancel`)**: Authenticated `RECEPTION` workspace showing clinic-wide KPIs (`today`, `upcoming`, `followUps`, `registeredStaff`, `rescheduled`), `RECEPTION_ACTION_REQUIRED` conflict alert queue with direct Cancel and Reschedule links, atomic `/reception/reschedule` flow (`ReceptionRescheduleServlet`), 5-step walk-in/desk booking wizard (`/reception/book`), filterable appointments with morning/afternoon windows and 4-status badges, doctor coverage cards (`ReceptionDoctorOverview`), cross-doctor availability/schedule management, and dedicated **Create Doctor Account** and **Create Reception Account** forms alongside separate **Doctor Accounts** and **Reception Accounts** tables on `/reception/users`.
- **Controlled Error Views (`web.xml`)**: Branded English error pages at `/WEB-INF/views/error/403.jsp`, `404.jsp`, `500.jsp` without exposing stack traces.

---

## 6. Configuration Profiles & Deployment

| Property / Artifact | `dev` (Default Maven Profile) | `prod` (`-Pprod`) |
|---|---|---|
| JNDI Datasource | `java:jboss/datasources/ExampleDS` (H2) | `java:/jboss/datasources/ClinicDS` (PostgreSQL, external WildFly config) |
| Schema Generation | `drop-and-create` | `validate` (`db/schema-postgres.sql` provisioned externally) |
| SQL Logging | `true` | `false` |
| Startup Seed (`DataSeeder`) | `clinic.seed.enabled=true` | `clinic.seed.enabled=false` |
| Demo Login Hints (`DemoSettings`) | `clinic.demo.visible=true` | `clinic.demo.visible=false` |
| Session Cookie `<secure>` | `false` (HTTP localhost dev) | `true` (requires HTTPS termination) |
| Packaged PostgreSQL Driver | Excluded (`test` scope only in `pom.xml`) | Excluded (`test` scope only; WildFly server module required) |
