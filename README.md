# Clinic Appointment Booking

**Status as of 28 November 2026:** The complete application (anonymous public patient discovery and quick search without a patient account, Doctor Portal with chronological daily schedule, Reception Portal including desk booking `/reception/book`, atomic rescheduling `/reception/reschedule` on `RECEPTION_ACTION_REQUIRED` conflicts, dedicated Doctor/Reception account forms and separated lists on `/reception/users`, strict post-login role menu isolation, security/IDOR guards, REST API, unified medical SaaS UI with zero scriptlets, and controlled EJB/HTTP error mapping) is implemented on the single `main` branch and verified by Maven tests (`126` tests detected: `124` passing, `2` opt-in PostgreSQL tests skipped), live execution on WildFly 42 in `dev` profile (`69` HTTP/REST checks passed, `0` application errors across `22,235` `server.log` lines), and Edge headless CDP visual inspection (`1440x900` desktop and `390x844` mobile, zero horizontal overflow). Live interactive Chrome inspection (`DevToolsActivePort` absent on this host), target `prod` WildFly runtime on PostgreSQL/`ClinicDS`, JDK 21 runtime comparison (absent locally), TLS/HTTPS termination, and the final `final-submission` Git tag remain to be verified in the target environment and are tracked in [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md).

## What the Application Does

Clinic Appointment Booking is a fully database-driven Jakarta EE 11 web application (zero hardcoded sample data other than development demo accounts when `clinic.seed.enabled=true`). An anonymous patient can browse active doctors, inspect open slots, book an appointment without creating an account, and cancel using the generated 20-character confirmation code. A signed-in doctor sees only internal doctor pages (zero public patient links) to manage availability windows and consult their own daily schedule. Whenever modifying or removing availability uncovers a future `BOOKED` appointment, that appointment transitions immediately to `RECEPTION_ACTION_REQUIRED` and leaves active `BOOKED` slots/schedules. Reception staff access only internal reception views to book at the front desk, cancel or atomically reschedule conflicts (`RESCHEDULED` + replacement `BOOKED`), and create/manage Doctor and Reception staff accounts via dedicated forms and separated lists. A JSON REST API exposes the same business rules as the web interface.

## Verified Status and Known Limits

| Area | Current State | Evidence or Limit |
|---|---|---|
| Platform and WAR | Jakarta EE 11, Maven, and WAR packaging configured (`maven-dependency-plugin` + `byte-buddy-agent` for Surefire). | `mvn clean test` and `mvn clean package` pass locally under JDK 25 (`--release 21`); both `dev` and `-Pprod` builds pass outside an IDE. |
| Model and Persistence | Five JPA entities, 4-state appointment lifecycle (`BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED`, `CANCELLED`), nullable self-link `rescheduledTo`, named JPQL queries, and parameterized Criteria queries. | `src/main/java/tn/clinic/model`, `tn.clinic.repository`, and [ERD](docs/erd.md). |
| Booking, Conflicts & Rescheduling | Input validation, availability coverage checks, half-open intervals, pessimistic doctor lock, automatic transition to `RECEPTION_ACTION_REQUIRED` when availability is withdrawn, and atomic `rescheduleForReception`. Only `BOOKED` appointments occupy schedules/slots. | `AppointmentService`, `AvailabilityService`, `TimeRange`, H2 concurrency tests (`ConcurrentBookingTest`), and WildFly 42 (`dev`) HTTP/REST verification; the 2 opt-in PostgreSQL tests are skipped without `CLINIC_PG_URL`. |
| Web and Security | Servlets/JSP/JSTL with zero scriptlets, shared UI (`style.css`, `app.js`, 4 JSPF layouts), strict post-login menu isolation (zero public patient links for `DOCTOR`/`RECEPTION`), `/reception/book`, `/reception/reschedule`, dedicated forms/lists on `/reception/users`, path normalization in `SecurityFilter`, cancellation code hidden from `DOCTOR`, masked `/cancel?code=...` preview, CSRF, and BCrypt. | Unit/filter tests + `69/69` HTTP/REST checks on WildFly 42 (`dev`) + headless Edge CDP desktop/mobile audit (`1440x900`, `390x844`); Chrome interactive browsing not connected (`DevToolsActivePort` absent). |
| REST API | JAX-RS endpoints, JSON DTOs, HTTP sessions, CSRF protection, and controlled JSON error statuses documented. | [API Contract](docs/api.md), [Request Paths](docs/request-path.md), Jersey/Grizzly tests, and live WildFly 42 (`dev`) checks (CSRF, login, schedule IDOR, booking, 409 conflict, cancel, logout). |
| PostgreSQL / WildFly | `dev` deployment (H2 `ExampleDS`) running and verified on WildFly 42 under JDK 25 (zero application errors in `server.log`). | This local WildFly instance lacks the PostgreSQL JDBC driver module and `ClinicDS`, and local PostgreSQL 17 credentials are not configured: the `prod` WildFly/PostgreSQL runtime remains **NOT VERIFIED** in this pass. |
| Delivery | Tracked documentation (`architecture.md`, `request-path.md`, `api.md`, `erd.md`, `security.md`, `design-note.md`, `PRODUCTION_CHECKLIST.md`, `AI_USAGE.md`) and regenerated `output/pdf/README.pdf`. Local study notes in `docs_explanations/` are excluded from Git via `.gitignore`. | All work consolidated and pushed onto the single `main` branch (`origin/main`); the `final-submission` tag and LMS upload remain to be executed after target PostgreSQL/JDK 21/HTTPS validation. |

