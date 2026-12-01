# REST / JSON API

The API is mounted at `/api` by `RestApplication`. In the deployed WAR, prefix the routes with the WAR context, for example `/clinic-booking/api/doctors`. Resources convert to small DTOs and delegate business rules to the same services used by the Servlet/JSP application; they do not read or write JPA entities directly.

## Routes

| Method and route | Access | Success | Purpose |
|---|---|---:|---|
| `GET /api/doctors` | Public | `200` | Lists active doctors with public fields only. |
| `GET /api/doctors/{id}` | Public | `200` | Returns one active doctor; missing/inactive doctor gives `404`. |
| `GET /api/doctors/{id}/slots?date=YYYY-MM-DD` | Public | `200` | Lists future, unbooked candidate intervals for one local clinic date. |
| `POST /api/appointments` | Public patient; active reception session is optional | `201` | Books via `AppointmentService.book`; response includes a cancellation code and `Location`. Reception bookings retain the reception actor; a doctor account cannot book through this endpoint. |
| `DELETE /api/appointments/{code}` | Anyone holding the session CSRF token and the cancellation code | `204` | Cancels through `AppointmentService.cancel`; the service enforces the one-hour deadline. |
| `GET /api/doctors/{id}/schedule?date=YYYY-MM-DD` | Signed-in active doctor/reception | `200` | Returns a staff schedule through `AppointmentService.scheduleFor`; doctors can see only their own schedule, reception can select an active doctor. |
| `GET /api/csrf` | Public | `200` | Starts/reuses an HTTP session and returns its CSRF token for JSON writes. |
| `POST /api/auth/login` | Public; requires the anonymous session's CSRF token | `200` | Reuses `AuthService`, rotates the session ID and CSRF token, then returns safe staff fields. |
| `POST /api/auth/logout` | Signed-in staff; requires the same session cookie and current CSRF token | `204` | Invalidates the existing server session, using the same logout helper as the Web application. |

## Detailed endpoint contract

All paths below are relative to the WAR context, such as `/clinic-booking`. Responses use JSON unless the success status is `204`. Date and time values use the clinic's local timezone (`Africa/Tunis`); the API does not accept a timezone offset.

| Method and URL | Authentication / role | Parameters or body | Success response | Expected error statuses |
|---|---|---|---|---|
| `GET /api/doctors` | Public | None | `200`; JSON array of `DoctorDto` objects: `id`, `name`, `specialty`, `consultationDurationMinutes`. Empty array if no active doctors. | `500` for an unexpected server failure. |
| `GET /api/doctors/{id}` | Public | Path `id`: positive integer. | `200`; one `DoctorDto`. | `400` invalid ID; `404` missing/inactive doctor; `500` unexpected failure. |
| `GET /api/doctors/{id}/slots?date=YYYY-MM-DD` | Public | Positive path `id`; required ISO `date`. | `200`; array of open `SlotDto`: doctor id/name, start/end, duration, `available`. | `400` invalid ID/date; `404` missing/inactive doctor; `500` unexpected failure. |
| `POST /api/appointments` | Anonymous patient or active `RECEPTION` session. `DOCTOR` is forbidden. Requires the same session cookie and CSRF header described below. | `Content-Type: application/json`; body shown in “Booking JSON”. Patient name, phone (`<= 40` chars), and Gmail address (`fullname@gmail.com`) are all required. | `201 Created`; `AppointmentResponseDto` receipt and `Location: /api/appointments/{code}`. | `400` invalid fields/date/time, non-Gmail email, or past start; `403` wrong role or CSRF; `404` missing doctor; `409` outside availability, overlap, or lock timeout; `500` unexpected failure. |
| `DELETE /api/appointments/{code}` | Patient/public caller with the cancellation code plus a CSRF token tied to the same session. | Path `code`; no body. | `204 No Content`; empty response body. | `403` missing/invalid CSRF; `404` blank/unknown code; `409` cancellation window closed or already rescheduled; `500` unexpected failure. Repeating a completed cancellation is an idempotent `204`. |
| `GET /api/doctors/{id}/schedule?date=YYYY-MM-DD` | Active signed-in `DOCTOR` or `RECEPTION`. A doctor may request only their own id; reception may select any active doctor. | Positive path `id`; required ISO `date`. | `200`; array of authorized `ScheduleItemDto` values, including patient contact data for staff use. | `400` invalid ID/date; `401` no active staff session; `403` wrong role or doctor ownership; `404` missing doctor/profile; `500` unexpected failure. |
| `GET /api/csrf` | Public; creates/reuses a session. | None. Keep the returned session cookie. | `200`; `{"token":"..."}` and session cookie. | `500` unexpected failure. |
| `POST /api/auth/login` | Public staff login; request must carry the cookie and token from `GET /api/csrf`. | JSON `{ "email": "...", "password": "..." }`; both fields are required. | `200`; safe `StaffSessionDto` (`userId`, `email`, `fullName`, `role`, rotated `csrfToken`) plus the session cookie. | `400` missing/invalid fields; `401` generic invalid/inactive credentials; `403` missing/invalid CSRF; `500` unexpected failure. |
| `POST /api/auth/logout` | Active staff session; keep the cookie and use the rotated token returned by login. | No body; `X-CSRF-Token` header required. | `204 No Content`; the server invalidates the session. | `401` no staff actor; `403` missing/invalid CSRF; `500` unexpected failure. |

