package tn.clinic.rest.dto;

import tn.clinic.domain.DoctorSummary;

/** Public JSON representation of a doctor; JavaBean accessors expose only safe fields to JSON-B. */
public class DoctorDto {
    private Long id;
    private String name;
    private String specialty;
    private int consultationDurationMinutes;

    public DoctorDto() {
    }

    public DoctorDto(Long id, String name, String specialty, int consultationDurationMinutes) {
        this.id = id;
        this.name = name;
        this.specialty = specialty;
        this.consultationDurationMinutes = consultationDurationMinutes;
    }

    /** Copies only public doctor fields into the REST response shape. */
    public static DoctorDto from(DoctorSummary doctor) {
        return new DoctorDto(doctor.id(), doctor.fullName(), doctor.specialty(), doctor.consultationMinutes());
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }
    public int getConsultationDurationMinutes() { return consultationDurationMinutes; }
    public void setConsultationDurationMinutes(int consultationDurationMinutes) {
        this.consultationDurationMinutes = consultationDurationMinutes;
    }
}
