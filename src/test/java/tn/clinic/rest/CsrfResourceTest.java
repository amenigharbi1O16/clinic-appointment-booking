package tn.clinic.rest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.rest.dto.CsrfTokenDto;
import tn.clinic.web.util.CsrfTokens;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying {@link CsrfResource} issues a 43-character
 * Base64URL CSRF token into a fresh session and reuses any existing session token.
 *
 * Verifies:
 *   - {@link tn.clinic.rest.CsrfResource}
 *   - {@link tn.clinic.web.util.CsrfTokens}
 * ============================================================
 */
class CsrfResourceTest {
    private CsrfResource resource;
    private HttpServletRequest request;
    private HttpSession session;

    /** Initializes CsrfResource with mocked HttpServletRequest and HttpSession. */
    @BeforeEach
    void setUp() throws Exception {
        resource = new CsrfResource();
        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);
        when(request.getSession(true)).thenReturn(session);
        injectRequest();
    }

    /** Verifies a new 43-char CSRF token is generated, stored in session, and returned as JSON. */
    @Test
    void createsAndReturnsARandomTokenWhenTheSessionHasNone() {
        when(session.getAttribute(CsrfTokens.SESSION_ATTRIBUTE)).thenReturn(null);

        Response response = resource.token();

        assertEquals(200, response.getStatus());
        assertEquals("application/json", response.getMediaType().toString());
        CsrfTokenDto body = (CsrfTokenDto) response.getEntity();
        assertNotNull(body.getToken());
        assertEquals(43, body.getToken().length());
        verify(session).setAttribute(CsrfTokens.SESSION_ATTRIBUTE, body.getToken());
    }

    /** Ensures an existing session CSRF token is returned idempotently without overwriting it. */
    @Test
    void returnsTheExistingSessionTokenInsteadOfReplacingIt() {
        when(session.getAttribute(CsrfTokens.SESSION_ATTRIBUTE)).thenReturn("existing-token");

        Response response = resource.token();

        assertEquals("existing-token", ((CsrfTokenDto) response.getEntity()).getToken());
        verify(session, never()).setAttribute(eq(CsrfTokens.SESSION_ATTRIBUTE), any());
    }

    /** Injects the mocked HttpServletRequest into CsrfResource's @Context field. */
    private void injectRequest() throws Exception {
        Field field = CsrfResource.class.getDeclaredField("request");
        field.setAccessible(true);
        field.set(resource, request);
    }
}
