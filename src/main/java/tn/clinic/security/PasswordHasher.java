package tn.clinic.security;

import jakarta.enterprise.context.ApplicationScoped;
import org.mindrot.jbcrypt.BCrypt;

/**
 * ============================================================
 * MISSION DE LA CLASSE
 * ============================================================
 *
 * PasswordHasher centralise toute la gestion des mots de passe.
 *
 * Il permet :
 *
 * 1. de créer un hash BCrypt ;
 * 2. de vérifier un mot de passe contre son hash.
 *
 * Le reste de l'application ne manipule donc jamais directement
 * BCrypt.
 *
 * Le mot de passe clair n'est jamais enregistré en base.
 */
@ApplicationScoped
public class PasswordHasher {

    /**
     * Coût BCrypt utilisé pour le hash.
     *
     * 12 fournit un niveau de travail suffisamment élevé
     * pour un projet d'authentification.
     */
    private static final int COST = 12;

    /**
     * =========================================================
     * hash(...)
     * =========================================================
     *
     * Transforme un mot de passe clair en hash BCrypt.
     *
     * Exemple :
     *
     * "admin123"
     *
     * devient une chaîne BCrypt du type :
     *
     * $2a$12$...
     *
     * Le hash généré contient également le salt.
     *
     * @param plainPassword mot de passe clair
     * @return hash BCrypt
     */
    public String hash(String plainPassword) {

        if (plainPassword == null || plainPassword.isBlank()) {
            throw new IllegalArgumentException(
                    "Password must not be empty"
            );
        }

        return BCrypt.hashpw(
                plainPassword,
                BCrypt.gensalt(COST)
        );
    }

    /**
     * =========================================================
     * matches(...)
     * =========================================================
     *
     * Vérifie un mot de passe clair contre un hash BCrypt.
     *
     * @param plainPassword mot de passe fourni par l'utilisateur
     * @param passwordHash hash stocké en base
     * @return true si le mot de passe correspond
     */
    public boolean matches(
            String plainPassword,
            String passwordHash) {

        if (plainPassword == null || passwordHash == null) {
            return false;
        }

        return BCrypt.checkpw(
                plainPassword,
                passwordHash
        );
    }
}
