package tn.clinic.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.CsrfTokens;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Protects all state-changing Web and REST requests ({@code POST}, {@code PUT}, {@code PATCH},
 * {@code DELETE}) against Cross-Site Request Forgery before any Servlet or JAX-RS resource runs.
 * Validates either the {@code _csrf} form parameter or the {@code X-CSRF-Token} request header
 * against the server session token via {@link CsrfTokens#isValid(HttpServletRequest)}.
 *
 * Route & filter ordering:
 *   - Mapped to {@code /*} third in {@code WEB-INF/web.xml}:
 *     {@code EncodingFilter -> SecurityFilter -> CsrfFilter -> Servlet / JAX-RS}
 *   - Invalid {@code /api/*} writes receive HTTP 403 JSON; invalid browser forms trigger HTTP 403.
 *
 * Collaborators:
 *   - Token helper & endpoints: {@link CsrfTokens}, {@link tn.clinic.rest.CsrfResource},
 *     {@link tn.clinic.rest.AuthResource}
 *   - Pipeline filters & error page: {@link EncodingFilter}, {@link SecurityFilter},
 *     {@code /WEB-INF/views/error/403.jsp}
 */
public class CsrfFilter implements Filter {

    /** Performs no startup setup; CSRF validation is stateless per request. */
    @Override
    public void init(FilterConfig filterConfig) {
    }

    /**
     * Allows safe read/preflight HTTP methods through and rejects state-changing requests lacking
     * a matching session CSRF secret.
     *
     * @param request  incoming servlet request
     * @param response outgoing servlet response
     * @param chain    remaining filter chain leading to the target Servlet or JAX-RS application
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String method = httpRequest.getMethod();
        // Only safe/idempotent methods skip CSRF token validation.
        boolean stateChanging = !"GET".equalsIgnoreCase(method)
                && !"HEAD".equalsIgnoreCase(method)
                && !"OPTIONS".equalsIgnoreCase(method)
                && !"TRACE".equalsIgnoreCase(method);
        // Reject unsafe requests when no session exists or submitted _csrf / X-CSRF-Token mismatches.
        if (stateChanging && !CsrfTokens.isValid(httpRequest)) {
            String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
            // Return structured 403 JSON to REST API clients instead of an HTML error page.
            if (path.startsWith("/api/")) {
                httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
                httpResponse.setContentType("application/json");
                httpResponse.setCharacterEncoding("UTF-8");
                httpResponse.getWriter().write(
                        "{\"status\":403,\"error\":\"FORBIDDEN\","
                                + "\"message\":\"A valid CSRF token is required.\",\"fieldErrors\":{}}");
            } else {
                // Delegate browser form CSRF failures to the container 403 error view.
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        // CSRF verified (or safe HTTP method); proceed to the target Servlet or REST endpoint.
        chain.doFilter(request, response);
    }

    /** Releases no resources; this filter holds no state. */
    @Override
    public void destroy() {
    }
}
