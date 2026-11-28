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
 * Rejects state-changing Web and REST requests lacking a matching session CSRF secret.
 *
 * <p><b>MISSION:</b> Protect all unsafe HTTP methods ({@code POST}, {@code PUT}, {@code PATCH},
 * {@code DELETE}) against cross-site request forgery.<br>
 * <b>Flow:</b> Executed after {@link SecurityFilter} -> validates {@code _csrf} form field or
 * {@code X-CSRF-Token} header using constant-time comparison -> returns 403 JSON/HTML or forwards
 * down the filter chain.</p>
 */
public class CsrfFilter implements Filter {

    /** No setup is needed for token validation. */
    @Override
    public void init(FilterConfig filterConfig) {
    }

    /** Checks POST requests before any servlet can change application state. */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String method = httpRequest.getMethod();
        boolean stateChanging = !"GET".equalsIgnoreCase(method)
                && !"HEAD".equalsIgnoreCase(method)
                && !"OPTIONS".equalsIgnoreCase(method)
                && !"TRACE".equalsIgnoreCase(method);
        if (stateChanging && !CsrfTokens.isValid(httpRequest)) {
            String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
            if (path.startsWith("/api/")) {
                httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
                httpResponse.setContentType("application/json");
                httpResponse.setCharacterEncoding("UTF-8");
                httpResponse.getWriter().write(
                        "{\"status\":403,\"error\":\"FORBIDDEN\","
                                + "\"message\":\"A valid CSRF token is required.\",\"fieldErrors\":{}}");
            } else {
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        chain.doFilter(request, response);
    }

    /** No resources need closing. */
    @Override
    public void destroy() {
    }
}
