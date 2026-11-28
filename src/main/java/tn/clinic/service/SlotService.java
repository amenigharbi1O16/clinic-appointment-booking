package tn.clinic.service;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.domain.DoctorDirectoryItem;
import tn.clinic.domain.DoctorSummary;
import tn.clinic.domain.SlotOption;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Dynamically calculates real bookable appointment slots and directory availability metrics
 * from persisted doctor profiles, declared AvailabilitySlot windows, and active BOOKED
 * appointments. Never serves hardcoded slots or booked states.
 *
 * Flow:
 *   Public / Reception / Doctor Servlet or DoctorResource
 *     -> SlotService (@Stateless)
 *          -> DoctorRepository / AvailabilitySlotRepository / AppointmentRepository -> DB
 */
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

        List<SlotOption> board = buildSlotBoard(doctor, date);
        List<AvailableSlot> open = new ArrayList<>();
        for (SlotOption option : board) {
            if (option.available()) {
                open.add(new AvailableSlot(
                        option.doctorId(),
                        option.doctorName(),
                        option.startTime(),
                        option.endTime(),
                        option.consultationMinutes()));
            }
        }
        return open;
    }

    /**
     * Lists every consultation slot across a doctor's declared availability windows on a date,
     * tagging each slot as available or disabled (booked/past) for UI clarity.
     */
    public List<SlotOption> findSlotBoard(Long doctorId, LocalDate date) {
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
        return buildSlotBoard(doctor, date);
    }

    /** Builds enriched public directory cards filtered by specialty, selected date, open availability, and length. */
    public List<DoctorDirectoryItem> findDirectoryDoctors(
            Long specialtyId,
            LocalDate targetDate,
            boolean availableOnly,
            String durationFilter) {
        LocalDate effectiveDate = targetDate == null ? clinicConfig.now().toLocalDate().plusDays(1) : targetDate;
        List<Doctor> doctors = specialtyId == null
                ? doctorRepository.findAllActive()
                : doctorRepository.findAllActiveBySpecialtyId(specialtyId);
        LocalDateTime now = clinicConfig.now();
        LocalDate today = now.toLocalDate();

        List<DoctorDirectoryItem> items = new ArrayList<>();
        for (Doctor doctor : doctors) {
            if (doctor.getConsultationMinutes() <= 0 || !matchesDuration(doctor.getConsultationMinutes(), durationFilter)) {
                continue;
            }
            List<SlotOption> dateBoard = buildSlotBoard(doctor, effectiveDate);
            int openOnDate = (int) dateBoard.stream().filter(SlotOption::available).count();
            if (availableOnly && openOnDate == 0) {
                continue;
            }
            LocalDateTime nextAvailable = findNextAvailableStart(doctor, now, 7);
            boolean availableToday = nextAvailable != null && nextAvailable.toLocalDate().equals(today);
            DoctorSummary summary = new DoctorSummary(
                    doctor.getId(),
                    doctor.getUser().getFullName(),
                    doctor.getSpecialty().getName(),
                    doctor.getConsultationMinutes());
            String description = DoctorService.describeSpecialty(doctor.getSpecialty().getName());
            items.add(new DoctorDirectoryItem(summary, description, openOnDate, nextAvailable, availableToday));
        }
        return items;
    }

    /** Generates consultation-step options from a day's declared availability windows using one appointment query. */
    private List<SlotOption> buildSlotBoard(Doctor doctor, LocalDate date) {
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        List<AvailabilitySlot> availability = availabilitySlotRepository
                .findByDoctorAndInterval(doctor.getId(), dayStart, dayEnd);
        List<Appointment> booked = appointmentRepository
                .findActiveByDoctorAndDay(doctor.getId(), dayStart, dayEnd);
        LocalDateTime now = clinicConfig.now();

        Map<LocalDateTime, SlotOption> byStart = new LinkedHashMap<>();
        for (AvailabilitySlot period : availability) {
            LocalDateTime candidateStart = period.getStartTime();
            while (candidateStart.plusMinutes(doctor.getConsultationMinutes())
                    .compareTo(period.getEndTime()) <= 0) {
                LocalDateTime candidateEnd = candidateStart.plusMinutes(doctor.getConsultationMinutes());
                TimeRange candidate = new TimeRange(candidateStart, candidateEnd);
                boolean conflicts = booked.stream().anyMatch(appointment ->
                        candidate.overlaps(new TimeRange(appointment.getStartTime(), appointment.getEndTime())));
                boolean inFuture = candidateStart.isAfter(now);
                boolean available = inFuture && !conflicts;
                String statusLabel = available ? "Available" : (conflicts ? "Booked" : "Past");
                byStart.putIfAbsent(candidateStart, new SlotOption(
                        doctor.getId(),
                        doctor.getUser().getFullName(),
                        candidateStart,
                        candidateEnd,
                        doctor.getConsultationMinutes(),
                        available,
                        statusLabel));
                candidateStart = candidateEnd;
            }
        }
        return new ArrayList<>(byStart.values());
    }

    /** Finds the earliest bookable slot start over the next horizonDays using two horizon queries. */
    private LocalDateTime findNextAvailableStart(Doctor doctor, LocalDateTime now, int horizonDays) {
        LocalDateTime rangeStart = now.toLocalDate().atStartOfDay();
        LocalDateTime rangeEnd = now.toLocalDate().plusDays(horizonDays + 1L).atStartOfDay();
        List<AvailabilitySlot> periods = availabilitySlotRepository
                .findByDoctorAndInterval(doctor.getId(), rangeStart, rangeEnd);
        if (periods.isEmpty()) {
            return null;
        }
        List<Appointment> booked = appointmentRepository
                .findActiveByDoctorAndDay(doctor.getId(), rangeStart, rangeEnd);
        return periods.stream()
                .sorted(Comparator.comparing(AvailabilitySlot::getStartTime))
                .map(period -> {
                    LocalDateTime cursor = period.getStartTime();
                    while (cursor.plusMinutes(doctor.getConsultationMinutes()).compareTo(period.getEndTime()) <= 0) {
                        LocalDateTime end = cursor.plusMinutes(doctor.getConsultationMinutes());
                        TimeRange candidate = new TimeRange(cursor, end);
                        boolean conflicts = booked.stream().anyMatch(a ->
                                candidate.overlaps(new TimeRange(a.getStartTime(), a.getEndTime())));
                        if (cursor.isAfter(now) && !conflicts) {
                            return cursor;
                        }
                        cursor = end;
                    }
                    return null;
                })
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private boolean matchesDuration(int minutes, String durationFilter) {
        if (durationFilter == null || durationFilter.isBlank()) {
            return true;
        }
        return switch (durationFilter) {
            case "short" -> minutes <= 20;
            case "standard" -> minutes > 20 && minutes <= 35;
            case "extended" -> minutes > 35;
            default -> {
                try {
                    yield minutes == Integer.parseInt(durationFilter.trim());
                } catch (NumberFormatException ignored) {
                    yield true;
                }
            }
        };
    }
}