Current runtime checks (69 Web + REST assertions) ran on WildFly 42.0.0.Final in `dev` profile (`ExampleDS`) under JDK 25. No local check could run under JDK 21 or validate the target PostgreSQL/HTTPS server. See exact evidence and open limits in [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md).

## Roles

| Role | Responsibility | Primary Enforcement |
|---|---|---|
| Patient (public visitor) | Discover doctors and open slots, book without an account, and cancel with a confirmation code. | Public routes; no `User` account or `Patient` entity is created. |
| `DOCTOR` | Manage own availability windows and inspect own daily schedule and appointments. | Route filter (`SecurityFilter`), strict role check, and service-level doctor ownership check against `Actor.userId()`. |
| `RECEPTION` | Book on behalf of patients, manage Doctor/Reception accounts, manage doctors' schedules/availability, and resolve `RECEPTION_ACTION_REQUIRED` conflicts. | Route filter (`SecurityFilter`) and service-level authorization (`AuthorizationService`). |

The credentials below are local development examples created by `DataSeeder` only when the `dev` profile is active (`clinic.seed.enabled=true`). They do not ship in production: `-Pprod` disables both seeding and demo credential rendering.

| Demo Email | Local Password | Role |
|---|---|---|
| `doctor@clinic.test` | `doctor123` | `DOCTOR` |
| `reception@clinic.test` | `reception123` | `RECEPTION` |
| `sara@clinic.test` | `doctor123` | `DOCTOR` |
| `youssef@clinic.test` | `doctor123` | `DOCTOR` |

## Architecture and Data Flow

```mermaid
flowchart LR
    Browser["Browser"] --> Filter["HTTP Filters"] --> Servlet["Servlet"] --> Service["Business Service"]
    Client["API Client"] --> Rest["JAX-RS Resource"] --> Service
    Service --> Repository["Repository"] --> EM["EntityManager / JPA"] --> DB["H2 or PostgreSQL"]
    Service --> Servlet --> JSP["JSP + JSTL"] --> Browser
    Service --> Rest --> DTO["JSON DTO"] --> Client
```

Filters inspect every incoming request before it reaches protected handlers. Servlets translate HTTP form inputs into service calls and forward to JSP views; JAX-RS resources perform the same role for JSON payloads. Services enforce business rules and transactions, then call repositories to read or write JPA entities. `EntityManager` stays confined inside `tn.clinic.repository` and never makes authorization decisions. JSP views do not expose raw JPA entity fields or scriptlets, and REST endpoints exchange dedicated DTOs only.

### CDI, EJB, and Transactions Used in the Codebase

| Annotation / Class | Role in This Application |
|---|---|
| `@Stateless` — `AuthService`, `DoctorService`, `SlotService` | Stateless EJB session beans without conversational state across calls; container manages pooling and injection while meeting the stateless EJB requirement. |
| `@SessionScoped` — `BookingDraft` | Holds temporary multi-step booking selections across browser requests (`Serializable` per CDI passivating-scope rules); not a persisted booking. |
| `@Singleton` — `ClinicConfig`, `DataSeeder` | `ClinicConfig` exposes shared configuration; `DataSeeder` runs once at startup and inserts sample rows only in `dev`. |
| `@Transactional` — write methods in `AppointmentService`, `AvailabilityService`, `UserService` | Container-managed JTA boundaries: for `book()`, doctor locking, availability/overlap checks, and persistence share one atomic transaction. |
| `@TransactionAttribute(REQUIRED)` — `DataSeeder.seed()` | Startup EJB transaction boundary used solely for `dev` seeding rather than runtime bookings. |
| `@Inject` | Wires services, repositories, clocks, and validators cleanly via container dependency injection instead of manual `new` instantiation. |

The codebase pairs `@Stateless` EJB beans with CDI `@ApplicationScoped` services using JTA `@Transactional` boundaries (`AppointmentService`, `AvailabilityService`, `UserService`). Together they satisfy the official `R3` requirement for proper Jakarta EE scopes, dependency injection, and declarative transaction management.

