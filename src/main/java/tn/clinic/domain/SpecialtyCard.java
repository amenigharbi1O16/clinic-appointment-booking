package tn.clinic.domain;

/** Public specialty card summary with doctor count and concise clinical description. */
public record SpecialtyCard(
        Long id,
        String name,
        long doctorCount,
        String description) {
    public Long getId() { return id; }
    public String getName() { return name; }
    public long getDoctorCount() { return doctorCount; }
    public String getDescription() { return description; }
}
