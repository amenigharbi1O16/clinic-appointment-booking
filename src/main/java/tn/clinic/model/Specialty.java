package tn.clinic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A medical specialty shared by one or more doctor profiles. */
@Entity
@Table(name = "specialty")
public class Specialty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true)
    private String name;

    /** Required by JPA. */
    public Specialty() {
    }

    /** Creates a specialty with its display name for seeding and staff setup. */
    public Specialty(String name) {
        this.name = name;
    }

    /** Returns the database identity referenced by doctor profiles. */
    public Long getId() {
        return id;
    }

    /** Assigns the database identity; normally JPA generates this value. */
    public void setId(Long id) {
        this.id = id;
    }

    /** Returns the name shown to patients and staff. */
    public String getName() {
        return name;
    }

    /** Updates the label used for this specialty. */
    public void setName(String name) {
        this.name = name;
    }
}
