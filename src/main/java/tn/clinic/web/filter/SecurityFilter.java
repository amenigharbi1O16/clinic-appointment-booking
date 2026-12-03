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
 * First web authorization barrier guarding protected {@code /doctor/*} and {@code /reception/*}
 * routes as well as {@code /logout}. Normalizes {@code servletPath + pathInfo} (or strips URI
 * matrix parameters such as {@code ;jsessionid=...}) to defeat matrix-URL traversal, revalidates
 * active account status via {@link UserService#isActiveActor}, and enforces strict role isolation
 * ({@link Role#DOCTOR} vs {@link Role#RECEPTION}) before forwarding to Servlets.
 * Services independently repeat role and object-ownership checks as defense in depth.
 *
 * Route & filter ordering:
 *   - Mapped to {@code /*} second in {@code WEB-INF/web.xml}:
 *     {@code EncodingFilter -> SecurityFilter -> CsrfFilter -> Servlet}
 *   - Unauthenticated/inactive requests redirect to {@code /login}; mismatched roles receive 403.
 *
 * Collaborators:
 *   - Services & security: {@link UserService}, {@link Actor}, {@link Role}
 *   - Pipeline filters: {@link EncodingFilter}, {@link CsrfFilter}
 *   - Deployment descriptor & error page: {@code /WEB-INF/web.xml}, {@code /WEB-INF/views/error/403.jsp}
 */
public class SecurityFilter implements Filter {

    @Inject
    private UserService userService;

    /** Performs no filter-specific setup; CDI injects {@link UserService}. */
    @Override
    public void init(FilterConfig filterConfig) {
    }

    /**
     * Enforces session authentication, active staff verification, and role isolation on protected
     * web routes; redirects unauthenticated callers to {@code /login} and rejects mismatched roles
     * with HTTP 403.
     *
     * @param request  incoming HTTP servlet request
     * @param response outgoing HTTP servlet response
     * @param chain    remaining filter chain (continuing to {@link CsrfFilter})
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        // Resolve matrix-stripped application path so ;jsessionid= or path tricks cannot bypass prefix rules.
        String path = resolveApplicationPath(httpRequest);
        Role requiredRole = requiredRole(path);
        boolean logout = "/logout".equals(path);
        // Allow public pages, REST endpoints (/api/*), and static assets straight through.
        if (requiredRole == null && !logout) {
            chain.doFilter(request, response);
            return;
        }

        // Read existing session without creating an anonymous session for protected routes.
        HttpSession session = httpRequest.getSession(false);
        Object candidate = session == null ? null : session.getAttribute("actor");
        // Verify both session Actor presence and current active status in the database.
        if (!(candidate instanceof Actor actor) || !userService.isActiveActor(actor)) {
            // Discard stale or deactivated session before redirecting to the staff login page.
            if (session != null) {
                session.invalidate();
            }
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
            return;
        }
        // Enforce strict Doctor vs Reception portal isolation; /logout permits any active staff role.
        if (requiredRole != null && actor.role() != requiredRole) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        // Attach the verified Actor as a request attribute for downstream Servlets, then continue to CsrfFilter.
        httpRequest.setAttribute("actor", actor);
        chain.doFilter(request, response);
    }

    /**
     * Resolves a normalized application-relative path so URI matrix parameters cannot bypass route
     * prefix checks.
     *
     * @param request current HTTP request
     * @return context-relative path without matrix parameters
     */
    private String resolveApplicationPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        String pathInfo = request.getPathInfo();
        // Prefer Servlet-container-decoded servletPath + pathInfo, which already strips matrix params.
        if (servletPath != null) {
            return pathInfo == null ? servletPath : servletPath + pathInfo;
        }
        // Fall back to requestURI stripped of contextPath when servletPath is unavailable.
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (uri == null) {
            return "";
        }
        String relative = contextPath != null && uri.startsWith(contextPath)
                ? uri.substring(contextPath.length())
                : uri;
        // Trim any URI matrix segment (e.g. ;jsessionid=...) prior to prefix matching.
        int matrixStart = relative.indexOf(';');
        return matrixStart >= 0 ? relative.substring(0, matrixStart) : relative;
    }

    /**
     * Maps protected staff portal prefixes to the single {@link Role} permitted to access them.
     *
     * @param path normalized context-relative request path
     * @return required {@link Role}, or {@code null} for non-portal routes
     */
    private Role requiredRole(String path) {
        // Protect all Doctor Portal views and actions.
        if ("/doctor".equals(path) || path.startsWith("/doctor/")) {
            return Role.DOCTOR;
        }
        // Protect all Reception Desk views and actions.
        if ("/reception".equals(path) || path.startsWith("/reception/")) {
            return Role.RECEPTION;
        }
        return null;
    }

    /** Releases no resources; this filter holds no state beyond its CDI proxy. */
    @Override
    public void destroy() {
    }
}
