package tn.clinic.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import tn.clinic.rest.dto.AppointmentRequestDto;
import tn.clinic.rest.dto.AppointmentResponseDto;
import tn.clinic.rest.security.ActorPrincipal;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;

import java.security.Principal;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * JAX-RS write and cancellation endpoints under {@code /api/appointments}.
 *
 * <p><b>Routes &amp; Security:</b>
 * <ul>
 *   <li>{@code POST /api/appointments} — creates a public patient booking or a Reception desk
 *       booking; {@code RestSecurityFilter} attaches an {@link ActorPrincipal} when an active
 *       staff session is present (allowing {@link AppointmentService} to audit Reception bookings
 *       and reject Doctor roles).</li>
 *   <li>{@code DELETE /api/appointments/{code}} — cancels an appointment by its high-entropy
 *       bearer confirmation code.</li>
 * </ul>
 * Both state-changing endpoints require a valid session {@code X-CSRF-Token} checked upstream by
 * {@code CsrfFilter}. Input validation runs in {@link AppointmentRequestDto#toDomain()}, while
 * transactional locking and booking rules live in {@link AppointmentService} and errors map via
 * {@link ApiExceptionMapper}.</p>
 */
@Path("/appointments")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AppointmentResource {
    @Inject
    private AppointmentService appointmentService;

    /** Public no-argument constructor required by JAX-RS resource instantiation. */
    public AppointmentResource() {
    }

    /**
     * Books an appointment from a JSON request payload and returns {@code 201 Created} with a
     * {@code Location} header pointing to the confirmation resource.
     *
     * <p><b>Security &amp; Transaction Context:</b> {@code RestSecurityFilter} populates
     * {@link ActorPrincipal} when an active staff session exists; {@link AppointmentService#book}
     * executes inside {@code @Transactional} under a doctor {@code PESSIMISTIC_WRITE} lock.</p>
     *
     * @param body            JSON booking payload validated via {@link AppointmentRequestDto#toDomain()}
     * @param uriInfo         JAX-RS URI context used to build the {@code Location} header
     * @param securityContext JAX-RS security context supplying an optional {@link ActorPrincipal}
     * @return HTTP 201 response containing {@link AppointmentResponseDto}
     */
    @POST
    public Response create(AppointmentRequestDto body, @Context UriInfo uriInfo,
                           @Context SecurityContext securityContext) {
        // Extract the optional staff principal injected by RestSecurityFilter (null for anonymous patients).
        Principal principal = securityContext == null ? null : securityContext.getUserPrincipal();
        // Unwrap the verified domain Actor if an ActorPrincipal is present.
        Actor actor = principal instanceof ActorPrincipal actorPrincipal ? actorPrincipal.actor() : null;
        // Validate DTO fields into a domain request and delegate atomic booking to AppointmentService.
        var confirmation = appointmentService.book(actor, body == null ? null : body.toDomain());
        // Project the domain confirmation into a patient-safe JSON receipt.
        AppointmentResponseDto dto = AppointmentResponseDto.from(confirmation);
        // Return 201 Created with Location /api/appointments/{code} and JSON receipt body.
        return Response.created(uriInfo.getAbsolutePathBuilder().path(confirmation.code()).build())
                .entity(dto)
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Cancels an existing appointment identified by its secret bearer confirmation code.
     *
     * <p><b>Security &amp; Transaction Context:</b> Protected against CSRF upstream by
     * {@code CsrfFilter}; delegates cancellation window enforcement and state transition to
     * {@link AppointmentService#cancel(String)}.</p>
     *
     * @param code high-entropy booking confirmation code from the URL path
     * @return HTTP 204 No Content on successful cancellation
     */
    @DELETE
    @Path("{code}")
    public Response delete(@PathParam("code") String code) {
        // Delegate bearer-code lookup, cancellation window check, and status update to AppointmentService.
        appointmentService.cancel(code);
        // Return 204 No Content with an empty body on successful cancellation.
        return Response.noContent().build();
    }
}
