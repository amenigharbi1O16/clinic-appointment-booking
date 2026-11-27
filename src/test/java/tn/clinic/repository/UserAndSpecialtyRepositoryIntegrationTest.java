package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;
import tn.clinic.model.Role;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class UserAndSpecialtyRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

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
