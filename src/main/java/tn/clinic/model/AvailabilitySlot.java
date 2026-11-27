package tn.clinic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A period during which one doctor accepts new appointments. */
@Entity
@Table(name = "availability_slot")
public class AvailabilitySlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Owning side: this entity's table contains doctor_id. */
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    /** Required by JPA. */
    public AvailabilitySlot() {
    }

    /** Returns the database identity of this availability period. */
    public Long getId() {
        return id;
    }

    /** Assigns the database identity; normally JPA generates this value. */
    public void setId(Long id) {
        this.id = id;
    }

    /** Returns the doctor who owns this period. */
    public Doctor getDoctor() {
        return doctor;
    }

    /** Sets the owning doctor relation that JPA stores in doctor_id. */
    public void setDoctor(Doctor doctor) {
        this.doctor = doctor;
    }

    /** Returns the inclusive beginning of the doctor's declared availability. */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /** Stores the start entered by the doctor or reception. */
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    /** Returns the exclusive end of the doctor's declared availability. */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /** Stores the end entered by the doctor or reception. */
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }
}
