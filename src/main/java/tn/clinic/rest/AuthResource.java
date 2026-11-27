package tn.clinic.rest;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import tn.clinic.model.User;
import tn.clinic.rest.dto.LoginRequestDto;
import tn.clinic.rest.dto.StaffSessionDto;
import tn.clinic.security.Actor;
import tn.clinic.service.AuthService;
import tn.clinic.service.exception.ApiValidationException;
import tn.clinic.service.exception.AuthenticationRequiredException;
import tn.clinic.web.util.StaffSessions;

import java.util.LinkedHashMap;
import java.util.Map;

/** Exposes the existing staff authentication and HTTP session as JSON operations. */
@Path("/auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    private AuthService authService;

    @Context
    private HttpServletRequest request;

    /** Public no-argument constructor lets JAX-RS create the resource before CDI injection. */
    public AuthResource() {
    }

    /**
     * Reuses AuthService/BCrypt, then establishes the same rotated staff session as the Web login.
     * CsrfFilter verifies the anonymous-session token before this POST reaches the resource.
     */
    @POST
    @Path("/login")
    public Response login(LoginRequestDto body) {
        validate(body);
        User user = authService.authenticate(body.getEmail(), body.getPassword());
        if (user == null) {
            // A single response avoids revealing whether an email exists or the password was wrong.
            throw new AuthenticationRequiredException();
        }
        String csrfToken = StaffSessions.establish(request, user);
        return Response.ok(StaffSessionDto.from(user, csrfToken))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Ends the existing server-side session. The application-wide CSRF filter checks the token
     * before this resource is invoked; 204 keeps logout safe to retry from a JSON client.
     */
    @POST
    @Path("/logout")
    public Response logout() {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("actor") instanceof Actor)) {
            throw new AuthenticationRequiredException();
        }
        StaffSessions.invalidate(request);
        return Response.noContent().build();
    }

    /** Collects boundary-level input errors before calling authentication or creating a session. */
    private void validate(LoginRequestDto body) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (body == null || body.getEmail() == null || body.getEmail().isBlank()) {
            errors.put("email", "Email is required.");
        } else if (body.getEmail().length() > 254) {
            errors.put("email", "Email must be at most 254 characters.");
        }
        if (body == null || body.getPassword() == null || body.getPassword().isBlank()) {
            errors.put("password", "Password is required.");
        }
        if (!errors.isEmpty()) {
            throw new ApiValidationException(errors);
        }
    }
}
