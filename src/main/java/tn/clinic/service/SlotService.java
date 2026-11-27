package tn.clinic.service;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.domain.TimeRange;
import tn.clinic.model.Appointment;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Calculates the public list of open appointment intervals for one doctor and day. */
@Stateless
public class SlotService {

    @Inject
    private DoctorRepository doctorRepository;

    @Inject
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Inject
    private AppointmentRepository appointmentRepository;

    @Inject
    private ClinicConfig clinicConfig;

    /**
     * Builds appointment-sized candidates from availability, removes past or overlapping
     * intervals, and uses one appointment query for the whole day instead of one per slot.
     */
    public List<AvailableSlot> findOpenSlots(Long doctorId, LocalDate date) {
        if (doctorId == null || date == null) {
            throw new IllegalArgumentException("Doctor and date are required.");
        }
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
            throw new ResourceNotFoundException("Doctor");
        }
        if (doctor.getConsultationMinutes() <= 0) {
            throw new IllegalStateException("Doctor consultation length must be positive.");
        }

        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        List<AvailabilitySlot> availability = availabilitySlotRepository
                .findByDoctorAndInterval(doctorId, dayStart, dayEnd);
        List<Appointment> booked = appointmentRepository
                .findActiveByDoctorAndDay(doctorId, dayStart, dayEnd);
        LocalDateTime now = clinicConfig.now();

        Map<LocalDateTime, AvailableSlot> openByStart = new LinkedHashMap<>();
        for (AvailabilitySlot period : availability) {
            LocalDateTime candidateStart = period.getStartTime();
            while (candidateStart.plusMinutes(doctor.getConsultationMinutes())
                    .compareTo(period.getEndTime()) <= 0) {
                LocalDateTime candidateEnd = candidateStart.plusMinutes(doctor.getConsultationMinutes());
                TimeRange candidate = new TimeRange(candidateStart, candidateEnd);
                boolean conflicts = booked.stream().anyMatch(appointment ->
                        candidate.overlaps(new TimeRange(appointment.getStartTime(), appointment.getEndTime())));
                if (candidateStart.isAfter(now) && !conflicts) {
                    openByStart.putIfAbsent(candidateStart, new AvailableSlot(
                            doctorId,
                            doctor.getUser().getFullName(),
                            candidateStart,
                            candidateEnd,
                            doctor.getConsultationMinutes()
                    ));
                }
                candidateStart = candidateEnd;
            }
        }
        return new ArrayList<>(openByStart.values());
    }
}
