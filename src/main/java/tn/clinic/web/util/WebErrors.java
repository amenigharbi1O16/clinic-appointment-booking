package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.service.exception.AppointmentConflictException;
import tn.clinic.service.exception.AuthenticationRequiredException;
import tn.clinic.service.exception.AvailabilityConflictException;
import tn.clinic.service.exception.BusinessException;
import tn.clinic.service.exception.CancellationWindowClosedException;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.OverlapException;
import tn.clinic.service.exception.ResourceNotFoundException;
import tn.clinic.service.exception.UserConflictException;
import tn.clinic.service.exception.LockTimeoutException;
import tn.clinic.service.exception.OutsideAvailabilityException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Translates EJB/service exceptions thrown during web Servlet execution into controlled HTTP
 * status codes (400, 401, 403, 404, 409, 500) and user-safe error messages without leaking
 * internal stack traces or unexpected exception details to browser pages.
 *
 * Collaborators:
 *   - Domain exceptions: {@link BusinessException} hierarchy in {@code tn.clinic.service.exception}
 *   - Public Servlets: {@code BookingServlet}, {@code CancelServlet}, {@code SlotListServlet}
 *   - Staff Servlets: {@code AvailabilityServlet}, {@code DoctorAppointmentsServlet},
 *     {@code DoctorDashboardServlet}, {@code DoctorOwnProfileServlet}, {@code ScheduleServlet},
 *     {@code ReceptionAppointmentsServlet}, {@code ReceptionBookingServlet},
 *     {@code ReceptionDoctorsServlet}, {@code ReceptionHomeServlet}, {@code ReceptionRescheduleServlet},
 *     {@code StaffAppointmentDetailServlet}, {@code UserAdminServlet}
 */
public final class WebErrors {

    /** Utility class; methods are stateless translations. */
    private WebErrors() {
    }

    /**
     * Maps an expected domain or argument exception (even when wrapped inside an EJB/JPA wrapper)
     * to the appropriate HTTP response status code.
     *
     * @param failure exception caught by a web Servlet
     * @return HTTP status code ({@code 401}, {@code 403}, {@code 404}, {@code 409}, {@code 400}, or {@code 500})
     */
    public static int status(Throwable failure) {
        // Peel off EJB/transaction wrappers so root domain exceptions determine the status.
        Throwable unwrapped = unwrap(failure);
        if (unwrapped instanceof AuthenticationRequiredException) return HttpServletResponse.SC_UNAUTHORIZED;
        if (unwrapped instanceof ForbiddenOperationException) return HttpServletResponse.SC_FORBIDDEN;
        if (unwrapped instanceof ResourceNotFoundException) return HttpServletResponse.SC_NOT_FOUND;
        // Map concurrency, slot overlap, availability, duplicate user, lock timeout, and cutoff violations to 409 Conflict.
        if (unwrapped instanceof OverlapException || unwrapped instanceof OutsideAvailabilityException
                || unwrapped instanceof AvailabilityConflictException || unwrapped instanceof UserConflictException
                || unwrapped instanceof AppointmentConflictException
                || unwrapped instanceof LockTimeoutException || unwrapped instanceof CancellationWindowClosedException) {
            return HttpServletResponse.SC_CONFLICT;
        }
        // Map remaining controlled validation/domain rules to 400 Bad Request.
        if (unwrapped instanceof BusinessException || unwrapped instanceof IllegalArgumentException) {
            return HttpServletResponse.SC_BAD_REQUEST;
        }
        // Fallback to 500 Internal Server Error for unanticipated runtime failures.
        return HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }

    /**
     * Returns a browser-safe message for controlled domain errors, hiding raw details for
     * unexpected server failures.
     *
     * @param failure exception caught by a web Servlet
     * @return domain error message for {@link BusinessException}/{@link IllegalArgumentException}, or generic fallback
     */
    public static String message(Throwable failure) {
        Throwable unwrapped = unwrap(failure);
        // Expose explicit message only for expected domain or input-validation exceptions.
        if (unwrapped instanceof BusinessException || unwrapped instanceof IllegalArgumentException) {
            return unwrapped.getMessage();
        }
        return "The request could not be completed. Please try again.";
    }

    /**
     * Walks the causal chain to uncover the first {@link BusinessException} or
     * {@link IllegalArgumentException} wrapped by EJB or persistence containers.
     *
     * @param failure outer throwable caught at the Servlet boundary
     * @return unwrapped domain exception when present, otherwise the original {@code failure}
     */
    private static Throwable unwrap(Throwable failure) {
        Throwable current = failure;
        // Traverse exception causes until a known controlled exception is found or chain ends.
        while (current != null) {
            if (current instanceof BusinessException || current instanceof IllegalArgumentException) {
                return current;
            }
            current = current.getCause();
        }
        return failure;
    }
}
