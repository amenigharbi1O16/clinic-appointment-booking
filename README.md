# Clinic Appointment Booking

## What the Application Does

Clinic Appointment Booking is a database-driven Jakarta EE 11 web application (zero hardcoded sample data other than development demo accounts when `clinic.seed.enabled=true`). An anonymous patient can browse active doctors, inspect open slots, book an appointment without creating an account (supplying name, mandatory phone number, and mandatory Gmail address), and cancel using the generated 20-character confirmation code. A signed-in doctor sees only internal doctor pages (zero public patient links) to manage availability windows and inspect their own daily schedule. Whenever modifying or removing availability uncovers a future `BOOKED` appointment, that appointment transitions immediately to `RECEPTION_ACTION_REQUIRED` and leaves active `BOOKED` slots/schedules. Reception staff access internal reception views to book at the front desk, cancel or atomically reschedule conflicts (`RESCHEDULED` + replacement `BOOKED`), and create/manage Doctor and Reception staff accounts via dedicated forms and separated lists. A JSON REST API (`/api/*`) enforces the exact same service rules.

## Verified Status and Known Limits

| Area | Current State | Evidence or Limit |
|---|---|---|
| Platform and WAR | Jakarta EE 11, Maven WAR (`clinic-booking.war`), Java `--release 21`. | `mvn clean test` and `mvn clean package -Pprod` pass locally under Temurin JDK 25 (`--release 21`; no local JDK 21 runtime installed). |
| Model and Persistence | Five JPA entities, 4-state `AppointmentStatus`, nullable `rescheduledTo` self-link, named JPQL and Criteria queries, and JTA `DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION` connection handling. | `src/main/java/tn/clinic/model`, `tn.clinic.repository`, [ERD](docs/erd.md), [Persistence Config](src/main/resources/META-INF/persistence.xml). |
| Booking, Validation & Conflicts | Backend `InputValidation` enforces mandatory phone (`<= 40`) + mandatory `fullname@gmail.com` on patients, Gmail + strong password complexity (`8–72`, uppercase, digit, special char) on new staff accounts, half-open intervals (`TimeRange`), `PESSIMISTIC_WRITE` doctor lock, `RECEPTION_ACTION_REQUIRED` transitions, and atomic `rescheduleForReception`. | `InputValidationTest`, `UserServiceTest`, `AppointmentServiceTest`, `FormValidationServletTest`, `RestApiHttpIntegrationTest`, `ConcurrentBookingTest` (H2), and opt-in PostgreSQL tests (`CLINIC_PG_URL`). |
| Web and Security | Servlets/JSP/JSTL (`0` scriptlets, `<c:out>` escaping), role-isolated navigation, `SecurityFilter` path normalization, `CsrfFilter`, `BCrypt` cost `12`, `HttpOnly` + `-Pprod` `Secure` session cookies, and preserved login compatibility (`AuthService`) for existing production accounts. | Automated unit/filter/servlet tests (`183` tests across `30` classes, `179` passing + `4` opt-in PG skipped) plus live WildFly 42 `-Pprod` HTTPS (`8443`) checks. |
| REST API | JAX-RS resources (`/api`), DTO payloads, session/CSRF guards, and mapped JSON errors (`400`/`401`/`403`/`404`/`409`). | [API Contract](docs/api.md), [Request Paths](docs/request-path.md), `RestApiHttpIntegrationTest` (`16` tests), and live WildFly 42 `-Pprod` REST checks (`200/201/204/400/401/403/404/409`). |
| PostgreSQL / WildFly | WildFly `42.0.0.Final` (`C:\Users\USER\Downloads\wildfly-42.0.0.Final`) runs PostgreSQL module `42.7.14`, `java:/jboss/datasources/ClinicDS` (`127.0.0.1:5432/clinic_booking`, `${env.CLINIC_DB_PASSWORD}`), HTTPS (`8443`), and `-Pprod` WAR (`target/clinic-booking.war`, `SHA256=FEF30CA1228D3096CAC9B75591C1A2F042281C0D4F481EBE569EBF4C3966E190`) with `ClinicDS:test-connection-in-pool` = `[true]`, live specialties, `RECEPTION` account, 2 `DOCTOR` profiles, availability slots, and patient Web/REST flows verified. | Human action required: re-run opt-in PostgreSQL Surefire tests with `CLINIC_PG_URL` + `$env:CLINIC_DB_PASSWORD` (`0 skipped`), run authenticated `DOCTOR`/`RECEPTION` portal & REST schedule/IDOR checks with live staff credentials, run non-destructive `pg_dump`/`pg_restore` rehearsal on `clinic_booking`, optionally test on JDK 21 runtime, and push branch/tag if hosting remotely. |

