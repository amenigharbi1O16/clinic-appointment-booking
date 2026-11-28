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
| `POST /api/appointments` | Anonymous patient or active `RECEPTION` session. `DOCTOR` is forbidden. Requires the same session cookie and CSRF header described below. | `Content-Type: application/json`; body shown in “Booking JSON”. Patient name required, email/phone optional. | `201 Created`; `AppointmentResponseDto` receipt and `Location: /api/appointments/{code}`. | `400` invalid fields/date/time or past start; `403` wrong role or CSRF; `404` missing doctor; `409` outside availability, overlap, or lock timeout; `500` unexpected failure. |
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

Dates and times are clinic-local (`Africa/Tunis`). IDs must be positive integers. `date` must use `YYYY-MM-DD`, and `start` must use `HH:mm`; the date/time must describe a future appointment. Patient name is required and limited to 120 characters. Phone is optional and limited to 40 characters. Email is optional and limited to 254 characters; if supplied, it must have non-space text on both sides of `@` and a dot in its domain. The service calculates the end using the doctor's configured consultation duration, so clients cannot submit an arbitrary end time. The interval must fit a declared availability period and not overlap another booked appointment. A candidate slot can be taken between listing and submitting, so the booking service locks the doctor and checks overlap again; such a race returns `409`.

## Booking JSON

```json
{
  "doctorId": 3,
  "date": "2030-05-13",
  "start": "09:00",
  "patientName": "Patient Example",
  "patientPhone": "12345678",
  "patientEmail": "patient@example.test"
}
```

`doctorId`, `date`, `start`, and `patientName` are required. `patientPhone` and `patientEmail` are optional. The date in this example is illustrative; choose a future date with an open availability period. The response is a safe receipt:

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

## Implementation and verification limits

`DoctorResource`, `AppointmentResource`, `AuthResource`, and `CsrfResource` define the HTTP boundary. `AuthResource` reuses `AuthService` and the shared `StaffSessions` helper used by `LoginServlet`; it does not create a separate password/session system. `RestSecurityFilter` transfers an active servlet-session `Actor` into JAX-RS `SecurityContext`; the schedule route requires that actor, and an optional reception actor on a public booking is passed through so the shared service can enforce the role and record `bookedBy`. `AppointmentService.scheduleFor()` checks role and doctor ownership again. `ApiExceptionMapper` translates expected failures, and `CsrfFilter` protects unsafe methods for both Web and REST.

`ApiExceptionMapper` checks known causes inside container wrappers such as `EJBException`; this preserves expected business statuses (for example, 404 for a missing doctor) instead of turning every wrapped service failure into 500. `ApiExceptionMapperTest` covers this case. `RestApiHttpIntegrationTest` runs the resource routes through a local Jersey/Grizzly HTTP server with injected service doubles. It verifies routes, JSON DTOs, request validation, status mapping, and delegation. `AuthResourceTest` verifies shared login/session setup, safe response fields and logout invalidation; `AppointmentResourceTest` verifies that a reception identity reaches the shared booking service; `RestSecurityFilterTest` checks session-to-JAX-RS identity handling; `CsrfFilterTest` checks the token boundary. `PostgreSqlSchemaIntegrationTest` is opt-in with `CLINIC_PG_URL`; it validates the hand-applied PostgreSQL schema and executes real JPA/JPQL repository queries.

On 27 November 2026, the rebuilt `dev` WAR (`ExampleDS` H2) deployed to WildFly 42.0.0.Final under JDK 25 passed 58 automated HTTP/REST runtime checks with zero exceptions in `server.log`: `GET /api/doctors`, unauthenticated `401` on `/api/doctors/{id}/schedule`, `GET /api/csrf`, valid `DOCTOR` and `RECEPTION` `POST /api/auth/login` (`200` + rotated `csrfToken`), own schedule `200`, cross-doctor IDOR `403` on `/api/doctors/2/schedule`, `POST /api/appointments` (`201` + 20-char code), duplicate overlap `409`, `DELETE /api/appointments/{code}` (`204`), `POST /api/auth/logout` (`204`), plus full public/Doctor/Reception Web portal verification (including `/reception/book`, availability edits, and masked cancellation lookups). In the current WildFly 42 setup, neither the PostgreSQL module nor `ClinicDS` is configured and PostgreSQL credentials are unavailable, so `prod` WAR PostgreSQL runtime behavior remains unverified here (an earlier isolated `prod` smoke on 26 November verified bootstrap without a valid staff account). TLS/HTTPS, durable target deployment, and live Chrome interactive browsing also remain outside local automation. For the complete Web and REST trace, see [docs/request-path.md](request-path.md) and [docs/architecture.md](architecture.md).
