package tn.clinic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A booked time with a doctor and the contact details of its anonymous patient. */
@Entity
@Table(name = "appointment")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Owning side: this entity's table contains doctor_id. */
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", nullable = false)
    private Doctor doctor;

    /** Null for patient self-booking; otherwise the receptionist's staff account. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booked_by_id")
    private User bookedBy;

    /** Public cancellation identifier; this is not the database primary key. */
    @Column(name = "code", nullable = false, unique = true)
    private String code;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(name = "patient_name")
    private String patientName;

    @Column(name = "patient_phone")
    private String patientPhone;

    @Column(name = "patient_email")
    private String patientEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AppointmentStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "reception_action_required", nullable = false)
    private boolean receptionActionRequired;

    /**
     * When Reception reschedules this appointment, links to the newly created replacement
     * BOOKED appointment so staff and patients can trace the updated visit directly.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rescheduled_to_id")
    private Appointment rescheduledTo;

    /** Required by JPA. */
    public Appointment() {
    }

    /** Returns the database identity used by repository and schedule lookups. */
    public Long getId() {
        return id;
    }

    /** Assigns the database identity; normally JPA generates this value. */
    public void setId(Long id) {
        this.id = id;
    }

    /** Returns the doctor whose schedule contains this appointment. */
    public Doctor getDoctor() {
        return doctor;
    }

    /** Sets the owning doctor relation that JPA stores in doctor_id. */
    public void setDoctor(Doctor doctor) {
        this.doctor = doctor;
    }

    /** Returns the receptionist who entered this booking, or null for a public patient. */
    public User getBookedBy() {
        return bookedBy;
    }

    /** Records the receptionist account responsible for a staff-entered booking. */
    public void setBookedBy(User bookedBy) {
        this.bookedBy = bookedBy;
    }

    /** Returns the secret a patient uses to find and cancel this appointment. */
    public String getCode() {
        return code;
    }

    /** Stores the generated cancellation secret, separate from the numeric primary key. */
    public void setCode(String code) {
        this.code = code;
    }

    /** Returns the inclusive start of this appointment interval. */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /** Stores the selected appointment start time. */
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    /** Returns the exclusive end of this appointment interval. */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /** Stores the end calculated from the doctor's consultation length. */
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    /** Returns the name supplied for the patient receiving care. */
    public String getPatientName() {
        return patientName;
    }

    /** Stores the patient name captured by the booking form. */
    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }

    /** Returns the mandatory patient phone number used by reception. */
    public String getPatientPhone() {
        return patientPhone;
    }

    /** Stores the mandatory phone number, normalized by the booking service. */
    public void setPatientPhone(String patientPhone) {
        this.patientPhone = patientPhone;
    }

    /** Returns the mandatory patient Gmail address. */
    public String getPatientEmail() {
        return patientEmail;
    }

    /** Stores the mandatory email address, normalized by the booking service. */
    public void setPatientEmail(String patientEmail) {
        this.patientEmail = patientEmail;
    }

    /** Returns whether the appointment is booked or cancelled. */
    public AppointmentStatus getStatus() {
        return status;
    }

    /** Changes the lifecycle state that decides whether this time blocks a new booking. */
    public void setStatus(AppointmentStatus status) {
        this.status = status;
    }

    /** Returns when the booking was first created in the clinic's local time. */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** Stores the creation time for the booking record. */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /** Returns whether reception must follow up after a doctor availability change. */
    public boolean isReceptionActionRequired() {
        return receptionActionRequired;
    }

    /** Sets the follow-up flag when an appointment enters RECEPTION_ACTION_REQUIRED. */
    public void setReceptionActionRequired(boolean receptionActionRequired) {
        this.receptionActionRequired = receptionActionRequired;
    }

    /** Returns the replacement appointment created when this record was rescheduled, or null. */
    public Appointment getRescheduledTo() {
        return rescheduledTo;
    }

    /** Links this superseded appointment directly to its newly booked replacement record. */
    public void setRescheduledTo(Appointment rescheduledTo) {
        this.rescheduledTo = rescheduledTo;
    }
}
