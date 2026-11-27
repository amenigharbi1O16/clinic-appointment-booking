package tn.clinic.domain;

/** Public specialty information used to browse doctors without exposing a JPA entity. */
public record SpecialtySummary(Long id, String name) {
    /** Exposes the identifier as a JSP bean property for the specialty filter. */
    public Long getId() { return id; }
    /** Returns the public specialty label. */
    public String getName() { return name; }
}
