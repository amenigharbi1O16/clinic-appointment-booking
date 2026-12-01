package tn.clinic.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.SpecialtyRepository;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.Actor;
import tn.clinic.security.PasswordHasher;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.UserConflictException;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Protects reception account validation, normalized duplicate checks, and deactivation locking. */
class UserServiceTest {
    private UserService service;
    private UserRepository users;
    private DoctorRepository doctors;
    private SpecialtyRepository specialties;
    private PasswordHasher passwordHasher;
    private AvailabilityService availabilityService;
    private final AuthorizationService authorization = new AuthorizationService();
    private final Actor reception = new Actor(1L, "reception@gmail.com", Role.RECEPTION);

    @BeforeEach
    void setUp() throws Exception {
        service = new UserService();
        users = mock(UserRepository.class);
        doctors = mock(DoctorRepository.class);
        specialties = mock(SpecialtyRepository.class);
        passwordHasher = mock(PasswordHasher.class);
        availabilityService = mock(AvailabilityService.class);
        inject("userRepository", users);
        inject("doctorRepository", doctors);
        inject("specialtyRepository", specialties);
        inject("passwordHasher", passwordHasher);
        inject("authorizationService", authorization);
        inject("availabilityService", availabilityService);
        inject("clinicConfig", new ClinicConfig(Clock.fixed(
                Instant.parse("2026-05-12T07:00:00Z"), ZoneId.of("Africa/Tunis"))));
    }

    @Test
    void rejectsMalformedOrNonGmailEmailBeforeWritingAnAccount() {
        assertThrows(IllegalArgumentException.class, () -> service.createReceptionist(
                reception, "not-an-email", "StrongPass1!", "Reception User"));
        assertThrows(IllegalArgumentException.class, () -> service.createReceptionist(
                reception, "user@yahoo.com", "StrongPass1!", "Reception User"));
        assertThrows(IllegalArgumentException.class, () -> service.createDoctor(
                reception, "doctor@clinic.test", "StrongPass1!", "Dr. Non Gmail", 2L, 30));

        verify(users, never()).findByEmail(any());
        verify(users, never()).save(any());
        verifyNoInteractions(passwordHasher);
    }

    @Test
    void rejectsWeakPasswordsBeforeHashingOrSavingAccount() {
        for (String weak : List.of("Abcd1!a", "A1!" + "a".repeat(70), "lowercase1!", "NoDigits!!", "NoSpecial12")) {
            assertThrows(IllegalArgumentException.class, () -> service.createReceptionist(
                    reception, "reception.staff@gmail.com", weak, "Reception User"),
                    "Expected rejection for password length=" + weak.length());
        }

        verify(users, never()).save(any());
        verifyNoInteractions(passwordHasher);
    }

    @Test
    void checksDuplicateEmailAfterCaseNormalization() {
        when(users.findByEmail("doctor.smith@gmail.com")).thenReturn(new User());

        assertThrows(UserConflictException.class, () -> service.createReceptionist(
                reception, "  Doctor.Smith@Gmail.Com ", "LongEnough1!", "Reception User"));

        verify(users).findByEmail("doctor.smith@gmail.com");
        verify(users, never()).save(any());
        verifyNoInteractions(passwordHasher);
    }

