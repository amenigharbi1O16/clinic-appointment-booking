# Final audit and delivery checklist

Project: Clinic Appointment Booking
Runtime target: WildFly 42 / Jakarta EE 11
Database target: PostgreSQL
Audit date: 27 November 2026

## How to read the status

- `[x]` means a concrete proof exists for the stated scope.
- `[ ]` means incomplete or only partly verified; the evidence column explains the limit.
- `[!]` means a concrete defect was found and still needs correction.

A Maven `prod` build is a package/test proof, not a production deployment. A local disposable server/database is not the durable target. The teacher’s assignment PDF defines the official R1–R12 requirements; the Clinic guide describes project workflows and suggestions. Where they differ, this file reports the official requirement first and identifies the guide’s recommendation separately.

## Official teacher requirements R1–R12

| Status | Requirement | Evidence in this project | Remaining proof / correction |
|---|---|---|---|
| [ ] Partial | **R1 — Platform/build:** Jakarta EE 11, WildFly 36+ or Payara 7+, Maven WAR, `mvn clean package` from a clean checkout, deployment outside IDE. | `pom.xml` targets Jakarta EE 11 and Java release 21; WAR name is `clinic-booking.war`. Both clean package profiles passed; a temporary source copy with no `.git`, `target` or IDE directory also passed `mvn clean package`; a prior local smoke deployed to isolated WildFly 42 under JDK 25. | The temporary copy is not a Git checkout. The current Git tree has staged, modified and untracked work, so repeat from the final commit/tag and required JDK. |
| [x] | **R2 — Servlets/JSP:** Servlet, JSP, JSTL/EL, no scriptlets, PRG, session and filter. | JSPs are under `WEB-INF`; forms use Servlets, JSTL/EL and CSRF; successful POST handlers redirect. Source scan and test/runtime evidence are described in the Step 3–5 guide. | Walk all pages visually before submission. |
| [x] | **R3 — Business layer:** EJB/CDI scopes, injection, service transactions and clear separation. | `AuthService`, `DoctorService`, `SlotService` use `@Stateless`; `BookingDraft` uses `@SessionScoped`; `ClinicConfig` and `DataSeeder` use `@Singleton`; services use injection; booking/availability/account write methods use `@Transactional`. `AppointmentService` is CDI `@ApplicationScoped`, not EJB `@Stateless`; the requirement is met by the other actual EJB services. | No design gap against the official minimum. Be ready to explain that the guide’s suggested bean placement is a design recommendation, not a different R3 rule. |
| [x] | **R4 — Persistence:** 5+ entities, relationships including inverse 1-N, named JPQL/Criteria, repositories, no unsafe concatenation. | Five entities; `Doctor`/`Appointment` and `Doctor`/`AvailabilitySlot` use `OneToMany(mappedBy=...)` with owning `ManyToOne`; `EntityManager` is confined to repository classes; JPQL values are named parameters; H2/JPA repository tests pass in the standard suite. | Retain an actual SQL/bind-parameter log capture only if the instructor asks for runtime query evidence; `docs/dev-logging.cli` explains how to produce one locally. |
| [x] | **R5 — REST:** JAX-RS, DTO JSON, at least 5 operations including writes, HTTP statuses, API documentation and request collection. | JAX-RS resources return DTOs; `docs/api.md` and `http/clinic.http` describe/exercise doctors, slots, booking/cancel, staff session, schedule and CSRF; Jersey/Grizzly HTTP integration tests run. | The prior deployed `prod` smoke had no valid staff account, so it did not complete a successful REST login/logout on WildFly. |
| [ ] Partial | **R6 — Security:** BCrypt, session lifecycle, roles, Web and REST authorization, CSRF on mutations, escaping, no real credentials in Git. | BCrypt cost 12; login rotates the session identifier and CSRF token; logout invalidates; web/REST filters and services check roles/ownership; forms and API writes check CSRF; JSP uses escaping; no production credentials are configured in source. | Complete valid-account Web/REST checks on the target server, confirm post-logout cookies cannot access protected routes, audit server secret source and HTTPS cookie behavior. |
| [x] | **R7 — Validation/errors:** boundary validation, field errors, controlled Web/JSON errors, not-found/ownership/already-taken handling. | Validation occurs at HTTP boundaries and services; typed exceptions map to safe status/page responses; tests cover validation, 400/401/403/404/409 and EJB-wrapped not-found. Generic 500 view does not print exception details. | Trigger a controlled internal failure on the target server and verify the user sees no stack trace. |
| [x] | **R8 — Tests:** JUnit 5, Mockito where isolation is needed, real H2 query, REST test and `mvn test`. | On 26 November 2026, the no-PostgreSQL `mvn clean test` run detected 90 tests: 0 failures/errors and 2 opt-in PostgreSQL tests skipped. With temporary PostgreSQL settings, all 90 tests passed, 0 failures/errors/skips. | The suite ran on JDK 25 while the project targets Java 21; rerun on the required JDK in the final environment. |
| [ ] Partial | **R9 — Configuration:** H2 dev, PostgreSQL prod, external credentials, production schema validation and no `update`. | `dev` selects H2 `ExampleDS`, schema recreation and demo seed. `prod` selects `ClinicDS`, disables seed/SQL and sets schema action to `validate`; PostgreSQL DDL and opt-in test exist. | Configure and audit real server-side secrets and target datasource; run schema validation and application against the durable target. |
| [ ] Partial | **R10 — Packaging/deployment:** WAR, clean server, PostgreSQL, outside-IDE deploy, reproducible README. | The WAR has been packaged and previously deployed from a terminal to a disposable WildFly 42 instance with PostgreSQL 17.9. The README now gives repeatable local build/deploy steps. | Repeat from the final clean commit on a clean server and target PostgreSQL instance. |
| [ ] Partial | **R11 — Git hygiene:** meaningful history, `.gitignore`, no secrets, target/IDE output excluded. | `.gitignore` excludes `target/`, IDE files, local databases and environment/credential files; `git ls-files target .idea` was empty in the audit. Existing history has meaningful messages. | The current tree contains prior staged changes, modifications and new files; there is no final clean commit/tag. Review the whole diff and commit intentionally before submission. |
| [ ] Partial | **R12 — Documentation:** README, API reference, ERD, checklist, AI usage and design explanations. | README, `docs/api.md`, `docs/erd.md`, `PRODUCTION_CHECKLIST.md`, `AI_USAGE.md`, and explanations for local Steps 0–2, 3–5, and 6–9 exist and cross-link. The README PDF was regenerated from the current README. | No independent classmate has yet followed the README from a clean checkout; the teacher may test that reproducibility. If the separate one-page design-note instruction applies, the student should condense that note in her own words. |

