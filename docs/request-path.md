# Clinic Appointment Booking — End-to-End Request Paths

Every HTTP request passes through the ordered filter chain declared in `src/main/webapp/WEB-INF/web.xml`:

```text
HTTP Request
   │
   ├─► 1. EncodingFilter     (/*) ──► Enforces UTF-8 request & response encoding
   ├─► 2. SecurityFilter     (/*) ──► Revalidates Actor via UserService.isActiveActor(),
   │                                  normalizes servletPath+pathInfo (blocking matrix params),
   │                                  enforces /doctor/* -> DOCTOR and /reception/* -> RECEPTION
   └─► 3. CsrfFilter         (/*) ──► Validates _csrf (Web) or X-CSRF-Token (REST) on
                                      POST, PUT, PATCH, DELETE using CsrfTokens (MessageDigest.isEqual)
```

For JAX-RS `/api/*` requests, `RestSecurityFilter` (`@Priority(AUTHENTICATION)`) additionally bridges the active HTTP session `Actor` into JAX-RS `SecurityContext` (`ActorPrincipal`), and `ApiExceptionMapper` maps exceptions to `ErrorResponseDto` JSON.

---

## 1. Web Request Paths (Servlets + JSP)

| Area | URL Pattern(s) | Servlet | Security Gate | Primary Service Calls | Rendering / Redirect |
|---|---|---|---|---|---|
| Public Home | `""`, `/home` | `HomeServlet` | Public | `DoctorService.findPublicSpecialties`, `findPublicSpecialtyCards`, `findPublicDoctors` | `/WEB-INF/views/home.jsp` |
| Specialties | `/specialties` | `SpecialtyListServlet` | Public | `DoctorService.findPublicSpecialtyCards` | `/WEB-INF/views/specialties.jsp` |
| Doctors Directory | `/doctors` | `DoctorListServlet` | Public | `SlotService.findDirectoryDoctors`, `DoctorService.findPublicSpecialties` | `/WEB-INF/views/doctors.jsp` |
| Doctor Public Profile | `/doctor-profile?id=&date=` | `DoctorProfileServlet` | Public | `DoctorService.findPublicDoctor`, `SlotService.findSlotBoard`, `ClinicDates.upcomingDays` | `/WEB-INF/views/doctor-profile.jsp` |
| Available Slots | `/slots?doctorId=&date=` | `SlotListServlet` | Public | `DoctorService.findPublicDoctors`, `SlotService.findSlotBoard`, `ClinicDates.upcomingDays` | `/WEB-INF/views/slots.jsp` |
| Booking Flow | `/book`, `/book/done` | `BookingServlet`, `BookingDoneServlet` | Public or `RECEPTION` (`DOCTOR` rejected `403`); CSRF on `POST` | `Forms.requiredPhone`/`requiredGmail` (`InputValidation`), `BookingDraft`, `AppointmentService.book` (`PESSIMISTIC_WRITE`) | `GET`: `book.jsp`; `POST`: PRG `302` `/book/done` -> `book-done.jsp` |
| Patient Cancellation | `/cancel`, `/cancel/done` | `CancelServlet`, `CancelDoneServlet` | Public with 20-char `code`; CSRF on `POST` | `AppointmentService.lookupForCancellation` (`GET ?code=`), `AppointmentService.cancel` (`POST >= 1h`, rejects passed bookings) | `GET`: `cancel.jsp` (masked preview); `POST`: PRG `302` `/cancel/done` -> `cancel-done.jsp` |
| Staff Authentication | `/login`, `/logout` | `LoginServlet`, `LogoutServlet` | Public; CSRF on `POST` | `AuthService.authenticate` (BCrypt), `StaffSessions.establish` (rotates `JSESSIONID` + CSRF), `StaffSessions.invalidate` | Bad `POST /login` -> `401` `login.jsp`; `DOCTOR` -> `302 /doctor/dashboard`; `RECEPTION` -> `302 /reception/home`; `POST /logout` -> `302 /login` |
| Doctor Dashboard | `/doctor/dashboard` | `DoctorDashboardServlet` | `SecurityFilter(DOCTOR)` + `AuthorizationService` | `DoctorService.findOwnProfile`, `AppointmentService.doctorDashboard`, `dailyTimeline`, `SlotService.findOpenSlots` | `/WEB-INF/views/doctor/dashboard.jsp` |
| Doctor Own Profile | `/doctor/profile` | `DoctorOwnProfileServlet` | `SecurityFilter(DOCTOR)` + `requireDoctorSelection` (`403` on foreign `doctorId`) | `DoctorService.findOwnProfile(actor, optionalDoctorId)` | `/WEB-INF/views/doctor/profile.jsp` |
| Doctor Availability | `/doctor/availability` | `AvailabilityServlet` | `SecurityFilter(DOCTOR)` + `requireDoctorSelection` | `AvailabilityService.periodsFor`, `upcomingPeriodsFor`, `addPeriod`, `updatePeriod`, `removePeriod` | `GET`/error: `doctor/availability.jsp`; `POST`: PRG `302 /doctor/availability?date=...` |
| Doctor Schedule | `/doctor/schedule` | `ScheduleServlet` | `SecurityFilter(DOCTOR)` + `requireDoctorSelection` | `AppointmentService.dailyTimeline`, `scheduleFor`, `AvailabilityService.periodsFor`, `SlotService.findOpenSlots` | `/WEB-INF/views/doctor/schedule.jsp` |
| Doctor Appointments | `/doctor/appointments` | `DoctorAppointmentsServlet` | `SecurityFilter(DOCTOR)` + `requireDoctorSelection` | `DoctorService.findOwnProfile`, `AppointmentService.doctorAppointments` (JPA Criteria) | `/WEB-INF/views/doctor/appointments.jsp` |
| Staff Appointment Detail | `/doctor/appointment?id=`, `/reception/appointment?id=` | `StaffAppointmentDetailServlet` | `SecurityFilter(DOCTOR/RECEPTION)` + `requireDoctorOwnerOrReception` | `AppointmentService.getAppointmentDetail` (clears cancellation `code` for `DOCTOR`; flags `passed` bookings to hide actions) | `/WEB-INF/views/staff/appointment-detail.jsp` |
| Reception Dashboard | `/reception/home` | `ReceptionHomeServlet` | `SecurityFilter(RECEPTION)` | `AppointmentService.receptionDashboard`, `receptionFollowUps`, `receptionAppointments`, `UserService.listStaff` | `/WEB-INF/views/reception/home.jsp` |
| Reception Appointments | `/reception/appointments` | `ReceptionAppointmentsServlet` | `SecurityFilter(RECEPTION)` | `DoctorService.findAllDoctorsForReception`, `AppointmentService.receptionAppointments` (`reschedulableById` excludes passed rows) | `/WEB-INF/views/reception/appointments.jsp` |
| Reception Desk Booking | `/reception/book` | `ReceptionBookingServlet` | `SecurityFilter(RECEPTION)` + CSRF on `POST` | `BookingDraft`, `Forms.requiredPhone`/`requiredGmail`, `DoctorService.findPublicDoctors`, `SlotService.findSlotBoard`, `AppointmentService.book` | `GET`: `reception/book.jsp` (5-step wizard); `POST`: PRG `302 /reception/book?done=true` |
| Reception Reschedule | `/reception/reschedule` | `ReceptionRescheduleServlet` | `SecurityFilter(RECEPTION)` + CSRF on `POST` | `AppointmentService.getAppointmentDetail`, `SlotService.findOpenSlots`, `AppointmentService.rescheduleForReception` (rejects passed bookings) | `GET`: `reception/reschedule.jsp`; `POST`: PRG `302 /reception/appointment?id=<newId>` |
| Reception Cancel | `/reception/cancel` | `CancelServlet` | `SecurityFilter(RECEPTION)` + CSRF on `POST` | `AppointmentService.cancelForReception` (rejects passed bookings; hides button when passed) | PRG `302` -> `/reception/home` or `/reception/appointments` |
| Reception Doctors | `/reception/doctors` | `ReceptionDoctorsServlet` | `SecurityFilter(RECEPTION)` | `DoctorService.findAllDoctorsForReception`, `SlotService.findOpenSlots`, `AppointmentService`, `AvailabilityService` | `/WEB-INF/views/reception/doctors.jsp` |
| Reception Availability & Schedule | `/reception/availability`, `/reception/schedule` | `AvailabilityServlet`, `ScheduleServlet` | `SecurityFilter(RECEPTION)` | `DoctorService.findAllDoctorsForReception`, `AvailabilityService`, `AppointmentService`, `SlotService` | `doctor/availability.jsp`, `doctor/schedule.jsp` (with reception sidebar & doctor dropdown) |
| Reception Staff Accounts | `/reception/users` | `UserAdminServlet` | `SecurityFilter(RECEPTION)` + CSRF on `POST` | `Forms.requiredGmail`/`requiredPassword` (`InputValidation`), `UserService` (`listStaff`, `createDoctor`, `createReceptionist`, `updateStaff`, `setActive`) | `GET`/error: `reception/users.jsp`; `POST`: PRG `302 /reception/users` |
| Health Probe | `/ping` | `PingServlet` | Public | None | `200 text/plain` (`pong`) |