    @Test
    void createsReceptionAccountWithNormalizedGmailAndOnlyAHash() {
        when(passwordHasher.hash("LongEnough1_")).thenReturn("bcrypt-hash");
        doAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(77L);
            return null;
        }).when(users).save(any(User.class));

        Long createdId = service.createReceptionist(
                reception, " Reception.User@Gmail.Com ", "LongEnough1_", "  Reception User  ");

        assertEquals(77L, createdId);
        var savedUser = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(savedUser.capture());
        assertEquals("reception.user@gmail.com", savedUser.getValue().getEmail());
        assertEquals("Reception User", savedUser.getValue().getFullName());
        assertEquals("bcrypt-hash", savedUser.getValue().getPasswordHash());
        assertEquals(Role.RECEPTION, savedUser.getValue().getRole());
        assertTrue(savedUser.getValue().isActive());
    }

    @Test
    void createsDoctorAccountWithMinimum8CharPasswordAndArbitrarySymbol() {
        var cardio = new tn.clinic.model.Specialty("Cardiology");
        cardio.setId(2L);
        when(specialties.findById(2L)).thenReturn(cardio);
        when(passwordHasher.hash("Abc1234?")).thenReturn("bcrypt-doc-hash");
        doAnswer(invocation -> {
            Doctor saved = invocation.getArgument(0);
            saved.setId(88L);
            return null;
        }).when(doctors).save(any(Doctor.class));

        Long doctorId = service.createDoctor(
                reception, " Dr.Cardio@Gmail.Com ", "Abc1234?", "Dr. Cardio", 2L, 30);

        assertEquals(88L, doctorId);
        var savedUser = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(savedUser.capture());
        assertEquals("dr.cardio@gmail.com", savedUser.getValue().getEmail());
        assertEquals("bcrypt-doc-hash", savedUser.getValue().getPasswordHash());
    }

    @Test
    void doctorDeactivationTakesTheBookingLockAndRefreshesAffectedAppointments() {
        User doctorUser = new User();
        doctorUser.setId(7L);
        doctorUser.setRole(Role.DOCTOR);
        doctorUser.setActive(true);
        Doctor doctor = new Doctor();
        doctor.setId(3L);
        doctor.setUser(doctorUser);
        when(users.findById(7L)).thenReturn(doctorUser);
        when(doctors.findByUserId(7L)).thenReturn(doctor);
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);

        service.setActive(reception, 7L, false);

        assertFalse(doctorUser.isActive());
        verify(doctors).findByIdForUpdate(3L, 5_000);
        verify(availabilityService).refreshFutureFlagsForDoctor(3L);
    }

    @Test
    void receptionistCannotDeactivateTheirOwnAccount() {
        assertThrows(ForbiddenOperationException.class, () -> service.setActive(reception, 1L, false));

        verifyNoInteractions(users, doctors, availabilityService);
    }

    @Test
    void lastActiveReceptionAccountCannotBeDisabled() {
        Actor administrator = new Actor(10L, "admin@example.test", Role.RECEPTION);
        User onlyReceptionist = new User();
        onlyReceptionist.setId(20L);
        onlyReceptionist.setRole(Role.RECEPTION);
        onlyReceptionist.setActive(true);
        when(users.findById(20L)).thenReturn(onlyReceptionist);
        when(users.findActiveReceptionistsForUpdate()).thenReturn(List.of(onlyReceptionist));

        assertThrows(UserConflictException.class, () -> service.setActive(administrator, 20L, false));

        assertTrue(onlyReceptionist.isActive());
    }

    @Test void updateStaffUpdatesDoctorProfileAndRejectsUnauthorizedOrInvalidInput() {
        var cardio = new tn.clinic.model.Specialty("Cardiology");
        cardio.setId(2L);
        User user = new User();
        user.setId(20L);
        user.setFullName("Dr. Before");
        user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setId(3L);
        doctor.setUser(user);
        doctor.setConsultationMinutes(30);

        when(users.findById(20L)).thenReturn(user);
        when(specialties.findById(2L)).thenReturn(cardio);
        when(doctors.findByUserId(20L)).thenReturn(doctor);
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);

        service.updateStaff(reception, 20L, "Dr. After", 2L, 45);
        assertEquals("Dr. After", user.getFullName());
        assertSame(cardio, doctor.getSpecialty());
        assertEquals(45, doctor.getConsultationMinutes());

        Actor docActor = new Actor(20L, "doc@example.test", Role.DOCTOR);
        assertThrows(ForbiddenOperationException.class, () ->
                service.updateStaff(docActor, 20L, "Blocked", 2L, 30));
        assertThrows(IllegalArgumentException.class, () ->
                service.updateStaff(reception, 20L, "Dr. Bad", 2L, 2));
    }

    /** Injects test doubles into the unmanaged service instance. */
    private void inject(String name, Object value) throws ReflectiveOperationException {
        Field field = UserService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }
}