## Current build and artifact evidence

| Status | Check | Result |
|---|---|---|
| [x] | `mvn clean test` with temporary PostgreSQL opt-in settings | BUILD SUCCESS; 90 tests, 0 failures, 0 errors, 0 skipped. The no-PostgreSQL invocation skips the two opt-in database tests. |
| [x] | `mvn clean package` with temporary PostgreSQL opt-in settings | BUILD SUCCESS; 90 tests, 0 failures, 0 errors, 0 skipped; created `target/clinic-booking.war`. |
| [x] | `mvn -Pprod clean package` with temporary PostgreSQL opt-in settings | BUILD SUCCESS; 90 tests, 0 failures, 0 errors, 0 skipped; created production-profile `target/clinic-booking.war`. |
| [x] | Production WAR inspection | `target/clinic-booking.war`, 3,552,466 bytes, 138 entries, 86 class files, 15 JSP/JSPF files and 3 bundled JARs. Filtered settings use `ClinicDS`/`validate`, SQL logging and demo seed/hints off, Secure/HttpOnly cookies on; PostgreSQL driver is not bundled. |
| [x] | README PDF | `output/pdf/README.pdf` is a 4-page A4 PDF regenerated from the current README; all pages were rendered and visually inspected. The generated PDF is excluded from Git. |

## Runtime, security and operations evidence

| Status | Check | Current evidence and what remains |
|---|---|---|
| [x] Local disposable environment | WildFly and PostgreSQL datasource | A previous isolated WildFly 42/JDK 25 instance loaded pgJDBC 42.7.14, bound `java:/jboss/datasources/ClinicDS`, passed its pool connection check, and started the `prod` WAR with Hibernate `validate` against PostgreSQL 17.9. This was a temporary local environment. |
| [x] Limited smoke only | HTTP behavior on that `prod` WAR | `/api/doctors` and `/api/csrf` returned 200; login without CSRF returned 403; unknown credentials with a valid CSRF token returned 401; a missing doctor returned JSON 404. No valid staff account was present for successful REST login/logout or a full API booking flow. |
| [ ] | Full Web and REST user journey | A previous cookie-aware smoke exercised a patient Web booking/cancellation journey; it was not a visual walkthrough of every page. Complete patient, doctor, reception and valid-account REST flows on the final deployment. |
| [x] Source configuration / [ ] target runtime | Session and transport settings | `web.xml` sets `HttpOnly`; `prod` enables the `Secure` cookie flag and `dev` disables it. HTTPS termination, browser behavior and logout invalidation at the target are not verified. |
| [x] Code/test proof / [ ] target runtime proof | Passwords, sessions, authorization, CSRF and output escaping | BCrypt cost 12; service/filter checks and tests exist. A real valid-account runtime path, session rejection after logout, and HTTPS cookie observation remain open. |
| [x] Source/WAR configuration | Demo data disabled in production | Inspected the final `prod` WAR after packaging: `clinic.seed.enabled=false`, `clinic.demo.visible=false`; `login.jsp` wraps the demo credential panel in `DemoSettings.isDemoVisible()`. This is a source/WAR proof, not a browser screenshot from the target server. |
| [x] Disposable PostgreSQL proof | Schema and JPA query compatibility | `schema-postgres.sql` was applied to a clean temporary PostgreSQL 17.9 database; `PostgreSqlSchemaIntegrationTest` previously passed 1/1 and the `prod` app started with schema `validate`. This does not establish a migration process for a real target database. |
| [ ] | Target credentials and first staff account | Existing PostgreSQL service on port 5432 required an unavailable password. There is no authorized durable target credential or documented initial reception-account bootstrap for an empty production database. Do not use demo credentials. |
| [x] Disposable PostgreSQL proof / [ ] target DB | PostgreSQL concurrency | `PostgreSqlConcurrentBookingTest` passed 1/1 against an isolated PostgreSQL 17.9 database; exactly one of two simultaneous bookings succeeded. Retest on the authorized durable target database before submission. |
| [ ] | HTTPS, backup and restore | HTTPS is not configured/checked on a durable server, and no database backup/restore procedure has been rehearsed. |
| [x] Source proof / [ ] runtime fault injection | Controlled errors | Error mappings/pages are tested or inspected; an induced internal 500 has not been checked in the target browser. |
| [x] | XNIO startup report | The prior `XNIO001001: No XNIO provider found` report was not reproduced in the isolated WildFly 42 run. JDK 21 was unavailable, so the JDK compatibility hypothesis has not been compared directly. |

