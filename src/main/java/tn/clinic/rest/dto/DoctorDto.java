package tn.clinic.rest.dto;

import tn.clinic.domain.DoctorSummary;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Public JSON projection of an active doctor returned by {@code GET /api/doctors} and
 * {@code GET /api/doctors/{id}} in {@code DoctorResource}.
 *
 * <p><b>DTO Contract:</b> Converts {@link DoctorSummary} via {@link #from(DoctorSummary)} into
 * safe public properties ({@code id}, {@code name}, {@code specialty},
 * {@code consultationDurationMinutes}) for JSON-B without exposing JPA {@code Doctor} or {@code User} entities.</p>
 */
public class DoctorDto {
    private Long id;
    private String name;
    private String specialty;
    private int consultationDurationMinutes;

    /** Public no-argument constructor required by JSON-B. */
    public DoctorDto() {
    }

    /**
     * Constructs a public doctor JSON projection with explicit field values.
     *
     * @param id                          doctor profile identifier
     * @param name                        public display name
     * @param specialty                   medical specialty label
     * @param consultationDurationMinutes fixed slot duration in minutes
     */
    public DoctorDto(Long id, String name, String specialty, int consultationDurationMinutes) {
        this.id = id;
        this.name = name;
        this.specialty = specialty;
        this.consultationDurationMinutes = consultationDurationMinutes;
    }

    /**
     * Converts a service-layer {@link DoctorSummary} into a public JSON {@link DoctorDto}.
     *
     * @param doctor public doctor summary from {@code DoctorService}
     * @return populated {@link DoctorDto}
     */
    public static DoctorDto from(DoctorSummary doctor) {
        // Copy only public display fields from DoctorSummary.
        return new DoctorDto(doctor.id(), doctor.fullName(), doctor.specialty(), doctor.consultationMinutes());
    }

    /** Returns the doctor's public profile identifier. */
    public Long getId() { return id; }
    /** Sets the doctor's public profile identifier. */
    public void setId(Long id) { this.id = id; }
    /** Returns the doctor's display name. */
    public String getName() { return name; }
    /** Sets the doctor's display name. */
    public void setName(String name) { this.name = name; }
    /** Returns the doctor's medical specialty label. */
    public String getSpecialty() { return specialty; }
    /** Sets the doctor's medical specialty label. */
    public void setSpecialty(String specialty) { this.specialty = specialty; }
    /** Returns the fixed consultation length in minutes. */
    public int getConsultationDurationMinutes() { return consultationDurationMinutes; }
    /** Sets the fixed consultation length in minutes. */
    public void setConsultationDurationMinutes(int consultationDurationMinutes) {
        this.consultationDurationMinutes = consultationDurationMinutes;
    }
}
