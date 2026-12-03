package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Staff-facing doctor profile projection containing doctor/user identifiers,
 * sign-in email, specialty, consultation duration, and account active flag,
 * intentionally free of stored password hashes.
 *
 * Collaborators:
 * - Produced by: DoctorService.findOwnProfile, DoctorService.findAllDoctorsForReception
 * - Consumed by: DoctorOwnProfileServlet (doctor/profile.jsp),
 *                DoctorDashboardServlet (doctor/dashboard.jsp),
 *                ReceptionDoctorsServlet (reception/doctors.jsp, ReceptionDoctorOverview),
 *                ReceptionAppointmentsServlet (reception/appointments.jsp),
 *                UserAdminServlet (reception/users.jsp)
 */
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
