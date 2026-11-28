# Security Guide — Clinic Appointment Booking

This document maps security controls directly to the codebase. Security never relies on hiding a JSP button: the filter pipeline and business services enforce roles, ownership, CSRF tokens, and validation on every request.

## Identity and Session Lifecycle

| Control | Implementation | What It Protects |
|---|---|---|
| Verify email, active status & BCrypt password | `AuthService`, `PasswordHasher`, `UserRepository` | Staff sessions are created only after credential verification against BCrypt (`COST = 12`); plaintext passwords are never stored. |
| Rotate session ID on login | `LoginServlet` & `AuthResource` → `StaffSessions.establish()` → `request.changeSessionId()` | Web and REST logins share identical session ID rotation to prevent session fixation. |
| Minimal session identity | `Actor` stored in HTTP session | Holds only `userId`, email, and `Role`; never holds password hashes or entity graphs. |
| Revalidate active account on staff routes | `SecurityFilter` → `UserService.isActiveActor()` | A deactivated staff user cannot keep using a pre-existing session cookie. |
| Complete session invalidation on logout | `LogoutServlet` & `AuthResource` → `StaffSessions.invalidate()` | Removes `Actor`, `BookingDraft`, flash attributes, and CSRF token, and invalidates the HTTP session. |

## Roles, Path Normalization, and Ownership (IDOR Prevention)

