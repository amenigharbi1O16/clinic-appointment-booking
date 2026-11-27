package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.transaction.Transactional;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.domain.ReceptionFollowUp;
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
import java.util.regex.Pattern;

/**
 * Transactional application service for booking, cancellation, and staff schedules.
 * This is a CDI service so Jakarta Transactions @Transactional applies; existing
 * AuthService and DoctorService remain the required @Stateless EJB services.
 */
@ApplicationScoped
public class AppointmentService {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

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
            appointment.setPatientPhone(blankToNull(request.patientPhone()));
            appointment.setPatientEmail(blankToNull(request.patientEmail()));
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
     * and enforces the project rule that patients cancel at least one hour before start.
     */
    @Transactional
    public void cancel(String code) {
        Appointment appointment = findByCode(code);
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            return;
        }
        LocalDateTime cutoff = appointment.getStartTime().minusHours(1);
        if (clinicConfig.now().isAfter(cutoff)) {
            throw new CancellationWindowClosedException();
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setReceptionActionRequired(false);
    }

    /** Cancels a flagged appointment for reception without applying the patient self-cancel cutoff. */
    @Transactional
    public void cancelForReception(Actor actor, String code) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        Appointment appointment = findByCode(code);
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            return;
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setReceptionActionRequired(false);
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

    /** Returns future appointments that availability changes have marked for reception. */
    @Transactional
    public List<ReceptionFollowUp> receptionFollowUps(Actor actor) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        return appointmentRepository.findReceptionFollowUps(clinicConfig.now())
                .stream()
                .map(appointment -> new ReceptionFollowUp(
                        appointment.getCode(),
                        appointment.getDoctor().getUser().getFullName(),
                        appointment.getPatientName(),
                        appointment.getStartTime()))
                .toList();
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
        if (request.patientPhone() != null && request.patientPhone().length() > 40) {
            throw new InvalidTimeRangeException("Phone number is too long.");
        }
        if (request.patientEmail() != null && !request.patientEmail().isBlank()
                && (!EMAIL_PATTERN.matcher(request.patientEmail()).matches()
                || request.patientEmail().length() > 254)) {
            throw new InvalidTimeRangeException("Enter a valid email address.");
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

    /** Normalizes optional text fields to null so blank values are not stored as data. */
    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