---

## 2. Example Flow Trace: Patient Booking & Cancellation

```text
1. GET /slots?doctorId=1&date=2026-12-01
   SlotListServlet -> SlotService.findOpenSlots(1, 2026-12-01)
     -> AvailabilitySlotRepository.findByDoctorAndInterval
     -> AppointmentRepository.findActiveByDoctorAndDay
     -> Subtracts booked intervals & past slots using ClinicConfig.now()
     -> Renders slots.jsp

2. GET /book?doctorId=1&start=2026-12-01T09:00
   BookingServlet -> BookingDraft.selectSlot(...) + CsrfTokens.ensureToken(request)
     -> Renders book.jsp with hidden _csrf, doctorId, startTime

3. POST /book (_csrf, doctorId=1, startTime=2026-12-01T09:00, patientName, patientPhone, patientEmail)
   EncodingFilter -> SecurityFilter -> CsrfFilter (validates _csrf via MessageDigest.isEqual)
   BookingServlet -> AppointmentService.book(actorOrNull, AppointmentRequest) [@Transactional]
     -> TimeRange check + active doctor PESSIMISTIC_WRITE lock (5000ms)
     -> AvailabilitySlotRepository.findByDoctorAndInterval(...) + containsAlignedSlot(...)
     -> AppointmentRepository.countOverlapping(...)
     -> CodeGenerator.nextCode() (20-char SecureRandom code)
     -> AppointmentRepository.save(...)
   BookingServlet clears BookingDraft, puts BookingConfirmation in Flash -> 302 /book/done

4. GET /book/done
   BookingDoneServlet consumes Flash confirmation -> renders book-done.jsp (<c:out> code)

5. POST /cancel (_csrf, code)
   CancelServlet -> AppointmentService.cancel(code) [@Transactional]
     -> Verifies now <= startTime - 1 hour (else 409 CancellationWindowClosedException)
     -> Sets status=CANCELLED, receptionActionRequired=false
     -> 302 /cancel/done
```

