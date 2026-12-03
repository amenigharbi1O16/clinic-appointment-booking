package tn.clinic.web.util;

import jakarta.ejb.ApplicationException;
import jakarta.ejb.EJBException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import tn.clinic.service.exception.BusinessException;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.OverlapException;
import tn.clinic.service.exception.ResourceNotFoundException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Unit tests verifying controlled HTTP status code mapping, EJBException unwrapping,
 * rollback metadata on {@link BusinessException}, and safe masking of unexpected exceptions.
 *
 * Verifies:
 *   - {@link tn.clinic.web.util.WebErrors}
 *   - {@link tn.clinic.service.exception.BusinessException} hierarchy
 * ============================================================
 */
class WebErrorsTest {

    /** Ensures BusinessException carries @ApplicationException(rollback = true) across EJB boundaries. */
    @Test
    void businessExceptionDeclaresApplicationRollbackSemantics() {
        ApplicationException annotation = BusinessException.class.getAnnotation(ApplicationException.class);
        assertNotNull(annotation, "BusinessException must preserve business types across EJB boundaries");
        assertTrue(annotation.rollback());
    }

    /** Verifies EJBException wrappers are unwrapped to extract the underlying 404 status and message. */
    @Test
    void unwrapsEjbWrappedBusinessExceptionsToExpectedStatusAndMessage() {
        EJBException wrapped = new EJBException(new ResourceNotFoundException("Doctor"));

        assertEquals(HttpServletResponse.SC_NOT_FOUND, WebErrors.status(wrapped));
        assertEquals("Doctor was not found.", WebErrors.message(wrapped));
    }

    /** Verifies 403/409/400 business mappings and generic 500 masking for unexpected internal errors. */
    @Test
    void mapsSecurityConflictValidationAndUnexpectedErrorsSafely() {
        // Assert deterministic HTTP status codes for business exceptions.
        assertEquals(HttpServletResponse.SC_FORBIDDEN, WebErrors.status(new ForbiddenOperationException()));
        assertEquals(HttpServletResponse.SC_CONFLICT, WebErrors.status(new OverlapException()));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, WebErrors.status(new InvalidTimeRangeException("Bad time")));
        // Assert unexpected runtime errors map to 500 with internal detail stripped from public message.
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                WebErrors.status(new IllegalStateException("Internal SQL detail")));
        assertEquals("The request could not be completed. Please try again.",
                WebErrors.message(new IllegalStateException("Internal SQL detail")));
    }
}
