package tn.clinic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

/** A doctor profile connected to a staff account and specialty. */
@Entity
@Table(name = "doctor")
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    @Column(name = "consultation_minutes", nullable = false)
    private int consultationMinutes;

    /** Inverse side; the availability_slot table owns the doctor foreign key. */
    @OneToMany(mappedBy = "doctor", fetch = FetchType.LAZY)
    private List<AvailabilitySlot> availabilitySlots = new ArrayList<>();

    /** Inverse side; the appointment table owns the doctor foreign key. */
    @OneToMany(mappedBy = "doctor", fetch = FetchType.LAZY)
    private List<Appointment> appointments = new ArrayList<>();

    /** Required by JPA. */
    public Doctor() {
    }

    /** Returns the database identity used by booking and schedule services. */
    public Long getId() {
        return id;
    }

    /** Assigns the database identity; normally JPA generates this value. */
    public void setId(Long id) {
        this.id = id;
    }

    /** Returns the staff account that authenticates as this doctor. */
    public User getUser() {
        return user;
    }

    /** Links this profile to its unique doctor login account. */
    public void setUser(User user) {
        this.user = user;
    }

    /** Returns the medical specialty shown in public doctor summaries. */
    public Specialty getSpecialty() {
        return specialty;
    }

    /** Assigns the specialty associated with this doctor profile. */
    public void setSpecialty(Specialty specialty) {
        this.specialty = specialty;
    }

    /** Returns the appointment duration used to construct candidate slots. */
    public int getConsultationMinutes() {
        return consultationMinutes;
    }

    /** Sets the duration used by slot generation and booking validation. */
    public void setConsultationMinutes(int consultationMinutes) {
        this.consultationMinutes = consultationMinutes;
    }

    /** Returns the inverse collection of availability periods for this doctor. */
    public List<AvailabilitySlot> getAvailabilitySlots() {
        return availabilitySlots;
    }

    /** Sets the inverse collection; each period still owns its doctor foreign key. */
    public void setAvailabilitySlots(List<AvailabilitySlot> availabilitySlots) {
        this.availabilitySlots = availabilitySlots;
    }

    /** Returns the inverse collection of appointments belonging to this doctor. */
    public List<Appointment> getAppointments() {
        return appointments;
    }

    /** Sets the inverse collection; each appointment still owns its doctor foreign key. */
    public void setAppointments(List<Appointment> appointments) {
        this.appointments = appointments;
    }
}
