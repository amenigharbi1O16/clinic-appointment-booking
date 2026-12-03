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
 * Dynamically computes real bookable consultation slots, full day slot boards (tagging open,
 * booked, and past intervals), and enriched directory availability metrics directly from persisted
 * {@link Doctor} profiles, declared {@link AvailabilitySlot} periods, and active
 * {@link tn.clinic.model.AppointmentStatus#BOOKED} {@link Appointment} rows. Never serves static
 * or hardcoded slot fixtures.
 *
 * Lifecycle:
 *   {@code @Stateless} EJB executing within container-managed JTA {@code REQUIRED} transaction
 *   semantics by default (read-only slot computation). Domain {@link ResourceNotFoundException}
 *   triggers JTA rollback ({@code @ApplicationException(rollback = true)}).
 *
 * Collaborators:
 *   - Repositories: {@link DoctorRepository}, {@link AvailabilitySlotRepository},
 *     {@link AppointmentRepository}
 *   - Services: {@link ClinicConfig}, {@link DoctorService} ({@code describeSpecialty})
 *   - Models, Domain & Exceptions: {@link Doctor}, {@link AvailabilitySlot}, {@link Appointment},
 *     {@link AvailableSlot}, {@link SlotOption}, {@link DoctorDirectoryItem}, {@link DoctorSummary},
 *     {@link TimeRange}, {@link ResourceNotFoundException}
 *   - Callers (Web / REST): {@link tn.clinic.web.servlet.BookingServlet},
 *     {@link tn.clinic.web.servlet.DoctorDashboardServlet},
 *     {@link tn.clinic.web.servlet.DoctorListServlet},
 *     {@link tn.clinic.web.servlet.DoctorProfileServlet}, {@link tn.clinic.web.servlet.HomeServlet},
 *     {@link tn.clinic.web.servlet.ReceptionBookingServlet},
 *     {@link tn.clinic.web.servlet.ReceptionDoctorsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionRescheduleServlet},
 *     {@link tn.clinic.web.servlet.ScheduleServlet}, {@link tn.clinic.web.servlet.SlotListServlet},
 *     {@link tn.clinic.rest.DoctorResource}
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
     * Computes strictly open future consultation slots for an active doctor on {@code date},
     * issuing only two day-scoped queries (availability periods and active bookings) instead of
     * querying per candidate slot.
     *
     * @param doctorId active doctor primary key
     * @param date target consultation date
     * @return chronological list of open {@link AvailableSlot} intervals
     * @throws IllegalArgumentException when {@code doctorId} or {@code date} is {@code null}
     * @throws ResourceNotFoundException when the doctor is missing or deactivated
     */
    public List<AvailableSlot> findOpenSlots(Long doctorId, LocalDate date) {
        // Require non-null doctor ID and calendar date
        if (doctorId == null || date == null) {
            throw new IllegalArgumentException("Doctor and date are required.");
        }
        // Load doctor and verify active staff status
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Guard against invalid non-positive consultation durations before stepping across periods
        if (doctor.getConsultationMinutes() <= 0) {
            throw new IllegalStateException("Doctor consultation length must be positive.");
        }

        // Build full slot board once and extract only future, conflict-free slots
        List<SlotOption> board = buildSlotBoard(doctor, date);
        List<AvailableSlot> open = new ArrayList<>();
        for (SlotOption option : board) {
            // Keep only slots currently bookable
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
     * Returns the full consultation slot board across an active doctor's declared availability
     * windows on {@code date}, labeling every candidate slot as {@code Available}, {@code Booked},
     * or {@code Past}.
     *
     * @param doctorId active doctor primary key
     * @param date target schedule date
     * @return chronological list of {@link SlotOption} entries
     * @throws IllegalArgumentException when {@code doctorId} or {@code date} is {@code null}
     * @throws ResourceNotFoundException when the doctor is missing or deactivated
     */
    public List<SlotOption> findSlotBoard(Long doctorId, LocalDate date) {
        // Require non-null doctor ID and calendar date
        if (doctorId == null || date == null) {
            throw new IllegalArgumentException("Doctor and date are required.");
        }
        // Load doctor and verify active staff status
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
            throw new ResourceNotFoundException("Doctor");
        }
        // Guard against invalid non-positive consultation durations
        if (doctor.getConsultationMinutes() <= 0) {
            throw new IllegalStateException("Doctor consultation length must be positive.");
        }
        // Generate day slot board using single day-range queries
        return buildSlotBoard(doctor, date);
    }

    /**
     * Builds enriched public doctor directory cards filtered by specialty, target date,
     * open-availability toggle, and consultation duration bucket, computing both open slot count
     * on {@code targetDate} and the next available slot over a 7-day lookahead horizon.
     *
     * @param specialtyId optional specialty primary key filter
     * @param targetDate optional date for open-slot counts (defaults to clinic tomorrow when {@code null})
     * @param availableOnly when {@code true}, excludes doctors with zero open slots on {@code effectiveDate}
     * @param durationFilter optional duration filter ({@code short}, {@code standard}, {@code extended}, or minutes)
     * @return list of enriched {@link DoctorDirectoryItem} cards
     */
    public List<DoctorDirectoryItem> findDirectoryDoctors(
            Long specialtyId,
            LocalDate targetDate,
            boolean availableOnly,
            String durationFilter) {
        // Default directory date to clinic tomorrow when caller does not specify a date
        LocalDate effectiveDate = targetDate == null ? clinicConfig.now().toLocalDate().plusDays(1) : targetDate;
        // Query all active doctors or restrict to the selected specialty
        List<Doctor> doctors = specialtyId == null
                ? doctorRepository.findAllActive()
                : doctorRepository.findAllActiveBySpecialtyId(specialtyId);
        LocalDateTime now = clinicConfig.now();
        LocalDate today = now.toLocalDate();

        // Evaluate slot availability and 7-day next-available timestamps for each matching doctor
        List<DoctorDirectoryItem> items = new ArrayList<>();
        for (Doctor doctor : doctors) {
            // Skip doctors with invalid step length or outside the requested consultation duration filter
            if (doctor.getConsultationMinutes() <= 0 || !matchesDuration(doctor.getConsultationMinutes(), durationFilter)) {
                continue;
            }
            // Compute open slots on the chosen effectiveDate
            List<SlotOption> dateBoard = buildSlotBoard(doctor, effectiveDate);
            int openOnDate = (int) dateBoard.stream().filter(SlotOption::available).count();
            // Exclude doctors without open slots when the "Available only" filter is active
            if (availableOnly && openOnDate == 0) {
                continue;
            }
            // Scan a 7-day horizon to find the doctor's earliest upcoming bookable start time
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

    /**
     * Generates consultation-duration-aligned candidate slots across a doctor's declared
     * availability windows for {@code date} using two day-bounded queries (slots + active bookings).
     *
     * @param doctor active managed {@link Doctor}
     * @param date target calendar date
     * @return ordered list of {@link SlotOption} entries for the day
     */
    private List<SlotOption> buildSlotBoard(Doctor doctor, LocalDate date) {
        // Compute half-open day window [date 00:00, date+1 00:00)
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        // Fetch day's declared working windows and active BOOKED appointments in two bulk queries
        List<AvailabilitySlot> availability = availabilitySlotRepository
                .findByDoctorAndInterval(doctor.getId(), dayStart, dayEnd);
        List<Appointment> booked = appointmentRepository
                .findActiveByDoctorAndDay(doctor.getId(), dayStart, dayEnd);
        LocalDateTime now = clinicConfig.now();

        // Step through each availability window in fixed consultationMinutes increments
        Map<LocalDateTime, SlotOption> byStart = new LinkedHashMap<>();
        for (AvailabilitySlot period : availability) {
            LocalDateTime candidateStart = period.getStartTime();
            // Emit candidate slots while a full consultation fits inside the declared period
            while (candidateStart.plusMinutes(doctor.getConsultationMinutes())
                    .compareTo(period.getEndTime()) <= 0) {
                LocalDateTime candidateEnd = candidateStart.plusMinutes(doctor.getConsultationMinutes());
                TimeRange candidate = new TimeRange(candidateStart, candidateEnd);
                // Check overlap against active BOOKED visits only (CANCELLED/RESCHEDULED/CONFLICT do not block)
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
                // Advance cursor to the next aligned consultation boundary
                candidateStart = candidateEnd;
            }
        }
        return new ArrayList<>(byStart.values());
    }

    /**
     * Scans up to {@code horizonDays} days ahead using two horizon-bounded queries to locate the
     * earliest future bookable slot start timestamp for a doctor.
     *
     * @param doctor active {@link Doctor}
     * @param now clinic-local reference timestamp
     * @param horizonDays number of forward days to inspect
     * @return earliest open slot start timestamp, or {@code null} if fully booked/unscheduled
     */
    private LocalDateTime findNextAvailableStart(Doctor doctor, LocalDateTime now, int horizonDays) {
        // Compute half-open lookahead horizon [today 00:00, today + horizonDays + 1 00:00)
        LocalDateTime rangeStart = now.toLocalDate().atStartOfDay();
        LocalDateTime rangeEnd = now.toLocalDate().plusDays(horizonDays + 1L).atStartOfDay();
        // Load all declared working windows across the horizon
        List<AvailabilitySlot> periods = availabilitySlotRepository
                .findByDoctorAndInterval(doctor.getId(), rangeStart, rangeEnd);
        // Short-circuit immediately when no availability windows exist in the horizon
        if (periods.isEmpty()) {
            return null;
        }
        // Load all active BOOKED appointments across the same horizon
        List<Appointment> booked = appointmentRepository
                .findActiveByDoctorAndDay(doctor.getId(), rangeStart, rangeEnd);
        // Sort periods chronologically and return the first unconflicted future slot start
        return periods.stream()
                .sorted(Comparator.comparing(AvailabilitySlot::getStartTime))
                .map(period -> {
                    LocalDateTime cursor = period.getStartTime();
                    // Walk consultation-sized increments within the period
                    while (cursor.plusMinutes(doctor.getConsultationMinutes()).compareTo(period.getEndTime()) <= 0) {
                        LocalDateTime end = cursor.plusMinutes(doctor.getConsultationMinutes());
                        TimeRange candidate = new TimeRange(cursor, end);
                        // Verify candidate does not overlap any active BOOKED appointment
                        boolean conflicts = booked.stream().anyMatch(a ->
                                candidate.overlaps(new TimeRange(a.getStartTime(), a.getEndTime())));
                        // Return the earliest slot starting strictly in the future without overlap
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

    /** Matches a doctor's consultation duration against named filter buckets or exact minute strings. */
    private boolean matchesDuration(int minutes, String durationFilter) {
        // Match all durations when no filter is specified
        if (durationFilter == null || durationFilter.isBlank()) {
            return true;
        }
        // Evaluate named duration presets or fall back to exact integer parsing
        return switch (durationFilter) {
            case "short" -> minutes <= 20;
            case "standard" -> minutes > 20 && minutes <= 35;
            case "extended" -> minutes > 35;
            default -> {
                try {
                    yield minutes == Integer.parseInt(durationFilter.trim());
                } catch (NumberFormatException ignored) {
                    // Ignore malformed duration filter values rather than failing public search
                    yield true;
                }
            }
        };
    }
}
