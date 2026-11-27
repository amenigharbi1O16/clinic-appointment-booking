package tn.clinic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A staff login account. Patients are anonymous and do not have User rows.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    /** Stores a BCrypt hash, never the plain-text password. */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role;

    @Column(name = "active", nullable = false)
    private boolean active;

    /** Required by JPA. */
    public User() {
    }

    /** Returns the database identity used for login/session references. */
    public Long getId() {
        return id;
    }

    /** Assigns the database identity; normally JPA generates this value. */
    public void setId(Long id) {
        this.id = id;
    }

    /** Returns the unique login address, normalized when the account is created. */
    public String getEmail() {
        return email;
    }

    /** Stores the normalized email used by the login repository query. */
    public void setEmail(String email) {
        this.email = email;
    }

    /** Returns the stored BCrypt hash for password verification, never a clear password. */
    public String getPasswordHash() {
        return passwordHash;
    }

    /** Stores a BCrypt hash produced by PasswordHasher. */
    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** Returns the display name used by doctor and reception pages. */
    public String getFullName() {
        return fullName;
    }

    /** Stores the staff member's display name. */
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    /** Returns the staff role used for server-side authorization decisions. */
    public Role getRole() {
        return role;
    }

    /** Assigns the role that limits this account's operations. */
    public void setRole(Role role) {
        this.role = role;
    }

    /** Returns whether this account may log in and perform its role's operations. */
    public boolean isActive() {
        return active;
    }

    /** Activates or suspends this staff account. */
    public void setActive(boolean active) {
        this.active = active;
    }
}
