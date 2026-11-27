package tn.clinic.service;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import tn.clinic.model.User;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.PasswordHasher;

import java.util.Locale;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * AuthService contient la logique d'authentification.
 *
 * It receives an email address and password.
 *
 * Il :
 * 1. recherche le User ;
 * 2. vérifie que le compte est actif ;
 * 3. vérifie le mot de passe avec BCrypt ;
 * 4. retourne le User authentifié.
 *
 * Le servlet ne connaît donc pas BCrypt ni EntityManager.
 */
@Stateless
public class AuthService {

    /**
     * Repository permettant de rechercher l'utilisateur.
     */
    @Inject
    private UserRepository userRepository;

    /**
     * Composant responsable de BCrypt.
     */
    @Inject
    private PasswordHasher passwordHasher;

    /**
     * Authentifie un utilisateur.
     *
     * @param email email address provided by the form
     * @param password mot de passe fourni par le formulaire
     * @return utilisateur authentifié ou null
     */
    public User authenticate(
            String email,
            String password) {

        if (email == null || password == null) {
            return null;
        }

        email = email.trim().toLowerCase(Locale.ROOT);

        if (email.isBlank() || password.isBlank()) {
            return null;
        }

        User user =
                userRepository.findByEmail(email);

        if (user == null) {
            return null;
        }

        if (!user.isActive()) {
            return null;
        }

        if (!passwordHasher.matches(
                password,
                user.getPasswordHash())) {

            return null;
        }

        return user;
    }
}
