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

/** Verifies that the CSRF bootstrap returns or creates the session-bound token. */
class CsrfResourceTest {
    private CsrfResource resource;
    private HttpServletRequest request;
    private HttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        resource = new CsrfResource();
        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);
        when(request.getSession(true)).thenReturn(session);
        injectRequest();
    }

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

    @Test
    void returnsTheExistingSessionTokenInsteadOfReplacingIt() {
        when(session.getAttribute(CsrfTokens.SESSION_ATTRIBUTE)).thenReturn("existing-token");

        Response response = resource.token();

        assertEquals("existing-token", ((CsrfTokenDto) response.getEntity()).getToken());
        verify(session, never()).setAttribute(eq(CsrfTokens.SESSION_ATTRIBUTE), any());
    }

    private void injectRequest() throws Exception {
        Field field = CsrfResource.class.getDeclaredField("request");
        field.setAccessible(true);
        field.set(resource, request);
    }
}
