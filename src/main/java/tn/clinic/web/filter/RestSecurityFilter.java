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
 * Bridges verified HTTP-session staff identity into JAX-RS endpoints under {@code /api/*}.
 *
 * <p><b>MISSION:</b> Reject unauthenticated requests to protected REST endpoints and preserve
 * active Reception actor identity for desk bookings without inventing a second auth mechanism.<br>
 * <b>Flow:</b> Inspects REST path -> checks session {@link Actor} against {@link UserService#isActiveActor}
 * -> installs {@code ActorPrincipal} into JAX-RS {@link SecurityContext} or aborts with 401 JSON.</p>
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class RestSecurityFilter implements ContainerRequestFilter {

    @Context
    private HttpServletRequest httpRequest;

    @Inject
    private UserService userService;

    /** Protects staff schedules and propagates an active actor to the reception booking service. */
    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        String path = requestContext.getUriInfo().getPath();
        String normalizedPath = path == null ? "" : path.replaceAll("^/+|/+$", "");
        String[] segments = normalizedPath.isEmpty() ? new String[0] : normalizedPath.split("/");
        int segmentCount = segments.length;
        // RESTEasy may expose the application prefix in UriInfo on the target server.
        boolean protectedSchedule = segmentCount >= 3
                && "doctors".equals(segments[segmentCount - 3])
                && "schedule".equals(segments[segmentCount - 1]);
        boolean receptionAwareBooking = "POST".equalsIgnoreCase(requestContext.getMethod())
                && segmentCount > 0
                && "appointments".equals(segments[segmentCount - 1]);
        if (!protectedSchedule && !receptionAwareBooking) {
            return;
        }
        var session = httpRequest.getSession(false);
        Object candidate = session == null ? null : session.getAttribute("actor");
        if (!(candidate instanceof Actor actor) || !userService.isActiveActor(actor)) {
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
            /** Returns the identity that passed the active-session check above. */
            @Override
            public java.security.Principal getUserPrincipal() {
                return new tn.clinic.rest.security.ActorPrincipal(actor);
            }

            /** Answers standard JAX-RS role checks using the verified session role. */
            @Override
            public boolean isUserInRole(String role) {
                return actor.role().name().equals(role);
            }

            /** Preserves the transport-security state of the original HTTP request. */
            @Override
            public boolean isSecure() {
                return secureRequest;
            }

            /** Names the server-side session as the authentication mechanism. */
            @Override
            public String getAuthenticationScheme() {
                return "SESSION";
            }
        });
    }
}
