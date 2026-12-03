package tn.clinic.rest.security;

import tn.clinic.security.Actor;

import java.security.Principal;
import java.util.Objects;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Bridges the verified HTTP-session {@link Actor} into the JAX-RS {@code SecurityContext}.
 *
 * <p><b>Security Context:</b> Instantiated by {@code RestSecurityFilter} after verifying the
 * session {@code actor} attribute against active database users, then read by
 * {@code AppointmentResource} and {@code DoctorResource} via {@code SecurityContext}.</p>
 */
public final class ActorPrincipal implements Principal {
    private final Actor actor;

    /**
     * Wraps a session actor that {@code RestSecurityFilter} has already validated.
     *
     * @param actor verified staff identity snapshot (never null)
     */
    public ActorPrincipal(Actor actor) {
        // Reject null actors at construction time so downstream resources can trust the principal.
        this.actor = Objects.requireNonNull(actor, "actor must be provided");
    }

    /**
     * Returns the wrapped session actor so REST resources can delegate role and ownership checks
     * to backend services.
     *
     * @return verified {@link Actor} identity
     */
    public Actor actor() {
        return actor;
    }

    /**
     * Returns the authenticated staff email as the standard {@link Principal} name.
     *
     * @return staff account email address
     */
    @Override
    public String getName() {
        return actor.email();
    }
}
