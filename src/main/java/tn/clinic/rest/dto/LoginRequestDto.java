package tn.clinic.rest.dto;

/** JSON credentials accepted by the REST login endpoint; this object is never returned to clients. */
public class LoginRequestDto {
    private String email;
    private String password;

    /** No-argument constructor used by JSON-B when it converts the request body. */
    public LoginRequestDto() {
    }

    /** Returns the staff email submitted by the client for authentication. */
    public String getEmail() { return email; }
    /** Stores the email value read from the JSON request body. */
    public void setEmail(String email) { this.email = email; }
    /** Returns the password submitted for this single authentication request. */
    public String getPassword() { return password; }
    /** Stores the password read from JSON so AuthResource can pass it to AuthService. */
    public void setPassword(String password) { this.password = password; }
}
