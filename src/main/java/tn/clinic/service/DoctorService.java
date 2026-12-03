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
 * Exposes doctor and specialty directory queries for public patient browsing, private doctor
 * self-profile inspection (with IDOR guards), and Reception staff directory administration.
 * Servlets and JAX-RS endpoints always delegate here rather than touching {@link DoctorRepository}.
 *
 * Lifecycle:
 *   {@code @Stateless} EJB executing with container-managed JTA {@code REQUIRED} transaction
 *   semantics by default. Domain {@link tn.clinic.service.exception.BusinessException} failures
 *   trigger JTA rollback ({@code @ApplicationException(rollback = true)}).
 *
 * Collaborators:
 *   - Repositories: {@link DoctorRepository}
 *   - Services & Security: {@link AuthorizationService}, {@link SlotService}, {@link Actor}
 *   - Models, Domain & Exceptions: {@link Doctor}, {@link Role}, {@link DoctorSummary},
 *     {@link DoctorProfileSummary}, {@link SpecialtySummary}, {@link SpecialtyCard},
 *     {@link ResourceNotFoundException}
 *   - Callers (Web / REST): {@link tn.clinic.web.servlet.AvailabilityServlet},
 *     {@link tn.clinic.web.servlet.BookingDoneServlet}, {@link tn.clinic.web.servlet.BookingServlet},
 *     {@link tn.clinic.web.servlet.DoctorDashboardServlet},
 *     {@link tn.clinic.web.servlet.DoctorListServlet},
 *     {@link tn.clinic.web.servlet.DoctorOwnProfileServlet},
 *     {@link tn.clinic.web.servlet.DoctorProfileServlet}, {@link tn.clinic.web.servlet.HomeServlet},
 *     {@link tn.clinic.web.servlet.ReceptionAppointmentsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionBookingServlet},
 *     {@link tn.clinic.web.servlet.ReceptionDoctorsServlet},
 *     {@link tn.clinic.web.servlet.ReceptionRescheduleServlet},
 *     {@link tn.clinic.web.servlet.ScheduleServlet}, {@link tn.clinic.web.servlet.SlotListServlet},
 *     {@link tn.clinic.web.servlet.SpecialtyListServlet},
 *     {@link tn.clinic.web.servlet.UserAdminServlet}, {@link tn.clinic.rest.DoctorResource}
 */
@Stateless
public class DoctorService {

    /** Repository providing parameterized doctor persistence queries. */
    @Inject
    private DoctorRepository doctorRepository;

    /** Authorization helper enforcing role and self-doctor ownership rules. */
    @Inject
    private AuthorizationService authorizationService;

    /**
     * Returns all persisted {@link Doctor} entities (both active and inactive) sorted by full name.
     *
     * @return full list of {@link Doctor} entities
     */
    public List<Doctor> findAll() {
        // Delegate full directory lookup to repository
        return doctorRepository.findAll();
    }

    /**
     * Returns public-safe {@link DoctorSummary} records for all active doctors.
     *
     * @return sorted list of active public doctor summaries
     */
    public List<DoctorSummary> findPublicDoctors() {
        // Query all active doctors without specialty filter
        return findPublicDoctors(null);
    }

    /**
     * Returns active public doctor summaries, optionally filtered by medical specialty ID.
     *
     * @param specialtyId optional specialty primary key filter, or {@code null} for all specialties
     * @return sorted list of matching active {@link DoctorSummary} records
     */
    public List<DoctorSummary> findPublicDoctors(Long specialtyId) {
        // Fetch active doctors overall or scoped to the requested specialty
        List<Doctor> doctors = specialtyId == null
                ? doctorRepository.findAllActive()
                : doctorRepository.findAllActiveBySpecialtyId(specialtyId);
        // Project entities onto public-safe DoctorSummary records omitting staff emails/hashes
        return doctors.stream()
                .map(this::toPublicSummary)
                .toList();
    }

    /**
     * Returns distinct specialties represented by at least one active doctor, sorted alphabetically
     * for public dropdown filters.
     *
     * @return sorted list of {@link SpecialtySummary} records
     */
    public List<SpecialtySummary> findPublicSpecialties() {
        // Extract distinct active doctor specialties sorted alphabetically by name
        return doctorRepository.findAllActive().stream()
                .map(doctor -> new SpecialtySummary(
                        doctor.getSpecialty().getId(), doctor.getSpecialty().getName()))
                .distinct()
                .sorted(Comparator.comparing(SpecialtySummary::name))
                .toList();
    }