---

## 3. REST Request Paths (`/api/*`)

| Method & Path | JAX-RS Resource | Security | Service Delegation | Status Codes |
|---|---|---|---|---|
| `GET /api/csrf` | `CsrfResource.getToken` | Public (creates/reuses session) | `CsrfTokens.ensureToken` | `200` `CsrfTokenDto` |
| `POST /api/auth/login` | `AuthResource.login` | CSRF (`X-CSRF-Token`) | `AuthService.authenticate` + `StaffSessions.establish` | `200` `StaffSessionDto`, `400`, `401`, `403` |
| `POST /api/auth/logout` | `AuthResource.logout` | `RestSecurityFilter` actor + CSRF | `StaffSessions.invalidate` | `204`, `401`, `403` |
| `GET /api/doctors` | `DoctorResource.listDoctors` | Public | `DoctorService.findPublicDoctors` | `200` `List<DoctorDto>` |
| `GET /api/doctors/{id}` | `DoctorResource.getDoctor` | Public | `DoctorService.findPublicDoctor` | `200` `DoctorDto`, `400`, `404` |
| `GET /api/doctors/{id}/slots?date=` | `DoctorResource.getSlots` | Public | `SlotService.findOpenSlots` | `200` `List<SlotDto>`, `400`, `404` |
| `GET /api/doctors/{id}/schedule?date=` | `DoctorResource.getSchedule` | `RestSecurityFilter` + `AuthorizationService` (ownership checked) | `AppointmentService.scheduleFor` | `200` `List<ScheduleItemDto>`, `400`, `401`, `403`, `404` |
| `POST /api/appointments` | `AppointmentResource.create` | Optional `RECEPTION` actor (`DOCTOR` denied `403`) + CSRF | `AppointmentService.book` | `201` `AppointmentResponseDto` + `Location`, `400`, `403`, `404`, `409` |
| `DELETE /api/appointments/{code}` | `AppointmentResource.delete` | Public caller with cancellation `code` + CSRF | `AppointmentService.cancel` | `204`, `403`, `404`, `409` |

---

## 4. Exception Translation Across Layers

`BusinessException` carries `@ApplicationException(rollback = true)` so container EJB proxies (such as `SlotService` and `DoctorService`) roll back on business failures cleanly. Both `WebErrors` (Web layer) and `ApiExceptionMapper` (REST layer) unwrap `EJBException` wrappers before translating exceptions:

| Exception Type | Web (`WebErrors`) | REST (`ApiExceptionMapper`) |
|---|---|---|
| `ApiValidationException` / `IllegalArgumentException` | `400 Bad Request` | `400 BAD_REQUEST` (+ `fieldErrors`) |
| `AuthenticationRequiredException` | `401 Unauthorized` | `401 UNAUTHORIZED` |
| `ForbiddenOperationException` | `403 Forbidden` | `403 FORBIDDEN` |
| `ResourceNotFoundException` | `404 Not Found` | `404 NOT_FOUND` |
| `OverlapException`, `OutsideAvailabilityException`, `AvailabilityConflictException`, `AppointmentConflictException`, `CancellationWindowClosedException`, `UserConflictException`, `LockTimeoutException`, `InvalidTimeRangeException` (REST 400 / Web 400 or 409) | `409` (or `400` for `InvalidTimeRangeException`) | `409 CONFLICT` (or `400` for `InvalidTimeRangeException`) |
| Unhandled `Exception` | `500` -> `/WEB-INF/views/error/500.jsp` (no stack trace) | `500` generic JSON error (no stack trace) |