## Core Business Rule: Availability and Overlap

Every interval uses half-open boundaries **`[start, end)`** (`start` inclusive, `end` exclusive). Two appointments overlap if and only if `existing.start < requested.end AND existing.end > requested.start`, allowing back-to-back bookings such as `09:00–09:30` and `09:30–10:00`.

During booking, `AppointmentService.book()` validates inputs, acquires a `PESSIMISTIC_WRITE` lock on the doctor row, verifies that an active `AvailabilitySlot` covers the requested interval and that no active `BOOKED` appointment overlaps it, and persists the booking within the same transaction. `ConcurrentBookingTest` proves two competing transactions on H2 allow at most one winner, and `PostgreSqlConcurrentBookingTest` verifies the same behavior against a disposable PostgreSQL 17.9 instance when opted in (note: local proof does not substitute for validating the durable target PostgreSQL server).

Clinic timestamps operate in `Africa/Tunis` local time; `Clock` injection lets tests control time deterministically. Slot length comes from the doctor's consultation duration. Displayed slots are live candidates, and every `POST` booking re-validates availability and overlap inside the lock.

## Prerequisites and Development Launch

Prerequisites: JDK 21 (course compiler target), Maven, and WildFly 42 (Web profile). Local runtime checks executed on JDK 25 because JDK 21 is absent on this host; `--release 21` bytecode compilation does not replace running under JDK 21 on the final host.

Build and run tests from the repository root:

```powershell
mvn clean test
mvn clean package
```

The `dev` profile is active by default. It targets H2 `ExampleDS`, recreates schema on startup, enables SQL logging, and seeds development accounts. Start WildFly with your chosen JDK and deploy the WAR to `standalone/deployments` (or via `jboss-cli.bat --connect --command="deploy --force ..."`):

```powershell
$env:WILDFLY_HOME = 'C:\path\to\wildfly'
& "$env:WILDFLY_HOME\bin\standalone.bat" -c standalone.xml
```

In a second PowerShell terminal:

```powershell
Copy-Item .\target\clinic-booking.war `
  "$env:WILDFLY_HOME\standalone\deployments\clinic-booking.war"
```

Open `http://localhost:8080/clinic-booking/` (`/home`, `/doctors`, `/specialties`, `/slots`, `/login`). All JSP templates sit under `/WEB-INF/views/` and are reachable exclusively through Servlets.

## Database Profiles and Production

`mvn -Pdev ...` selects H2 `ExampleDS`. `mvn -Pprod clean package` filters `ClinicDS`, Hibernate `validate`, SQL logging disabled, seeder disabled, demo credentials hidden, and `<secure>true</secure>` session cookies. The `prod` WAR bundles no JDBC driver: the target WildFly instance must supply the PostgreSQL driver module and JNDI datasource `java:/jboss/datasources/ClinicDS` using external credentials. [`schema-postgres.sql`](src/main/resources/db/schema-postgres.sql) initializes the PostgreSQL schema prior to deployment.

Before real production rollout, an administrator must provision the PostgreSQL database, driver module, external secrets, backup/restore workflow, initial `RECEPTION` account, and TLS termination. Packaging `-Pprod` successfully proves artifact configuration only, never live production readiness; see [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md).

## REST API

The JAX-RS API is mounted at `/api` and exposes active doctors, open slots, public booking/cancellation, staff login/logout, CSRF token issuance, and protected doctor schedules. State-changing REST requests require the active session cookie and current `X-CSRF-Token` header. Complete routes, JSON DTOs, roles, and error codes are documented in [`docs/api.md`](docs/api.md) with runnable request samples in [`http/clinic.http`](http/clinic.http).

## Test Suite Overview

Run `mvn clean test` to execute the standard suite. Verified on 28 November 2026 across 28 test classes (`126` tests detected): without `CLINIC_PG_URL`, `124` Mockito/H2/HTTP/Filter tests pass (`0` failures, `0` errors) and `2` opt-in PostgreSQL tests are skipped (and therefore do not prove PostgreSQL behavior unless explicitly configured). See detailed evidence in [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md).