    /**
     * Returns distinct specialties represented by active doctors enriched with active doctor counts
     * and clinical descriptions for public specialty overview cards.
     *
     * @return alphabetically sorted list of {@link SpecialtyCard} views
     */
    public List<SpecialtyCard> findPublicSpecialtyCards() {
        // Group active doctors by specialty ID to compute per-specialty doctor counts
        Map<Long, List<Doctor>> bySpecialty = new LinkedHashMap<>();
        for (Doctor doctor : doctorRepository.findAllActive()) {
            // Skip any unexpected doctor missing a specialty reference
            if (doctor.getSpecialty() != null) {
                bySpecialty.computeIfAbsent(doctor.getSpecialty().getId(), ignored -> new java.util.ArrayList<>())
                        .add(doctor);
            }
        }
        // Map each grouped specialty to a SpecialtyCard sorted alphabetically by name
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

    /**
     * Returns concise clinical copy describing a medical specialty without requiring extra schema
     * columns.
     *
     * @param specialtyName specialty display name, or {@code null}
     * @return human-readable clinical summary for the specialty
     */
    public static String describeSpecialty(String specialtyName) {
        // Fall back to generic clinical summary when no specialty name is provided
        if (specialtyName == null) {
            return "General consultations and patient follow-up care.";
        }
        // Match normalized specialty label against curated clinical descriptions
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

    /**
     * Returns one active doctor's public-safe summary, or {@code null} when the profile does not
     * exist or belongs to a deactivated staff account.
     *
     * @param doctorId primary key of the doctor, or {@code null}
     * @return public {@link DoctorSummary}, or {@code null} if missing or inactive
     */
    public DoctorSummary findPublicDoctor(Long doctorId) {
        // Guard against null doctor ID
        if (doctorId == null) {
            return null;
        }
        // Load doctor profile and hide deactivated or incomplete accounts from public views
        Doctor doctor = doctorRepository.findById(doctorId);
        if (doctor == null || doctor.getUser() == null || !doctor.getUser().isActive()) {
            return null;
        }
        return toPublicSummary(doctor);
    }

    /**
     * Returns the authenticated {@link Role#DOCTOR}'s own private profile summary, enforcing
     * role and self-ownership checks so foreign {@code requestedDoctorId} tampering is rejected.
     *
     * @param actor authenticated staff actor (must hold {@link Role#DOCTOR})
     * @param requestedDoctorId optional explicit doctor ID parameter from the request
     * @return private {@link DoctorProfileSummary} for the signed-in doctor
     * @throws ResourceNotFoundException when no doctor profile is linked to the staff account
     */
    public DoctorProfileSummary findOwnProfile(Actor actor, Long requestedDoctorId) {
        // Require DOCTOR role before resolving the caller's own profile
        authorizationService.requireRole(actor, Role.DOCTOR);
        // Load eagerly hydrated profile bound to the authenticated user ID
        Doctor doctor = doctorRepository.findByUserIdWithDetails(actor.userId());
        if (doctor == null) {
            throw new ResourceNotFoundException("Doctor profile");
        }
        // Block IDOR attempts where a doctor passes another doctor's ID
        authorizationService.requireDoctorSelection(actor, requestedDoctorId, doctor);
        return toPrivateProfile(doctor);
    }

    /**
     * Returns private directory profiles for all doctors (both active and inactive), restricted
     * strictly to {@link Role#RECEPTION}.
     *
     * @param actor authenticated staff actor (must hold {@link Role#RECEPTION})
     * @return list of {@link DoctorProfileSummary} entries for Reception management views
     */
    public List<DoctorProfileSummary> findAllDoctorsForReception(Actor actor) {
        // Restrict full staff directory listing to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Map every doctor entity onto a staff-safe profile DTO (omitting password hashes)
        return doctorRepository.findAll().stream()
                .map(this::toPrivateProfile)
                .toList();
    }

    /** Projects a {@link Doctor} onto public-safe fields used by patient directory and booking pages. */
    private DoctorSummary toPublicSummary(Doctor doctor) {
        return new DoctorSummary(
                doctor.getId(),
                doctor.getUser().getFullName(),
                doctor.getSpecialty().getName(),
                doctor.getConsultationMinutes());
    }

    /** Projects a {@link Doctor} onto staff-visible profile fields (never exposing {@code passwordHash}). */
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
