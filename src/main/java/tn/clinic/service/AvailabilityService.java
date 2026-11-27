package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import jakarta.transaction.Transactional;
import tn.clinic.domain.AvailabilityPeriod;
import tn.clinic.domain.TimeRange;
import tn.clinic.model.Appointment;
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

/** Transactional operations for doctor availability and affected-booking flags. */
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

    /** Lists one doctor's declared periods for the chosen day after checking staff ownership. */
    @Transactional
    public List<AvailabilityPeriod> periodsFor(Actor actor, Long requestedDoctorId, LocalDate date) {
        if (date == null) {
            throw new InvalidTimeRangeException("Choose a date.");
        }
        Doctor doctor = resolveManagedDoctor(actor, requestedDoctorId, false);
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        return availabilitySlotRepository.findByDoctorAndInterval(doctor.getId(), start, end)
                .stream()
                .map(slot -> new AvailabilityPeriod(slot.getId(), slot.getStartTime(), slot.getEndTime()))
                .toList();
    }

    /**
     * Adds a same-day, non-overlapping period while holding the doctor's row lock.
     * Existing appointments are preserved and their reception flags are recalculated.
     */
    @Transactional
    public void addPeriod(Actor actor, Long doctorId, LocalDateTime start, LocalDateTime end) {
        validateAvailabilityRange(start, end);
        try {
            Doctor doctor = resolveManagedDoctor(actor, doctorId, true);
            if (!availabilitySlotRepository.findByDoctorAndInterval(
                    doctor.getId(), start, end).isEmpty()) {
                throw new AvailabilityConflictException();
            }
            AvailabilitySlot slot = new AvailabilitySlot();
            slot.setDoctor(doctor);
            slot.setStartTime(start);
            slot.setEndTime(end);
            availabilitySlotRepository.save(slot);
            recalculateFutureFlags(doctor);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /**
     * Deletes one declared period under the doctor lock. Unlike the guide's simpler
     * refusal option, this project preserves BOOKED appointments and flags uncovered ones
     * for reception, matching docs/design-note.md.
     */
    @Transactional
    public void removePeriod(Actor actor, Long slotId) {
        AvailabilitySlot found = availabilitySlotRepository.findById(slotId);
        if (found == null) {
            throw new ResourceNotFoundException("Availability period");
        }
        Long doctorId = found.getDoctor().getId();
        try {
            Doctor doctor = resolveManagedDoctor(actor, doctorId, true);
            AvailabilitySlot managed = availabilitySlotRepository.findById(slotId);
            if (managed == null || !managed.getDoctor().getId().equals(doctor.getId())) {
                throw new ResourceNotFoundException("Availability period");
            }
            availabilitySlotRepository.delete(managed);
            recalculateFutureFlags(doctor);
        } catch (LockTimeoutException | PessimisticLockException exception) {
            throw new tn.clinic.service.exception.LockTimeoutException();
        }
    }

    /** Rechecks future bookings after a receptionist activates or deactivates their doctor. */
    @Transactional
    public void refreshFutureFlagsForDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        recalculateFutureFlags(doctor);
    }

    /** Resolves the current doctor's own profile or an explicitly selected profile for reception. */
    private Doctor resolveManagedDoctor(Actor actor, Long requestedDoctorId, boolean lock) {
        authorizationService.requireAuthenticated(actor);
        Long doctorId = requestedDoctorId;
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
        if (doctorId == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        Doctor doctor = lock
                ? doctorRepository.findByIdForUpdate(doctorId, clinicConfig.doctorLockTimeoutMillis())
                : doctorRepository.findById(doctorId);
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor");
        }
        if (doctor.getUser() == null || !doctor.getUser().isActive()) {
            throw new ResourceNotFoundException("Active doctor");
        }
        return doctor;
    }

    /** Checks ordering and the clinic rule that one availability period cannot cross midnight. */
    private void validateAvailabilityRange(LocalDateTime start, LocalDateTime end) {
        try {
            new TimeRange(start, end);
        } catch (RuntimeException exception) {
            throw new InvalidTimeRangeException("The availability start must be before its end.");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new InvalidTimeRangeException("An availability period cannot cross midnight.");
        }
    }

    /** Sets each future BOOKED appointment to flagged exactly when no current period covers it. */
    private void recalculateFutureFlags(Doctor doctor) {
        List<Appointment> future = appointmentRepository.findFutureBookedByDoctor(
                doctor.getId(), clinicConfig.now());
        boolean doctorActive = doctor.getUser() != null && doctor.getUser().isActive();
        for (Appointment appointment : future) {
            boolean covered = doctorActive && availabilitySlotRepository.existsCoveringInterval(
                    doctor.getId(), appointment.getStartTime(), appointment.getEndTime());
            appointment.setReceptionActionRequired(!covered);
        }
    }
}
