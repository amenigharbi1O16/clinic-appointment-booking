package tn.clinic.security;

import tn.clinic.model.Role;

import java.io.Serializable;
import java.util.Objects;

/**
 * Immutable identity snapshot kept in the server-side HTTP session.
 * It contains authorization data, never a password or password hash.
 */
public record Actor(Long userId, String email, Role role) implements Serializable {

    /** Rejects incomplete identities so downstream authorization checks stay simple. */
    public Actor {
        Objects.requireNonNull(userId, "userId must be provided");
        Objects.requireNonNull(email, "email must be provided");
        Objects.requireNonNull(role, "role must be provided");
    }
}
