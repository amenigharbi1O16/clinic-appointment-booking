package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.transaction.Transactional;
import tn.clinic.domain.AvailabilityPeriod;
import tn.clinic.domain.TimeRange;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.AvailabilityConflictException;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Manages doctor declared working periods (read, add, edit, remove) under a doctor-level
 * {@code PESSIMISTIC_WRITE} lock and immediately reconciles future non-terminal appointments
 * against the updated availability:
 *   - Uncovered future {@code BOOKED} appointments (or appointments whose doctor is deactivated)
 *     transition to {@code RECEPTION_ACTION_REQUIRED} ({@code receptionActionRequired = true}) so
 *     they never remain falsely {@code BOOKED}.
 *   - Restored availability heals eligible {@code RECEPTION_ACTION_REQUIRED} bookings back to
 *     {@code BOOKED} ({@code receptionActionRequired = false}) unless another {@code BOOKED}
 *     appointment occupies that interval; terminal {@code CANCELLED}/{@code RESCHEDULED} rows are
 *     untouched.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean whose public methods execute inside {@code @Transactional}
 *   JTA boundaries with automatic rollback on {@link tn.clinic.service.exception.BusinessException}
 *   ({@code @ApplicationException(rollback = true)}) and {@link RuntimeException}.
 *
 * Collaborators:
 *   - Repositories: {@link DoctorRepository} ({@code PESSIMISTIC_WRITE} + {@code refreshLinkedUser}),
 *     {@link AvailabilitySlotRepository}, {@link AppointmentRepository}
 *   - Services & Security: {@link AuthorizationService}, {@link ClinicConfig}, {@link UserService},
 *     {@link Actor}
 *   - Models & Domain: {@link AvailabilitySlot}, {@link Appointment}, {@link AppointmentStatus},
 *     {@link Doctor}, {@link Role}, {@link AvailabilityPeriod}, {@link TimeRange}
 *   - Exceptions: {@link AvailabilityConflictException}, {@link ForbiddenOperationException},
 *     {@link InvalidTimeRangeException}, {@link ResourceNotFoundException},
 *     {@link tn.clinic.service.exception.LockTimeoutException}
 *   - Callers (Servlets): {@link tn.clinic.web.servlet.AvailabilityServlet},
 *     {@link tn.clinic.web.servlet.ReceptionDoctorsServlet},
 *     {@link tn.clinic.web.servlet.ScheduleServlet}
 */
@ApplicationScoped
public class AvailabilityService {

    @Inject
    private DoctorRepository doctorRepository;

    @Inject
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Inject
    private AppointmentRepository appointmentRepository;

    @Inject
    private AuthorizationService authorizationService;

    @Inject
    private ClinicConfig clinicConfig;

    /**
     * Lists one doctor's declared availability periods for a given day after verifying staff
     * authentication, role, and doctor ownership inside a {@code @Transactional} read context.
     *
     * @param actor authenticated staff actor
     * @param requestedDoctorId optional doctor ID (doctors may only view their own profile)
     * @param date target schedule date
     * @return chronological list of {@link AvailabilityPeriod} summaries for {@code date}
     * @throws InvalidTimeRangeException when {@code date} is {@code null}
     */
    @Transactional
    public List<AvailabilityPeriod> periodsFor(Actor actor, Long requestedDoctorId, LocalDate date) {
        // Require a non-null calendar date before resolving profile or querying slots
        if (date == null) {
            throw new InvalidTimeRangeException("Choose a date.");
        }
        // Authorize caller and resolve active target doctor without acquiring a write lock
        Doctor doctor = resolveManagedDoctor(actor, requestedDoctorId, false);
        // Compute half-open day boundaries [date 00:00, date+1 00:00)
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        // Query declared periods overlapping the day and map to immutable DTOs
        return availabilitySlotRepository.findByDoctorAndInterval(doctor.getId(), start, end)
                .stream()
                .map(slot -> new AvailabilityPeriod(slot.getId(), slot.getStartTime(), slot.getEndTime()))
                .toList();
    }

