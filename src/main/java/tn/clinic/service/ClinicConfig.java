package tn.clinic.service;

import jakarta.ejb.Singleton;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Centralizes clinic-wide temporal and concurrency settings: the canonical {@code Africa/Tunis}
 * time zone, an injectable {@link Clock} for deterministic time comparisons, and the
 * {@code PESSIMISTIC_WRITE} doctor lock wait timeout ({@value #DOCTOR_LOCK_TIMEOUT_MILLIS} ms).
 *
 * Lifecycle:
 *   {@code @Singleton} EJB shared across the application; supplies deterministic clinic timestamps
 *   without performing database writes.
 *
 * Collaborators:
 *   - Services: {@link AppointmentService}, {@link AvailabilityService}, {@link DataSeeder},
 *     {@link SlotService}, {@link UserService}
 *   - Servlets: {@link tn.clinic.web.servlet.AvailabilityServlet},
 *     {@link tn.clinic.web.servlet.CancelServlet}, {@link tn.clinic.web.servlet.DoctorDashboardServlet},
 *     {@link tn.clinic.web.servlet.DoctorListServlet}, {@link tn.clinic.web.servlet.DoctorProfileServlet},
 *     {@link tn.clinic.web.servlet.HomeServlet}, {@link tn.clinic.web.servlet.ReceptionAppointmentsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionBookingServlet}, {@link tn.clinic.web.servlet.ReceptionDoctorsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionHomeServlet}, {@link tn.clinic.web.servlet.ReceptionRescheduleServlet},
 *     {@link tn.clinic.web.servlet.ScheduleServlet}, {@link tn.clinic.web.servlet.SlotListServlet},
 *     {@link tn.clinic.web.servlet.StaffAppointmentDetailServlet}
 */
@Singleton
public class ClinicConfig {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Africa/Tunis");
    private static final int DOCTOR_LOCK_TIMEOUT_MILLIS = 5_000;

    private final Clock clock;

    /**
     * Creates the default production configuration anchored to the system clock in the
     * {@code Africa/Tunis} clinic time zone.
     */
    public ClinicConfig() {
        // Initialize production singleton with Africa/Tunis system clock
        this(Clock.system(CLINIC_ZONE));
    }

    /**
     * Creates a configuration backed by an explicit {@link Clock}, enabling deterministic
     * unit testing of booking, slot filtering, passed-appointment guards, and cancellation cutoffs.
     *
     * @param clock non-null time source
     */
    public ClinicConfig(Clock clock) {
        // Require a non-null clock instance for all temporal calculations
        this.clock = Objects.requireNonNull(clock, "clock must be provided");
    }

    /**
     * Returns the clinic's canonical time zone ({@code Africa/Tunis}) used to interpret all
     * {@link LocalDateTime} scheduling values.
     *
     * @return clinic {@link ZoneId}
     */
    public ZoneId zoneId() {
        return CLINIC_ZONE;
    }

    /**
     * Returns the injectable {@link Clock} used by services instead of calling
     * {@code LocalDateTime.now()} directly.
     *
     * @return configured {@link Clock}
     */
    public Clock clock() {
        return clock;
    }

    /**
     * Returns the current clinic-local timestamp derived from the injectable {@link Clock}.
     *
     * @return current clinic-local {@link LocalDateTime}
     */
    public LocalDateTime now() {
        // Read current instant through the injected clock so tests can freeze or advance time
        return LocalDateTime.now(clock);
    }

    /**
     * Returns the maximum duration in milliseconds a competing transaction waits when acquiring a
     * {@code PESSIMISTIC_WRITE} lock on a doctor row.
     *
     * @return lock timeout in milliseconds
     */
    public int doctorLockTimeoutMillis() {
        return DOCTOR_LOCK_TIMEOUT_MILLIS;
    }
}
