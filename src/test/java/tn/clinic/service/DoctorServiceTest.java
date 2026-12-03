package tn.clinic.service;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Doctor;
import tn.clinic.model.Specialty;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.ForbiddenOperationException;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying {@link DoctorService} read projections and role
 * guards: distinct sorted public specialties, filtered doctor queries, doctor
 * self-profile access control, Reception full roster (including inactive doctors),
 * and grouped public specialty cards.
 *
 * Verifies:
 *   - {@link tn.clinic.service.DoctorService}
 *   - Collaborates with {@link AuthorizationService} and mocked {@link DoctorRepository}
 * ============================================================
 */
class DoctorServiceTest {

    /** Ensures public specialties are deduplicated and sorted alphabetically by name. */
    @Test
    void publicSpecialtyListIsDistinctAndSorted() throws Exception {
        DoctorService service = createService(mock(DoctorRepository.class));
        DoctorRepository repository = getRepository(service);

        when(repository.findAllActive()).thenReturn(List.of(
                doctor(3L, "Zoe", 11L, "Pediatrics"),
                doctor(4L, "Adam", 12L, "Cardiology"),
                doctor(5L, "Sara", 12L, "Cardiology")));

        var specialties = service.findPublicSpecialties();

        assertEquals(List.of("Cardiology", "Pediatrics"),
                specialties.stream().map(specialty -> specialty.name()).toList());
        assertEquals(List.of(12L, 11L), specialties.stream().map(specialty -> specialty.id()).toList());
    }

    /** Ensures filtering by specialtyId delegates directly to the filtered active-doctor query. */
    @Test
    void specialtySelectionUsesOnlyTheFilteredActiveDoctorRepositoryQuery() throws Exception {
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = createService(repository);
        when(repository.findAllActiveBySpecialtyId(12L))
                .thenReturn(List.of(doctor(4L, "Adam", 12L, "Cardiology")));

        var doctors = service.findPublicDoctors(12L);

        assertEquals(1, doctors.size());
        assertEquals("Cardiology", doctors.get(0).specialty());
    }

    /** Ensures a doctor can load their own profile details while foreign doctorId selection throws 403. */
    @Test
    void findOwnProfileReturnsAuthenticatedDoctorsDetailsAndBlocksForeignDoctorId() throws Exception {
        // Arrange: link active doctor profile to user id 104.
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = createService(repository);
        Doctor own = doctor(4L, "Adam", 12L, "Cardiology");
        own.getUser().setEmail("adam@clinic.test");
        when(repository.findByUserIdWithDetails(104L)).thenReturn(own);
        Actor actor = new Actor(104L, "adam@clinic.test", Role.DOCTOR);

        // Act & Assert: own profile succeeds; requesting foreign doctorId 99 throws ForbiddenOperationException.
        var profile = service.findOwnProfile(actor, null);
        assertEquals(4L, profile.doctorId());
        assertEquals("adam@clinic.test", profile.email());
        assertEquals("Cardiology", profile.specialty());

        assertThrows(ForbiddenOperationException.class, () -> service.findOwnProfile(actor, 99L));
    }

    /** Ensures findAllDoctorsForReception rejects doctors and exposes active + inactive rosters to Reception. */
    @Test
    void findAllDoctorsForReceptionRequiresReceptionRoleAndIncludesInactiveProfiles() throws Exception {
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = createService(repository);
        Doctor inactive = doctor(5L, "Sara", 11L, "Pediatrics");
        inactive.getUser().setActive(false);
        when(repository.findAll()).thenReturn(List.of(doctor(4L, "Adam", 12L, "Cardiology"), inactive));

        // Verify DOCTOR role is blocked with ForbiddenOperationException.
        assertThrows(ForbiddenOperationException.class, () -> service.findAllDoctorsForReception(
                new Actor(104L, "adam@clinic.test", Role.DOCTOR)));

        // Verify RECEPTION receives full roster including deactivated doctors.
        var all = service.findAllDoctorsForReception(
                new Actor(1L, "reception@clinic.test", Role.RECEPTION));
        assertEquals(2, all.size());
        assertEquals(false, all.get(1).active());
    }

    /** Ensures public specialty cards aggregate doctor counts and provide descriptive copy per specialty. */
    @Test
    void findPublicSpecialtyCardsGroupsDoctorsAndSuppliesCopy() throws Exception {
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = createService(repository);
        when(repository.findAllActive()).thenReturn(List.of(
                doctor(1L, "Amine", 10L, "Pediatrics"),
                doctor(2L, "Sarah", 11L, "Cardiology"),
                doctor(3L, "Salma", 11L, "Cardiology")));

        var cards = service.findPublicSpecialtyCards();
        assertEquals(2, cards.size());
        assertEquals("Cardiology", cards.get(0).name());
        assertEquals(2, cards.get(0).doctorCount());
        assertEquals("Pediatrics", cards.get(1).name());
        assertEquals(1, cards.get(1).doctorCount());
        assertEquals(true, cards.get(0).description().length() > 10);
    }

    /** Builds a DoctorService wired with a mocked DoctorRepository and real AuthorizationService. */
    private DoctorService createService(DoctorRepository repository) throws Exception {
        DoctorService service = new DoctorService();
        Field repoField = DoctorService.class.getDeclaredField("doctorRepository");
        repoField.setAccessible(true);
        repoField.set(service, repository);
        Field authField = DoctorService.class.getDeclaredField("authorizationService");
        authField.setAccessible(true);
        authField.set(service, new AuthorizationService());
        return service;
    }

    /** Reflectively retrieves the injected DoctorRepository from a DoctorService instance. */
    private DoctorRepository getRepository(DoctorService service) throws Exception {
        Field repoField = DoctorService.class.getDeclaredField("doctorRepository");
        repoField.setAccessible(true);
        return (DoctorRepository) repoField.get(service);
    }

    /** Fixture builder creating an active Doctor entity with linked User and Specialty. */
    private Doctor doctor(Long doctorId, String name, Long specialtyId, String specialtyName) {
        User user = new User();
        user.setId(doctorId + 100);
        user.setFullName("Dr. " + name);
        user.setActive(true);
        user.setRole(Role.DOCTOR);
        Specialty specialty = new Specialty(specialtyName);
        specialty.setId(specialtyId);
        Doctor doctor = new Doctor();
        doctor.setId(doctorId);
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setConsultationMinutes(30);
        return doctor;
    }
}
