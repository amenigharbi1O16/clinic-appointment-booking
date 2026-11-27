package tn.clinic.rest.dto;

import tn.clinic.domain.BookingConfirmation;

/** Patient-safe booking receipt returned by REST; getters/setters expose its JSON-B properties. */
public class AppointmentResponseDto {
    private String code;
    private String doctorName;
    private String date;
    private String start;
    private String end;
    private String status;

    public AppointmentResponseDto() {
    }

    public AppointmentResponseDto(String code, String doctorName, String date,
                                  String start, String end, String status) {
        this.code = code;
        this.doctorName = doctorName;
        this.date = date;
        this.start = start;
        this.end = end;
        this.status = status;
    }

    /** Converts the service confirmation into a JSON-safe patient receipt. */
    public static AppointmentResponseDto from(BookingConfirmation confirmation) {
        return new AppointmentResponseDto(
                confirmation.code(), confirmation.doctorName(),
                confirmation.startTime().toLocalDate().toString(),
                confirmation.startTime().toLocalTime().toString(),
                confirmation.endTime().toLocalTime().toString(), "BOOKED");
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }
    public String getEnd() { return end; }
    public void setEnd(String end) { this.end = end; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
