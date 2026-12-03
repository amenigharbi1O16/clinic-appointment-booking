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

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Exposes staff authentication and HTTP-session lifecycle endpoints under {@code /api/auth}.
 *
 * <p><b>Routes &amp; Security:</b>
 * <ul>
 *   <li>{@code POST /api/auth/login} — validates credentials at the JSON boundary, delegates
 *       BCrypt verification to {@link AuthService#authenticate(String, String)}, rotates session ID
 *       and CSRF secret via {@link StaffSessions#establish(HttpServletRequest, User)}, and returns
 *       {@link StaffSessionDto}.</li>
 *   <li>{@code POST /api/auth/logout} — verifies an active {@link Actor} session and invalidates it
 *       via {@link StaffSessions#invalidate(HttpServletRequest)}, returning {@code 204 No Content}.</li>
 * </ul>
 * Both {@code POST} routes require a valid session {@code X-CSRF-Token} verified upstream by
 * {@code CsrfFilter} (obtained beforehand via {@link CsrfResource}). Errors translate through
 * {@link ApiExceptionMapper}.</p>
 */
@Path("/auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    private AuthService authService;

    @Context
    private HttpServletRequest request;

    /** Public no-argument constructor allowing JAX-RS to instantiate the resource before CDI injection. */
    public AuthResource() {
    }

    /**
     * Authenticates staff credentials via {@link AuthService} and establishes the shared HTTP
     * session and rotated anti-CSRF token via {@link StaffSessions#establish}.
     *
     * <p><b>Security Context:</b> {@code CsrfFilter} verifies the pre-login CSRF token before this
     * endpoint executes; failed email or password checks throw the same
     * {@link AuthenticationRequiredException} (HTTP 401) to prevent account enumeration.</p>
     *
     * @param body JSON email and password credentials
     * @return HTTP 200 {@link StaffSessionDto} containing safe staff identity fields and new CSRF token
     */
    @POST
    @Path("/login")
    public Response login(LoginRequestDto body) {
        // Validate required JSON fields at the API boundary before calling AuthService.
        validate(body);
        // Delegate active-account lookup and BCrypt password verification to AuthService (@Stateless).
        User user = authService.authenticate(body.getEmail(), body.getPassword());
        // Reject invalid credentials with a uniform 401 error to avoid leaking account existence.
        if (user == null) {
            throw new AuthenticationRequiredException();
        }
        // Rotate session ID and CSRF token and store the Actor snapshot in the HTTP session.
        String csrfToken = StaffSessions.establish(request, user);
        // Return 200 OK with safe staff session metadata and the newly rotated CSRF token.
        return Response.ok(StaffSessionDto.from(user, csrfToken))
                .type(MediaType.APPLICATION_JSON)
                .build();
    }

    /**
     * Ends the authenticated staff HTTP session and discards its CSRF secret.
     *
     * <p><b>Security Context:</b> {@code CsrfFilter} validates {@code X-CSRF-Token} before this
     * method runs; requires an active session containing an {@link Actor} attribute, otherwise
     * throws {@link AuthenticationRequiredException} (HTTP 401).</p>
     *
     * @return HTTP 204 No Content after invalidating the server-side session
     */
    @POST
    @Path("/logout")
    public Response logout() {
        // Retrieve the current HTTP session without creating a new one.
        HttpSession session = request.getSession(false);
        // Reject unauthenticated logout calls when no active staff Actor exists in session.
        if (session == null || !(session.getAttribute("actor") instanceof Actor)) {
            throw new AuthenticationRequiredException();
        }
        // Invalidate the HTTP session to clear identity, role, and anti-CSRF state.
        StaffSessions.invalidate(request);
        // Return 204 No Content so logout remains idempotent for JSON clients.
        return Response.noContent().build();
    }

    /**
     * Performs boundary-level presence and length validation on {@link LoginRequestDto} fields.
     *
     * @param body parsed JSON login payload (may be null)
     * @throws ApiValidationException when email or password fails boundary checks (mapped to HTTP 400)
     */
    private void validate(LoginRequestDto body) {
        // Accumulate field-specific validation failures in insertion order.
        Map<String, String> errors = new LinkedHashMap<>();
        // Validate email presence and RFC-bounded length (max 254 chars).
        if (body == null || body.getEmail() == null || body.getEmail().isBlank()) {
            // Record missing email fieldError.
            errors.put("email", "Email is required.");
        } else if (body.getEmail().length() > 254) {
            // Record oversized email fieldError.
            errors.put("email", "Email must be at most 254 characters.");
        }
        // Guard against missing body or blank password.
        if (body == null || body.getPassword() == null || body.getPassword().isBlank()) {
            // Record missing password fieldError.
            errors.put("password", "Password is required.");
        }
        // Abort with HTTP 400 VALIDATION_ERROR containing all collected fieldErrors.
        if (!errors.isEmpty()) {
            throw new ApiValidationException(errors);
        }
    }
}
