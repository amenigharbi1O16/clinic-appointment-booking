package tn.clinic.service;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Doctor;
import tn.clinic.model.Specialty;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.DoctorRepository;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Unit coverage for public doctor and specialty projections. */
class DoctorServiceTest {

    @Test
    void publicSpecialtyListIsDistinctAndSorted() throws Exception {
        DoctorRepository repository = mock(DoctorRepository.class);
        DoctorService service = new DoctorService();
        Field field = DoctorService.class.getDeclaredField("doctorRepository");
        field.setAccessible(true);
        field.set(service, repository);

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
        DoctorService service = new DoctorService();
        Field field = DoctorService.class.getDeclaredField("doctorRepository");
        field.setAccessible(true);
        field.set(service, repository);
        when(repository.findAllActiveBySpecialtyId(12L))
                .thenReturn(List.of(doctor(4L, "Adam", 12L, "Cardiology")));

        var doctors = service.findPublicDoctors(12L);

        assertEquals(1, doctors.size());
        assertEquals("Cardiology", doctors.get(0).specialty());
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
