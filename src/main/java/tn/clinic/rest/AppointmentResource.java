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

/** Writes and cancellation endpoints delegated to the same transactional service as the Web flow. */
@Path("/appointments")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AppointmentResource {
    @Inject
    private AppointmentService appointmentService;

    /** Public no-argument constructor is required by JAX-RS resource instantiation. */
    public AppointmentResource() {
    }

    /** Validates the JSON boundary, then delegates all booking rules and persistence to AppointmentService. */
    @POST
    public Response create(AppointmentRequestDto body, @Context UriInfo uriInfo,
                           @Context SecurityContext securityContext) {
        Principal principal = securityContext == null ? null : securityContext.getUserPrincipal();
        Actor actor = principal instanceof ActorPrincipal actorPrincipal ? actorPrincipal.actor() : null;
        var confirmation = appointmentService.book(actor, body == null ? null : body.toDomain());
        AppointmentResponseDto dto = AppointmentResponseDto.from(confirmation);
        return Response.created(uriInfo.getAbsolutePathBuilder().path(confirmation.code()).build())
                .entity(dto)
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /** Cancels by the high-entropy bearer code and returns no response body on success. */
    @DELETE
    @Path("{code}")
    public Response delete(@PathParam("code") String code) {
        appointmentService.cancel(code);
        return Response.noContent().build();
    }
}
