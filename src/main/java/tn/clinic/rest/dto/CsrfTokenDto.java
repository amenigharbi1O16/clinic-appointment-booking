package tn.clinic.rest.dto;

/** Token returned to JSON clients; JavaBean accessors expose its JSON-B property. */
public class CsrfTokenDto {
    private String token;

    public CsrfTokenDto() {
    }

    public CsrfTokenDto(String token) {
        this.token = token;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
}
