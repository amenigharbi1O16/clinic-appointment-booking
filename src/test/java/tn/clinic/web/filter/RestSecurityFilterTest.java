package tn.clinic.web.filter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Role;
import tn.clinic.rest.security.ActorPrincipal;
import tn.clinic.security.Actor;
import tn.clinic.service.UserService;

import java.lang.reflect.Field;
import java.security.Principal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying JAX-RS {@link RestSecurityFilter} behavior:
 *   - Aborting unauthenticated protected REST calls with 401 JSON
 *   - Binding verified active session actors into JAX-RS {@link SecurityContext} via {@link ActorPrincipal}
 *   - Allowing anonymous access to public read paths while preserving staff identity on public booking POSTs
 *
 * Verifies:
 *   - {@link tn.clinic.web.filter.RestSecurityFilter}
 *   - {@link tn.clinic.rest.security.ActorPrincipal}
 * ============================================================
 */
class RestSecurityFilterTest {
    private RestSecurityFilter filter;
    private HttpServletRequest httpRequest;
    private ContainerRequestContext requestContext;
    private UserService userService;

    /** Creates RestSecurityFilter with mocked HTTP request, JAX-RS context, and UserService. */
    @BeforeEach
    void setUp() throws Exception {
        filter = new RestSecurityFilter();
        httpRequest = mock(HttpServletRequest.class);
        requestContext = mock(ContainerRequestContext.class);
        userService = mock(UserService.class);
        inject("httpRequest", httpRequest);
        inject("userService", userService);
        UriInfo uriInfo = mock(UriInfo.class);
        when(requestContext.getUriInfo()).thenReturn(uriInfo);
        when(requestContext.getSecurityContext()).thenReturn(mock(SecurityContext.class));
    }

    /** Ensures protected doctor schedule endpoint aborts with HTTP 401 JSON when no actor is in session. */
    @Test
    void unauthenticatedStaffScheduleIsAbortedWith401() throws Exception {
        // Arrange: active session exists without an authenticated actor attribute.
        HttpSession session = mock(HttpSession.class);
        when(httpRequest.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(null);
        when(requestContext.getUriInfo().getPath()).thenReturn("api/doctors/3/schedule");

        // Act
        filter.filter(requestContext);

        // Assert: request aborted with 401 JSON and UserService is not queried.
        var response = org.mockito.ArgumentCaptor.forClass(jakarta.ws.rs.core.Response.class);
        verify(requestContext).abortWith(response.capture());
        assertEquals(401, response.getValue().getStatus());
        assertEquals("application/json", response.getValue().getMediaType().toString());
        verifyNoInteractions(userService);
    }

    /** Verifies active session actors populate JAX-RS SecurityContext principal, roles, and scheme. */
    @Test
    void activeSessionActorIsPlacedInJaxRsSecurityContext() throws Exception {
        // Arrange: session carries active DOCTOR actor over secure transport.
        Actor actor = new Actor(17L, "doctor@example.test", Role.DOCTOR);
        HttpSession session = mock(HttpSession.class);
        when(httpRequest.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(actor);
        when(userService.isActiveActor(actor)).thenReturn(true);
        when(requestContext.getUriInfo().getPath()).thenReturn("api/doctors/3/schedule");
        when(requestContext.getSecurityContext().isSecure()).thenReturn(true);

        // Act
        filter.filter(requestContext);

        // Assert: ActorPrincipal and SESSION scheme bound into JAX-RS SecurityContext without aborting.
        var securityContext = org.mockito.ArgumentCaptor.forClass(SecurityContext.class);
        verify(requestContext).setSecurityContext(securityContext.capture());
        Principal principal = securityContext.getValue().getUserPrincipal();
        assertInstanceOf(ActorPrincipal.class, principal);
        assertEquals(actor, ((ActorPrincipal) principal).actor());
        assertTrue(securityContext.getValue().isUserInRole("DOCTOR"));
        assertFalse(securityContext.getValue().isUserInRole("RECEPTION"));
        assertTrue(securityContext.getValue().isSecure());
        assertEquals("SESSION", securityContext.getValue().getAuthenticationScheme());
        verify(requestContext, never()).abortWith(any());
    }

    /** Ensures public read endpoints bypass HTTP session and UserService lookups completely. */
    @Test
    void publicReadPathDoesNotRequireSessionLookup() throws Exception {
        when(requestContext.getUriInfo().getPath()).thenReturn("doctors");

        filter.filter(requestContext);

        verifyNoInteractions(httpRequest, userService);
        verify(requestContext, never()).abortWith(any());
    }

    /** Ensures public POST /api/appointments still forwards an active Reception actor when logged in. */
    @Test
    void publicBookingPathKeepsAnActiveReceptionIdentityForTheService() throws Exception {
        // Arrange: logged-in Receptionist submits booking through public REST endpoint.
        Actor actor = new Actor(40L, "reception@example.test", Role.RECEPTION);
        HttpSession session = mock(HttpSession.class);
        when(httpRequest.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(actor);
        when(userService.isActiveActor(actor)).thenReturn(true);
        when(requestContext.getUriInfo().getPath()).thenReturn("api/appointments");
        when(requestContext.getMethod()).thenReturn("POST");

        // Act
        filter.filter(requestContext);

        // Assert: Reception actor is attached so service attribution distinguishes staff-assisted bookings.
        var securityContext = org.mockito.ArgumentCaptor.forClass(SecurityContext.class);
        verify(requestContext).setSecurityContext(securityContext.capture());
        assertEquals(actor, ((ActorPrincipal) securityContext.getValue().getUserPrincipal()).actor());
        verify(requestContext, never()).abortWith(any());
    }

    /** Reflective field injector used to wire mocks without a CDI container. */
    private void inject(String name, Object value) throws Exception {
        Field field = RestSecurityFilter.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(filter, value);
    }
}
