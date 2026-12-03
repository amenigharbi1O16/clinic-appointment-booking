package tn.clinic.rest.dto;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * JSON response DTO returned by {@code GET /api/csrf} in {@code CsrfResource}.
 *
 * <p><b>DTO Contract:</b> Exposes the session's anti-CSRF secret ({@code token}) via JSON-B
 * JavaBean accessors for clients to echo in the {@code X-CSRF-Token} header checked by {@code CsrfFilter}.</p>
 */
public class CsrfTokenDto {
    private String token;

    /** Public no-argument constructor required by JSON-B. */
    public CsrfTokenDto() {
    }

    /**
     * Constructs a DTO wrapping the active session's anti-CSRF token.
     *
     * @param token session-bound anti-CSRF secret
     */
    public CsrfTokenDto(String token) {
        this.token = token;
    }

    /** Returns the anti-CSRF token to send in {@code X-CSRF-Token}. */
    public String getToken() { return token; }
    /** Sets the anti-CSRF token value. */
    public void setToken(String token) { this.token = token; }
}
