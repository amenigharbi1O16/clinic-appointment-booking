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

/** Starts or reuses a session and returns the token required for JSON POST/DELETE requests. */
@Path("/csrf")
@Produces(MediaType.APPLICATION_JSON)
public class CsrfResource {
    @Context
    private HttpServletRequest request;

    /** Creates or reuses the caller's session token so JSON clients can protect later writes. */
    @GET
    public Response token() {
        return Response.ok(new CsrfTokenDto(CsrfTokens.ensureToken(request)))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }
}
