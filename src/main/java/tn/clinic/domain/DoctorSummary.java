package tn.clinic.domain;

/** Public doctor information; it intentionally contains no account or password fields. */
public record DoctorSummary(
        Long id,
        String fullName,
        String specialty,
        int consultationMinutes) {
    /** Exposes record values as ordinary JSP bean properties. */
    public Long getId() { return id; }
    /** Returns the public doctor display name. */
    public String getFullName() { return fullName; }
    /** Returns the public specialty label. */
    public String getSpecialty() { return specialty; }
    /** Returns the fixed consultation length in minutes. */
    public int getConsultationMinutes() { return consultationMinutes; }
}
