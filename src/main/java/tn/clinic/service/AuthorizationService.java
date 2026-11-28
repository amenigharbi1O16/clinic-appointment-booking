package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.AuthenticationRequiredException;
import tn.clinic.service.exception.ForbiddenOperationException;

/**
 * Centralizes server-side role and doctor-ownership guards shared by Web and REST entry points.
 *
 * <p><b>MISSION:</b> Prevent horizontal (IDOR) and vertical privilege escalation inside business
 * services regardless of UI menu state.<br>
 * <b>Flow:</b> Invoked at entry of service methods to validate {@link Actor} presence, strict
 * {@link Role}, self-doctor binding, and appointment ownership.</p>
 */
@ApplicationScoped
public class AuthorizationService {

    /** Requires an authenticated staff identity and returns it for fluent checks. */
    public Actor requireAuthenticated(Actor actor) {
        if (actor == null) {
            throw new AuthenticationRequiredException();
        }
        return actor;
    }

    /** Requires the actor to have the exact role needed for an operation. */
    public Actor requireRole(Actor actor, Role requiredRole) {
        requireAuthenticated(actor);
        if (actor.role() != requiredRole) {
            throw new ForbiddenOperationException();
        }
        return actor;
    }

    /** Allows reception or the doctor whose own profile is being accessed. */
    public void requireDoctorOwnerOrReception(Actor actor, Doctor doctor) {
        requireAuthenticated(actor);
        if (actor.role() == Role.RECEPTION) {
            return;
        }
        if (actor.role() != Role.DOCTOR
                || doctor == null
                || doctor.getUser() == null
                || !actor.userId().equals(doctor.getUser().getId())) {
            throw new ForbiddenOperationException();
        }
    }

    /** Rejects a doctor who explicitly selects a different profile, even if the servlet URL is protected. */
    public void requireDoctorSelection(Actor actor, Long requestedDoctorId, Doctor ownProfile) {
        requireDoctorOwnerOrReception(actor, ownProfile);
        if (actor.role() == Role.DOCTOR && requestedDoctorId != null
                && !requestedDoctorId.equals(ownProfile.getId())) {
            throw new ForbiddenOperationException();
        }
    }
}
