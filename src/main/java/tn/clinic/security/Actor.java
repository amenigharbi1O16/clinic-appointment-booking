package tn.clinic.security;

import tn.clinic.model.Role;

import java.io.Serializable;
import java.util.Objects;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Immutable {@link Serializable} staff identity snapshot stored in the server-side HTTP session
 * after login; carries only authorization fields and never holds a password or BCrypt hash.
 *
 * <p><b>Collaborators:</b> Created by {@code StaffSessions} ({@code LoginServlet},
 * {@code AuthResource}); verified by {@code SecurityFilter}, {@code RestSecurityFilter}, and
 * {@code UserService#isActiveActor}; wrapped in {@code ActorPrincipal} for JAX-RS
 * {@code SecurityContext}; enforced by {@code AuthorizationService}, {@code AppointmentService},
 * {@code AvailabilityService}, {@code DoctorService}, and protected staff servlets/resources.</p>
 *
 * @param userId persistent staff {@code User} primary key
 * @param email  normalized staff sign-in email address
 * @param role   authoritative staff {@link Role} ({@code DOCTOR} or {@code RECEPTION})
 */
public record Actor(Long userId, String email, Role role) implements Serializable {

    /**
     * Compact canonical constructor rejecting incomplete identities so downstream authorization
     * guards can rely on non-null user metadata.
     */
    public Actor {
        // Reject null userId to guarantee reliable ownership and audit-trail checks.
        Objects.requireNonNull(userId, "userId must be provided");
        // Reject null email so session identity metadata always remains complete.
        Objects.requireNonNull(email, "email must be provided");
        // Reject null role to prevent ambiguous role-based access decisions.
        Objects.requireNonNull(role, "role must be provided");
    }
}
