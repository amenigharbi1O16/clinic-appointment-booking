package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import jakarta.persistence.PersistenceException;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.Doctor;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppointmentRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    private final AppointmentRepository repository = new AppointmentRepository();

    @Test
    void savesAndFindsAppointmentByItsUniquePublicCode() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        String code = "cancel-" + UUID.randomUUID();
        Appointment appointment = appointment(
                doctor, code, time(10, 0), time(10, 30), AppointmentStatus.BOOKED, false);

        repository.save(appointment);
        entityManager.flush();
        entityManager.clear();

        Appointment found = repository.findByCode(code);
        assertNotNull(found);
        assertEquals(code, found.getCode());
        assertEquals(doctor.getId(), found.getDoctor().getId());
        assertEquals(AppointmentStatus.BOOKED, found.getStatus());
        assertEquals(LocalDateTime.of(2030, 4, 1, 12, 0), found.getCreatedAt());
        Object storedStatus = entityManager.createNativeQuery(
                        "SELECT status FROM appointment WHERE id = :appointmentId")
                .setParameter("appointmentId", found.getId())
                .getSingleResult();
        assertEquals("BOOKED", storedStatus.toString(),
                "EnumType.STRING must store the enum name, not its ordinal");
        assertNull(repository.findByCode("missing-" + UUID.randomUUID()));
    }

    @Test
    void databaseRejectsDuplicateAppointmentCodes() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        String duplicateCode = "duplicate-" + UUID.randomUUID();

        repository.save(appointment(
                doctor, duplicateCode, time(9, 0), time(9, 30),
                AppointmentStatus.BOOKED, false));
        entityManager.flush();

        assertThrows(PersistenceException.class, () -> {
            repository.save(appointment(
                    doctor, duplicateCode, time(10, 0), time(10, 30),
                    AppointmentStatus.BOOKED, false));
            entityManager.flush();
        });
    }

    @Test
    void activeDayQueryReturnsBookedRowsAndIncludesReceptionFlaggedBookings() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        Appointment booked = appointment(
                doctor, "booked-" + UUID.randomUUID(), time(9, 0), time(9, 30),
                AppointmentStatus.BOOKED, true);
        Appointment cancelled = appointment(
                doctor, "cancelled-" + UUID.randomUUID(), time(10, 0), time(10, 30),
                AppointmentStatus.CANCELLED, false);
        repository.save(booked);
        repository.save(cancelled);
        entityManager.flush();

        var active = repository.findActiveByDoctorAndDay(
                doctor.getId(), LocalDateTime.of(2030, 4, 3, 0, 0),
                LocalDateTime.of(2030, 4, 4, 0, 0));

        assertEquals(1, active.size());
        assertEquals(booked.getCode(), active.get(0).getCode());
        org.junit.jupiter.api.Assertions.assertTrue(active.get(0).isReceptionActionRequired());
    }

    @Test
    void futureAndReceptionQueriesUseJpqlCompliantFetchJoins() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        Appointment followUp = appointment(
                doctor, "follow-up-" + UUID.randomUUID(), time(9, 0), time(9, 30),
                AppointmentStatus.BOOKED, true);
        repository.save(followUp);
        entityManager.flush();
        entityManager.clear();

        LocalDateTime beforeAppointments = LocalDateTime.of(2030, 4, 2, 0, 0);
        var future = repository.findFutureBookedByDoctor(doctor.getId(), beforeAppointments);
        var receptionFollowUps = repository.findReceptionFollowUps(beforeAppointments);

        assertEquals(1, future.size());
        assertEquals(doctor.getId(), future.get(0).getDoctor().getId());
        assertEquals(1, receptionFollowUps.size());
        assertNotNull(receptionFollowUps.get(0).getDoctor().getUser().getFullName());
    }

    private Appointment appointment(
            Doctor doctor,
            String code,
            LocalDateTime start,
            LocalDateTime end,
            AppointmentStatus status,
            boolean receptionActionRequired) {
        Appointment appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setCode(code);
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        appointment.setCreatedAt(LocalDateTime.of(2030, 4, 1, 12, 0));
        appointment.setPatientName("Test Patient");
        appointment.setPatientPhone("+21600000000");
        appointment.setPatientEmail("patient@test.invalid");
        appointment.setStatus(status);
        appointment.setReceptionActionRequired(receptionActionRequired);
        return appointment;
    }

    private LocalDateTime time(int hour, int minute) {
        return LocalDateTime.of(2030, 4, 3, hour, minute);
    }
}