See [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md) for the full item-by-item verification status.

## Roles & Development Credentials

| Role | Responsibility | Primary Enforcement |
|---|---|---|
| Patient (public visitor) | Discover doctors and open slots, book without an account (name + mandatory phone + mandatory Gmail), and cancel with the confirmation code (`>= 1h` prior). | Public routes + backend `InputValidation`; no `User` or `Patient` row is created. |
| `DOCTOR` | Manage own availability windows and inspect own daily schedule and appointments (cancellation code suppressed). | `SecurityFilter`, role check, and service-level doctor ownership check against `Actor.userId()`. |
| `RECEPTION` | Book on behalf of patients, create/manage Doctor & Reception accounts, manage availability/schedules, and resolve `RECEPTION_ACTION_REQUIRED` conflicts. | `SecurityFilter` and `AuthorizationService.requireRole`. |

The credentials below are seeded by `DataSeeder` **only** when the `dev` profile is active (`clinic.seed.enabled=true`). They are never created or displayed when built with `-Pprod`:

| Demo Email (`dev` only) | Local Password (`dev` only) | Role |
|---|---|---|
| `ahmed.benali@gmail.com` | `Doctor@123` | `DOCTOR` |
| `sara.trabelsi@gmail.com` | `Doctor@123` | `DOCTOR` |
| `youssef.gharbi@gmail.com` | `Doctor@123` | `DOCTOR` |
| `reception.staff@gmail.com` | `Recept@123` | `RECEPTION` |

## Architecture, Security & Validation Overview

```mermaid
flowchart LR
    Browser["Browser"] --> Filter["HTTP Filters"] --> Servlet["Servlet"] --> Service["Business Service"]
    Client["API Client"] --> Rest["JAX-RS Resource"] --> Service
    Service --> Repository["Repository"] --> EM["EntityManager / JPA"] --> DB["H2 or PostgreSQL"]
    Service --> Servlet --> JSP["JSP + JSTL"] --> Browser
    Service --> Rest --> DTO["JSON DTO"] --> Client
```

- **CDI / EJB & JTA:** `AuthService`, `DoctorService`, and `SlotService` are `@Stateless` EJBs; `AppointmentService`, `AvailabilityService`, and `UserService` are `@ApplicationScoped` + `@Transactional`; `BookingDraft` is `@SessionScoped`; `ClinicConfig` and `DataSeeder` (`@Startup`) are `@Singleton`. `BusinessException` carries `@ApplicationException(rollback = true)`.
- **Centralized input validation (`InputValidation`):**
  - **Emails (`fullname@gmail.com`):** Trimmed, lowercased, `<= 254` chars, matching `^[A-Za-z0-9._-]+@gmail\.com$` on all newly created `User` accounts (`UserService`, `UserAdminServlet`, `CreateInitialReception`) and patient bookings (`AppointmentService`, `BookingServlet`, `ReceptionBookingServlet`, `AppointmentRequestDto`). Existing production accounts continue logging in seamlessly through `AuthService`.
  - **Patient contact (`Appointment`):** Both `patientPhone` (non-blank, `<= 40` chars) and Gmail `patientEmail` are mandatory on Web and REST bookings.
  - **New account passwords:** `8` to `72` chars with at least one uppercase letter, one digit, and any non-alphanumeric special character (`^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,72}$`), validated before `BCrypt` (`COST = 12`) hashing.
- **Availability, half-open overlap & JTA lock fix:** Intervals use `[start, end)` in `Africa/Tunis`. `AppointmentService.book()` acquires `PESSIMISTIC_WRITE` (`5000ms`) on the doctor row before verifying alignment inside `AvailabilitySlotRepository.findByDoctorAndInterval` and active `BOOKED` overlap via `AppointmentRepository.countOverlapping`. `persistence.xml` configures `hibernate.connection.handling_mode=DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION` so Hibernate 7.4's PostgreSQL `SET LOCAL lock_timeout` runs on an active JTA connection in WildFly.

