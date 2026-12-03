package tn.clinic.domain;

import tn.clinic.model.Role;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Reception-only staff account projection containing user identity, role,
 * activation state, and optional linked doctor metadata, intentionally
 * omitting stored password hashes.
 *
 * Collaborators:
 * - Produced by: UserService.listStaff
 * - Consumed by: UserAdminServlet (reception/users.jsp),
 *                ReceptionHomeServlet (registeredStaffCount on reception/home.jsp)
 */
public record StaffUserSummary(
        Long id,
        String email,
        String fullName,
        Role role,
        boolean active,
        Long doctorId,
        String specialty) {
    /** Returns the staff account identifier. */
    public Long getId() { return id; }
    /** Returns the staff sign-in email address. */
    public String getEmail() { return email; }
    /** Returns the staff member's display name. */
    public String getFullName() { return fullName; }
    /** Returns the assigned security role (DOCTOR or RECEPTION). */
    public Role getRole() { return role; }
    /** Reports whether sign-in is currently enabled for this account. */
    public boolean isActive() { return active; }
    /** Returns the linked doctor profile identifier, or null for reception accounts. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the doctor specialty label, or null for reception accounts. */
    public String getSpecialty() { return specialty; }
}
