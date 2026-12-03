package tn.clinic.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Enforces UTF-8 character encoding on every incoming HTTP request and outgoing response across the
 * web pipeline before any filter or Servlet reads form or query parameters.
 *
 * Route & filter ordering:
 *   - Mapped to {@code /*} first in {@code WEB-INF/web.xml}:
 *     {@code EncodingFilter -> SecurityFilter -> CsrfFilter -> Servlet / JAX-RS}
 *
 * Collaborators:
 *   - Pipeline filters: {@link SecurityFilter}, {@link CsrfFilter}
 *   - Deployment descriptor: {@code /WEB-INF/web.xml}
 */
public class EncodingFilter implements Filter {

    /** Performs no startup initialization; UTF-8 encoding is unconditional. */
    @Override
    public void init(FilterConfig filterConfig) {
    }

    /**
     * Sets UTF-8 encoding on both request and response, then passes control down the filter chain.
     *
     * @param request  incoming servlet request whose parameter decoding must use UTF-8
     * @param response outgoing servlet response
     * @param chain    remaining web filter chain ending at the target Servlet or REST endpoint
     */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        // Set UTF-8 before any filter or Servlet inspects parameters or request bodies.
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        // Forward to SecurityFilter and downstream handlers.
        chain.doFilter(request, response);
    }

    /** Releases no resources; this filter holds no state. */
    @Override
    public void destroy() {
    }
}
