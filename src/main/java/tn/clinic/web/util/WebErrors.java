package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletResponse;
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

/** Converts expected service failures into safe messages and matching HTTP status codes. */
public final class WebErrors {

    /** Utility class; methods are stateless translations. */
    private WebErrors() {
    }

    /** Chooses a browser-facing status for an expected business exception. */
    public static int status(Throwable failure) {
        if (failure instanceof AuthenticationRequiredException) return HttpServletResponse.SC_UNAUTHORIZED;
        if (failure instanceof ForbiddenOperationException) return HttpServletResponse.SC_FORBIDDEN;
        if (failure instanceof ResourceNotFoundException) return HttpServletResponse.SC_NOT_FOUND;
        if (failure instanceof OverlapException || failure instanceof OutsideAvailabilityException
                || failure instanceof AvailabilityConflictException || failure instanceof UserConflictException
                || failure instanceof LockTimeoutException || failure instanceof CancellationWindowClosedException) {
            return HttpServletResponse.SC_CONFLICT;
        }
        if (failure instanceof BusinessException || failure instanceof IllegalArgumentException) {
            return HttpServletResponse.SC_BAD_REQUEST;
        }
        return HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }

    /** Returns a known-safe message; unexpected errors are not exposed to the browser. */
    public static String message(Throwable failure) {
        if (failure instanceof BusinessException || failure instanceof IllegalArgumentException) {
            return failure.getMessage();
        }
        return "The request could not be completed. Please try again.";
    }
}
