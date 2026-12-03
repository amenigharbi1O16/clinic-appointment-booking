package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a requested clinic entity ({@code Doctor}, {@code AvailabilitySlot},
 * {@code Appointment}, {@code Specialty}, or staff {@code User}) does not exist or is inactive.
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService}, {@code AvailabilityService},
 * {@code DoctorService}, {@code SlotService}, {@code UserService}, and {@code DoctorResource};
 * mapped to HTTP 404 Not Found ({@code SC_NOT_FOUND} / {@code "NOT_FOUND"}) by {@code WebErrors}
 * and {@code ApiExceptionMapper}.</p>
 */
public class ResourceNotFoundException extends BusinessException {
    /**
     * Creates a user-safe not-found failure naming only the logical resource category.
     *
     * @param resource human-readable resource label (for example {@code "Doctor"} or {@code "Appointment"})
     */
    public ResourceNotFoundException(String resource) { super(resource + " was not found."); }
}
