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

/** Unit coverage for public doctor, specialty, and staff profile projections. */
class DoctorServiceTest {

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

    @Test
    void findOwnProfileReturnsAuthenticatedDoctorsDetailsAndBlocksForeignDoctorId() throws Exception {
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = createService(repository);
        Doctor own = doctor(4L, "Adam", 12L, "Cardiology");
        own.getUser().setEmail("adam@clinic.test");
        when(repository.findByUserIdWithDetails(104L)).thenReturn(own);
        Actor actor = new Actor(104L, "adam@clinic.test", Role.DOCTOR);

        var profile = service.findOwnProfile(actor, null);
        assertEquals(4L, profile.doctorId());
        assertEquals("adam@clinic.test", profile.email());
        assertEquals("Cardiology", profile.specialty());

        assertThrows(ForbiddenOperationException.class, () -> service.findOwnProfile(actor, 99L));
    }

    @Test
    void findAllDoctorsForReceptionRequiresReceptionRoleAndIncludesInactiveProfiles() throws Exception {
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = createService(repository);
        Doctor inactive = doctor(5L, "Sara", 11L, "Pediatrics");
        inactive.getUser().setActive(false);
        when(repository.findAll()).thenReturn(List.of(doctor(4L, "Adam", 12L, "Cardiology"), inactive));

        assertThrows(ForbiddenOperationException.class, () -> service.findAllDoctorsForReception(
                new Actor(104L, "adam@clinic.test", Role.DOCTOR)));

        var all = service.findAllDoctorsForReception(
                new Actor(1L, "reception@clinic.test", Role.RECEPTION));
        assertEquals(2, all.size());
        assertEquals(false, all.get(1).active());
    }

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

    private DoctorRepository getRepository(DoctorService service) throws Exception {
        Field repoField = DoctorService.class.getDeclaredField("doctorRepository");
        repoField.setAccessible(true);
        return (DoctorRepository) repoField.get(service);
    }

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