Examples of successful read responses:

```json
{"id":1,"name":"Dr Example","specialty":"Cardiology","consultationDurationMinutes":30}
```

```json
{"doctorId":1,"doctorName":"Dr Example","start":"2026-11-27T09:00","end":"2026-11-27T09:30","consultationDurationMinutes":30,"available":true}
```

Schedule entries are staff-only and include `appointmentId`, `doctorId`, `doctorName`, `start`, `end`, `patientName`, `patientPhone`, `patientEmail`, `status` (`BOOKED`, `RECEPTION_ACTION_REQUIRED`, `RESCHEDULED`, or `CANCELLED`), and `receptionActionRequired`. Only `BOOKED` appointments occupy active calendar slots (`GET /api/doctors/{id}/slots` ignores `CANCELLED`, `RESCHEDULED`, and `RECEPTION_ACTION_REQUIRED` records).

Dates and times are clinic-local (`Africa/Tunis`). IDs must be positive integers. `date` must use `YYYY-MM-DD`, and `start` must use `HH:mm`; the date/time must describe a future appointment. Patient name is required and limited to 120 characters. Patient phone is required (non-blank, max 40 characters). Patient email is required (max 254 characters), trimmed/lowercased, and validated against `^[A-Za-z0-9._-]+@gmail\.com$`. The service calculates the end using the doctor's configured consultation duration, so clients cannot submit an arbitrary end time. The interval must fit a declared availability period and not overlap another booked appointment. A candidate slot can be taken between listing and submitting, so the booking service locks the doctor and checks overlap again; such a race returns `409`.

## Booking JSON

```json
{
  "doctorId": 3,
  "date": "2030-05-13",
  "start": "09:00",
  "patientName": "Patient Example",
  "patientPhone": "+216 20 123 456",
  "patientEmail": "patient.example@gmail.com"
}
```

`doctorId`, `date`, `start`, `patientName`, `patientPhone`, and `patientEmail` (`@gmail.com`) are all required. The date in this example is illustrative; choose a future date with an open availability period. The response is a safe receipt:

```json
{
  "code": "generated-secret-code",
  "doctorName": "Dr Example",
  "date": "2030-05-13",
  "start": "09:00",
  "end": "09:30",
  "status": "BOOKED"
}
```

Save the cancellation code: a patient has no account, and the code is the proof used to request cancellation. The API never returns an `Appointment` JPA entity.

## CSRF for JSON writes

1. Make `GET /api/csrf` with a cookie-aware HTTP client and retain the returned session cookie and `token` value.
2. Send that same cookie and `X-CSRF-Token: <token>` header with login and every other `POST`, `PUT`, `PATCH`, or `DELETE` request.
3. Successful login rotates both the session identifier and the CSRF token. Store the new cookie and the `csrfToken` in `StaffSessionDto` for later requests.
4. A missing or mismatched token returns `403` with a JSON error body. A read-only `GET` does not require the token.

The token is tied to the server-side session. A token from a different session cannot authorize the request. The Web forms use the same session token in their hidden `_csrf` parameter.

## Error response and status mapping

All mapped API errors use this envelope; unexpected exceptions receive a generic message and no stack trace:

```json
{
  "status": 409,
  "error": "CONFLICT",
  "message": "This appointment time was just taken. Please choose another slot.",
  "fieldErrors": {}
}
```

| HTTP status | Meaning in this application |
|---:|---|
| `400` | Invalid path/query/body value, malformed date/time, a past booking start, or an invalid interval; field validation may populate `fieldErrors`. |
| `401` | Login credentials are invalid/inactive, logout has no staff actor, or protected schedule is requested without a valid active staff session. |
| `403` | Authenticated actor has the wrong role/ownership, or CSRF token is missing/invalid. |
| `404` | Doctor, appointment, or other requested resource does not exist. |
| `409` | Booking overlap/outside availability, changed availability, already rescheduled appointment, closed cancellation window, duplicate account, or lock timeout. |
| `500` | Unexpected failure; response deliberately hides exception details. |

## Reproducible PowerShell / curl verification examples

