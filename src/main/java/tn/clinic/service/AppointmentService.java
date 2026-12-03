package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.transaction.Transactional;
import tn.clinic.domain.AppointmentDetail;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.domain.CancellationPreview;
import tn.clinic.domain.DailyTimelineItem;
import tn.clinic.domain.DoctorDashboardStats;
import tn.clinic.domain.ReceptionDashboardStats;
import tn.clinic.domain.ReceptionFollowUp;
import tn.clinic.domain.RescheduleResult;
import tn.clinic.domain.ScheduleEntry;
import tn.clinic.domain.TimeRange;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.Actor;
import tn.clinic.security.InputValidation;
import tn.clinic.service.exception.AppointmentConflictException;
import tn.clinic.service.exception.CancellationWindowClosedException;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.OverlapException;
import tn.clinic.service.exception.OutsideAvailabilityException;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Central transactional business service owning the complete appointment lifecycle:
 *   - Atomic public or Reception booking under a doctor-row {@code PESSIMISTIC_WRITE} lock
 *     ({@link AppointmentStatus#BOOKED})
 *   - Patient online self-cancellation up to 1 hour prior to start time
 *     ({@link AppointmentStatus#CANCELLED}) with idempotent repeat handling
 *   - Privacy-masked public cancellation and reschedule status preview
 *   - Reception direct cancellation (no 1-hour cutoff, guarded against started/passed visits) and
 *     atomic cross-doctor or same-doctor rescheduling ({@code BOOKED} /
 *     {@code RECEPTION_ACTION_REQUIRED} -> {@link AppointmentStatus#RESCHEDULED} on superseded row
 *     + new {@link AppointmentStatus#BOOKED} replacement linked via {@code rescheduledTo})
 *   - Active-only ({@code BOOKED}) daily schedules/timelines, Reception follow-up queues, detail
 *     views with IDOR/secret-code protection, and Doctor/Reception dashboard KPI aggregations
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean whose public methods run inside {@code @Transactional}
 *   JTA boundaries with automatic rollback on {@link tn.clinic.service.exception.BusinessException}
 *   ({@code @ApplicationException(rollback = true)}) and {@link RuntimeException}.
 *
 * Collaborators:
 *   - Repositories: {@link DoctorRepository} ({@code PESSIMISTIC_WRITE}),
 *     {@link AppointmentRepository} ({@code EntityManager.refresh}), {@link UserRepository},
 *     {@link tn.clinic.repository.AvailabilitySlotRepository}
 *   - Services & Security: {@link ClinicConfig}, {@link CodeGenerator}, {@link AuthorizationService},
 *     {@link Actor}, {@link InputValidation}
 *   - Models & Domain: {@link Appointment}, {@link AppointmentStatus}, {@link AvailabilitySlot},
 *     {@link Doctor}, {@link Role}, {@link User}, {@link AppointmentDetail},
 *     {@link AppointmentRequest}, {@link BookingConfirmation}, {@link CancellationPreview},
 *     {@link DailyTimelineItem}, {@link DoctorDashboardStats}, {@link ReceptionDashboardStats},
 *     {@link ReceptionFollowUp}, {@link RescheduleResult}, {@link ScheduleEntry}, {@link TimeRange}
 *   - Exceptions: {@link AppointmentConflictException}, {@link CancellationWindowClosedException},
 *     {@link ForbiddenOperationException}, {@link InvalidTimeRangeException},
 *     {@link OverlapException}, {@link OutsideAvailabilityException},
 *     {@link ResourceNotFoundException}, {@link tn.clinic.service.exception.LockTimeoutException}
 *   - Callers (Web / REST): {@link tn.clinic.web.servlet.BookingServlet},
 *     {@link tn.clinic.web.servlet.CancelServlet},
 *     {@link tn.clinic.web.servlet.DoctorAppointmentsServlet},
 *     {@link tn.clinic.web.servlet.DoctorDashboardServlet},
 *     {@link tn.clinic.web.servlet.ReceptionAppointmentsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionBookingServlet},
 *     {@link tn.clinic.web.servlet.ReceptionDoctorsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionHomeServlet},
 *     {@link tn.clinic.web.servlet.ReceptionRescheduleServlet},
 *     {@link tn.clinic.web.servlet.ScheduleServlet},
 *     {@link tn.clinic.web.servlet.StaffAppointmentDetailServlet},
 *     {@link tn.clinic.rest.AppointmentResource}, {@link tn.clinic.rest.DoctorResource}
 */
@ApplicationScoped
public class AppointmentService {

    @Inject
    private DoctorRepository doctorRepository;

    @Inject
    private AppointmentRepository appointmentRepository;

    @Inject
    private UserRepository userRepository;

    @Inject
    private tn.clinic.repository.AvailabilitySlotRepository availabilitySlotRepository;

    @Inject
    private ClinicConfig clinicConfig;

    @Inject
    private CodeGenerator codeGenerator;

    @Inject
    private AuthorizationService authorizationService;

    /**
     * Atomically reserves a future aligned consultation slot inside a {@code @Transactional}
     * boundary under a {@code PESSIMISTIC_WRITE} lock on the target doctor row:
     * validates patient inputs and future timing, verifies {@code actor} (anonymous {@code null}
     * or {@link Role#RECEPTION}), checks {@link AvailabilitySlot} alignment and active {@code BOOKED}
     * overlaps, and persists a {@code BOOKED} {@link Appointment} with a 20-character bearer code.
     * Any validation, lock, or conflict failure throws a {@code BusinessException} and rolls back JTA.
     *
     * @param actor authenticated Reception actor when booked by staff, or {@code null} for patient booking
     * @param request validated booking request containing doctor ID, start time, and patient details
     * @return immutable {@link BookingConfirmation} containing the generated cancellation secret
     */
    @Transactional
    public BookingConfirmation book(Actor actor, AppointmentRequest request) {
        // Validate non-null request, patient contact fields, and Gmail format
        validateRequest(request);
        LocalDateTime now = clinicConfig.now();
        // Reject past or immediate-now slot start times before locking any database row
        if (!request.startTime().isAfter(now)) {
            throw new InvalidTimeRangeException("Choose a start time in the future.");
        }
        // Only anonymous patients (null actor) or Reception staff may create appointments
        if (actor != null && actor.role() != Role.RECEPTION) {
            throw new ForbiddenOperationException();
        }

        try {
            // Acquire PESSIMISTIC_WRITE lock on target doctor to serialize concurrent bookings
            Doctor doctor = doctorRepository.findByIdForUpdate(
                    request.doctorId(), clinicConfig.doctorLockTimeoutMillis());
            // Reject missing or deactivated doctor profiles under lock
            if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
                throw new ResourceNotFoundException("Doctor");
            }

            // Compute consultation end time and guard against calendar overflow
            LocalDateTime endTime;
            try {
                endTime = request.startTime().plusMinutes(doctor.getConsultationMinutes());
            } catch (DateTimeException exception) {
                throw new InvalidTimeRangeException("The appointment time is outside the supported date range.");
            }
            // Enforce positive interval and single-calendar-day constraint
            TimeRange requested = checkedRange(request.startTime(), endTime);
            if (!request.startTime().toLocalDate().equals(endTime.toLocalDate())) {
                throw new InvalidTimeRangeException("Appointments cannot cross midnight.");
            }
            // Verify requested slot aligns exactly with the doctor's declared availability grid
            List<AvailabilitySlot> periods = availabilitySlotRepository.findByDoctorAndInterval(
                    doctor.getId(), requested.start(), requested.end());
            if (periods.stream().noneMatch(period -> containsAlignedSlot(
                    period, requested.start(), requested.end(), doctor.getConsultationMinutes()))) {
                throw new OutsideAvailabilityException();
            }
            // Reject booking if an active BOOKED appointment already overlaps [start, end)
            if (appointmentRepository.countOverlapping(
                    doctor.getId(), requested.start(), requested.end()) > 0) {
                throw new OverlapException();
            }

            // Attribute booking to the active Reception user when initiated from Reception portal
            User bookedBy = null;
            if (actor != null) {
                authorizationService.requireRole(actor, Role.RECEPTION);
                bookedBy = userRepository.findById(actor.userId());
                if (bookedBy == null || !bookedBy.isActive() || bookedBy.getRole() != Role.RECEPTION) {
                    throw new ForbiddenOperationException();
                }
            }

            // Generate collision-free bearer code and persist new BOOKED appointment
            String code = nextUnusedCode();
            Appointment appointment = new Appointment();
            appointment.setDoctor(doctor);
            appointment.setBookedBy(bookedBy);
            appointment.setCode(code);
            appointment.setStartTime(requested.start());
            appointment.setEndTime(requested.end());
            appointment.setPatientName(request.patientName().trim());
            appointment.setPatientPhone(request.patientPhone().trim());
            appointment.setPatientEmail(InputValidation.normalizeEmail(request.patientEmail()));
            appointment.setStatus(AppointmentStatus.BOOKED);
            appointment.setCreatedAt(now);
            appointment.setReceptionActionRequired(false);
            appointmentRepository.save(appointment);

            // Return booking confirmation DTO for confirmation screen or JSON response
            return new BookingConfirmation(
                    code,
                    doctor.getUser().getFullName(),
                    requested.start(),
                    requested.end(),
                    appointment.getPatientName());
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate JPA lock timeout into domain exception (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Cancels an appointment publicly using its high-entropy bearer code inside a
     * {@code @Transactional} boundary: acquires the doctor's {@code PESSIMISTIC_WRITE} lock,
     * calls {@code EntityManager.refresh} on the appointment, treats repeat cancellation as an
     * idempotent no-op, rejects {@code RESCHEDULED} codes, enforces the 1-hour patient cutoff, and
     * transitions {@code BOOKED}/{@code RECEPTION_ACTION_REQUIRED} -> {@code CANCELLED}.
     *
     * @param code bearer cancellation code
     * @throws ResourceNotFoundException when the code is blank or unknown
     * @throws AppointmentConflictException when the appointment is already rescheduled or non-cancellable
     * @throws CancellationWindowClosedException when clinic time is past {@code startTime - 1h}
     * @throws tn.clinic.service.exception.LockTimeoutException on doctor row lock timeout
     */
    @Transactional
    public void cancel(String code) {
        // Resolve appointment by bearer code (throws 404-mapped ResourceNotFoundException if absent)
        Appointment appointment = findByCode(code);
        try {
            // Lock owning doctor and refresh appointment state to serialize against reschedule/edits
            lockAppointmentDoctor(appointment);
            appointmentRepository.refresh(appointment);
            // Treat repeat cancellation on an already CANCELLED booking as an idempotent no-op
            if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                return;
            }
            // Reject obsolete codes belonging to superseded RESCHEDULED appointments
            if (appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
                throw new AppointmentConflictException(
                        "This appointment has already been rescheduled; please use the updated appointment code.");
            }
            // Ensure status is either BOOKED or RECEPTION_ACTION_REQUIRED before proceeding
            if (!isCancellableStatus(appointment.getStatus())) {
                throw new AppointmentConflictException("This appointment is not available for cancellation.");
            }
            // Enforce 1-hour online self-cancellation deadline relative to clinic time
            LocalDateTime cutoff = appointment.getStartTime().minusHours(1);
            if (clinicConfig.now().isAfter(cutoff)) {
                throw new CancellationWindowClosedException();
            }
            // Transition appointment to terminal CANCELLED status and clear conflict flag
            appointment.setStatus(AppointmentStatus.CANCELLED);
            appointment.setReceptionActionRequired(false);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate JPA lock failure into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Looks up an appointment by its bearer cancellation code inside a {@code @Transactional} read
     * context to render a privacy-safe public cancellation/status preview (masking patient name,
     * omitting phone/email PII, and describing cutoff, conflict, passed, or rescheduled status).
     *
     * @param code bearer cancellation code
     * @return privacy-masked {@link CancellationPreview}
     */
    @Transactional
    public CancellationPreview lookupForCancellation(String code) {
        // Look up appointment by trimmed public cancellation code
        Appointment appointment = findByCode(code);
        LocalDateTime now = clinicConfig.now();
        Doctor doctor = appointment.getDoctor();
        LocalDateTime cutoff = appointment.getStartTime().minusHours(1);
        AppointmentStatus status = appointment.getStatus();
        // Evaluate passed-appointment guard and 1-hour online cancellation eligibility
        boolean passed = !appointment.getStartTime().isAfter(now);
        boolean pastCutoff = now.isAfter(cutoff);
        boolean cancellable = isCancellableStatus(status) && !passed && !pastCutoff;

        // Build status-specific guidance message for the public cancellation confirmation page
        String rescheduledSummary = formatRescheduledSummary(appointment.getRescheduledTo());
        String cutoffMessage;
        if (status == AppointmentStatus.CANCELLED) {
            cutoffMessage = "This appointment has already been cancelled.";
        } else if (status == AppointmentStatus.RESCHEDULED) {
            cutoffMessage = rescheduledSummary != null
                    ? "This appointment has been rescheduled to " + rescheduledSummary + "."
                    : "This appointment has been rescheduled by reception.";
        } else if (passed) {
            cutoffMessage = "This appointment has already passed and can no longer be cancelled or rescheduled.";
        } else if (pastCutoff) {
            cutoffMessage = "Online cancellation closed 1 hour before start time; please contact reception.";
        } else if (status == AppointmentStatus.RECEPTION_ACTION_REQUIRED) {
            cutoffMessage = "Doctor availability changed for this time slot; reception can reschedule it, or you may cancel online until "
                    + cutoff.toLocalDate() + " at " + cutoff.toLocalTime().toString().substring(0, 5) + ".";
        } else {
            cutoffMessage = "Online cancellation is open until "
                    + cutoff.toLocalDate() + " at " + cutoff.toLocalTime().toString().substring(0, 5) + ".";
        }
        // Return masked preview DTO omitting patient phone and email
        return new CancellationPreview(
                appointment.getCode(),
                doctor.getUser().getFullName(),
                doctor.getSpecialty().getName(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                maskPatientName(appointment.getPatientName()),
                status,
                cancellable,
                cutoffMessage,
                rescheduledSummary);
    }

    /**
     * Cancels an upcoming {@code BOOKED} or {@code RECEPTION_ACTION_REQUIRED} appointment for
     * {@link Role#RECEPTION} inside a {@code @Transactional} boundary under the doctor's
     * {@code PESSIMISTIC_WRITE} lock + {@code EntityManager.refresh}. Unlike patient
     * self-cancellation, Reception bypasses the 1-hour cutoff but is blocked on already-started
     * or passed appointments ({@link #ensureAppointmentNotPassed}).
     *
     * @param actor authenticated Reception actor
     * @param code appointment bearer cancellation code
     */
    @Transactional
    public void cancelForReception(Actor actor, String code) {
        // Require RECEPTION role before resolving or locking any appointment
        authorizationService.requireRole(actor, Role.RECEPTION);
        Appointment appointment = findByCode(code);
        try {
            // Acquire doctor write lock and refresh appointment state before enforcing guards
            lockAppointmentDoctor(appointment);
            appointmentRepository.refresh(appointment);
            // Enforce passed-appointment guard: started or past visits cannot be cancelled
            ensureAppointmentNotPassed(appointment, clinicConfig.now(), "cancelled");
            // Return idempotently if already cancelled concurrently
            if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                return;
            }
            // Reject already-rescheduled appointments so replacement links remain consistent
            if (appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
                throw new AppointmentConflictException(
                        "This appointment has already been rescheduled and cannot be cancelled.");
            }
            // Reject any non-cancellable lifecycle state
            if (!isCancellableStatus(appointment.getStatus())) {
                throw new AppointmentConflictException("This appointment is not available for cancellation.");
            }
            // Transition appointment to CANCELLED and clear any pending reception follow-up flag
            appointment.setStatus(AppointmentStatus.CANCELLED);
            appointment.setReceptionActionRequired(false);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate JPA lock contention into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Atomically reschedules a future {@code BOOKED} or {@code RECEPTION_ACTION_REQUIRED}
     * appointment to a valid open slot (on the same or another active doctor) inside a
     * {@code @Transactional} boundary:
     *   1. Verifies {@link Role#RECEPTION}, active staff user, future target start time, and
     *      non-passed/non-terminal source appointment.
     *   2. Locks involved doctor rows in ascending ID order ({@code PESSIMISTIC_WRITE}) to avoid
     *      deadlocks and refreshes the source appointment ({@code EntityManager.refresh}).
     *   3. Validates target doctor activity, midnight boundary, and {@link AvailabilitySlot} alignment.
     *   4. Transitions source row to {@link AppointmentStatus#RESCHEDULED} ({@code flag = false})
     *      prior to overlap checking so moving a slot on the same doctor releases its old window.
     *   5. Persists a new {@link AppointmentStatus#BOOKED} replacement linked via
     *      {@code original.rescheduledTo} (any validation/overlap/lock error triggers JTA rollback).
     *
     * @param actor authenticated Reception actor
     * @param appointmentId primary key of the appointment to reschedule
     * @param targetDoctorId primary key of the destination active doctor
     * @param newStartTime future slot start timestamp aligned with target doctor's availability
     * @return {@link RescheduleResult} linking original ID, replacement ID, and confirmation summary
     */
    @Transactional
    public RescheduleResult rescheduleForReception(
            Actor actor,
            Long appointmentId,
            Long targetDoctorId,
            LocalDateTime newStartTime) {
        // Restrict rescheduling strictly to Reception staff
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Validate required target identifiers and slot timestamp
        if (appointmentId == null || targetDoctorId == null || newStartTime == null) {
            throw new InvalidTimeRangeException("Choose an appointment, active doctor, and open time slot.");
        }
        LocalDateTime now = clinicConfig.now();
        // Reject rescheduling into a past or current timestamp
        if (!newStartTime.isAfter(now)) {
            throw new InvalidTimeRangeException("Choose a new start time in the future.");
        }
        // Verify Reception actor still maps to an active RECEPTION account for audit attribution
        User receptionUser = userRepository.findById(actor.userId());
        if (receptionUser == null || !receptionUser.isActive() || receptionUser.getRole() != Role.RECEPTION) {
            throw new ForbiddenOperationException();
        }
        // Load original appointment with doctor details and verify pre-lock eligibility
        Appointment original = appointmentRepository.findByIdWithDetails(appointmentId);
        if (original == null) {
            throw new ResourceNotFoundException("Appointment");
        }
        // Reject already terminal CANCELLED or RESCHEDULED appointments before locking
        if (original.getStatus() == AppointmentStatus.CANCELLED
                || original.getStatus() == AppointmentStatus.RESCHEDULED) {
            throw new AppointmentConflictException("Cancelled or already-rescheduled appointments cannot be rescheduled.");
        }
        // Reject rescheduling once the original appointment start time has passed
        ensureAppointmentNotPassed(original, now, "rescheduled");

        try {
            // Lock original and target doctor rows in ascending ID order to prevent lock-order deadlocks
            Long originalDoctorId = original.getDoctor().getId();
            Doctor targetDoctor = lockForReschedule(originalDoctorId, targetDoctorId);
            // Refresh original appointment after locking so concurrent status transitions are observed
            appointmentRepository.refresh(original);
            if (original.getStatus() == AppointmentStatus.CANCELLED
                    || original.getStatus() == AppointmentStatus.RESCHEDULED) {
                throw new AppointmentConflictException(
                        "Cancelled or already-rescheduled appointments cannot be rescheduled.");
            }
            // Confirm original status remains eligible (BOOKED or RECEPTION_ACTION_REQUIRED)
            if (!isCancellableStatus(original.getStatus())) {
                throw new AppointmentConflictException("This appointment is not available for rescheduling.");
            }
            // Re-check passed-appointment guard under lock against current clinic time
            ensureAppointmentNotPassed(original, clinicConfig.now(), "rescheduled");
            // Ensure destination doctor exists and remains active under lock
            if (targetDoctor == null || targetDoctor.getUser() == null || !targetDoctor.getUser().isActive()) {
                throw new ResourceNotFoundException("Doctor");
            }

            // Compute replacement end time and guard against date overflow
            LocalDateTime endTime;
            try {
                endTime = newStartTime.plusMinutes(targetDoctor.getConsultationMinutes());
            } catch (DateTimeException exception) {
                throw new InvalidTimeRangeException("The appointment time is outside the supported date range.");
            }
            // Enforce positive interval and single-calendar-day constraint
            TimeRange requested = checkedRange(newStartTime, endTime);
            if (!newStartTime.toLocalDate().equals(endTime.toLocalDate())) {
                throw new InvalidTimeRangeException("Appointments cannot cross midnight.");
            }

            // Confirm target slot falls on the destination doctor's aligned availability grid
            List<AvailabilitySlot> periods = availabilitySlotRepository.findByDoctorAndInterval(
                    targetDoctor.getId(), requested.start(), requested.end());
            if (periods.stream().noneMatch(period -> containsAlignedSlot(
                    period, requested.start(), requested.end(), targetDoctor.getConsultationMinutes()))) {
                throw new OutsideAvailabilityException();
            }

            // Transition superseded appointment to RESCHEDULED before overlap check so shifting on the same doctor cleanly frees its old slot
            original.setStatus(AppointmentStatus.RESCHEDULED);
            original.setReceptionActionRequired(false);

            // Verify target slot has no overlapping active BOOKED appointment (rolls back JTA on throw)
            if (appointmentRepository.countOverlapping(
                    targetDoctor.getId(), requested.start(), requested.end()) > 0) {
                throw new OverlapException();
            }

            // Persist new BOOKED replacement carrying patient details and fresh bearer code
            String newCode = nextUnusedCode();
            Appointment replacement = new Appointment();
            replacement.setDoctor(targetDoctor);
            replacement.setBookedBy(receptionUser);
            replacement.setCode(newCode);
            replacement.setStartTime(requested.start());
            replacement.setEndTime(requested.end());
            replacement.setPatientName(original.getPatientName());
            replacement.setPatientPhone(original.getPatientPhone());
            replacement.setPatientEmail(original.getPatientEmail());
            replacement.setStatus(AppointmentStatus.BOOKED);
            replacement.setCreatedAt(now);
            replacement.setReceptionActionRequired(false);
            appointmentRepository.save(replacement);

            // Link original superseded appointment to the newly persisted replacement
            original.setRescheduledTo(replacement);

            // Build confirmation summary and return linked reschedule result
            BookingConfirmation confirmation = new BookingConfirmation(
                    newCode,
                    targetDoctor.getUser().getFullName(),
                    requested.start(),
                    requested.end(),
                    replacement.getPatientName());
            return new RescheduleResult(original.getId(), replacement.getId(), confirmation);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate JPA lock timeout into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Returns active {@link AppointmentStatus#BOOKED} schedule entries for a doctor on {@code date}
     * inside a {@code @Transactional} boundary, enforcing role and self-doctor IDOR checks via
     * {@link AuthorizationService}.
     *
     * @param actor authenticated staff actor
     * @param requestedDoctorId optional target doctor ID (doctors may only access their own schedule)
     * @param date required schedule date
     * @return chronological list of {@link ScheduleEntry} records for active {@code BOOKED} visits
     */
    @Transactional
    public List<ScheduleEntry> scheduleFor(Actor actor, Long requestedDoctorId, LocalDate date) {
        // Require authenticated staff identity and non-null schedule date
        authorizationService.requireAuthenticated(actor);
        if (date == null) {
            throw new InvalidTimeRangeException("A schedule date is required.");
        }
        // Resolve effective doctor ID: DOCTOR is pinned to own profile; RECEPTION may choose any doctor
        Long doctorId = requestedDoctorId;
        if (actor.role() == Role.DOCTOR) {
            Doctor ownDoctor = doctorRepository.findByUserId(actor.userId());
            if (ownDoctor == null) {
                throw new ResourceNotFoundException("Doctor profile");
            }
            authorizationService.requireDoctorSelection(actor, requestedDoctorId, ownDoctor);
            doctorId = ownDoctor.getId();
        } else {
            authorizationService.requireRole(actor, Role.RECEPTION);
        }
        // Verify selected doctor exists
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Query active BOOKED appointments overlapping the day and map to view entries
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime nextDayStart = date.plusDays(1).atStartOfDay();
        return appointmentRepository.findActiveByDoctorAndDay(doctorId, dayStart, nextDayStart)
                .stream()
                .map(appointment -> toScheduleEntry(doctor, appointment))
                .toList();
    }

    /**
     * Returns all upcoming {@link AppointmentStatus#RECEPTION_ACTION_REQUIRED} appointments across
     * the clinic inside a {@code @Transactional} boundary for {@link Role#RECEPTION} resolution.
     *
     * @param actor authenticated Reception actor
     * @return chronological list of {@link ReceptionFollowUp} items
     */
    @Transactional
    public List<ReceptionFollowUp> receptionFollowUps(Actor actor) {
        // Restrict follow-up conflict queue strictly to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Load upcoming conflict-flagged appointments and project to follow-up DTOs
        return appointmentRepository.findReceptionFollowUps(clinicConfig.now())
                .stream()
                .map(appointment -> new ReceptionFollowUp(
                        appointment.getId(),
                        appointment.getCode(),
                        appointment.getDoctor().getId(),
                        appointment.getDoctor().getUser().getFullName(),
                        appointment.getDoctor().getSpecialty().getName(),
                        appointment.getPatientName(),
                        appointment.getPatientPhone(),
                        appointment.getPatientEmail(),
                        appointment.getStartTime(),
                        appointment.getEndTime(),
                        appointment.getDoctor().getUser().isActive()))
                .toList();
    }

    /**
     * Computes live dashboard KPI counters and the earliest upcoming {@code BOOKED} appointment
     * for the signed-in {@link Role#DOCTOR} inside a {@code @Transactional} boundary.
     *
     * @param actor authenticated Doctor actor
     * @return live {@link DoctorDashboardStats}
     */
    @Transactional
    public DoctorDashboardStats doctorDashboard(Actor actor) {
        // Require DOCTOR role and load own profile with user/specialty details
        authorizationService.requireRole(actor, Role.DOCTOR);
        Doctor ownDoctor = doctorRepository.findByUserIdWithDetails(actor.userId());
        if (ownDoctor == null) {
            throw new ResourceNotFoundException("Doctor profile");
        }
        // Aggregate today's bookings, upcoming bookings, active periods, conflicts, and next patient
        LocalDateTime now = clinicConfig.now();
        LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        long todayCount = appointmentRepository.countBookedByDoctorAndRange(ownDoctor.getId(), todayStart, tomorrowStart);
        long upcomingCount = appointmentRepository.countUpcomingBookedByDoctor(ownDoctor.getId(), now);
        long availabilityCount = availabilitySlotRepository.countActiveFrom(ownDoctor.getId(), now);
        long conflictCount = appointmentRepository.countConflictsByDoctorFrom(ownDoctor.getId(), now);
        Appointment next = appointmentRepository.findNextBookedByDoctor(ownDoctor.getId(), now);
        ScheduleEntry nextEntry = next == null ? null : toScheduleEntry(ownDoctor, next);
        return new DoctorDashboardStats(todayCount, upcomingCount, availabilityCount, conflictCount, nextEntry);
    }

    /**
     * Lists appointments belonging strictly to the authenticated {@link Role#DOCTOR} with optional
     * date and lifecycle status filters inside a {@code @Transactional} boundary, rejecting foreign
     * {@code requestedDoctorId} tampering.
     *
     * @param actor authenticated Doctor actor
     * @param requestedDoctorId optional doctor ID parameter (must match own doctor profile if supplied)
     * @param dateOrNull optional date filter
     * @param statusOrNull optional lifecycle status filter
     * @return list of matching {@link ScheduleEntry} items ordered descending by start time
     */
    @Transactional
    public List<ScheduleEntry> doctorAppointments(
            Actor actor,
            Long requestedDoctorId,
            LocalDate dateOrNull,
            AppointmentStatus statusOrNull) {
        // Require DOCTOR role and load caller's own doctor profile
        authorizationService.requireRole(actor, Role.DOCTOR);
        Doctor ownDoctor = doctorRepository.findByUserIdWithDetails(actor.userId());
        if (ownDoctor == null) {
            throw new ResourceNotFoundException("Doctor profile");
        }
        // Reject IDOR parameter tampering if a different doctorId was requested
        authorizationService.requireDoctorSelection(actor, requestedDoctorId, ownDoctor);
        // Compute optional half-open day bounds and run typed Criteria query
        LocalDateTime dayStart = dateOrNull == null ? null : dateOrNull.atStartOfDay();
        LocalDateTime nextDayStart = dateOrNull == null ? null : dateOrNull.plusDays(1).atStartOfDay();
        return appointmentRepository.findByDoctorWithFilters(ownDoctor.getId(), dayStart, nextDayStart, statusOrNull)
                .stream()
                .map(appointment -> toScheduleEntry(ownDoctor, appointment))
                .toList();
    }

    /**
     * Loads full details for one appointment inside a {@code @Transactional} boundary after
     * enforcing role and doctor ownership ({@link AuthorizationService#requireDoctorOwnerOrReception}).
     * Doctors cannot view another doctor's appointments and never receive the patient's secret
     * cancellation code ({@code visibleCode} is exposed only to {@link Role#RECEPTION}).
     *
     * @param actor authenticated staff actor
     * @param appointmentId primary key of the requested appointment
     * @return hydrated {@link AppointmentDetail} record
     */
    @Transactional
    public AppointmentDetail getAppointmentDetail(Actor actor, Long appointmentId) {
        // Require authenticated staff identity and eagerly fetch appointment graph
        authorizationService.requireAuthenticated(actor);
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId);
        if (appointment == null) {
            throw new ResourceNotFoundException("Appointment");
        }
        // Enforce clinic-wide Reception access or self-only Doctor ownership
        authorizationService.requireDoctorOwnerOrReception(actor, appointment.getDoctor());
        Doctor doctor = appointment.getDoctor();
        // Attribute creator staff name if booked via Reception and mask bearer secret from Doctors
        String bookedByName = appointment.getBookedBy() == null ? null : appointment.getBookedBy().getFullName();
        String visibleCode = actor.role() == Role.RECEPTION ? appointment.getCode() : null;
        Appointment replacement = appointment.getRescheduledTo();
        Long replacementId = replacement == null ? null : replacement.getId();
        String replacementSummary = formatRescheduledSummary(replacement);
        return new AppointmentDetail(
                appointment.getId(),
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialty().getName(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getPatientName(),
                appointment.getPatientPhone(),
                appointment.getPatientEmail(),
                appointment.getStatus(),
                appointment.getCreatedAt(),
                appointment.isReceptionActionRequired(),
                bookedByName,
                visibleCode,
                replacementId,
                replacementSummary);
    }

    /**
     * Computes clinic-wide live KPI counters inside a {@code @Transactional} boundary for the
     * Reception Portal dashboard.
     *
     * @param actor authenticated Reception actor
     * @return live {@link ReceptionDashboardStats}
     */
    @Transactional
    public ReceptionDashboardStats receptionDashboard(Actor actor) {
        // Restrict clinic-wide KPI aggregation to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Compute today's boundaries and aggregate live status and doctor counts
        LocalDateTime now = clinicConfig.now();
        LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        long todayCount = appointmentRepository.countBookedBetween(todayStart, tomorrowStart);
        long upcomingCount = appointmentRepository.countUpcomingBooked(now);
        long cancelledCount = appointmentRepository.countByStatus(AppointmentStatus.CANCELLED);
        long rescheduledCount = appointmentRepository.countByStatus(AppointmentStatus.RESCHEDULED);
        long followUpsCount = appointmentRepository.countReceptionFollowUps(now);
        long activeDoctorsCount = doctorRepository.countActiveDoctors();
        return new ReceptionDashboardStats(
                todayCount, upcomingCount, cancelledCount, rescheduledCount, followUpsCount, activeDoctorsCount);
    }

    /**
     * Lists clinic-wide appointments for {@link Role#RECEPTION} inside a {@code @Transactional}
     * boundary with optional doctor, date, status, follow-up conflict, and patient/code search filters.
     *
     * @param actor authenticated Reception actor
     * @param doctorIdOrNull optional doctor primary key filter
     * @param dateOrNull optional calendar date filter
     * @param statusOrNull optional lifecycle status filter
     * @param followUpOnly when {@code true}, restricts to {@code RECEPTION_ACTION_REQUIRED}
     * @param searchOrNull optional substring matched against patient details or cancellation code
     * @return matching list of {@link ScheduleEntry} records sorted descending by start time
     */
    @Transactional
    public List<ScheduleEntry> receptionAppointments(
            Actor actor,
            Long doctorIdOrNull,
            LocalDate dateOrNull,
            AppointmentStatus statusOrNull,
            boolean followUpOnly,
            String searchOrNull) {
        // Restrict clinic-wide appointment search strictly to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Compute optional half-open day bounds and delegate to typed Criteria query
        LocalDateTime dayStart = dateOrNull == null ? null : dateOrNull.atStartOfDay();
        LocalDateTime nextDayStart = dateOrNull == null ? null : dateOrNull.plusDays(1).atStartOfDay();
        return appointmentRepository.findForReception(
                        doctorIdOrNull, dayStart, nextDayStart, statusOrNull, followUpOnly, searchOrNull)
                .stream()
                .map(appointment -> toScheduleEntry(appointment.getDoctor(), appointment))
                .toList();
    }

    /**
     * Builds a chronological daily timeline inside a {@code @Transactional} boundary combining
     * active {@code BOOKED} visits, open consultation slots, and inter-period {@code BREAK} gaps,
     * while enforcing role and doctor ownership checks via {@link AuthorizationService}.
     *
     * @param actor authenticated staff actor
     * @param requestedDoctorId optional doctor ID (doctors may only view their own timeline)
     * @param date required calendar date
     * @return chronologically ordered list of {@link DailyTimelineItem} blocks
     */
    @Transactional
    public List<DailyTimelineItem> dailyTimeline(Actor actor, Long requestedDoctorId, LocalDate date) {
        // Require authenticated staff principal and non-null target date
        authorizationService.requireAuthenticated(actor);
        if (date == null) {
            throw new InvalidTimeRangeException("A schedule date is required.");
        }
        // Resolve effective doctor ID: pin DOCTOR callers to own profile, allow RECEPTION any doctor
        Long doctorId = requestedDoctorId;
        if (actor.role() == Role.DOCTOR) {
            Doctor ownDoctor = doctorRepository.findByUserId(actor.userId());
            if (ownDoctor == null) {
                throw new ResourceNotFoundException("Doctor profile");
            }
            authorizationService.requireDoctorSelection(actor, requestedDoctorId, ownDoctor);
            doctorId = ownDoctor.getId();
        } else {
            authorizationService.requireRole(actor, Role.RECEPTION);
        }
        // Verify resolved doctor exists
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Load sorted availability windows and active BOOKED appointments for the day
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime nextDayStart = date.plusDays(1).atStartOfDay();
        List<AvailabilitySlot> periods = availabilitySlotRepository.findByDoctorAndInterval(doctorId, dayStart, nextDayStart)
                .stream()
                .sorted(java.util.Comparator.comparing(AvailabilitySlot::getStartTime))
                .toList();
        List<Appointment> active = appointmentRepository.findActiveByDoctorAndDay(doctorId, dayStart, nextDayStart);
        int step = doctor.getConsultationMinutes();
        List<DailyTimelineItem> items = new java.util.ArrayList<>();
        java.util.Set<Long> emittedBookings = new java.util.HashSet<>();

        // Walk each declared availability period to emit breaks, booked slots, and open slots
        for (int index = 0; index < periods.size(); index++) {
            AvailabilitySlot period = periods.get(index);
            // Emit BREAK block whenever a gap exists between consecutive availability periods
            if (index > 0) {
                LocalDateTime previousEnd = periods.get(index - 1).getEndTime();
                if (previousEnd.isBefore(period.getStartTime())) {
                    long breakMinutes = ChronoUnit.MINUTES.between(previousEnd, period.getStartTime());
                    items.add(new DailyTimelineItem(
                            "BREAK", doctor.getId(), null, previousEnd, period.getStartTime(),
                            breakMinutes, null, null, null, null, false, "Break / Unscheduled"));
                }
            }
            // Step through the period in consultation-minute increments
            LocalDateTime cursor = period.getStartTime();
            while (step > 0 && !cursor.plusMinutes(step).isAfter(period.getEndTime())) {
                LocalDateTime slotEnd = cursor.plusMinutes(step);
                TimeRange candidate = new TimeRange(cursor, slotEnd);
                // Check if an active BOOKED appointment overlaps this candidate window
                Appointment match = active.stream()
                        .filter(a -> candidate.overlaps(new TimeRange(a.getStartTime(), a.getEndTime())))
                        .findFirst()
                        .orElse(null);
                // Emit BOOKED visit (once per booking ID) or AVAILABLE slot and advance cursor
                if (match != null) {
                    if (emittedBookings.add(match.getId())) {
                        items.add(toBookedTimelineItem(doctor, match));
                    }
                    cursor = match.getEndTime().isAfter(slotEnd) ? match.getEndTime() : slotEnd;
                } else {
                    items.add(new DailyTimelineItem(
                            "AVAILABLE", doctor.getId(), null, cursor, slotEnd, step,
                            null, null, null, null, false, "Available"));
                    cursor = slotEnd;
                }
            }
        }
        // Include any active BOOKED appointment not emitted above (e.g., outside current periods)
        for (Appointment appointment : active) {
            if (emittedBookings.add(appointment.getId())) {
                items.add(toBookedTimelineItem(doctor, appointment));
            }
        }
        // Sort final combined timeline chronologically by start time
        items.sort(java.util.Comparator.comparing(DailyTimelineItem::startTime));
        return items;
    }

    /** Converts an active {@link Appointment} into a {@code BOOKED} {@link DailyTimelineItem}. */
    private DailyTimelineItem toBookedTimelineItem(Doctor doctor, Appointment appointment) {
        long minutes = ChronoUnit.MINUTES.between(appointment.getStartTime(), appointment.getEndTime());
        return new DailyTimelineItem(
                "BOOKED",
                doctor.getId(),
                appointment.getId(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                minutes,
                appointment.getPatientName(),
                appointment.getPatientPhone(),
                appointment.getPatientEmail(),
                appointment.getStatus(),
                appointment.isReceptionActionRequired(),
                "Booked consultation");
    }

    /**
     * Masks each whitespace-delimited token of a patient's name (keeping only the initial letter)
     * so public cancellation lookups protect patient privacy.
     *
     * @param rawName full patient name stored on the appointment
     * @return masked display name
     */
    private String maskPatientName(String rawName) {
        // Fall back to wildcard mask when name is null or blank
        if (rawName == null || rawName.isBlank()) {
            return "***";
        }
        String[] parts = rawName.trim().split("\\s+");
        StringBuilder masked = new StringBuilder();
        // Mask each name token individually preserving only the first character
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) masked.append(' ');
            String token = parts[i];
            if (token.length() <= 1) {
                masked.append('*');
            } else {
                masked.append(token.charAt(0)).append("***");
            }
        }
        return masked.toString();
    }

    /**
     * Validates booking request fields (doctor ID, start time, patient name, phone, and Gmail
     * format) prior to acquiring database locks.
     *
     * @param request incoming booking request DTO
     * @throws InvalidTimeRangeException when any required field or format check fails
     */
    private void validateRequest(AppointmentRequest request) {
        // Require non-null request with doctor selection and slot start timestamp
        if (request == null || request.doctorId() == null || request.startTime() == null) {
            throw new InvalidTimeRangeException("Choose a doctor and an available start time.");
        }
        // Require patient name within database column limit
        if (request.patientName() == null || request.patientName().isBlank()
                || request.patientName().trim().length() > 120) {
            throw new InvalidTimeRangeException("Enter a patient name of at most 120 characters.");
        }
        // Require non-blank phone number within maximum permitted length
        if (request.patientPhone() == null || request.patientPhone().isBlank()) {
            throw new InvalidTimeRangeException("Patient phone number is required.");
        }
        if (request.patientPhone().trim().length() > InputValidation.MAX_PHONE_LENGTH) {
            throw new InvalidTimeRangeException("Phone number is too long.");
        }
        // Require non-blank patient email matching clinic Gmail validation rule
        if (request.patientEmail() == null || request.patientEmail().isBlank()) {
            throw new InvalidTimeRangeException("Patient email is required.");
        }
        if (!InputValidation.isValidGmail(request.patientEmail())) {
            throw new InvalidTimeRangeException(InputValidation.GMAIL_MESSAGE);
        }
    }

    /**
     * Constructs a validated {@link TimeRange} and translates low-level argument exceptions into a
     * domain {@link InvalidTimeRangeException}.
     */
    private TimeRange checkedRange(LocalDateTime start, LocalDateTime end) {
        // Enforce strict start < end ordering via TimeRange value object
        try {
            return new TimeRange(start, end);
        } catch (IllegalArgumentException exception) {
            throw new InvalidTimeRangeException("The appointment interval is invalid.");
        }
    }

    /**
     * Verifies that a requested {@code [start, end]} interval fits within {@code period} and aligns
     * cleanly on the doctor's {@code durationMinutes} step grid matching {@link SlotService}.
     */
    private boolean containsAlignedSlot(AvailabilitySlot period, LocalDateTime start,
                                        LocalDateTime end, int durationMinutes) {
        // Reject non-positive durations or intervals outside [period.startTime, period.endTime]
        if (durationMinutes <= 0 || period.getStartTime().isAfter(start) || period.getEndTime().isBefore(end)) {
            return false;
        }
        // Verify start aligns exactly on an integer multiple of consultationMinutes from period start
        long offsetMinutes = ChronoUnit.MINUTES.between(period.getStartTime(), start);
        return offsetMinutes >= 0
                && period.getStartTime().plusMinutes(offsetMinutes).equals(start)
                && offsetMinutes % durationMinutes == 0;
    }

    /**
     * Generates a high-entropy 20-character cancellation code via {@link CodeGenerator}, retrying
     * up to 5 times to guarantee uniqueness against persisted rows.
     */
    private String nextUnusedCode() {
        // Attempt up to 5 draws to verify uniqueness against existing appointment codes
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = codeGenerator.nextCode();
            if (appointmentRepository.findByCode(code) == null) {
                return code;
            }
        }
        // Fail loudly in the virtually impossible case of repeated 20-char collisions
        throw new IllegalStateException("Could not create a unique cancellation code.");
    }

    /**
     * Resolves an appointment by its bearer cancellation code, throwing
     * {@link ResourceNotFoundException} consistently for blank or unknown codes.
     */
    private Appointment findByCode(String code) {
        // Reject null or blank codes without querying the database
        if (code == null || code.isBlank()) {
            throw new ResourceNotFoundException("Appointment");
        }
        // Trim whitespace and look up appointment by unique code
        Appointment appointment = appointmentRepository.findByCode(code.trim());
        if (appointment == null) {
            throw new ResourceNotFoundException("Appointment");
        }
        return appointment;
    }

    /**
     * Acquires the {@code PESSIMISTIC_WRITE} lock on the appointment's owning {@link Doctor} row
     * using the same lock granularity as booking and availability edits.
     */
    private void lockAppointmentDoctor(Appointment appointment) {
        // Extract doctor ID and acquire PESSIMISTIC_WRITE lock within configured timeout
        Long doctorId = appointment.getDoctor() == null ? null : appointment.getDoctor().getId();
        if (doctorId == null || doctorRepository.findByIdForUpdate(
                doctorId, clinicConfig.doctorLockTimeoutMillis()) == null) {
            throw new ResourceNotFoundException("Doctor");
        }
    }

    /** Returns {@code true} for non-terminal statuses eligible for cancellation or rescheduling. */
    private boolean isCancellableStatus(AppointmentStatus status) {
        return status == AppointmentStatus.BOOKED
                || status == AppointmentStatus.RECEPTION_ACTION_REQUIRED;
    }

    /**
     * Passed-appointment guard: rejects Reception cancellation or rescheduling once an appointment's
     * start timestamp is at or before clinic {@code now}.
     *
     * @param appointment target appointment to verify
     * @param now clinic-local reference timestamp
     * @param actionVerb action label inserted into conflict message (e.g., {@code "cancelled"})
     */
    private void ensureAppointmentNotPassed(Appointment appointment, LocalDateTime now, String actionVerb) {
        // Reject mutation once startTime <= now
        if (!appointment.getStartTime().isAfter(now)) {
            throw new AppointmentConflictException(
                    "Appointments that have already started or passed cannot be " + actionVerb + ".");
        }
    }

    /** Converts a managed {@link Appointment} into an immutable {@link ScheduleEntry} DTO. */
    private ScheduleEntry toScheduleEntry(Doctor doctor, Appointment appointment) {
        return new ScheduleEntry(
                appointment.getId(),
                doctor.getId(),
                doctor.getUser().getFullName(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getPatientName(),
                appointment.getPatientPhone(),
                appointment.getPatientEmail(),
                appointment.getStatus(),
                appointment.isReceptionActionRequired());
    }

    /**
     * Acquires {@code PESSIMISTIC_WRITE} row locks on both involved doctors in ascending primary-key
     * order so concurrent cross-doctor reschedules cannot deadlock.
     *
     * @param originalDoctorId source appointment's doctor ID
     * @param targetDoctorId destination doctor ID
     * @return locked managed target {@link Doctor}
     */
    private Doctor lockForReschedule(Long originalDoctorId, Long targetDoctorId) {
        int timeout = clinicConfig.doctorLockTimeoutMillis();
        // Acquire single lock when rescheduling within the same doctor
        if (originalDoctorId.equals(targetDoctorId)) {
            return doctorRepository.findByIdForUpdate(targetDoctorId, timeout);
        }
        // Acquire locks in ascending PK order to enforce global deadlock-free lock ordering
        if (originalDoctorId < targetDoctorId) {
            doctorRepository.findByIdForUpdate(originalDoctorId, timeout);
            return doctorRepository.findByIdForUpdate(targetDoctorId, timeout);
        }
        Doctor target = doctorRepository.findByIdForUpdate(targetDoctorId, timeout);
        doctorRepository.findByIdForUpdate(originalDoctorId, timeout);
        return target;
    }

    /**
     * Formats a concise doctor + date/time summary of a replacement appointment when linked via
     * {@code rescheduledTo}, or returns {@code null} otherwise.
     */
    private String formatRescheduledSummary(Appointment replacement) {
        // Return null when no replacement appointment is linked
        if (replacement == null) {
            return null;
        }
        // Format doctor display name and YYYY-MM-DD HH:mm slot start safely
        String doctorLabel = replacement.getDoctor() != null && replacement.getDoctor().getUser() != null
                ? replacement.getDoctor().getUser().getFullName()
                : "Doctor";
        String startText = replacement.getStartTime().toString();
        return doctorLabel + " · " + startText.substring(0, 10) + " at " + startText.substring(11, 16);
    }
}
