package tn.clinic.service;

import jakarta.ejb.Singleton;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Centralizes clinic timezone, injectable clock, and pessimistic lock timeout settings.
 *
 * <p><b>MISSION:</b> Ensure deterministic {@code Africa/Tunis} temporal logic across booking,
 * slot computation, and cancellation cutoffs in both production and unit tests.<br>
 * <b>Flow:</b> Injected as {@code @Singleton} into services to supply {@code now()}, {@code zoneId()},
 * and {@code doctorLockTimeoutMillis()}.</p>
 */
@Singleton
public class ClinicConfig {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Africa/Tunis");
    private static final int DOCTOR_LOCK_TIMEOUT_MILLIS = 5_000;

    private final Clock clock;

    /** Creates the production clock using the clinic's documented time zone. */
    public ClinicConfig() {
        this(Clock.system(CLINIC_ZONE));
    }

    /** Creates a configuration with a supplied clock, mainly for deterministic tests. */
    public ClinicConfig(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must be provided");
    }

    /** Returns the time zone used to interpret all LocalDateTime values. */
    public ZoneId zoneId() {
        return CLINIC_ZONE;
    }

    /** Returns the clock used by services instead of calling LocalDateTime.now directly. */
    public Clock clock() {
        return clock;
    }

    /** Returns the current clinic-local time from the injectable clock. */
    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    /** Returns the maximum time a competing booking waits for the doctor lock. */
    public int doctorLockTimeoutMillis() {
        return DOCTOR_LOCK_TIMEOUT_MILLIS;
    }
}
