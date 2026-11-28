package tn.clinic.service;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import tn.clinic.domain.DoctorProfileSummary;
import tn.clinic.domain.DoctorSummary;
import tn.clinic.domain.SpecialtyCard;
import tn.clinic.domain.SpecialtySummary;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    @Inject
    private AuthorizationService authorizationService;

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

    /** Returns distinct specialties with active doctor counts and descriptions for public browsing. */
    public List<SpecialtyCard> findPublicSpecialtyCards() {
        Map<Long, List<Doctor>> bySpecialty = new LinkedHashMap<>();
        for (Doctor doctor : doctorRepository.findAllActive()) {
            if (doctor.getSpecialty() != null) {
                bySpecialty.computeIfAbsent(doctor.getSpecialty().getId(), ignored -> new java.util.ArrayList<>())
                        .add(doctor);
            }
        }
        return bySpecialty.values().stream()
                .map(group -> {
                    var specialty = group.get(0).getSpecialty();
                    return new SpecialtyCard(
                            specialty.getId(),
                            specialty.getName(),
                            group.size(),
                            describeSpecialty(specialty.getName()));
                })
                .sorted(Comparator.comparing(SpecialtyCard::name))
                .toList();
    }

    /** Returns concise clinical copy for a specialty label without storing extra schema columns. */
    public static String describeSpecialty(String specialtyName) {
        if (specialtyName == null) {
            return "General consultations and patient follow-up care.";
        }
        return switch (specialtyName.trim().toLowerCase(Locale.ROOT)) {
            case "cardiology" -> "Heart rhythm, blood pressure, and cardiovascular consultations.";
            case "pediatrics" -> "Infant, child, and adolescent preventive and acute medical care.";
            case "dermatology" -> "Skin, hair, and nail diagnostics, allergies, and targeted care.";
            case "general medicine" -> "Primary health assessments, routine checkups, and referrals.";
            case "dentistry" -> "Preventive dental exams, oral hygiene, and restorative care.";
            case "gynecology" -> "Women's health consultations, screenings, and routine follow-up.";
            case "orthopedics" -> "Joint, bone, tendon, and musculoskeletal injury evaluation.";
            default -> "Specialist clinical assessment, diagnosis, and follow-up consultations.";
        };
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

    /** Returns the authenticated doctor's own private profile, rejecting any foreign doctorId selection. */
    public DoctorProfileSummary findOwnProfile(Actor actor, Long requestedDoctorId) {
        authorizationService.requireRole(actor, Role.DOCTOR);
        Doctor doctor = doctorRepository.findByUserIdWithDetails(actor.userId());
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor profile");
        }
        authorizationService.requireDoctorSelection(actor, requestedDoctorId, doctor);
        return toPrivateProfile(doctor);
    }

    /** Returns all doctors (active and inactive) for the Reception portal directory. */
    public List<DoctorProfileSummary> findAllDoctorsForReception(Actor actor) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        return doctorRepository.findAll().stream()
                .map(this::toPrivateProfile)
                .toList();
    }

    /** Keeps the public API and Web list on the same safe doctor fields. */
    private DoctorSummary toPublicSummary(Doctor doctor) {
        return new DoctorSummary(
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialty().getName(),
                doctor.getConsultationMinutes());
    }

    /** Projects a doctor profile with staff email and active state, never exposing passwordHash. */
    private DoctorProfileSummary toPrivateProfile(Doctor doctor) {
        return new DoctorProfileSummary(
                doctor.getId(),
                doctor.getUser().getId(),
                doctor.getUser().getFullName(),
                doctor.getUser().getEmail(),
                doctor.getSpecialty().getName(),
                doctor.getConsultationMinutes(),
                doctor.getUser().isActive());
    }
}
