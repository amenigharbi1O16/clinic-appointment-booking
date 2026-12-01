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
 * Central transactional service owning all appointment lifecycle transitions:
 *   - Atomic public or Reception booking under doctor PESSIMISTIC_WRITE lock (BOOKED)
 *   - Patient self-cancellation up to 1 hour prior (CANCELLED)
 *   - Masked public cancellation / reschedule status lookup
 *   - Reception conflict resolution: direct cancellation (CANCELLED) or atomic
 *     rescheduling (RESCHEDULED on superseded row + new BOOKED replacement linked via rescheduledTo)
 *   - Strictly active-only (BOOKED) daily schedules/timelines and Reception/Doctor KPIs
 *
 * Flow:
 *   Web Servlet / JAX-RS Resource -> AppointmentService (@Transactional)
 *                                        -> DoctorRepository (Lock) / AvailabilitySlotRepository / AppointmentRepository -> DB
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
     * Reserves an appointment atomically: validate, lock the doctor row, check availability,
     * check the real overlap query, and persist one BOOKED appointment with a secret code.
     * A null actor is the anonymous patient; only reception may submit a staff actor.
     */
    @Transactional
    public BookingConfirmation book(Actor actor, AppointmentRequest request) {
        validateRequest(request);
        LocalDateTime now = clinicConfig.now();
        if (!request.startTime().isAfter(now)) {
            throw new InvalidTimeRangeException("Choose a start time in the future.");
        }
        if (actor != null && actor.role() != Role.RECEPTION) {
            throw new ForbiddenOperationException();
        }

        try {
            Doctor doctor = doctorRepository.findByIdForUpdate(
                    request.doctorId(), clinicConfig.doctorLockTimeoutMillis());
            if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
                throw new ResourceNotFoundException("Doctor");
            }

            LocalDateTime endTime;
            try {
                endTime = request.startTime().plusMinutes(doctor.getConsultationMinutes());
            } catch (DateTimeException exception) {
                throw new InvalidTimeRangeException("The appointment time is outside the supported date range.");
            }
            TimeRange requested = checkedRange(request.startTime(), endTime);
            if (!request.startTime().toLocalDate().equals(endTime.toLocalDate())) {
                throw new InvalidTimeRangeException("Appointments cannot cross midnight.");
            }
            List<AvailabilitySlot> periods = availabilitySlotRepository.findByDoctorAndInterval(
                    doctor.getId(), requested.start(), requested.end());
            if (periods.stream().noneMatch(period -> containsAlignedSlot(
                    period, requested.start(), requested.end(), doctor.getConsultationMinutes()))) {
                throw new OutsideAvailabilityException();
            }
            if (appointmentRepository.countOverlapping(
                    doctor.getId(), requested.start(), requested.end()) > 0) {
                throw new OverlapException();
            }

            User bookedBy = null;
            if (actor != null) {
                authorizationService.requireRole(actor, Role.RECEPTION);
                bookedBy = userRepository.findById(actor.userId());
                if (bookedBy == null || !bookedBy.isActive() || bookedBy.getRole() != Role.RECEPTION) {
                    throw new ForbiddenOperationException();
                }
            }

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

            return new BookingConfirmation(
                    code,
                    doctor.getUser().getFullName(),
                    requested.start(),
                    requested.end(),
                    appointment.getPatientName());
        } catch (LockTimeoutException | PessimisticLockException exception) {
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Cancels by the high-entropy patient code, allows repeat cancellation as a no-op,
     * rejects already-rescheduled codes, and enforces the 1-hour self-cancellation cutoff.
     */
    @Transactional
    public void cancel(String code) {
        Appointment appointment = findByCode(code);
        try {
            lockAppointmentDoctor(appointment);
            appointmentRepository.refresh(appointment);
            if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                return;
            }
            if (appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
                throw new AppointmentConflictException(
                        "This appointment has already been rescheduled; please use the updated appointment code.");
            }
            if (!isCancellableStatus(appointment.getStatus())) {
                throw new AppointmentConflictException("This appointment is not available for cancellation.");
            }
            LocalDateTime cutoff = appointment.getStartTime().minusHours(1);
            if (clinicConfig.now().isAfter(cutoff)) {
                throw new CancellationWindowClosedException();
            }
            appointment.setStatus(AppointmentStatus.CANCELLED);
            appointment.setReceptionActionRequired(false);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Looks up a booking by its cancellation code for public preview before confirming
     * cancellation, masking the patient name, omitting phone/email contact fields,
     * and reflecting conflict or reschedule status accurately.
     */
    @Transactional
    public CancellationPreview lookupForCancellation(String code) {
        Appointment appointment = findByCode(code);
        Doctor doctor = appointment.getDoctor();
        LocalDateTime cutoff = appointment.getStartTime().minusHours(1);
        AppointmentStatus status = appointment.getStatus();
        boolean pastCutoff = clinicConfig.now().isAfter(cutoff);
        boolean cancellable = (status == AppointmentStatus.BOOKED || status == AppointmentStatus.RECEPTION_ACTION_REQUIRED)
                && !pastCutoff;

        String rescheduledSummary = formatRescheduledSummary(appointment.getRescheduledTo());
        String cutoffMessage;
        if (status == AppointmentStatus.CANCELLED) {
            cutoffMessage = "This appointment has already been cancelled.";
        } else if (status == AppointmentStatus.RESCHEDULED) {
            cutoffMessage = rescheduledSummary != null
                    ? "This appointment has been rescheduled to " + rescheduledSummary + "."
                    : "This appointment has been rescheduled by reception.";
        } else if (pastCutoff) {
            cutoffMessage = "Online cancellation closed 1 hour before start time; please contact reception.";
        } else if (status == AppointmentStatus.RECEPTION_ACTION_REQUIRED) {
            cutoffMessage = "Doctor availability changed for this time slot; reception can reschedule it, or you may cancel online until "
                    + cutoff.toLocalDate() + " at " + cutoff.toLocalTime().toString().substring(0, 5) + ".";
        } else {
            cutoffMessage = "Online cancellation is open until "
                    + cutoff.toLocalDate() + " at " + cutoff.toLocalTime().toString().substring(0, 5) + ".";
        }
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

    /** Cancels an active or conflict-flagged appointment for reception without applying the patient 1-hour cutoff. */
    @Transactional
    public void cancelForReception(Actor actor, String code) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        Appointment appointment = findByCode(code);
        try {
            lockAppointmentDoctor(appointment);
            appointmentRepository.refresh(appointment);
            if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
                return;
            }
            if (appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
                throw new AppointmentConflictException(
                        "This appointment has already been rescheduled and cannot be cancelled.");
            }
            if (!isCancellableStatus(appointment.getStatus())) {
                throw new AppointmentConflictException("This appointment is not available for cancellation.");
            }
            appointment.setStatus(AppointmentStatus.CANCELLED);
            appointment.setReceptionActionRequired(false);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Atomically reschedules an existing BOOKED or RECEPTION_ACTION_REQUIRED appointment directly
     * to a new valid open slot (same doctor or another active doctor):
     *   1. Transitions the original record to RESCHEDULED (receptionActionRequired = false) so the
     *      old slot immediately clears from active schedules and availability.
     *   2. Persists a new BOOKED appointment carrying the patient's details under the target doctor's lock
     *      and links original.rescheduledTo -> replacement.
     */
    @Transactional
    public RescheduleResult rescheduleForReception(
            Actor actor,
            Long appointmentId,
            Long targetDoctorId,
            LocalDateTime newStartTime) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        if (appointmentId == null || targetDoctorId == null || newStartTime == null) {
            throw new InvalidTimeRangeException("Choose an appointment, active doctor, and open time slot.");
        }
        LocalDateTime now = clinicConfig.now();
        if (!newStartTime.isAfter(now)) {
            throw new InvalidTimeRangeException("Choose a new start time in the future.");
        }
        User receptionUser = userRepository.findById(actor.userId());
        if (receptionUser == null || !receptionUser.isActive() || receptionUser.getRole() != Role.RECEPTION) {
            throw new ForbiddenOperationException();
        }
        Appointment original = appointmentRepository.findByIdWithDetails(appointmentId);
        if (original == null) {
            throw new ResourceNotFoundException("Appointment");
        }
        if (original.getStatus() == AppointmentStatus.CANCELLED
                || original.getStatus() == AppointmentStatus.RESCHEDULED) {
            throw new AppointmentConflictException("Cancelled or already-rescheduled appointments cannot be rescheduled.");
        }

        try {
            Long originalDoctorId = original.getDoctor().getId();
            Doctor targetDoctor = lockForReschedule(originalDoctorId, targetDoctorId);
            appointmentRepository.refresh(original);
            if (original.getStatus() == AppointmentStatus.CANCELLED
                    || original.getStatus() == AppointmentStatus.RESCHEDULED) {
                throw new AppointmentConflictException(
                        "Cancelled or already-rescheduled appointments cannot be rescheduled.");
            }
            if (!isCancellableStatus(original.getStatus())) {
                throw new AppointmentConflictException("This appointment is not available for rescheduling.");
            }
            if (targetDoctor == null || targetDoctor.getUser() == null || !targetDoctor.getUser().isActive()) {
                throw new ResourceNotFoundException("Doctor");
            }

            LocalDateTime endTime;
            try {
                endTime = newStartTime.plusMinutes(targetDoctor.getConsultationMinutes());
            } catch (DateTimeException exception) {
                throw new InvalidTimeRangeException("The appointment time is outside the supported date range.");
            }
            TimeRange requested = checkedRange(newStartTime, endTime);
            if (!newStartTime.toLocalDate().equals(endTime.toLocalDate())) {
                throw new InvalidTimeRangeException("Appointments cannot cross midnight.");
            }

            List<AvailabilitySlot> periods = availabilitySlotRepository.findByDoctorAndInterval(
                    targetDoctor.getId(), requested.start(), requested.end());
            if (periods.stream().noneMatch(period -> containsAlignedSlot(
                    period, requested.start(), requested.end(), targetDoctor.getConsultationMinutes()))) {
                throw new OutsideAvailabilityException();
            }

            // Mark the superseded appointment RESCHEDULED before checking overlap so shifting on the same doctor cleanly frees its old slot.
            original.setStatus(AppointmentStatus.RESCHEDULED);
            original.setReceptionActionRequired(false);

            if (appointmentRepository.countOverlapping(
                    targetDoctor.getId(), requested.start(), requested.end()) > 0) {
                throw new OverlapException();
            }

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

            original.setRescheduledTo(replacement);

            BookingConfirmation confirmation = new BookingConfirmation(
                    newCode,
                    targetDoctor.getUser().getFullName(),
                    requested.start(),
                    requested.end(),
                    replacement.getPatientName());
            return new RescheduleResult(original.getId(), replacement.getId(), confirmation);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Returns a staff schedule after checking role and object ownership in the service.
     * Doctors may request only their own profile; reception may request any active profile.
     */
    @Transactional
    public List<ScheduleEntry> scheduleFor(Actor actor, Long requestedDoctorId, LocalDate date) {
        authorizationService.requireAuthenticated(actor);
        if (date == null) {
            throw new InvalidTimeRangeException("A schedule date is required.");
        }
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
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime nextDayStart = date.plusDays(1).atStartOfDay();
        return appointmentRepository.findActiveByDoctorAndDay(doctorId, dayStart, nextDayStart)
                .stream()
                .map(appointment -> toScheduleEntry(doctor, appointment))
                .toList();
    }

    /** Returns future appointments in RECEPTION_ACTION_REQUIRED status needing Reception cancellation or rescheduling. */
    @Transactional
    public List<ReceptionFollowUp> receptionFollowUps(Actor actor) {
        authorizationService.requireRole(actor, Role.RECEPTION);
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

    /** Computes real dashboard counters and next BOOKED appointment for the signed-in doctor. */
    @Transactional
    public DoctorDashboardStats doctorDashboard(Actor actor) {
        authorizationService.requireRole(actor, Role.DOCTOR);
        Doctor ownDoctor = doctorRepository.findByUserIdWithDetails(actor.userId());
        if (ownDoctor == null) {
            throw new ResourceNotFoundException("Doctor profile");
        }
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

    /** Lists the authenticated doctor's own appointments, rejecting foreign doctorId parameters. */
    @Transactional
    public List<ScheduleEntry> doctorAppointments(
            Actor actor,
            Long requestedDoctorId,
            LocalDate dateOrNull,
            AppointmentStatus statusOrNull) {
        authorizationService.requireRole(actor, Role.DOCTOR);
        Doctor ownDoctor = doctorRepository.findByUserIdWithDetails(actor.userId());
        if (ownDoctor == null) {
            throw new ResourceNotFoundException("Doctor profile");
        }
        authorizationService.requireDoctorSelection(actor, requestedDoctorId, ownDoctor);
        LocalDateTime dayStart = dateOrNull == null ? null : dateOrNull.atStartOfDay();
        LocalDateTime nextDayStart = dateOrNull == null ? null : dateOrNull.plusDays(1).atStartOfDay();
        return appointmentRepository.findByDoctorWithFilters(ownDoctor.getId(), dayStart, nextDayStart, statusOrNull)
                .stream()
                .map(appointment -> toScheduleEntry(ownDoctor, appointment))
                .toList();
    }

    /**
     * Loads one appointment detail after enforcing role and doctor ownership.
     * Doctors cannot view another doctor's appointment and do not receive the patient cancellation secret.
     */
    @Transactional
    public AppointmentDetail getAppointmentDetail(Actor actor, Long appointmentId) {
        authorizationService.requireAuthenticated(actor);
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId);
        if (appointment == null) {
            throw new ResourceNotFoundException("Appointment");
        }
        authorizationService.requireDoctorOwnerOrReception(actor, appointment.getDoctor());
        Doctor doctor = appointment.getDoctor();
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

    /** Computes real clinic-wide statistics for the Reception Portal dashboard. */
    @Transactional
    public ReceptionDashboardStats receptionDashboard(Actor actor) {
        authorizationService.requireRole(actor, Role.RECEPTION);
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

    /** Lists clinic appointments for Reception with optional doctor, date, status, follow-up, and search filters. */
    @Transactional
    public List<ScheduleEntry> receptionAppointments(
            Actor actor,
            Long doctorIdOrNull,
            LocalDate dateOrNull,
            AppointmentStatus statusOrNull,
            boolean followUpOnly,
            String searchOrNull) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        LocalDateTime dayStart = dateOrNull == null ? null : dateOrNull.atStartOfDay();
        LocalDateTime nextDayStart = dateOrNull == null ? null : dateOrNull.plusDays(1).atStartOfDay();
        return appointmentRepository.findForReception(
                        doctorIdOrNull, dayStart, nextDayStart, statusOrNull, followUpOnly, searchOrNull)
                .stream()
                .map(appointment -> toScheduleEntry(appointment.getDoctor(), appointment))
                .toList();
    }

    /**
     * Builds a chronological daily timeline combining booked visits, remaining open slots,
     * and inter-period breaks while enforcing role and doctor ownership.
     */
    @Transactional
    public List<DailyTimelineItem> dailyTimeline(Actor actor, Long requestedDoctorId, LocalDate date) {
        authorizationService.requireAuthenticated(actor);
        if (date == null) {
            throw new InvalidTimeRangeException("A schedule date is required.");
        }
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
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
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

        for (int index = 0; index < periods.size(); index++) {
            AvailabilitySlot period = periods.get(index);
            if (index > 0) {
                LocalDateTime previousEnd = periods.get(index - 1).getEndTime();
                if (previousEnd.isBefore(period.getStartTime())) {
                    long breakMinutes = ChronoUnit.MINUTES.between(previousEnd, period.getStartTime());
                    items.add(new DailyTimelineItem(
                            "BREAK", doctor.getId(), null, previousEnd, period.getStartTime(),
                            breakMinutes, null, null, null, null, false, "Break / Unscheduled"));
                }
            }
            LocalDateTime cursor = period.getStartTime();
            while (step > 0 && !cursor.plusMinutes(step).isAfter(period.getEndTime())) {
                LocalDateTime slotEnd = cursor.plusMinutes(step);
                TimeRange candidate = new TimeRange(cursor, slotEnd);
                Appointment match = active.stream()
                        .filter(a -> candidate.overlaps(new TimeRange(a.getStartTime(), a.getEndTime())))
                        .findFirst()
                        .orElse(null);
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
        for (Appointment appointment : active) {
            if (emittedBookings.add(appointment.getId())) {
                items.add(toBookedTimelineItem(doctor, appointment));
            }
        }
        items.sort(java.util.Comparator.comparing(DailyTimelineItem::startTime));
        return items;
    }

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

    /** Partially masks patient display names for public cancellation preview privacy. */
    private String maskPatientName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "***";
        }
        String[] parts = rawName.trim().split("\\s+");
        StringBuilder masked = new StringBuilder();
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

    /** Converts and validates form input before any persistence operation begins. */
    private void validateRequest(AppointmentRequest request) {
        if (request == null || request.doctorId() == null || request.startTime() == null) {
            throw new InvalidTimeRangeException("Choose a doctor and an available start time.");
        }
        if (request.patientName() == null || request.patientName().isBlank()
                || request.patientName().trim().length() > 120) {
            throw new InvalidTimeRangeException("Enter a patient name of at most 120 characters.");
        }
        if (request.patientPhone() == null || request.patientPhone().isBlank()) {
            throw new InvalidTimeRangeException("Patient phone number is required.");
        }
        if (request.patientPhone().trim().length() > InputValidation.MAX_PHONE_LENGTH) {
            throw new InvalidTimeRangeException("Phone number is too long.");
        }
        if (request.patientEmail() == null || request.patientEmail().isBlank()) {
            throw new InvalidTimeRangeException("Patient email is required.");
        }
        if (!InputValidation.isValidGmail(request.patientEmail())) {
            throw new InvalidTimeRangeException(InputValidation.GMAIL_MESSAGE);
        }
    }

    /** Builds a checked interval and translates its low-level argument error to a business error. */
    private TimeRange checkedRange(LocalDateTime start, LocalDateTime end) {
        try {
            return new TimeRange(start, end);
        } catch (IllegalArgumentException exception) {
            throw new InvalidTimeRangeException("The appointment interval is invalid.");
        }
    }

    /** Requires a requested booking to match the same duration-based grid shown by SlotService. */
    private boolean containsAlignedSlot(AvailabilitySlot period, LocalDateTime start,
                                        LocalDateTime end, int durationMinutes) {
        if (durationMinutes <= 0 || period.getStartTime().isAfter(start) || period.getEndTime().isBefore(end)) {
            return false;
        }
        long offsetMinutes = ChronoUnit.MINUTES.between(period.getStartTime(), start);
        return offsetMinutes >= 0
                && period.getStartTime().plusMinutes(offsetMinutes).equals(start)
                && offsetMinutes % durationMinutes == 0;
    }

    /** Generates a cancellation code that is not already present in this database. */
    private String nextUnusedCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = codeGenerator.nextCode();
            if (appointmentRepository.findByCode(code) == null) {
                return code;
            }
        }
        throw new IllegalStateException("Could not create a unique cancellation code.");
    }

    /** Finds an appointment by code while keeping absence behavior consistent. */
    private Appointment findByCode(String code) {
        if (code == null || code.isBlank()) {
            throw new ResourceNotFoundException("Appointment");
        }
        Appointment appointment = appointmentRepository.findByCode(code.trim());
        if (appointment == null) {
            throw new ResourceNotFoundException("Appointment");
        }
        return appointment;
    }

    /** Acquires the same doctor-level write lock used by availability and booking operations. */
    private void lockAppointmentDoctor(Appointment appointment) {
        Long doctorId = appointment.getDoctor() == null ? null : appointment.getDoctor().getId();
        if (doctorId == null || doctorRepository.findByIdForUpdate(
                doctorId, clinicConfig.doctorLockTimeoutMillis()) == null) {
            throw new ResourceNotFoundException("Doctor");
        }
    }

    private boolean isCancellableStatus(AppointmentStatus status) {
        return status == AppointmentStatus.BOOKED
                || status == AppointmentStatus.RECEPTION_ACTION_REQUIRED;
    }

    /** Converts a managed entity to a JSP-safe schedule row before its transaction ends. */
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

    /** Locks involved doctor rows in ascending primary-key order so cross-doctor rescheduling cannot deadlock. */
    private Doctor lockForReschedule(Long originalDoctorId, Long targetDoctorId) {
        int timeout = clinicConfig.doctorLockTimeoutMillis();
        if (originalDoctorId.equals(targetDoctorId)) {
            return doctorRepository.findByIdForUpdate(targetDoctorId, timeout);
        }
        if (originalDoctorId < targetDoctorId) {
            doctorRepository.findByIdForUpdate(originalDoctorId, timeout);
            return doctorRepository.findByIdForUpdate(targetDoctorId, timeout);
        }
        Doctor target = doctorRepository.findByIdForUpdate(targetDoctorId, timeout);
        doctorRepository.findByIdForUpdate(originalDoctorId, timeout);
        return target;
    }

    /** Formats a human-readable summary of a replacement appointment when present. */
    private String formatRescheduledSummary(Appointment replacement) {
        if (replacement == null) {
            return null;
        }
        String doctorLabel = replacement.getDoctor() != null && replacement.getDoctor().getUser() != null
                ? replacement.getDoctor().getUser().getFullName()
                : "Doctor";
        String startText = replacement.getStartTime().toString();
        return doctorLabel + " · " + startText.substring(0, 10) + " at " + startText.substring(11, 16);
    }
}
