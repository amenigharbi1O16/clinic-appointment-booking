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

/** Protects web route authorization, matrix-parameter normalization, and inactive-account invalidation. */
class SecurityFilterTest {
    private SecurityFilter filter;
    private UserService userService;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain chain;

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

    @Test
    void unauthenticatedDoctorDashboardRedirectsToLogin() throws Exception {
        when(request.getServletPath()).thenReturn("/doctor/dashboard");
        when(request.getSession(false)).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/clinic-booking/login");
        verifyNoInteractions(chain);
    }

    @Test
    void matrixParameterCannotBypassProtectedDoctorPrefix() throws Exception {
        when(request.getServletPath()).thenReturn(null);
        when(request.getRequestURI()).thenReturn("/clinic-booking/doctor/;jsessionid=evil/profile");
        when(request.getSession(false)).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/clinic-booking/login");
        verifyNoInteractions(chain);
    }

    @Test
    void doctorCannotAccessReceptionRoutes() throws Exception {
        Actor doctor = new Actor(10L, "doctor@clinic.test", Role.DOCTOR);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletPath()).thenReturn("/reception/appointments");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(doctor);
        when(userService.isActiveActor(doctor)).thenReturn(true);

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void receptionCannotAccessDoctorPortalRoutes() throws Exception {
        Actor reception = new Actor(20L, "reception@clinic.test", Role.RECEPTION);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletPath()).thenReturn("/doctor/dashboard");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(reception);
        when(userService.isActiveActor(reception)).thenReturn(true);

        filter.doFilter(request, response, chain);

        verify(response).sendError(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void deactivatedActorSessionIsInvalidatedAndRedirectedToLogin() throws Exception {
        Actor doctor = new Actor(10L, "doctor@clinic.test", Role.DOCTOR);
        HttpSession session = mock(HttpSession.class);
        when(request.getServletPath()).thenReturn("/doctor/profile");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("actor")).thenReturn(doctor);
        when(userService.isActiveActor(doctor)).thenReturn(false);

        filter.doFilter(request, response, chain);

        verify(session).invalidate();
        verify(response).sendRedirect("/clinic-booking/login");
        verifyNoInteractions(chain);
    }

    @Test
    void publicDoctorProfileRouteRemainsAccessibleWithoutSession() throws Exception {
        when(request.getServletPath()).thenReturn("/doctor-profile");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(response);
    }
}
