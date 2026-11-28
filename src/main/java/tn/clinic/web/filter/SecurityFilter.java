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

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * First web authorization barrier guarding protected /doctor/* and /reception/* routes
 * (as well as /logout). Normalizes servletPath + pathInfo to defeat URI matrix-parameter
 * traversal (;jsessionid=...), revalidates active status via UserService.isActiveActor(),
 * and enforces strict role isolation (DOCTOR vs RECEPTION) before forwarding to Servlets.
 * Services independently repeat role and object-ownership verification as defense in depth.
 *
 * Flow:
 *   HTTP Request -> EncodingFilter -> SecurityFilter (path + Actor + Role check) -> CsrfFilter -> Servlet
 */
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
        String path = resolveApplicationPath(httpRequest);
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

    /** Resolves a normalized application-relative path so matrix parameters cannot bypass prefix checks. */
    private String resolveApplicationPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        String pathInfo = request.getPathInfo();
        if (servletPath != null) {
            return pathInfo == null ? servletPath : servletPath + pathInfo;
        }
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (uri == null) {
            return "";
        }
        String relative = contextPath != null && uri.startsWith(contextPath)
                ? uri.substring(contextPath.length())
                : uri;
        int matrixStart = relative.indexOf(';');
        return matrixStart >= 0 ? relative.substring(0, matrixStart) : relative;
    }

    /** Maps the protected web prefixes to the role required by their screen. */
    private Role requiredRole(String path) {
        if ("/doctor".equals(path) || path.startsWith("/doctor/")) {
            return Role.DOCTOR;
        }
        if ("/reception".equals(path) || path.startsWith("/reception/")) {
            return Role.RECEPTION;
        }
        return null;
    }

    /** No resources need closing. */
    @Override
    public void destroy() {
    }
}
