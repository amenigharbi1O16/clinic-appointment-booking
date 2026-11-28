package tn.clinic.domain;

import java.time.LocalDateTime;

/** Enriched public directory card combining safe doctor details with real slot availability. */
public record DoctorDirectoryItem(
        DoctorSummary doctor,
        String description,
        int openSlotCountOnDate,
        LocalDateTime nextAvailableTime,
        boolean availableToday) {
    public DoctorSummary getDoctor() { return doctor; }
    public String getDescription() { return description; }
    public int getOpenSlotCountOnDate() { return openSlotCountOnDate; }
    public LocalDateTime getNextAvailableTime() { return nextAvailableTime; }
    public boolean isAvailableToday() { return availableToday; }
}
