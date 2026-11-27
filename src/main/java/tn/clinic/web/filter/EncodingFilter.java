package tn.clinic.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import java.io.IOException;

/** Sets UTF-8 before parameters are read, preserving accents in names and messages. */
public class EncodingFilter implements Filter {

    /** No setup is needed for the fixed UTF-8 policy. */
    @Override
    public void init(FilterConfig filterConfig) {
    }

    /** Applies UTF-8 then delegates to the next filter or servlet. */
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        chain.doFilter(request, response);
    }

    /** No resources need closing. */
    @Override
    public void destroy() {
    }
}
