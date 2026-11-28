package tn.clinic.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import java.io.IOException;

/**
 * Enforces UTF-8 request and response character encoding across the filter pipeline.
 *
 * <p><b>MISSION:</b> Guarantee accents and multilingual inputs remain intact before parameter reads.<br>
 * <b>Flow:</b> Runs first in {@code web.xml} ({@code /*}) -> sets UTF-8 encoding -> delegates to
 * {@link SecurityFilter}.</p>
 */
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