Replace `https://127.0.0.1:8443/clinic-booking` if deployed elsewhere (`-k` accepts WildFly's local self-signed keystore certificate; omit `-k` when a trusted TLS certificate is installed):

```powershell
# 1. Public doctors list (200) and unauthenticated schedule rejection (401)
curl.exe -k -sS https://127.0.0.1:8443/clinic-booking/api/doctors
curl.exe -k -sS -i "https://127.0.0.1:8443/clinic-booking/api/doctors/1/schedule?date=2030-05-13"

# 2. Acquire session cookie + CSRF token
$cookieJar = "$env:TEMP\clinic-cookies.txt"
$csrf = (curl.exe -k -sS -c $cookieJar -b $cookieJar https://127.0.0.1:8443/clinic-booking/api/csrf | ConvertFrom-Json).token

# 3. Staff login (returns rotated csrfToken in JSON + updated session cookie)
# Send {"email":"...","password":"..."} from an interactive prompt/variable (never commit real passwords)
# POST /api/auth/login with X-CSRF-Token: $csrf

# 4. Book appointment (201) -> duplicate slot (409) -> cancel (204) -> logout (204)
# See runnable VS Code REST Client samples in http/clinic.http.
```

## Implementation and verification limits

`DoctorResource`, `AppointmentResource`, `AuthResource`, and `CsrfResource` define the HTTP boundary. `AuthResource` reuses `AuthService` and the shared `StaffSessions` helper used by `LoginServlet`; it does not create a separate password/session system. `RestSecurityFilter` transfers an active servlet-session `Actor` into JAX-RS `SecurityContext`; the schedule route requires that actor, and an optional reception actor on a public booking is passed through so the shared service can enforce the role and record `bookedBy`. `AppointmentService.scheduleFor()` checks role and doctor ownership again. `ApiExceptionMapper` translates expected failures, and `CsrfFilter` protects unsafe methods for both Web and REST.

`ApiExceptionMapper` checks known causes inside container wrappers such as `EJBException`; this preserves expected business statuses (for example, 404 for a missing doctor) instead of turning every wrapped service failure into 500. `ApiExceptionMapperTest` covers this case. `RestApiHttpIntegrationTest` runs the resource routes through a local Jersey/Grizzly HTTP server with injected service doubles. It verifies routes, JSON DTOs, request validation, status mapping, and delegation. `AuthResourceTest` verifies shared login/session setup, safe response fields and logout invalidation; `AppointmentResourceTest` verifies that a reception identity reaches the shared booking service; `RestSecurityFilterTest` checks session-to-JAX-RS identity handling; `CsrfFilterTest` checks the token boundary. `PostgreSqlSchemaIntegrationTest` and `PostgreSqlConcurrentBookingTest` are opt-in with `CLINIC_PG_URL`; they validate the PostgreSQL schema, run JPA/JPQL queries, and test concurrent locking against PostgreSQL.

On 1 December 2026, the rebuilt `-Pprod` WAR deployed on WildFly `42.0.0.Final` (`ClinicDS` -> PostgreSQL `17.9` `clinic_booking`, HTTPS port `8443`) passed live REST checks with zero errors in `server.log`: `GET /api/doctors` (`200` returning id `9` `ahmed bannour` in Cardiology and id `10` `mohamed bannour` in Dermatology), `GET /api/doctors/9` (`200`), `GET /api/doctors/9/slots?date=2026-12-02` (`200` returning open slots), `GET /api/doctors/999` (`404 NOT_FOUND`), `GET /api/doctors/abc` (`400 BAD_REQUEST`), `GET /api/doctors/9/schedule?date=2026-12-02` (`401 UNAUTHORIZED`), `GET /api/csrf` (`200` + `Secure; HttpOnly` `JSESSIONID`), `POST /api/auth/login` without CSRF (`403 FORBIDDEN`), `POST /api/auth/login` missing fields (`400 VALIDATION_ERROR`) and wrong credentials (`401 UNAUTHORIZED`), `POST /api/appointments` missing required `patientPhone`/`patientEmail` (`400 VALIDATION_ERROR`), `POST /api/appointments` non-Gmail `patientEmail` (`400 VALIDATION_ERROR`), `POST /api/appointments` unknown doctor `999` with valid contact (`404 NOT_FOUND`, confirming the `hibernate.connection.handling_mode` JTA lock fix), full `POST /api/appointments` booking (`201 Created` + `Location` + safe `AppointmentResponseDto`) -> immediate duplicate overlap (`409 CONFLICT`) -> `DELETE /api/appointments/{code}` (`204 No Content`, idempotent `204` on repeat, slot released cleanly), `DELETE /api/appointments/UNKNOWN0000000000000` (`404 NOT_FOUND`), and unauthenticated `POST /api/auth/logout` (`401 UNAUTHORIZED`). Authenticated `POST /api/auth/login` -> `GET /api/doctors/{id}/schedule` (`200` and cross-doctor IDOR `403`) -> `POST /api/auth/logout` (`204`) are verified by `RestApiHttpIntegrationTest`, `AuthResourceTest`, `AppointmentServiceTest`, and earlier WildFly `dev` checks, and require operator execution with live `clinic_booking` staff credentials on `-Pprod`. For the complete Web and REST trace, see [request-path.md](request-path.md) and [design-note.md](design-note.md).
