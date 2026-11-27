package tn.clinic.rest.security;

import tn.clinic.security.Actor;

import java.security.Principal;
import java.util.Objects;

/** Carries the already-verified session actor through the JAX-RS SecurityContext. */
public final class ActorPrincipal implements Principal {
    private final Actor actor;

    /** Wraps an actor that the REST security filter has already validated. */
    public ActorPrincipal(Actor actor) {
        this.actor = Objects.requireNonNull(actor, "actor must be provided");
    }

    /** Returns the session actor so a resource can delegate role and ownership checks. */
    public Actor actor() {
        return actor;
    }

    /** Returns the authenticated staff email as the principal name. */
    @Override
    public String getName() {
        return actor.email();
    }
}
