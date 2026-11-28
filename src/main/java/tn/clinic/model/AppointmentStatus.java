package tn.clinic.model;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Defines the strict persisted lifecycle states of an Appointment:
 * - BOOKED: Active confirmed appointment covered by doctor availability;
 *   displayed on doctor/reception schedules and blocks overlapping slots.
 * - RECEPTION_ACTION_REQUIRED: Conflict state entered automatically when a doctor
 *   removes/changes availability covering this time (or is deactivated). No longer
 *   counted or displayed as BOOKED; requires Reception to cancel or reschedule.
 * - RESCHEDULED: Historical record superseded directly when Reception reschedules
 *   the patient to a new BOOKED appointment; never active/booked and never blocks slots.
 * - CANCELLED: Terminal cancelled record (by patient self-service or Reception);
 *   never active/booked and immediately releases the time interval.
 */
public enum AppointmentStatus {
    BOOKED,
    RECEPTION_ACTION_REQUIRED,
    RESCHEDULED,
    CANCELLED
}
