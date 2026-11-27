package tn.clinic.domain;

import java.time.LocalDateTime;

/** Reception-only follow-up row, including its bearer code solely for the protected cancel action. */
public record ReceptionFollowUp(String code, String doctorName, String patientName, LocalDateTime startTime) {
    /** JavaBean accessors keep the record readable through the JSP Expression Language resolver. */
    public String getCode() { return code; }
    /** Returns the doctor label for the reception dashboard. */
    public String getDoctorName() { return doctorName; }
    /** Returns the patient's display name. */
    public String getPatientName() { return patientName; }
    /** Returns the local clinic start time. */
    public LocalDateTime getStartTime() { return startTime; }
}