See complete architecture and workflow details in [`docs/design-note.md`](docs/design-note.md), [`docs/erd.md`](docs/erd.md), [`docs/request-path.md`](docs/request-path.md), [`docs/api.md`](docs/api.md), and [`docs/security.md`](docs/security.md).

## Prerequisites and Development Setup (`-Pdev`)

Prerequisites: Java 21 target JDK, Maven, and WildFly 42 (local checks ran on Temurin JDK 25 compiling with `--release 21`).

```powershell
mvn clean test
mvn clean package
```

The default `dev` profile uses H2 `ExampleDS`, `drop-and-create`, SQL logging enabled, `clinic.seed.enabled=true`, `clinic.demo.visible=true`, and `<secure>false</secure>`. For optional JDBC bind-parameter tracing in dev WildFly, apply [`scripts/dev-logging.cli`](scripts/dev-logging.cli).

Start WildFly and deploy `target/clinic-booking.war`, then open `http://localhost:8080/clinic-booking/` (`/home`, `/doctors`, `/specialties`, `/slots`, `/login`).

## Production Deployment & PostgreSQL Setup (`-Pprod`)

`mvn -Pprod clean package` builds a production WAR configured for `java:/jboss/datasources/ClinicDS`, `hibernate.hbm2ddl.auto=validate`, `hibernate.show_sql=false`, `DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION`, `clinic.seed.enabled=false`, `clinic.demo.visible=false`, and `<http-only>true</http-only>` + `<secure>true</secure>` cookies, with zero bundled JDBC drivers. Credentials remain strictly outside Git via `${env.CLINIC_DB_PASSWORD}` in WildFly `standalone.xml`.

### 1. PostgreSQL Database & Schema (`127.0.0.1:5432`, `clinic_booking`, `clinic_app`)

- **Path A — Existing populated `clinic_booking` database (current target):** Never re-run bootstrap DDL or drop/truncate tables. Ensure baseline specialties exist idempotently (`Cardiology`, `Pediatrics`, `Dermatology`) and verify constraints read-only:
  ```powershell
  $env:PGPASSWORD = $env:CLINIC_DB_PASSWORD
  & 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -h 127.0.0.1 -p 5432 -U clinic_app -d clinic_booking -v ON_ERROR_STOP=1 -f .\scripts\production-catalog.sql
  & 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -h 127.0.0.1 -p 5432 -U clinic_app -d clinic_booking -v ON_ERROR_STOP=1 -f .\scripts\verify-postgres-schema.sql
  Remove-Item Env:PGPASSWORD
  ```
- **Path B — Fresh empty PostgreSQL server:** Run [`scripts/postgres-bootstrap.sql`](scripts/postgres-bootstrap.sql) as `postgres` (guards against populated schemas, creates role/DB if missing, applies [`src/main/resources/db/schema-postgres.sql`](src/main/resources/db/schema-postgres.sql), seeds specialties, and verifies constraints).

### 2. Initial Production `RECEPTION` Account

[`scripts/CreateInitialReception.java`](scripts/CreateInitialReception.java) validates Gmail-only email + strong password rules, hashes with BCrypt cost 12, and inserts an active `RECEPTION` account without printing secrets:

```powershell
$jbcrypt = "$env:USERPROFILE\.m2\repository\org\mindrot\jbcrypt\0.4\jbcrypt-0.4.jar"
$postgres = "$env:USERPROFILE\.m2\repository\org\postgresql\postgresql\42.7.14\postgresql-42.7.14.jar"
java --class-path "$jbcrypt;$postgres" .\scripts\CreateInitialReception.java
```

### 3. WildFly `ClinicDS`, Build, Start, Deploy & HTTPS Verification

1. Configure driver/module & datasource on stopped WildFly (defaults to `C:\Users\USER\Downloads\wildfly-42.0.0.Final`, `127.0.0.1:5432`, `clinic_booking`, `clinic_app`, `${env.CLINIC_DB_PASSWORD}`):
   ```powershell
   & .\scripts\Configure-WildFlyProd.ps1
   ```
2. Build production WAR:
   ```powershell
   mvn -Pprod clean package
   ```
3. Start WildFly in a PowerShell window where `$env:CLINIC_DB_PASSWORD` is defined (or let the script prompt silently):
   ```powershell
   & .\scripts\Start-WildFlyProd.ps1
   ```
