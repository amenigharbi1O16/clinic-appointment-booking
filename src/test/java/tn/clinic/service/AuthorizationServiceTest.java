package tn.clinic.service;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.AuthenticationRequiredException;
import tn.clinic.service.exception.ForbiddenOperationException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Pure unit tests verifying role-based and ownership-based server-side
 * authorization guards in {@link AuthorizationService}.
 *
 * Verifies:
 *   - {@link tn.clinic.service.AuthorizationService}
 *   - {@link tn.clinic.service.exception.AuthenticationRequiredException}
 *   - {@link tn.clinic.service.exception.ForbiddenOperationException}
 * ============================================================
 */
class AuthorizationServiceTest {
    private final AuthorizationService service = new AuthorizationService();

    /** Ensures null actor fails with AuthenticationRequiredException (401 semantics). */
    @Test void missingActorNeedsAuthentication() {
        assertThrows(AuthenticationRequiredException.class, () -> service.requireRole(null, Role.RECEPTION));
    }

    /** Ensures DOCTOR calling a RECEPTION-only guard fails with ForbiddenOperationException (403). */
    @Test void wrongRoleIsForbidden() {
        Actor doctor = new Actor(1L, "doctor@example.test", Role.DOCTOR);
        assertThrows(ForbiddenOperationException.class, () -> service.requireRole(doctor, Role.RECEPTION));
    }

    /** Ensures a doctor user can manage their own linked Doctor entity. */
    @Test void doctorMayAccessOwnProfile() {
        User user = new User(); user.setId(7L);
        Doctor doctor = new Doctor(); doctor.setUser(user);
        assertDoesNotThrow(() -> service.requireDoctorOwnerOrReception(
                new Actor(7L, "doctor@example.test", Role.DOCTOR), doctor));
    }

    /** Ensures a doctor cannot mutate or read another doctor's profile. */
    @Test void doctorMayNotAccessAnotherProfile() {
        User owner = new User(); owner.setId(7L);
        Doctor doctor = new Doctor(); doctor.setUser(owner);
        assertThrows(ForbiddenOperationException.class, () -> service.requireDoctorOwnerOrReception(
                new Actor(8L, "other@example.test", Role.DOCTOR), doctor));
    }

    /** Ensures a doctor cannot override doctorId selection to target a foreign profile. */
    @Test void doctorMayNotExplicitlySelectAnotherDoctorProfile() {
        User owner = new User(); owner.setId(7L);
        Doctor ownProfile = new Doctor(); ownProfile.setId(11L); ownProfile.setUser(owner);
        assertThrows(ForbiddenOperationException.class, () -> service.requireDoctorSelection(
                new Actor(7L, "doctor@example.test", Role.DOCTOR), 12L, ownProfile));
    }

    /** Ensures RECEPTION staff have clinic-wide access across any doctor profile. */
    @Test void receptionMayAccessAnyDoctorProfile() {
        User owner = new User(); owner.setId(7L);
        Doctor doctor = new Doctor(); doctor.setUser(owner);
        assertDoesNotThrow(() -> service.requireDoctorOwnerOrReception(
                new Actor(9L, "reception@example.test", Role.RECEPTION), doctor));
    }
}