| Test Class | What It Verifies |
|---|---|
| `TimeRangeTest` | Boundary validation (`start < end`) and adjacent vs. overlapping interval logic. |
| `AppointmentRepositoryIntegrationTest` | Persistence, unique cancellation code constraint, daily schedules, and JPQL/Criteria queries on H2/JPA. |
| `AvailabilitySlotRepositoryIntegrationTest` | Overlap, full-coverage, and exact availability window queries on H2/JPA. |
| `ConcurrentBookingTest` | Competing concurrent threads/transactions attempting to book the exact same interval on H2 (one succeeds, one receives conflict). |
| `DoctorRepositoryIntegrationTest` | Doctor loading, inactive-doctor filtering, bidirectional relations, and `PESSIMISTIC_WRITE` locking. |
| `OverlapQueryTest` | Overlap detection excludes `CANCELLED`, `RESCHEDULED`, and `RECEPTION_ACTION_REQUIRED` while allowing adjacent slots. |
| `PostgreSqlSchemaIntegrationTest` | Opt-in PostgreSQL schema validation and named JPQL execution. |
| `PostgreSqlConcurrentBookingTest` | Opt-in concurrent two-transaction booking test against PostgreSQL with automatic cleanup. |
| `UserAndSpecialtyRepositoryIntegrationTest` | User lookup by normalized email and specialty queries persisted in H2. |
| `ApiExceptionMapperTest` | Ensures EJB-wrapped business exceptions unwrap to clean HTTP `404`/`409` JSON responses. |
| `AppointmentResourceTest` | REST booking/cancellation delegation including `RECEPTION` attribution. |
| `AuthResourceTest` | REST staff login, generic invalid-credential messages, missing-field errors, and logout invalidation. |
| `CsrfResourceTest` | CSRF token creation and reuse within a single session. |
| `RestApiHttpIntegrationTest` | End-to-end Jersey/Grizzly HTTP/JSON routing, DTO serialization, validation, statuses, and authorization. |
| `PasswordHasherTest` | BCrypt hash verification (`COST = 12`) without storing plaintext passwords. |
| `AppointmentServiceTest` | Booking rules, overlap/availability checks, cancellation window, atomic `rescheduleForReception`, IDOR guards, and business errors via Mockito. |
| `AuthorizationServiceTest` | Authentication checks, role checks, and doctor profile ownership enforcement. |
| `AuthServiceTest` | Credential validation, inactive-account blocking, email normalization, and password matching. |
| `AvailabilityServiceTest` | Add/edit/remove availability periods, automatic flagging into `RECEPTION_ACTION_REQUIRED`, and automatic recovery when still clean. |
| `DataSeederIntegrationTest` | Idempotent `dev` seeding and `prod` opt-out behavior. |
| `SlotServiceTest` | Past/booked slot exclusion and missing/inactive doctor rejection. |
| `UserServiceTest` | Email normalization/validation, role account creation, deactivation guards, and last-reception protection. |
| `CsrfFilterTest` | State-mutating requests rejected without valid CSRF tokens and accepted with matching tokens. |
| `RestSecurityFilterTest` | Session, role, doctor ownership, and CSRF enforcement on `/api/*`. |
| `SecurityFilterTest` | Anonymous redirect enforcement, matrix parameter stripping (`;jsessionid=...`), role blocking, and disabled-account eviction. |
| `WebErrorsTest` | Unwraps business exceptions and `EJBException` wrappers into controlled HTTP `400`/`401`/`403`/`404`/`409` statuses. |

Mockito unit tests isolate service logic, H2 tests run real JPA queries in memory, Jersey/Grizzly tests exercise REST HTTP layers, and opt-in PostgreSQL tests validate a real PostgreSQL engine. None of those layers alone replaces a full runtime server check.

## Documentation and References

- [Architecture Reference](docs/architecture.md) — application layers, CDI/EJB scopes, transactions, concurrency, UI portals, and deployment profiles.
- [End-to-End Request Paths](docs/request-path.md) — complete Web (Servlet/JSP) and REST (JAX-RS/DTO) call traces.
- [REST API Contract](docs/api.md), [ERD](docs/erd.md), [Security Guide](docs/security.md), [Design Note](docs/design-note.md), [Final Checklist](PRODUCTION_CHECKLIST.md), and [AI Usage Log](AI_USAGE.md).
- *(Local step-by-step study notes under `docs_explanations/` are kept locally only and excluded from Git via `.gitignore`.)*

The official assignment's `R1–R12` grading gates take precedence; [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md) separates locally verified evidence from remaining target-environment proofs.

## Remaining Target-Environment Checks Before Final Submission

- Perform an interactive manual click-through in Google Chrome (`DevToolsActivePort` was unavailable locally, though headless Edge CDP verified `1440x900` desktop and `390x844` mobile layouts with zero horizontal overflow).
- Configure the PostgreSQL JDBC driver module and `java:/jboss/datasources/ClinicDS` on the target WildFly server, execute [`schema-postgres.sql`](src/main/resources/db/schema-postgres.sql), provision external credentials, and validate the `-Pprod` WAR behind HTTPS (`Secure` session cookies).
- Re-run `mvn clean package` under JDK 21 on the target machine and create the `final-submission` tag only after all target checks pass prior to LMS upload and viva defense (`output/pdf/README.pdf` is generated from this `README.md` on the single `main` branch synced with `origin/main`).

AI usage is logged in [`AI_USAGE.md`](AI_USAGE.md). Every implementation decision, security control, and workflow must be understood and demonstrated independently during the viva.
