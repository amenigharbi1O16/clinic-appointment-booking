package tn.clinic.domain;

/** Authenticated doctor's private profile view, free of password hashes. */
public record DoctorProfileSummary(
        Long doctorId,
        Long userId,
        String fullName,
        String email,
        String specialty,
        int consultationMinutes,
        boolean active) {
    /** Returns the doctor entity identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the linked staff account identifier. */
    public Long getUserId() { return userId; }
    /** Returns the doctor's full display name. */
    public String getFullName() { return fullName; }
    /** Returns the doctor's sign-in email address. */
    public String getEmail() { return email; }
    /** Returns the medical specialty label. */
    public String getSpecialty() { return specialty; }
    /** Returns the configured consultation duration in minutes. */
    public int getConsultationMinutes() { return consultationMinutes; }
    /** Returns whether the doctor's staff account is active. */
    public boolean isActive() { return active; }
}
