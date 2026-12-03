package tn.clinic.model;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Defines the two staff authorization roles recognized by the clinic system (patients remain
 * anonymous and have no User or Role rows). Persisted on {@link User}, stored in {@code Actor},
 * and enforced by {@code AuthorizationService}, {@code SecurityFilter}, {@code RestSecurityFilter},
 * {@code UserRepository}, and staff services/servlets.
 */
public enum Role {
    /** Clinical practitioner permitted to manage own availability and view own appointments/schedule. */
    DOCTOR,
    /** Front-desk administrator permitted to manage staff accounts, clinic bookings, and follow-ups. */
    RECEPTION
}
