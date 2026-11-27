package tn.clinic.web.filter;

import jakarta.inject.Inject;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.UserService;

import java.io.IOException;

/** First web authorization barrier for doctor and reception URLs; services repeat the checks. */
public class SecurityFilter implements Filter {

    @Inject
    private UserService userService;

    /** CDI supplies UserService; no filter-specific initialization is needed. */
    @Override
    public void init(FilterConfig filterConfig) {
    }

    /** Redirects unauthenticated staff to login and returns 403 for a wrong role. */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
        Role requiredRole = requiredRole(path);
        boolean logout = "/logout".equals(path);
        if (requiredRole == null && !logout) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = httpRequest.getSession(false);
        Object candidate = session == null ? null : session.getAttribute("actor");
        if (!(candidate instanceof Actor actor) || !userService.isActiveActor(actor)) {
            if (session != null) {
                session.invalidate();
            }
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
            return;
        }
        if (requiredRole != null && actor.role() != requiredRole) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        httpRequest.setAttribute("actor", actor);
        chain.doFilter(request, response);
    }

    /** Maps the protected web prefixes to the role required by their screen. */
    private Role requiredRole(String path) {
        if (path.startsWith("/doctor/")) {
            return Role.DOCTOR;
        }
        if (path.startsWith("/reception/")) {
            return Role.RECEPTION;
        }
        return null;
    }

    /** No resources need closing. */
    @Override
    public void destroy() {
    }
}