| Route / Operation | Filter Gate | Service-Level Authority Check |
|---|---|---|
| `/doctor`, `/doctor/*` (`/doctor/dashboard`, `/doctor/profile`, `/doctor/availability`, `/doctor/schedule`, `/doctor/appointments`, `/doctor/appointment`) | `SecurityFilter` normalizes `servletPath + pathInfo` (strips matrix parameters such as `;jsessionid=...`) and requires role `DOCTOR`. | `DoctorService.findOwnProfile`, `AvailabilityService`, and `AppointmentService` resolve the doctor from `Actor.userId()`, reject any foreign `doctorId` (`403` via `requireDoctorSelection`), verify `requireDoctorOwnerOrReception` on appointment details, and hide the patient's cancellation `code` from `DOCTOR`. |
| `/reception`, `/reception/*` (`/reception/home`, `/reception/appointments`, `/reception/appointment`, `/reception/reschedule`, `/reception/book`, `/reception/doctors`, `/reception/availability`, `/reception/schedule`, `/reception/users`, `/reception/cancel`) | `SecurityFilter` requires role `RECEPTION`. | `AppointmentService`, `AvailabilityService`, `DoctorService.findAllDoctorsForReception`, and `UserService` enforce `AuthorizationService.requireRole`. |
| `/home`, `/doctors`, `/specialties`, `/doctor-profile`, `/slots`, `/book`, `/cancel` | Public patient flow. | Staff bookings pass an `Actor` (`DOCTOR` rejected `403`); anonymous patient bookings pass `null`; `GET /cancel?code=...` masks patient name (`A***`) and omits phone/email; patient cancellation requires the 20-character secret code and the `>= 1h` rule. |
| `GET /api/doctors/{id}/schedule` | `RestSecurityFilter` requires an active staff session and binds `ActorPrincipal` into JAX-RS `SecurityContext`. | `AppointmentService.scheduleFor` re-enforces role and doctor ownership (`403` if Doctor 1 requests Doctor 2's schedule). |
| `POST /api/appointments` | Public for patients; when a staff session is present, `RestSecurityFilter` forwards `Actor` to `AppointmentResource`. | `AppointmentService.book` allows anonymous patients or `RECEPTION` (recording `bookedBy`), and forbids `DOCTOR` (`403`). |
| `POST /api/auth/login`, `POST /api/auth/logout` | Login passes through `CsrfFilter`; `AuthResource` uses the servlet session. | `AuthService` remains the single authenticator; `StaffSessions` shares login rotation and logout invalidation with Servlets. |
| Public reads `GET /api/doctors`, `/api/doctors/{id}`, `/api/doctors/{id}/slots` | Exposed via `RestApplication` and `DoctorResource`. | Services return sanitized public DTOs (`DoctorDto`, `SlotDto`); JPA entities and staff account metadata are never serialized. |

Filters eliminate coarse routing exposure while services act as the authoritative security boundary. As an additional UI safeguard, `header.jspf`, `footer.jspf`, and `doctor/profile.jsp` remove all public patient links (`Home`, `Find a Doctor`, `Specialties`, `Cancel Appointment`, `Book an Appointment`, `Staff Login`) whenever a `DOCTOR` or `RECEPTION` session is signed in so portals remain cleanly isolated. Reception manages any active doctor; a doctor can only view or manage their own profile and appointments.

## CSRF Protection, Encoding, and Output Escaping

`web.xml` declares `EncodingFilter`, `SecurityFilter`, and `CsrfFilter` in strict order:

1. `EncodingFilter` enforces UTF-8 on request parameters and responses.
2. `SecurityFilter` validates active staff identity and URL role requirements.
3. `CsrfFilter` rejects state-changing methods (`POST`, `PUT`, `PATCH`, `DELETE`) when `_csrf` (Web forms) or `X-CSRF-Token` (REST calls) does not match the session secret.

`CsrfTokens` generates 32 random bytes using `SecureRandom`, URL-safe Base64 encodes them, compares values in constant time with `MessageDigest.isEqual`, and rotates the token upon login. Web forms submit hidden `_csrf` fields; JSON clients obtain a token via `GET /api/csrf`, retain the session cookie, transmit `X-CSRF-Token`, and adopt the rotated `csrfToken` returned by `POST /api/auth/login`. CSRF checks never substitute for role/ownership authorization. See [API Contract](api.md) and [End-to-End Request Paths](request-path.md).

All JSP views live under `/WEB-INF/views/` (blocked from direct browser access), contain zero `<% %>` scriptlets, and render dynamic values with `<c:out>` to prevent XSS.

## Session Configuration, Passwords, and Profiles

`web.xml` sets a 30-minute idle timeout and `<http-only>true</http-only>` (mitigating JavaScript `document.cookie` theft, though CSRF still handles cross-origin writes). Maven filters `<secure>`: `false` in `dev` for local HTTP, and `true` in `-Pprod` for HTTPS. Production deployment still requires real TLS termination at the target server/proxy. `SameSite` attributes, login throttling, and cancellation-lookup rate limiting remain future production enhancements.

Maven `dev` enables demo seeding and login hints (`clinic.seed.enabled=true`, `clinic.demo.visible=true`); `-Pprod` sets both to `false` so `DemoSettings` hides demo credentials on `login.jsp`. Real secrets and production credentials must never be committed to Git.

## Error Handling

`WebErrors` unwraps `EJBException` wrappers and maps domain exceptions to controlled HTTP statuses: `400` validation failure, `401` missing/invalid actor authentication, `403` role or IDOR denial, `404` missing resource, and `409` overlap, conflict, or lock timeout (`ApiExceptionMapper` mirrors these statuses as `ErrorResponseDto` JSON). Custom `WEB-INF/views/error/{403,404,500}.jsp` pages ensure unexpected failures display generic user messages while stack traces stay in server logs.

## Verified Security Scope and Open Items

- **Implemented in code:** `Actor` session isolation, `changeSessionId()` + CSRF rotation on login, complete logout invalidation, matrix-parameter normalization in `SecurityFilter`, active-account revalidation, service-layer role/ownership guards (with cancellation `code` suppressed for `DOCTOR`), strict post-login portal UI isolation, constant-time CSRF checks on mutations, UTF-8 encoding, `HttpOnly` cookies, `-Pprod` demo masking, hidden `/WEB-INF/views/` JSPs with zero scriptlets, and stack-trace-free HTML/JSON errors.
- **Automated unit & isolated HTTP tests:** `SecurityFilterTest`, `CsrfFilterTest`, `RestSecurityFilterTest`, `AuthorizationServiceTest`, `AuthServiceTest`, `UserServiceTest`, `PasswordHasherTest`, `WebErrorsTest`, `ApiExceptionMapperTest`, and `RestApiHttpIntegrationTest`.
- **Verified at runtime on WildFly 42 (`dev`, H2 `ExampleDS`, JDK 25) on 28 November 2026:** `69/69` HTTP/REST checks passed (`0` application errors across `22,235` `server.log` lines) plus headless Edge CDP desktop/mobile inspection (`1440x900`, `390x844`) covering anonymous redirects (`/doctor/dashboard`, `/reception/home`, `/reception/book`), matrix URL blocking (`/doctor/;jsessionid=evil/profile`), masked `/cancel?code=...` lookup, `JSESSIONID` + CSRF rotation for both `DOCTOR` and `RECEPTION`, zero public links inside staff portals, Web IDOR `403` blocks (`/doctor/profile?doctorId=2`, `/doctor/availability?doctorId=2`, `/doctor/schedule?doctorId=2`, `/doctor/appointments?doctorId=2`, `/doctor/appointment?id=<foreign>`), REST IDOR `403` (`GET /api/doctors/2/schedule`), missing cancellation code on `/doctor/appointment`, availability removal conflict flow (`RECEPTION_ACTION_REQUIRED` → `/reception/reschedule`), dedicated Doctor/Reception creation on `/reception/users`, `/reception/book`, `403` missing-CSRF rejection, and post-logout session invalidation.
- **Not verified locally (target environment required):** live interactive walkthrough in Google Chrome (`DevToolsActivePort` absent locally), `-Pprod` deployment on target WildFly + PostgreSQL/`ClinicDS` (driver module, `ClinicDS`, and PostgreSQL 17 credentials absent here), JDK 21 runtime comparison, and live TLS/HTTPS `Secure` cookie delivery.
