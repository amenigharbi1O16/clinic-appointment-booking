package tn.clinic.domain;

import tn.clinic.model.Role;

/** Reception-only account summary without the stored password hash. */
public record StaffUserSummary(
        Long id,
        String email,
        String fullName,
        Role role,
        boolean active,
        Long doctorId,
        String specialty) {
    /** Exposes the account identifier to staff action forms. */
    public Long getId() { return id; }
    /** Returns the staff email address. */
    public String getEmail() { return email; }
    /** Returns the display name. */
    public String getFullName() { return fullName; }
    /** Returns the staff role. */
    public Role getRole() { return role; }
    /** Returns whether sign-in is enabled. */
    public boolean isActive() { return active; }
    /** Returns the profile ID for doctor accounts. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the doctor specialty, or null for reception accounts. */
    public String getSpecialty() { return specialty; }
}