### Final security gate — evidence level is explicit

| Check | Code/test evidence | Target WildFly/HTTPS evidence | Status |
|---|---|---|---|
| Valid staff login | `AuthServiceTest` and `AuthResourceTest` cover authentication and session response branches. | No valid target staff account was available for a complete login flow. | PARTIAL |
| Wrong password | Authentication tests cover generic rejection without exposing which credential was wrong. | Not repeated with a target account. | PARTIAL |
| Session ID/token rotation | Login code and isolated REST tests cover identifier/token renewal. | Browser/container rotation not verified on the target. | PARTIAL |
| Logout | Web and REST handlers invalidate the session; `AuthResourceTest` covers the response branch. | Successful valid-account logout and access-after-logout were not exercised end to end. | PARTIAL |
| Access after logout | Session invalidation and filters are covered at code/test level. | Protected-route rejection with the former browser cookie remains unverified. | PARTIAL |
| Doctor accesses own data | Authorization service and protected schedule path enforce ownership. | Complete authenticated doctor journey on the target remains unverified. | PARTIAL |
| Doctor accesses another doctor's data | Service/filter tests cover the ownership rejection. | Complete cross-account HTTP attempt on the final server remains unverified. | PARTIAL |
| Reception access | Role filters/services and account-management rules are implemented and tested. | Complete reception journey on the target remains unverified. | PARTIAL |
| Valid CSRF | Web filter/API tests cover a matching session token; a prior smoke exercised a token-bearing login request. | Not repeated on the final server. | PARTIAL |
| Missing CSRF | Filter test and prior smoke show rejection; the smoke returned HTTP 403. | Prior isolated-server proof only. | PASS LOCAL |
| Invalid CSRF | Filter tests cover a nonmatching token. | Not repeated on the final server. | PASS TEST |
| XSS escaping | JSP uses JSTL `<c:out>` for displayed user-controlled text. | No target browser security walkthrough; this is source-level evidence. | PASS SOURCE |
| BCrypt | `PasswordHasherTest` verifies hash/match behavior; cost factor is configured in code. | No separate target authentication run with a valid account. | PASS TEST |
| Production secrets outside Git | No production datasource password is configured in the project; credentials are intended to be supplied by the server environment. | Durable server secret source was not available for inspection. | PARTIAL |
| Secure cookie / HTTPS | Production WAR inspection confirmed the `Secure` setting; `HttpOnly` is configured in `web.xml`. | HTTPS termination and browser cookie behavior on a durable target were not verified. | PARTIAL |

## Step 9 delivery readiness

| Status | Delivery item | Evidence / next action |
|---|---|---|
| [x] | Final source audit and explanation update | Current files and the two provided PDFs were compared; the R1–R12 matrix and honest limits are recorded above and in the README. |
| [x] | README PDF | `output/pdf/README.pdf` generated, rendered and visually inspected. |
| [ ] | Clean final commit and tag `final-submission` | The existing index/worktree already contained unrelated-to-this-turn staged/dirty project work. Review and commit the final intended files first; tag only that verified commit. No tag has been made. |
| [ ] | LMS upload | Upload the final tag’s WAR and README PDF with repository URL after the final commit/tag. No LMS upload has been performed. |
| [ ] | Viva booking and rehearsal | Reserve the slot using the course process and rehearse the main flow, one service method, the overlap/concurrency rule, two what-if questions and REST authorization. AI assistance is not allowed during the viva. |

## Backup and deployment notes

- `mvn -Pprod clean package` builds the production-profile artifact; it does not configure WildFly, PostgreSQL, secrets or TLS.
- The production WildFly JDBC driver is external to the WAR. The server must provide the PostgreSQL driver and `ClinicDS` JNDI datasource.
- `prod` must remain on Hibernate `validate`; schema creation/update belongs to development or a controlled migration process, never automatic production startup.
- Keep production database credentials outside the repository and out of command history/logs.
- Before release, rehearse a PostgreSQL backup and restore using the target environment’s authorized credentials and document the commands and evidence here.
