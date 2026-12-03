package tn.clinic.rest.dto;

import tn.clinic.model.User;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Safe JSON staff-session summary returned by {@code POST /api/auth/login} in {@code AuthResource}.
 *
 * <p><b>DTO Contract:</b> Projects an authenticated {@link User} and rotated anti-CSRF secret
 * (created by {@code StaffSessions.establish}) via {@link #from(User, String)} into safe JSON-B
 * properties ({@code userId}, {@code email}, {@code fullName}, {@code role}, {@code csrfToken})
 * without ever exposing password hashes or JPA entity graphs.</p>
 */
public class StaffSessionDto {
    private Long userId;
    private String email;
    private String fullName;
    private String role;
    private String csrfToken;

    /** No-argument constructor used by JSON-B when it serializes the response DTO. */
    public StaffSessionDto() {
    }

    /**
     * Builds the safe JSON fields returned after a successful staff login.
     *
     * @param userId    authenticated staff account identifier
     * @param email     staff account email address
     * @param fullName  staff display name
     * @param role      staff {@code Role} name
     * @param csrfToken rotated session anti-CSRF token
     */
    public StaffSessionDto(Long userId, String email, String fullName, String role, String csrfToken) {
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
        this.role = role;
        this.csrfToken = csrfToken;
    }

    /**
     * Copies only presentation-safe staff fields; no JPA entity or password hash reaches JSON.
     *
     * @param user      authenticated staff {@link User} entity
     * @param csrfToken rotated session anti-CSRF secret from {@code StaffSessions.establish}
     * @return populated {@link StaffSessionDto}
     */
    public static StaffSessionDto from(User user, String csrfToken) {
        // Project only presentation-safe User fields alongside the newly rotated session CSRF token.
        return new StaffSessionDto(user.getId(), user.getEmail(), user.getFullName(),
                user.getRole().name(), csrfToken);
    }

    /** Returns the staff account identifier included in the JSON session response. */
    public Long getUserId() { return userId; }
    /** Sets the staff account identifier for JSON serialization or deserialization. */
    public void setUserId(Long userId) { this.userId = userId; }
    /** Returns the authenticated staff email. */
    public String getEmail() { return email; }
    /** Sets the email field exposed by the session response. */
    public void setEmail(String email) { this.email = email; }
    /** Returns the staff display name shown by the client. */
    public String getFullName() { return fullName; }
    /** Sets the safe display name field for the session response. */
    public void setFullName(String fullName) { this.fullName = fullName; }
    /** Returns the staff role used by the client to display authorized controls. */
    public String getRole() { return role; }
    /** Sets the role string exposed in the response, never the full JPA user object. */
    public void setRole(String role) { this.role = role; }
    /** Returns the rotated CSRF value required for the next state-changing request. */
    public String getCsrfToken() { return csrfToken; }
    /** Sets the CSRF value included in the safe login response. */
    public void setCsrfToken(String csrfToken) { this.csrfToken = csrfToken; }
}
