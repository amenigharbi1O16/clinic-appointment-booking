package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.AuthenticationRequiredException;
import tn.clinic.service.exception.ForbiddenOperationException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Centralizes server-side role and doctor-ownership authorization guards shared across all staff
 * business services to prevent horizontal (IDOR) and vertical privilege escalation regardless of
 * URL filters or UI state.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean executing inside the calling service's JTA transaction
 *   and security context. Throwing {@link AuthenticationRequiredException} or
 *   {@link ForbiddenOperationException} marks any active JTA transaction for rollback
 *   ({@code @ApplicationException(rollback = true)}).
 *
 * Collaborators:
 *   - Services: {@link AppointmentService}, {@link AvailabilityService}, {@link DoctorService},
 *     {@link UserService}
 *   - Models & Security: {@link Actor}, {@link Role}, {@link Doctor}
 *   - Exceptions: {@link AuthenticationRequiredException}, {@link ForbiddenOperationException}
 */
@ApplicationScoped
public class AuthorizationService {

    /**
     * Ensures an authenticated staff {@link Actor} is present for the current request.
     *
     * @param actor authenticated staff principal from HTTP session, or {@code null}
     * @return the validated non-null {@link Actor} for fluent chaining
     * @throws AuthenticationRequiredException when {@code actor} is {@code null} (triggers JTA rollback)
     */
    public Actor requireAuthenticated(Actor actor) {
        // Reject unauthenticated callers before accessing protected clinic resources
        if (actor == null) {
            throw new AuthenticationRequiredException();
        }
        return actor;
    }

    /**
     * Requires the caller to be authenticated and hold the exact {@link Role} required by an
     * administrative or clinical operation.
     *
     * @param actor authenticated staff principal
     * @param requiredRole exact role permitted to perform the operation
     * @return validated {@link Actor} holding {@code requiredRole}
     * @throws AuthenticationRequiredException when {@code actor} is {@code null}
     * @throws ForbiddenOperationException when {@code actor.role()} differs from {@code requiredRole}
     */
    public Actor requireRole(Actor actor, Role requiredRole) {
        // Ensure a valid authenticated staff identity exists first
        requireAuthenticated(actor);
        // Reject callers whose role does not match the required privilege
        if (actor.role() != requiredRole) {
            throw new ForbiddenOperationException();
        }
        return actor;
    }

    /**
     * Permits {@link Role#RECEPTION} staff clinic-wide access, or allows a {@link Role#DOCTOR}
     * to access only their own linked {@link Doctor} profile.
     *
     * @param actor authenticated staff principal
     * @param doctor target doctor profile being accessed
     * @throws AuthenticationRequiredException when {@code actor} is {@code null}
     * @throws ForbiddenOperationException when a non-reception caller accesses a null or foreign profile
     */
    public void requireDoctorOwnerOrReception(Actor actor, Doctor doctor) {
        // Verify authenticated staff session exists
        requireAuthenticated(actor);
        // Grant clinic-wide read/manage scope to Reception staff
        if (actor.role() == Role.RECEPTION) {
            return;
        }
        // Reject non-doctor roles, missing doctor records, or cross-doctor IDOR attempts
        if (actor.role() != Role.DOCTOR
                || doctor == null
                || doctor.getUser() == null
                || !actor.userId().equals(doctor.getUser().getId())) {
            throw new ForbiddenOperationException();
        }
    }

    /**
     * Validates an optional {@code requestedDoctorId} parameter so a {@link Role#DOCTOR} cannot
     * impersonate or inspect another doctor's schedule, appointments, or profile via query/form
     * parameter tampering.
     *
     * @param actor authenticated staff principal
     * @param requestedDoctorId optional explicit doctor ID supplied by the caller
     * @param ownProfile caller's own {@link Doctor} profile (or target profile when Reception)
     * @throws AuthenticationRequiredException when {@code actor} is {@code null}
     * @throws ForbiddenOperationException when a doctor supplies a different {@code requestedDoctorId}
     */
    public void requireDoctorSelection(Actor actor, Long requestedDoctorId, Doctor ownProfile) {
        // Enforce baseline role and profile ownership first
        requireDoctorOwnerOrReception(actor, ownProfile);
        // Block doctors from selecting any doctorId other than their own profile ID
        if (actor.role() == Role.DOCTOR && requestedDoctorId != null
                && !requestedDoctorId.equals(ownProfile.getId())) {
            throw new ForbiddenOperationException();
        }
    }
}
