package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;
import tn.clinic.model.Role;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * H2 JPA repository integration tests verifying {@link UserRepository} and
 * {@link SpecialtyRepository} JPQL queries, alphabetical sorting, and active
 * RECEPTION pessimistic lock query.
 *
 * Verifies:
 *   - {@link tn.clinic.repository.UserRepository}
 *   - {@link tn.clinic.repository.SpecialtyRepository}
 * ============================================================
 */
class UserAndSpecialtyRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    /** Verifies UserRepository saves a user and retrieves it by exact unique email (or null if absent). */
    @Test
    void userRepositoryPersistsAndFindsByUniqueEmail() {
        UserRepository repository = injectEntityManager(new UserRepository());
        String email = "user-" + UUID.randomUUID() + "@test.invalid";
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("test-hash");
        user.setFullName("Integration User");
        user.setRole(tn.clinic.model.Role.RECEPTION);
        user.setActive(true);
        repository.save(user);
        entityManager.flush();
        entityManager.clear();

        assertEquals(email, repository.findByEmail(email).getEmail());
        assertNull(repository.findByEmail("missing-" + UUID.randomUUID() + "@test.invalid"));
    }

    /** Verifies SpecialtyRepository lookups by name and alphabetical ordering in findAll(). */
    @Test
    void specialtyRepositoryFindsByNameAndReturnsSortedRows() {
        SpecialtyRepository repository = injectEntityManager(new SpecialtyRepository());
        String suffix = UUID.randomUUID().toString();
        Specialty zebra = new Specialty("Zebra " + suffix);
        Specialty alpha = new Specialty("Alpha " + suffix);
        repository.save(zebra);
        repository.save(alpha);
        entityManager.flush();
        entityManager.clear();

        assertNotNull(repository.findByName(zebra.getName()));
        assertEquals("Alpha " + suffix, repository.findAll().get(0).getName());
    }

    /** Ensures findActiveReceptionistsForUpdate selects active RECEPTION accounts only and excludes inactive ones. */
    @Test
    void activeReceptionQueryLocksAndExcludesInactiveAccounts() {
        UserRepository repository = injectEntityManager(new UserRepository());
        User active = staff("active-" + UUID.randomUUID() + "@test.invalid", true);
        User inactive = staff("inactive-" + UUID.randomUUID() + "@test.invalid", false);
        repository.save(active);
        repository.save(inactive);
        entityManager.flush();
        entityManager.clear();

        var lockedReceptionists = repository.findActiveReceptionistsForUpdate();

        assertEquals(1, lockedReceptionists.size());
        assertEquals(active.getEmail(), lockedReceptionists.get(0).getEmail());
    }

    /** Fixture builder creating a RECEPTION User entity with the specified active flag. */
    private User staff(String email, boolean active) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("test-hash");
        user.setFullName("Reception User");
        user.setRole(Role.RECEPTION);
        user.setActive(active);
        return user;
    }
}
