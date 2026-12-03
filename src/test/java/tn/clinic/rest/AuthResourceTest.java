package tn.clinic.rest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.rest.dto.LoginRequestDto;
import tn.clinic.rest.dto.StaffSessionDto;
import tn.clinic.security.Actor;
import tn.clinic.service.AuthService;
import tn.clinic.service.exception.ApiValidationException;
import tn.clinic.service.exception.AuthenticationRequiredException;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying the REST authentication adapter {@link AuthResource}:
 *   - Session rotation (changeSessionId), actor binding, and CSRF token issuance on login
 *   - Safe {@link StaffSessionDto} projection excluding password fields
 *   - Field validation before service call and generic 401 on bad credentials
 *   - Session invalidation on logout and 401 guard when unauthenticated
 *
 * Verifies:
 *   - {@link tn.clinic.rest.AuthResource}
 *   - {@link tn.clinic.rest.dto.StaffSessionDto}
 * ============================================================
 */
class AuthResourceTest {
    private AuthResource resource;
    private AuthService authService;
    private HttpServletRequest request;
    private HttpSession session;

    /** Initializes AuthResource with mocked AuthService, HttpServletRequest, and HttpSession. */
    @BeforeEach
    void setUp() throws Exception {
        resource = new AuthResource();
        authService = mock(AuthService.class);
        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);
        inject("authService", authService);
        inject("request", request);
    }

    /** Ensures successful REST login rotates session ID, sets session attributes, and omits password data. */
    @Test
    void successfulLoginUsesSharedAuthenticationAndCreatesSafeSessionResponse() throws Exception {
        // Arrange: valid active Reception account authenticated by shared AuthService.
        User user = staffUser();
        when(authService.authenticate("reception@clinic.test", "reception123")).thenReturn(user);
        when(request.getSession(true)).thenReturn(session);

        LoginRequestDto body = new LoginRequestDto();
        body.setEmail("reception@clinic.test");
        body.setPassword("reception123");

        // Act
        Response response = resource.login(body);

        // Assert: HTTP 200 StaffSessionDto returned, session ID rotated against fixation, and attributes stored.
        assertEquals(200, response.getStatus());
        StaffSessionDto result = (StaffSessionDto) response.getEntity();
        assertEquals(7L, result.getUserId());
        assertEquals("reception@clinic.test", result.getEmail());
        assertEquals("RECEPTION", result.getRole());
        assertNotNull(result.getCsrfToken());
        assertFalse(result.getCsrfToken().isBlank());
        assertFalse(java.util.Arrays.stream(StaffSessionDto.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase().contains("password")));
        verify(request).changeSessionId();
        verify(session).setAttribute(eq("actor"), any(Actor.class));
        verify(session).setAttribute("userId", 7L);
        verify(session).setAttribute("email", "reception@clinic.test");
        verify(session).setAttribute("fullName", "Reception Test");
        verify(session).setAttribute("role", "RECEPTION");
        verify(session).setAttribute("csrfToken", result.getCsrfToken());
    }

    /** Ensures invalid credentials throw AuthenticationRequiredException without creating a session. */
    @Test
    void invalidCredentialsReturnTheSameGenericAuthenticationFailure() {
        when(authService.authenticate("missing@clinic.test", "wrong-password")).thenReturn(null);
        LoginRequestDto body = new LoginRequestDto();
        body.setEmail("missing@clinic.test");
        body.setPassword("wrong-password");

        assertThrows(AuthenticationRequiredException.class, () -> resource.login(body));
        verify(request, never()).getSession(true);
    }

    /** Ensures blank email or null password fails with ApiValidationException before calling AuthService. */
    @Test
    void missingLoginFieldsAreReportedBeforeTheAuthenticationServiceIsCalled() {
        LoginRequestDto body = new LoginRequestDto();
        body.setEmail(" ");
        body.setPassword(null);

        ApiValidationException failure = assertThrows(ApiValidationException.class,
                () -> resource.login(body));

        assertTrue(failure.fieldErrors().containsKey("email"));
        assertTrue(failure.fieldErrors().containsKey("password"));
        verifyNoInteractions(authService);
        verify(request, never()).getSession(true);
    }

    /** Ensures logout invalidates an active staff session and returns HTTP 204 No Content. */
    @Test
    void logoutInvalidatesTheExistingStaffSession() {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(new Actor(7L, "reception@clinic.test", Role.RECEPTION));

        Response response = resource.logout();

        assertEquals(204, response.getStatus());
        assertNull(response.getEntity());
        verify(session).invalidate();
    }

    /** Ensures logout without an authenticated session actor raises AuthenticationRequiredException. */
    @Test
    void logoutWithoutAStaffActorIsUnauthorized() {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(null);

        assertThrows(AuthenticationRequiredException.class, () -> resource.logout());
        verify(session, never()).invalidate();
    }

    /** Fixture builder creating an active Reception User entity for login tests. */
    private User staffUser() {
        User user = new User();
        user.setId(7L);
        user.setEmail("reception@clinic.test");
        user.setFullName("Reception Test");
        user.setPasswordHash("secret-hash-must-not-be-returned");
        user.setRole(Role.RECEPTION);
        user.setActive(true);
        return user;
    }

    /** Reflective field injector used to wire mocks into AuthResource without CDI. */
    private void inject(String name, Object dependency) throws Exception {
        Field field = AuthResource.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(resource, dependency);
    }
}
