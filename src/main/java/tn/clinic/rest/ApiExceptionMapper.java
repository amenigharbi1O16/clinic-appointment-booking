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

/** Converts expected service failures to a consistent JSON envelope and hides unexpected details. */
@Provider
public class ApiExceptionMapper implements ExceptionMapper<Exception> {

    /** Translates expected business and input failures into safe, consistent HTTP JSON errors. */
    @Override
    public Response toResponse(Exception failure) {
        if (hasCause(failure, jakarta.json.stream.JsonParsingException.class)) {
            return response(400, "INVALID_JSON", "The request body must contain valid JSON.", Map.of());
        }
        failure = unwrapExpectedFailure(failure);
        if (failure instanceof ApiValidationException validation) {
            return response(400, "VALIDATION_ERROR", validation.getMessage(), validation.fieldErrors());
        }
        if (failure instanceof AuthenticationRequiredException) {
            return response(401, "UNAUTHORIZED", failure.getMessage(), Map.of());
        }
        if (failure instanceof ForbiddenOperationException) {
            return response(403, "FORBIDDEN", failure.getMessage(), Map.of());
        }
        if (failure instanceof ResourceNotFoundException) {
            return response(404, "NOT_FOUND", failure.getMessage(), Map.of());
        }
        if (failure instanceof OverlapException || failure instanceof OutsideAvailabilityException
                || failure instanceof AvailabilityConflictException || failure instanceof UserConflictException
                || failure instanceof AppointmentConflictException
                || failure instanceof LockTimeoutException || failure instanceof CancellationWindowClosedException) {
            return response(409, "CONFLICT", failure.getMessage(), Map.of());
        }
        if (failure instanceof InvalidTimeRangeException || failure instanceof IllegalArgumentException) {
            return response(400, "BAD_REQUEST", failure.getMessage(), Map.of());
        }
        if (failure instanceof BusinessException) {
            return response(400, "BUSINESS_ERROR", failure.getMessage(), Map.of());
        }
        if (failure instanceof WebApplicationException webFailure) {
            int status = webFailure.getResponse().getStatus();
            if (status >= 500) {
                return response(500, "INTERNAL_ERROR", "The request could not be completed.", Map.of());
            }
            return response(status, status == 404 ? "NOT_FOUND" : "BAD_REQUEST",
                    "The request could not be completed.", Map.of());
        }
        return response(500, "INTERNAL_ERROR", "The request could not be completed.", Map.of());
    }

    /** Checks wrapped provider failures without exposing parser messages or request contents. */
    private boolean hasCause(Throwable failure, Class<? extends Throwable> expectedType) {
        Throwable current = failure;
        while (current != null) {
            if (expectedType.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * Finds a known client/business failure inside a container wrapper such as EJBException.
     * EJB transaction interceptors wrap service exceptions, so mapping only the outer wrapper
     * would incorrectly turn expected 404/409/400 responses into HTTP 500.
     */
    private Exception unwrapExpectedFailure(Exception failure) {
        Throwable current = failure;
        while (current != null) {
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

    /** Builds the common error envelope while preventing exception details from leaking. */
    private Response response(int status, String error, String message, Map<String, String> fieldErrors) {
        ErrorResponseDto body = new ErrorResponseDto(status, error, message, fieldErrors);
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
