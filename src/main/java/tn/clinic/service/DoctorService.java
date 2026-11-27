package tn.clinic.service;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import tn.clinic.model.Doctor;
import tn.clinic.domain.DoctorSummary;
import tn.clinic.domain.SpecialtySummary;
import tn.clinic.repository.DoctorRepository;

import java.util.List;
import java.util.Comparator;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * DoctorService contient la logique métier liée aux médecins.
 *
 * Le servlet ne communique jamais directement avec
 * DoctorRepository.
 *
 * Architecture :
 *
 * DoctorListServlet
 *       |
 *       v
 * DoctorService
 *       |
 *       v
 * DoctorRepository
 *       |
 *       v
 * EntityManager
 *       |
 *       v
 * Database
 */
@Stateless
public class DoctorService {

    /**
     * Repository injecté automatiquement par CDI.
     */
    @Inject
    private DoctorRepository doctorRepository;

    /**
     * Retourne la liste des médecins.
     *
     * @return médecins disponibles
     */
    public List<Doctor> findAll() {
        return doctorRepository.findAll();
    }

    /** Returns only active doctors as public-safe summaries for the anonymous clinic list. */
    public List<DoctorSummary> findPublicDoctors() {
        return findPublicDoctors(null);
    }

    /** Returns active public doctors, optionally filtered by the selected specialty. */
    public List<DoctorSummary> findPublicDoctors(Long specialtyId) {
        List<Doctor> doctors = specialtyId == null
                ? doctorRepository.findAllActive()
                : doctorRepository.findAllActiveBySpecialtyId(specialtyId);
        return doctors.stream()
                .map(this::toPublicSummary)
                .toList();
    }

    /** Returns distinct specialties represented by active doctors, sorted for public browsing. */
    public List<SpecialtySummary> findPublicSpecialties() {
        return doctorRepository.findAllActive().stream()
                .map(doctor -> new SpecialtySummary(
                        doctor.getSpecialty().getId(), doctor.getSpecialty().getName()))
                .distinct()
                .sorted(Comparator.comparing(SpecialtySummary::name))
                .toList();
    }

    /** Returns one active doctor's public summary, or null when the profile is absent or inactive. */
    public DoctorSummary findPublicDoctor(Long doctorId) {
        if (doctorId == null) {
            return null;
        }
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
            return null;
        }
        return toPublicSummary(doctor);
    }

    /** Keeps the public API and Web list on the same safe doctor fields. */
    private DoctorSummary toPublicSummary(Doctor doctor) {
        return new DoctorSummary(
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialty().getName(),
                doctor.getConsultationMinutes());
    }
}
