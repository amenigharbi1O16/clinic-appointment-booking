package tn.clinic.web.filter;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import tn.clinic.rest.dto.ErrorResponseDto;
import tn.clinic.security.Actor;
import tn.clinic.service.UserService;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Bridges verified HTTP-session staff identity into JAX-RS endpoints mounted under {@code /api/*}
 * via {@link tn.clinic.rest.RestApplication}. Rejects unauthenticated requests to staff schedule
 * reads ({@code GET /api/doctors/{id}/schedule}) with HTTP 401 JSON and propagates an active
 * {@link Actor} identity into {@code POST /api/appointments} so Reception bookings keep their
 * {@code bookedBy} audit trail without creating a second authentication token mechanism.
 *
 * Route & filter ordering:
 *   - Runs inside JAX-RS at {@link Priorities#AUTHENTICATION} after servlet filters
 *     ({@code EncodingFilter -> SecurityFilter -> CsrfFilter -> RestApplication / RestSecurityFilter}).
 *   - Protected schedule: {@code GET /api/doctors/{id}/schedule} (401 JSON if unauthenticated).
 *   - Actor-aware write: {@code POST /api/appointments} (anonymous public callers allowed; active
 *     staff session installed as {@link tn.clinic.rest.security.ActorPrincipal}).
 *
 * Collaborators:
 *   - Services & security: {@link UserService}, {@link Actor}, {@link tn.clinic.rest.security.ActorPrincipal}
 *   - REST endpoints & DTOs: {@link tn.clinic.rest.RestApplication},
 *     {@link tn.clinic.rest.DoctorResource}, {@link tn.clinic.rest.AppointmentResource},
 *     {@link ErrorResponseDto}
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class RestSecurityFilter implements ContainerRequestFilter {

    @Context
    private HttpServletRequest httpRequest;

    @Inject
    private UserService userService;

    /**
     * Inspects incoming JAX-RS routes, aborts unauthenticated staff schedule requests with 401 JSON,
     * and installs a session-backed {@link SecurityContext} carrying {@link tn.clinic.rest.security.ActorPrincipal} when an
     * active staff session is present.
     *
     * @param requestContext JAX-RS container request context for the matched REST call
     */
    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        // Normalize leading/trailing slashes and split into segments to handle container prefix differences.
        String path = requestContext.getUriInfo().getPath();
        String normalizedPath = path == null ? "" : path.replaceAll("^/+|/+$", "");
        String[] segments = normalizedPath.isEmpty() ? new String[0] : normalizedPath.split("/");
        int segmentCount = segments.length;
        // RESTEasy may expose the application prefix in UriInfo on the target server.
        // Match /doctors/{id}/schedule regardless of optional leading application segment.
        boolean protectedSchedule = segmentCount >= 3
                && "doctors".equals(segments[segmentCount - 3])
                && "schedule".equals(segments[segmentCount - 1]);
        // Match POST /appointments so signed-in Reception staff propagate into AppointmentService.book().
        boolean receptionAwareBooking = "POST".equalsIgnoreCase(requestContext.getMethod())
                && segmentCount > 0
                && "appointments".equals(segments[segmentCount - 1]);
        // Skip session lookup for purely public REST endpoints (doctors list, slots, csrf, login, cancel).
        if (!protectedSchedule && !receptionAwareBooking) {
            return;
        }
        // Inspect existing HTTP session without creating one and revalidate active database status.
        var session = httpRequest.getSession(false);
        Object candidate = session == null ? null : session.getAttribute("actor");
        if (!(candidate instanceof Actor actor) || !userService.isActiveActor(actor)) {
            // Abort staff schedule endpoint with 401 JSON; anonymous POST /appointments proceeds as public.
            if (protectedSchedule) {
                requestContext.abortWith(Response.status(Response.Status.UNAUTHORIZED)
                        .type(jakarta.ws.rs.core.MediaType.APPLICATION_JSON)
                        .entity(new ErrorResponseDto(401, "UNAUTHORIZED",
                                "Please sign in to view this schedule.", java.util.Map.of()))
                        .build());
            }
            return;
        }
        // Public endpoints remain public, but an active staff identity must reach the service
        // so reception bookings retain their bookedBy audit field and doctor roles are rejected.
        requestContext.setProperty("clinic.actor", actor);
        boolean secureRequest = requestContext.getSecurityContext().isSecure();
        // Carry the verified session identity through the standard JAX-RS security context.
        requestContext.setSecurityContext(new SecurityContext() {
            /** Returns the verified session identity wrapped as an {@code ActorPrincipal}. */
            @Override
            public java.security.Principal getUserPrincipal() {
                return new tn.clinic.rest.security.ActorPrincipal(actor);
            }

            /** Answers JAX-RS role checks using the verified session actor role. */
            @Override
            public boolean isUserInRole(String role) {
                return actor.role().name().equals(role);
            }

            /** Preserves the transport-security state of the original HTTP request. */
            @Override
            public boolean isSecure() {
                return secureRequest;
            }

            /** Reports the server-side HTTP session as the authentication scheme. */
            @Override
            public String getAuthenticationScheme() {
                return "SESSION";
            }
        });
    }
}