4. Test `ClinicDS` pool and deploy in a second PowerShell window:
   ```powershell
   $env:NOPAUSE = 'true'
   $cli = 'C:\Users\USER\Downloads\wildfly-42.0.0.Final\bin\jboss-cli.bat'
   & $cli --connect --commands="/subsystem=datasources/data-source=ClinicDS:test-connection-in-pool,deploy --force .\target\clinic-booking.war,deployment-info"
   ```
5. Verify HTTPS (`8443`) `Secure; HttpOnly` session cookies (`-k` accepts WildFly's local self-signed `application.keystore`; use a CA-signed cert in external hosting, and access `https://` directly since HTTP `8080` does not auto-redirect):
   ```powershell
   curl.exe -k -sS -D - -o NUL https://127.0.0.1:8443/clinic-booking/login
   ```

### 4. Non-Destructive Backup & Restore Rehearsal

```powershell
$backupRoot = 'C:\clinic-backups'
New-Item -ItemType Directory -Path $backupRoot -Force | Out-Null
$backupFile = Join-Path $backupRoot "clinic_booking-$(Get-Date -Format 'yyyyMMdd-HHmmss').dump"
& 'C:\Program Files\PostgreSQL\17\bin\pg_dump.exe' -h 127.0.0.1 -p 5432 -U postgres -W -Fc -f $backupFile clinic_booking
& 'C:\Program Files\PostgreSQL\17\bin\createdb.exe' -h 127.0.0.1 -p 5432 -U postgres -W clinic_restore_test
& 'C:\Program Files\PostgreSQL\17\bin\pg_restore.exe' -h 127.0.0.1 -p 5432 -U postgres -W --no-owner --no-privileges -d clinic_restore_test $backupFile
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -h 127.0.0.1 -p 5432 -U postgres -d clinic_restore_test -W -v ON_ERROR_STOP=1 -f .\scripts\verify-postgres-schema.sql
& 'C:\Program Files\PostgreSQL\17\bin\dropdb.exe' -h 127.0.0.1 -p 5432 -U postgres -W clinic_restore_test
```

## Test Suite Overview & Real Evidence Captures

Run `mvn clean test` offline (`183` tests across `30` classes: `179` pass with `0` failures and `0` errors; `4` opt-in PostgreSQL tests skip unless `CLINIC_PG_URL` is configured). To execute all `183` tests against `clinic_booking` with `0` skipped:

```powershell
$env:CLINIC_PG_URL = 'jdbc:postgresql://127.0.0.1:5432/clinic_booking'
$env:CLINIC_PG_USER = 'clinic_app'
$env:CLINIC_PG_PASSWORD = $env:CLINIC_DB_PASSWORD
mvn clean test
Remove-Item Env:CLINIC_PG_URL, Env:CLINIC_PG_USER, Env:CLINIC_PG_PASSWORD
```

Real verification captures stored in `docs/img/`:
- [`docs/img/sql-log.png`](docs/img/sql-log.png) — actual Hibernate SQL execution & parameter-binding log from real JPA booking/overlap transactions.
- [`docs/img/test-report.png`](docs/img/test-report.png) — actual Maven Surefire execution summary (`30` test classes).

| Test Class | What It Verifies |
|---|---|
| `TimeRangeTest` | Boundary validation (`start < end`), adjacent vs. overlapping intervals, and same-start different-end overlap. |
| `AppointmentRepositoryIntegrationTest` | Persistence, unique cancellation code constraint, daily schedules, and JPQL/Criteria queries on H2/JPA. |
| `AvailabilitySlotRepositoryIntegrationTest` | Overlap, full-coverage, and exact availability window queries on H2/JPA. |
| `ConcurrentBookingTest` | Competing concurrent threads/transactions attempting to book the exact same interval on H2. |
| `DoctorRepositoryIntegrationTest` | Doctor loading, inactive-doctor filtering, bidirectional relations, and `PESSIMISTIC_WRITE` locking. |
| `OverlapQueryTest` | Overlap detection excludes `CANCELLED`, `RESCHEDULED`, and `RECEPTION_ACTION_REQUIRED` while allowing adjacent slots. |
| `PostgreSqlSchemaIntegrationTest` | Opt-in PostgreSQL schema validation and named JPQL execution against `clinic_booking`. |
| `PostgreSqlConcurrentBookingTest` | Opt-in concurrent booking and conflict-cancellation tests against PostgreSQL with automatic row cleanup. |
| `UserAndSpecialtyRepositoryIntegrationTest` | User lookup by normalized email and specialty queries persisted in H2. |
| `ApiExceptionMapperTest` | Unwraps EJB business exceptions to HTTP `404`/`409` JSON responses. |
| `AppointmentResourceTest` | REST booking delegation including `RECEPTION` attribution and contact validation. |
| `AuthResourceTest` | REST staff login, generic invalid-credential messages, missing-field errors, and logout invalidation. |
| `CsrfResourceTest` | CSRF token creation and reuse within a single session. |
| `RestApiHttpIntegrationTest` | End-to-end Jersey/Grizzly HTTP/JSON routing, DTO validation (mandatory phone + Gmail), and status mapping. |
| `InputValidationTest` | Gmail normalization/domain rules, mandatory phone validation, and 8–72 password complexity including arbitrary special characters. |
| `PasswordHasherTest` | BCrypt hash verification (`COST = 12`) without storing plaintext passwords. |
| `AppointmentServiceTest` | Booking rules, mandatory phone + Gmail checks, overlap/availability checks, cancellation window, past-appointment cancellation/reschedule rejection, atomic `rescheduleForReception`, and IDOR guards. |
| `AuthorizationServiceTest` | Authentication checks, role checks, and doctor profile ownership enforcement. |
| `AuthServiceTest` | Credential validation, inactive-account blocking, email trimming/lowercasing, and password matching (including pre-existing accounts). |
| `AvailabilityCancellationWorkflowIntegrationTest` | End-to-end JPA/service workflow when availability withdrawal flags bookings as `RECEPTION_ACTION_REQUIRED`, heals clean edits, and blocks cancelling/rescheduling passed appointments. |
| `AvailabilityServiceTest` | Add/edit/remove availability periods, automatic conflict flagging, and automatic recovery. |
| `DataSeederIntegrationTest` | Idempotent `dev` seeding (`@gmail.com` + compliant passwords) and `-Pprod` opt-out behavior. |
| `DoctorServiceTest` | Active/all doctor listing, specialty filtering, profile lookup, and inactive/unknown doctor errors. |
| `SlotServiceTest` | Past/booked slot exclusion and missing/inactive doctor rejection. |
| `UserServiceTest` | Gmail normalization/rejection, weak password rejection pre-hashing, arbitrary symbol acceptance, deactivation guards, and last-reception protection. |
| `CsrfFilterTest` | State-mutating requests rejected without valid CSRF tokens and accepted with matching tokens. |
| `RestSecurityFilterTest` | Session, role, doctor ownership, and CSRF enforcement on `/api/*`. |
| `SecurityFilterTest` | Anonymous redirect enforcement, matrix parameter stripping (`;jsessionid=...`), role blocking, and disabled-account eviction. |
| `FormValidationServletTest` | Backend Servlet validation on `BookingServlet`, `ReceptionBookingServlet`, and `UserAdminServlet`, plus disabled actions on passed appointments across cancel/detail/reschedule Servlets. |
| `WebErrorsTest` | Unwraps business exceptions and `EJBException` wrappers into controlled HTTP `400`/`401`/`403`/`404`/`409` statuses. |

## Documentation Structure

- [`docs/design-note.md`](docs/design-note.md) — problem statement, roles, architecture, layers, CDI/EJB scopes, concurrency/locking rules, and dev/prod profile matrix.
- [`docs/erd.md`](docs/erd.md) — database entities, attributes, relationships, cardinalities, and schema vs. service constraints.
- [`docs/request-path.md`](docs/request-path.md) — end-to-end Web (Filter -> Servlet -> Service -> Repository -> JSP) and REST request paths.
- [`docs/api.md`](docs/api.md) — REST endpoints, JSON DTO contracts, CSRF workflow, and error mapping.
- [`docs/security.md`](docs/security.md) — authentication, authorization/ownership guards, centralized input validation, CSRF, sessions, and cookies.
- [`docs/img/sql-log.png`](docs/img/sql-log.png) and [`docs/img/test-report.png`](docs/img/test-report.png) — real captured runtime SQL and Maven Surefire test evidence.
- [`PRODUCTION_CHECKLIST.md`](PRODUCTION_CHECKLIST.md) — item-by-item R1–R12 and production verification status.
- [`AI_USAGE.md`](AI_USAGE.md) — transparent log of human authorship and AI assistance.
