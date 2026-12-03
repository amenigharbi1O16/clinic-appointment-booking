package tn.clinic.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.UserService;

import java.lang.reflect.Field;

import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying web Servlet route protection in {@link SecurityFilter}:
 *   - Redirecting unauthenticated portal requests to /login
 *   - Stripping matrix parameters (;jsessionid=...) to prevent path bypasses
 *   - Enforcing strict DOCTOR vs. RECEPTION role segregation (403)
 *   - Invalidating deactivated user sessions and allowing anonymous public pages
 *
 * Verifies:
 *   - {@link tn.clinic.web.filter.SecurityFilter}
 * ============================================================
 */
class SecurityFilterTest {
    private SecurityFilter filter;
    private UserService userService;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain chain;

    /** Initializes SecurityFilter with a mocked UserService and Servlet mocks. */
    @BeforeEach
    void setUp() throws Exception {
        filter = new SecurityFilter();
        userService = mock(UserService.class);
        Field field = SecurityFilter.class.getDeclaredField("userService");
        field.setAccessible(true);
        field.set(filter, userService);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        chain = mock(FilterChain.class);
        when(request.getContextPath()).thenReturn("/clinic-booking");
    }

    /** Ensures unauthenticated requests to /doctor/* redirect to /login without reaching servlets. */
    @Test
    void unauthenticatedDoctorDashboardRedirectsToLogin() throws Exception {
        when(request.getServletPath()).thenReturn("/doctor/dashboard");
        when(request.getSession(false)).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/clinic-booking/login");
        verifyNoInteractions(chain);
    }

    /** Ensures matrix path parameters (;jsessionid=evil) cannot bypass /doctor/* prefix checks. */
    @Test
    void matrixParameterCannotBypassProtectedDoctorPrefix() throws Exception {
        // Arrange: servletPath absent so filter normalizes requestURI containing matrix segment.
        when(request.getServletPath()).thenReturn(null);
        when(request.getRequestURI()).thenReturn("/clinic-booking/doctor/;jsessionid=evil/profile");
        when(request.getSession(false)).thenReturn(null);

        // Act
        filter.doFilter(request, response, chain);

        // Assert: still recognized as protected /doctor/* route and redirected to login.
        verify(response).sendRedirect("/clinic-booking/login");
        verifyNoInteractions(chain);
    }

    /** Ensures DOCTOR sessions receive HTTP 403 when requesting /reception/* routes. */
    @Test
    void doctorCannotAccessReceptionRoutes() throws Exception {
        // Arrange: active DOCTOR requesting Reception appointment management.
        Actor doctor = new Actor(10L, "doctor@clinic.test", Role.DOCTOR);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletPath()).thenReturn("/reception/appointments");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(doctor);
        when(userService.isActiveActor(doctor)).thenReturn(true);

        // Act
        filter.doFilter(request, response, chain);

        // Assert
        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    /** Ensures RECEPTION sessions receive HTTP 403 when requesting /doctor/* portal routes. */
    @Test
    void receptionCannotAccessDoctorPortalRoutes() throws Exception {
        // Arrange: active RECEPTION requesting Doctor dashboard.
        Actor reception = new Actor(20L, "reception@clinic.test", Role.RECEPTION);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletPath()).thenReturn("/doctor/dashboard");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(reception);
        when(userService.isActiveActor(reception)).thenReturn(true);

        // Act
        filter.doFilter(request, response, chain);

        // Assert
        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    /** Ensures deactivated users have their session invalidated immediately and redirect to /login. */
    @Test
    void deactivatedActorSessionIsInvalidatedAndRedirectedToLogin() throws Exception {
        // Arrange: session still holds actor object, but DB marks user inactive.
        Actor doctor = new Actor(10L, "doctor@clinic.test", Role.DOCTOR);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletPath()).thenReturn("/doctor/profile");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(doctor);
        when(userService.isActiveActor(doctor)).thenReturn(false);

        // Act
        filter.doFilter(request, response, chain);

        // Assert: session destroyed and user redirected to login.
        verify(session).invalidate();
        verify(response).sendRedirect("/clinic-booking/login");
        verifyNoInteractions(chain);
    }

    /** Ensures public routes such as /doctor-profile pass through without an HTTP session. */
    @Test
    void publicDoctorProfileRouteRemainsAccessibleWithoutSession() throws Exception {
        when(request.getServletPath()).thenReturn("/doctor-profile");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(response);
    }
}
