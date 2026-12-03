package tn.clinic.rest;

import jakarta.ejb.EJBException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;
import tn.clinic.rest.dto.ErrorResponseDto;
import tn.clinic.service.exception.ResourceNotFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Unit tests verifying JAX-RS {@link ApiExceptionMapper} unwraps container
 * {@link EJBException} wrappers and serializes controlled JSON error responses.
 *
 * Verifies:
 *   - {@link tn.clinic.rest.ApiExceptionMapper}
 *   - {@link tn.clinic.rest.dto.ErrorResponseDto}
 * ============================================================
 */
class ApiExceptionMapperTest {

    /** Keeps a service-level 404 when an EJB transaction interceptor wraps the exception. */
    @Test
    void mapsEjbWrappedNotFoundAsHttp404() {
        // Arrange: wrap ResourceNotFoundException inside container EJBException.
        ApiExceptionMapper mapper = new ApiExceptionMapper();
        EJBException wrapped = new EJBException(new ResourceNotFoundException("Doctor"));

        // Act & Assert: mapper unwraps cause to 404 NOT_FOUND JSON payload.
        try (Response response = mapper.toResponse(wrapped)) {
            assertEquals(404, response.getStatus());
            ErrorResponseDto body = assertInstanceOf(ErrorResponseDto.class, response.getEntity());
            assertEquals("NOT_FOUND", body.getError());
            assertEquals("Doctor was not found.", body.getMessage());
        }
    }
}
