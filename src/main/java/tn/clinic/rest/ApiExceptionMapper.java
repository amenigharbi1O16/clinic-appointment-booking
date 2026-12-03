package tn.clinic.rest;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import tn.clinic.rest.dto.ErrorResponseDto;
import tn.clinic.service.exception.ApiValidationException;
import tn.clinic.service.exception.AppointmentConflictException;
import tn.clinic.service.exception.AuthenticationRequiredException;
import tn.clinic.service.exception.AvailabilityConflictException;
import tn.clinic.service.exception.BusinessException;
import tn.clinic.service.exception.CancellationWindowClosedException;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.LockTimeoutException;
import tn.clinic.service.exception.OutsideAvailabilityException;
import tn.clinic.service.exception.OverlapException;
import tn.clinic.service.exception.ResourceNotFoundException;
import tn.clinic.service.exception.UserConflictException;

import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Global JAX-RS {@link ExceptionMapper} translating backend and boundary exceptions into a
 * uniform {@link ErrorResponseDto} JSON envelope under {@code /api/*}.
 *
 * <p><b>Exception Translation &amp; Security:</b> Unwraps container wrappers such as
 * {@code EJBException} so expected {@link BusinessException} and {@link ApiValidationException}
 * failures map to accurate HTTP 400/401/403/404/409 responses with safe messages and
 * {@code fieldErrors}, while unexpected errors and 5xx {@link WebApplicationException}s collapse
 * to a generic HTTP 500 without leaking stack traces or internal details.</p>
 *
 * <p><b>Collaborators:</b> Registered by {@link RestApplication}; handles failures thrown by
 * {@link DoctorResource}, {@link AppointmentResource}, {@link AuthResource}, DTO validation
 * ({@code AppointmentRequestDto}), and service/EJB layers ({@code AppointmentService},
 * {@code AuthService}, {@code DoctorService}, {@code SlotService}).</p>
 */
@Provider
public class ApiExceptionMapper implements ExceptionMapper<Exception> {

    /**
     * Maps boundary, validation, security, conflict, and unexpected runtime failures into
     * standardized HTTP status codes and {@link ErrorResponseDto} JSON payloads.
     *
     * @param failure exception raised during request parsing, resource execution, or service calls
     * @return JAX-RS JSON {@link Response} with safe error code, message, and optional field errors
     */
    @Override
    public Response toResponse(Exception failure) {
        // Reject malformed JSON payloads before unwrapping so parser internals never leak.
        if (hasCause(failure, jakarta.json.stream.JsonParsingException.class)) {
            return response(400, "INVALID_JSON", "The request body must contain valid JSON.", Map.of());
        }
        // Unwrap EJB/container exception wrappers to reach the underlying domain or validation failure.
        failure = unwrapExpectedFailure(failure);
        // Map DTO/resource field validation failures to 400 with fieldErrors details.
        if (failure instanceof ApiValidationException validation) {
            return response(400, "VALIDATION_ERROR", validation.getMessage(), validation.fieldErrors());
        }
        // Map missing or invalid staff authentication to 401 UNAUTHORIZED.
        if (failure instanceof AuthenticationRequiredException) {
            return response(401, "UNAUTHORIZED", failure.getMessage(), Map.of());
        }
        // Map role or ownership authorization denials to 403 FORBIDDEN.
        if (failure instanceof ForbiddenOperationException) {
            return response(403, "FORBIDDEN", failure.getMessage(), Map.of());
        }
        // Map missing doctors, appointments, or accounts to 404 NOT_FOUND.
        if (failure instanceof ResourceNotFoundException) {
            return response(404, "NOT_FOUND", failure.getMessage(), Map.of());
        }
        // Map scheduling overlaps, availability violations, lock timeouts, and cancellation window blocks to 409 CONFLICT.
        if (failure instanceof OverlapException || failure instanceof OutsideAvailabilityException
                || failure instanceof AvailabilityConflictException || failure instanceof UserConflictException
                || failure instanceof AppointmentConflictException
                || failure instanceof LockTimeoutException || failure instanceof CancellationWindowClosedException) {
            return response(409, "CONFLICT", failure.getMessage(), Map.of());
        }
        // Map malformed path/query arguments or invalid time ranges to 400 BAD_REQUEST.
        if (failure instanceof InvalidTimeRangeException || failure instanceof IllegalArgumentException) {
            return response(400, "BAD_REQUEST", failure.getMessage(), Map.of());
        }
        // Fallback for any remaining domain BusinessException subclasses as 400 BUSINESS_ERROR.
        if (failure instanceof BusinessException) {
            return response(400, "BUSINESS_ERROR", failure.getMessage(), Map.of());
        }
        // Map JAX-RS framework HTTP errors while scrubbing internal 5xx details.
        if (failure instanceof WebApplicationException webFailure) {
            int status = webFailure.getResponse().getStatus();
            // Collapse 5xx container errors to a generic 500 response; preserve safe 4xx status codes.
            if (status >= 500) {
                return response(500, "INTERNAL_ERROR", "The request could not be completed.", Map.of());
            }
            return response(status, status == 404 ? "NOT_FOUND" : "BAD_REQUEST",
                    "The request could not be completed.", Map.of());
        }
        // Catch-all for unexpected exceptions: return opaque 500 INTERNAL_ERROR.
        return response(500, "INTERNAL_ERROR", "The request could not be completed.", Map.of());
    }

    /**
     * Walks the exception cause chain to detect a specific nested failure type without
     * exposing raw parser or container messages to the client.
     *
     * @param failure      outer exception thrown by JAX-RS or EJB
     * @param expectedType nested throwable class to look for
     * @return {@code true} if {@code expectedType} appears anywhere in the cause chain
     */
    private boolean hasCause(Throwable failure, Class<? extends Throwable> expectedType) {
        Throwable current = failure;
        // Traverse nested causes until a matching type is found or the chain ends.
        while (current != null) {
            // Match found on the current cause level.
            if (expectedType.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * Extracts a known client or business exception from container wrappers such as
     * {@code EJBException}. EJB transaction interceptors wrap unchecked or rolled-back
     * service exceptions, so mapping only the outer wrapper would turn expected
     * 400/401/403/404/409 failures into HTTP 500.
     *
     * @param failure outer exception caught by JAX-RS
     * @return unwrapped expected {@link Exception}, or the original {@code failure} if none found
     */
    private Exception unwrapExpectedFailure(Exception failure) {
        Throwable current = failure;
        // Inspect each cause layer from outer wrapper to root cause.
        while (current != null) {
            // Stop at the first recognized validation, business, argument, or JAX-RS exception.
            if (current instanceof ApiValidationException
                    || current instanceof BusinessException
                    || current instanceof IllegalArgumentException
                    || current instanceof WebApplicationException) {
                return (Exception) current;
            }
            current = current.getCause();
        }
        return failure;
    }

    /**
     * Builds the uniform JSON error response payload without exposing stack traces.
     *
     * @param status      HTTP status code
     * @param error       machine-readable error code
     * @param message     safe user-facing summary
     * @param fieldErrors map of field names to validation messages (may be empty)
     * @return JAX-RS {@link Response} containing the serialized {@link ErrorResponseDto}
     */
    private Response response(int status, String error, String message, Map<String, String> fieldErrors) {
        // Package status, error code, safe message, and fieldErrors into the standard JSON envelope.
        ErrorResponseDto body = new ErrorResponseDto(status, error, message, fieldErrors);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
