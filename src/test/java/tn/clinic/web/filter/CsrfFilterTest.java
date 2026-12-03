package tn.clinic.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.web.util.CsrfTokens;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying synchronizer-token CSRF enforcement across
 * unsafe REST (/api/*) and form POST requests while allowing safe GET requests.
 *
 * Verifies:
 *   - {@link tn.clinic.web.filter.CsrfFilter}
 *   - {@link tn.clinic.web.util.CsrfTokens}
 * ============================================================
 */
class CsrfFilterTest {
    private CsrfFilter filter;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain chain;
    private StringWriter responseBody;

    /** Initializes CsrfFilter and mocked Servlet request/response/chain collaborators. */
    @BeforeEach
    void setUp() throws Exception {
        filter = new CsrfFilter();
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        chain = mock(FilterChain.class);
        responseBody = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseBody));
        when(request.getContextPath()).thenReturn("/clinic-booking");
    }

    /** Ensures unsafe REST calls lacking a session/token fail with HTTP 403 JSON and stop the chain. */
    @Test
    void missingRestTokenReturnsJson403AndDoesNotReachResource() throws Exception {
        // Arrange: unauthenticated POST to /api/appointments without CSRF header.
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/clinic-booking/api/appointments");
        when(request.getSession(false)).thenReturn(null);

        // Act: run CSRF filter.
        filter.doFilter(request, response, chain);

        // Assert: JSON 403 error returned and downstream filter chain never invoked.
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(response).setContentType("application/json");
        assertTrue(responseBody.toString().contains("CSRF token is required"));
        verifyNoInteractions(chain);
    }

    /** Ensures matching X-CSRF-Token header permits unsafe REST DELETE calls. */
    @Test
    void validSessionHeaderAllowsUnsafeRestRequest() throws Exception {
        // Arrange: DELETE request with header matching session CSRF token.
        when(request.getMethod()).thenReturn("DELETE");
        when(request.getRequestURI()).thenReturn("/clinic-booking/api/appointments/code");
        when(request.getHeader("X-CSRF-Token")).thenReturn("session-token");
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CsrfTokens.SESSION_ATTRIBUTE)).thenReturn("session-token");

        // Act
        filter.doFilter(request, response, chain);

        // Assert: request passes downstream without 403 rejection.
        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    /** Ensures matching hidden form parameter token permits HTML form POST requests. */
    @Test
    void validFormParameterAllowsWebPost() throws Exception {
        // Arrange: form POST to /book carrying CSRF token parameter instead of header.
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/clinic-booking/book");
        when(request.getHeader("X-CSRF-Token")).thenReturn(null);
        when(request.getParameter(CsrfTokens.FORM_PARAMETER)).thenReturn("session-token");
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CsrfTokens.SESSION_ATTRIBUTE)).thenReturn("session-token");

        // Act
        filter.doFilter(request, response, chain);

        // Assert
        verify(chain).doFilter(request, response);
    }

    /** Ensures safe read-only GET requests bypass CSRF token validation. */
    @Test
    void readOnlyRequestDoesNotNeedToken() throws Exception {
        when(request.getMethod()).thenReturn("GET");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(response);
    }
}
