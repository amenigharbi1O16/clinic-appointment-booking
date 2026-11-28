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

/** Verifies controlled error status/message mapping and EJB wrapper unwrapping for web callers. */
class WebErrorsTest {

    @Test
    void businessExceptionDeclaresApplicationRollbackSemantics() {
        ApplicationException annotation = BusinessException.class.getAnnotation(ApplicationException.class);
        assertNotNull(annotation, "BusinessException must preserve business types across EJB boundaries");
        assertTrue(annotation.rollback());
    }

    @Test
    void unwrapsEjbWrappedBusinessExceptionsToExpectedStatusAndMessage() {
        EJBException wrapped = new EJBException(new ResourceNotFoundException("Doctor"));

        assertEquals(HttpServletResponse.SC_NOT_FOUND, WebErrors.status(wrapped));
        assertEquals("Doctor was not found.", WebErrors.message(wrapped));
    }

    @Test
    void mapsSecurityConflictValidationAndUnexpectedErrorsSafely() {
        assertEquals(HttpServletResponse.SC_FORBIDDEN, WebErrors.status(new ForbiddenOperationException()));
        assertEquals(HttpServletResponse.SC_CONFLICT, WebErrors.status(new OverlapException()));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, WebErrors.status(new InvalidTimeRangeException("Bad time")));
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                WebErrors.status(new IllegalStateException("Internal SQL detail")));
        assertEquals("The request could not be completed. Please try again.",
                WebErrors.message(new IllegalStateException("Internal SQL detail")));
    }
}