    /**
     * Lists all upcoming availability periods ending after clinic current time for one doctor,
     * enforcing staff ownership checks inside a {@code @Transactional} boundary.
     *
     * @param actor authenticated staff actor
     * @param requestedDoctorId optional doctor ID (doctors may only access their own profile)
     * @return chronological list of upcoming {@link AvailabilityPeriod} summaries
     */
    @Transactional
    public List<AvailabilityPeriod> upcomingPeriodsFor(Actor actor, Long requestedDoctorId) {
        // Authorize caller and resolve active target doctor without write lock
        Doctor doctor = resolveManagedDoctor(actor, requestedDoctorId, false);
        // Load all future-ending declared periods and map to DTOs
        return availabilitySlotRepository.findUpcomingByDoctor(doctor.getId(), clinicConfig.now())
                .stream()
                .map(slot -> new AvailabilityPeriod(slot.getId(), slot.getStartTime(), slot.getEndTime()))
                .toList();
    }

    /**
     * Adds a same-day, non-overlapping availability period inside a {@code @Transactional}
     * boundary while holding a {@code PESSIMISTIC_WRITE} lock on the doctor row (plus linked
     * user refresh). Existing future appointments are preserved and reconciled via
     * {@link #recalculateFutureFlags(Doctor)}. Any exception rolls back the JTA transaction.
     *
     * @param actor authenticated Doctor (self) or Reception actor
     * @param doctorId target doctor primary key (optional for Doctor callers)
     * @param start period start timestamp
     * @param end period end timestamp
     * @throws AvailabilityConflictException when the new period overlaps an existing period
     * @throws tn.clinic.service.exception.LockTimeoutException when the doctor lock times out
     */
    @Transactional
    public void addPeriod(Actor actor, Long doctorId, LocalDateTime start, LocalDateTime end) {
        // Validate start < end and same-day constraint before acquiring database locks
        validateAvailabilityRange(start, end);
        try {
            // Authorize caller and acquire PESSIMISTIC_WRITE lock on the active doctor row
            Doctor doctor = resolveManagedDoctor(actor, doctorId, true);
            // Reject periods overlapping any existing declared window for the same doctor
            if (!availabilitySlotRepository.findByDoctorAndInterval(
                    doctor.getId(), start, end).isEmpty()) {
                throw new AvailabilityConflictException();
            }
            // Persist the new declared availability window
            AvailabilitySlot slot = new AvailabilitySlot();
            slot.setDoctor(doctor);
            slot.setStartTime(start);
            slot.setEndTime(end);
            availabilitySlotRepository.save(slot);
            // Heal any future RECEPTION_ACTION_REQUIRED appointments now covered by this window
            recalculateFutureFlags(doctor);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate JPA lock contention into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Updates one declared period's boundaries inside a {@code @Transactional} boundary under the
     * doctor's {@code PESSIMISTIC_WRITE} lock, rejecting overlaps with sibling periods and
     * reconciling future appointment statuses ({@code BOOKED} <-> {@code RECEPTION_ACTION_REQUIRED}).
     *
     * @param actor authenticated Doctor (owner) or Reception actor
     * @param slotId primary key of the {@link AvailabilitySlot} to edit
     * @param start new period start timestamp
     * @param end new period end timestamp
     * @throws ResourceNotFoundException when the slot does not exist or changed owner concurrently
     * @throws AvailabilityConflictException when updated bounds overlap a sibling period
     * @throws tn.clinic.service.exception.LockTimeoutException on doctor row lock timeout
     */
    @Transactional
    public void updatePeriod(Actor actor, Long slotId, LocalDateTime start, LocalDateTime end) {
        // Validate ordering and same-day boundaries before touching persistence
        validateAvailabilityRange(start, end);
        // Load target availability slot to discover the owning doctor before locking
        AvailabilitySlot found = availabilitySlotRepository.findById(slotId);
        if (found == null) {
            throw new ResourceNotFoundException("Availability period");
        }
        Long doctorId = found.getDoctor().getId();
        try {
            // Enforce ownership and acquire PESSIMISTIC_WRITE lock on the owning doctor
            Doctor doctor = resolveManagedDoctor(actor, doctorId, true);
            // Re-fetch slot inside locked transaction and verify it still belongs to the doctor
            AvailabilitySlot managed = availabilitySlotRepository.findById(slotId);
            if (managed == null || !managed.getDoctor().getId().equals(doctor.getId())) {
                throw new ResourceNotFoundException("Availability period");
            }
            // Check whether the modified range overlaps any sibling period other than itself
            boolean overlapsSibling = availabilitySlotRepository
                    .findByDoctorAndInterval(doctor.getId(), start, end)
                    .stream()
                    .anyMatch(sibling -> !sibling.getId().equals(slotId));
            if (overlapsSibling) {
                throw new AvailabilityConflictException();
            }
            // Apply updated boundaries and reconcile affected future appointments
            managed.setStartTime(start);
            managed.setEndTime(end);
            recalculateFutureFlags(doctor);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate JPA lock failure into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Deletes one declared availability period inside a {@code @Transactional} boundary under the
     * doctor's {@code PESSIMISTIC_WRITE} lock. Rather than blocking removal when appointments
     * exist, existing {@code BOOKED} appointments remain intact and uncovered future bookings
     * transition to {@code RECEPTION_ACTION_REQUIRED} for Reception follow-up.
     *
     * @param actor authenticated Doctor (owner) or Reception actor
     * @param slotId primary key of the {@link AvailabilitySlot} to remove
     * @throws ResourceNotFoundException when the slot is absent or removed concurrently
     * @throws tn.clinic.service.exception.LockTimeoutException on doctor row lock timeout
     */
    @Transactional
    public void removePeriod(Actor actor, Long slotId) {
        // Look up slot before locking to resolve owning doctor ID
        AvailabilitySlot found = availabilitySlotRepository.findById(slotId);
        if (found == null) {
            throw new ResourceNotFoundException("Availability period");
        }
        Long doctorId = found.getDoctor().getId();
        try {
            // Enforce role/ownership and acquire PESSIMISTIC_WRITE lock on the doctor row
            Doctor doctor = resolveManagedDoctor(actor, doctorId, true);
            // Re-verify slot existence and ownership after acquiring the doctor lock
            AvailabilitySlot managed = availabilitySlotRepository.findById(slotId);
            if (managed == null || !managed.getDoctor().getId().equals(doctor.getId())) {
                throw new ResourceNotFoundException("Availability period");
            }
            // Delete the slot and flag any newly uncovered future BOOKED appointments
            availabilitySlotRepository.delete(managed);
            recalculateFutureFlags(doctor);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate lock contention into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Reconciles future non-terminal appointments for a doctor under a {@code PESSIMISTIC_WRITE}
     * lock whenever Reception activates or deactivates that doctor's staff account.
     *
     * @param doctorId primary key of the doctor whose future appointments must be re-evaluated
     * @throws ResourceNotFoundException when the doctor row is missing
     * @throws tn.clinic.service.exception.LockTimeoutException on doctor row lock timeout
     */
    @Transactional
    public void refreshFutureFlagsForDoctor(Long doctorId) {
        try {
            // Acquire PESSIMISTIC_WRITE lock on the doctor before reading/updating appointments
            Doctor doctor = doctorRepository.findByIdForUpdate(
                    doctorId, clinicConfig.doctorLockTimeoutMillis());
            if (doctor == null) {
                throw new ResourceNotFoundException("Doctor");
            }
            // Re-evaluate coverage and doctor active state across all future non-terminal visits
            recalculateFutureFlags(doctor);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            // Translate lock contention into domain LockTimeoutException (triggers JTA rollback)
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Authorizes the caller ({@link Role#DOCTOR} self-only via
     * {@link AuthorizationService#requireDoctorSelection}, or {@link Role#RECEPTION} for any
     * active doctor), loads the doctor (optionally with {@code PESSIMISTIC_WRITE}), refreshes
     * the linked {@link tn.clinic.model.User} via {@code EntityManager.refresh} when locked, and
     * verifies the doctor's account is active.
     *
     * @param actor authenticated staff actor
     * @param requestedDoctorId requested doctor primary key (optional for Doctor callers)
     * @param lock whether to acquire {@code PESSIMISTIC_WRITE} lock on the doctor row
     * @return active managed {@link Doctor}
     */
    private Doctor resolveManagedDoctor(Actor actor, Long requestedDoctorId, boolean lock) {
        // Ensure authenticated staff identity is present
        authorizationService.requireAuthenticated(actor);
        Long doctorId = requestedDoctorId;
        // Enforce self-only doctor selection for DOCTOR actors, or RECEPTION role otherwise
        if (actor.role() == Role.DOCTOR) {
            Doctor ownProfile = doctorRepository.findByUserId(actor.userId());
            if (ownProfile == null) {
                throw new ResourceNotFoundException("Doctor profile");
            }
            authorizationService.requireDoctorSelection(actor, requestedDoctorId, ownProfile);
            doctorId = ownProfile.getId();
        } else {
            authorizationService.requireRole(actor, Role.RECEPTION);
        }
        // Reject null doctor ID for Reception callers who did not select a doctor
        if (doctorId == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Load doctor row with or without PESSIMISTIC_WRITE lock depending on mutation intent
        Doctor doctor = lock
                ? doctorRepository.findByIdForUpdate(doctorId, clinicConfig.doctorLockTimeoutMillis())
                : doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Refresh linked User state via EntityManager.refresh after locking to see concurrent toggles
        if (lock) {
            doctorRepository.refreshLinkedUser(doctor);
        }
        // Reject operations targeting deactivated or unlinked doctor accounts
        if (doctor.getUser() == null || !doctor.getUser().isActive()) {
            throw new ResourceNotFoundException("Active doctor");
        }
        return doctor;
    }

    /**
     * Validates that {@code start < end} and that the availability window stays within a single
     * calendar day (cannot cross midnight).
     *
     * @param start period start timestamp
     * @param end period end timestamp
     * @throws InvalidTimeRangeException when ordering is invalid or the range spans midnight
     */
    private void validateAvailabilityRange(LocalDateTime start, LocalDateTime end) {
        // Validate non-null and strictly ordered [start, end) boundaries via TimeRange
        try {
            new TimeRange(start, end);
        } catch (RuntimeException exception) {
            throw new InvalidTimeRangeException("The availability start must be before its end.");
        }
        // Enforce clinic rule forbidding single availability slots from crossing midnight
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new InvalidTimeRangeException("An availability period cannot cross midnight.");
        }
    }

    /**
     * Reconciles lifecycle status and {@code receptionActionRequired} across all future
     * {@code BOOKED} and {@code RECEPTION_ACTION_REQUIRED} appointments for a locked doctor:
     *   - {@code BOOKED} / {@code RECEPTION_ACTION_REQUIRED} covered by an active doctor's slot
     *     (and not overlapping another {@code BOOKED} visit) -> {@code BOOKED} ({@code false})
     *   - Uncovered or deactivated doctor (or restoration conflict) ->
     *     {@code RECEPTION_ACTION_REQUIRED} ({@code true})
     *
     * @param doctor locked managed {@link Doctor} entity
     */
    private void recalculateFutureFlags(Doctor doctor) {
        // Load all future non-terminal (BOOKED or RECEPTION_ACTION_REQUIRED) appointments
        List<Appointment> future = appointmentRepository.findFutureForAvailabilityCheck(
                doctor.getId(), clinicConfig.now());
        boolean doctorActive = doctor.getUser() != null && doctor.getUser().isActive();
        // Evaluate coverage, active state, and potential overlap conflict for each future visit
        for (Appointment appointment : future) {
            // Confirm active doctor status and full enclosure by at least one AvailabilitySlot
            boolean covered = doctorActive && availabilitySlotRepository.existsCoveringInterval(
                    doctor.getId(), appointment.getStartTime(), appointment.getEndTime());
            // Only active BOOKED rows or conflict-flagged RECEPTION_ACTION_REQUIRED rows may heal
            boolean restorationEligible = appointment.getStatus() == AppointmentStatus.BOOKED
                    || (appointment.getStatus() == AppointmentStatus.RECEPTION_ACTION_REQUIRED
                    && appointment.isReceptionActionRequired());
            // Prevent healing a RECEPTION_ACTION_REQUIRED row back to BOOKED if another BOOKED visit took that time
            boolean conflictIfRestored = covered
                    && restorationEligible
                    && appointment.getStatus() == AppointmentStatus.RECEPTION_ACTION_REQUIRED
                    && appointmentRepository.countOverlapping(
                            doctor.getId(), appointment.getStartTime(), appointment.getEndTime()) > 0;
            // Apply state transition: BOOKED <-> RECEPTION_ACTION_REQUIRED
            if (covered && restorationEligible && !conflictIfRestored) {
                appointment.setStatus(AppointmentStatus.BOOKED);
                appointment.setReceptionActionRequired(false);
            } else {
                appointment.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
                appointment.setReceptionActionRequired(true);
            }
        }
    }
}
