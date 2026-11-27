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

/** Unit tests for the REST login/logout adapter; the same AuthService powers the Web login. */
class AuthResourceTest {
    private AuthResource resource;
    private AuthService authService;
    private HttpServletRequest request;
    private HttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        resource = new AuthResource();
        authService = mock(AuthService.class);
        request = mock(HttpServletRequest.class);
        session = mock(HttpSession.class);
        inject("authService", authService);
        inject("request", request);
    }

    @Test
    void successfulLoginUsesSharedAuthenticationAndCreatesSafeSessionResponse() throws Exception {
        User user = staffUser();
        when(authService.authenticate("reception@clinic.test", "reception123")).thenReturn(user);
        when(request.getSession(true)).thenReturn(session);

        LoginRequestDto body = new LoginRequestDto();
        body.setEmail("reception@clinic.test");
        body.setPassword("reception123");
        Response response = resource.login(body);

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

    @Test
    void invalidCredentialsReturnTheSameGenericAuthenticationFailure() {
        when(authService.authenticate("missing@clinic.test", "wrong-password")).thenReturn(null);
        LoginRequestDto body = new LoginRequestDto();
        body.setEmail("missing@clinic.test");
        body.setPassword("wrong-password");

        assertThrows(AuthenticationRequiredException.class, () -> resource.login(body));
        verify(request, never()).getSession(true);
    }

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

    @Test
    void logoutInvalidatesTheExistingStaffSession() {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(new Actor(7L, "reception@clinic.test", Role.RECEPTION));

        Response response = resource.logout();

        assertEquals(204, response.getStatus());
        assertNull(response.getEntity());
        verify(session).invalidate();
    }

    @Test
    void logoutWithoutAStaffActorIsUnauthorized() {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(null);

        assertThrows(AuthenticationRequiredException.class, () -> resource.logout());
        verify(session, never()).invalidate();
    }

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

    private void inject(String name, Object dependency) throws Exception {
        Field field = AuthResource.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(resource, dependency);
    }
}
