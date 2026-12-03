package tn.clinic.rest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import tn.clinic.rest.dto.CsrfTokenDto;
import tn.clinic.web.util.CsrfTokens;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Exposes the {@code GET /api/csrf} endpoint for JSON clients to obtain an anti-CSRF token.
 *
 * <p><b>Route &amp; Security:</b> Mapped at {@code /api/csrf}; safe {@code GET} bypasses
 * {@code CsrfFilter} and uses {@link CsrfTokens#ensureToken(HttpServletRequest)} to create or
 * reuse the session token expected in {@code X-CSRF-Token} on subsequent {@code POST}/{@code DELETE}
 * calls to {@link AuthResource} and {@link AppointmentResource}.</p>
 */
@Path("/csrf")
@Produces(MediaType.APPLICATION_JSON)
public class CsrfResource {
    @Context
    private HttpServletRequest request;

    /**
     * Starts or reuses the caller's HTTP session and returns its current anti-CSRF token as JSON.
     *
     * @return HTTP 200 {@link CsrfTokenDto} containing the session's anti-CSRF secret
     */
    @GET
    public Response token() {
        // Ensure a session-bound CSRF token exists and wrap it in the JSON response envelope.
        return Response.ok(new CsrfTokenDto(CsrfTokens.ensureToken(request)))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }
}
