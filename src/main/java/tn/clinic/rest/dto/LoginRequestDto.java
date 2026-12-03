package tn.clinic.rest.dto;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Request-only JSON DTO accepted by {@code POST /api/auth/login} in {@code AuthResource}.
 *
 * <p><b>DTO Contract:</b> Binds staff {@code email} and {@code password} properties via JSON-B;
 * validated at the boundary by {@code AuthResource} before delegation to {@code AuthService},
 * and never serialized back in any response.</p>
 */
public class LoginRequestDto {
    private String email;
    private String password;

    /** No-argument constructor used by JSON-B when it converts the request body. */
    public LoginRequestDto() {
    }

    /** Returns the staff email submitted by the client for authentication. */
    public String getEmail() { return email; }
    /** Sets the email value read from the JSON request body. */
    public void setEmail(String email) { this.email = email; }
    /** Returns the password submitted for this single authentication request. */
    public String getPassword() { return password; }
    /** Sets the password read from JSON so {@code AuthResource} can pass it to {@code AuthService}. */
    public void setPassword(String password) { this.password = password; }
}
