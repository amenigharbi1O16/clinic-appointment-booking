package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.DoctorProfileSummary;
import tn.clinic.domain.StaffUserSummary;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.DoctorService;
import tn.clinic.service.UserService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Reception-only controller for dynamic staff user management:
 *   - Dedicated creation form for new Doctor accounts (User + Doctor specialty & duration)
 *   - Dedicated creation form for new Receptionist accounts (User RECEPTION role)
 *   - Separate synchronized user-management lists (Doctor Accounts and Reception Accounts)
 *   - Inline metadata editing and account activation/deactivation
 *
 * Route mapping:
 *   GET/POST /reception/users
 *
 * Role & security rules:
 *   - RECEPTION only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on {@code /reception/*}).
 *   - {@link UserService} and {@link DoctorService#findAllDoctorsForReception} independently
 *     enforce RECEPTION authorization and prevent disabling the acting admin's own account.
 *
 * Collaborators:
 *   - Services & domain: {@link UserService}, {@link DoctorService}, {@link DoctorProfileSummary},
 *     {@link StaffUserSummary}, {@link Role}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/reception/users.jsp}
 */
@WebServlet("/reception/users")
public class UserAdminServlet extends HttpServlet {

    @Inject private UserService userService;
    @Inject private DoctorService doctorService;

    /**
     * Loads staff account directories, role filter state, and any PRG flash message, then
     * forwards to {@code /WEB-INF/views/reception/users.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Resolve the Reception actor, populate staff management tables, and consume flash feedback.
        Actor actor = (Actor) request.getAttribute("actor");
        loadPage(request, actor);
        request.setAttribute("message", Flash.consume(request, "userMessage"));
        request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
    }

    /**
     * Processes staff creation ({@code createDoctor}, {@code createReception}, {@code create}),
     * metadata editing ({@code edit}), and activation toggling ({@code active}), redirecting PRG
     * to {@code /reception/users} on success or returning HTTP 400 / mapped status on failure.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Enforce UTF-8 for staff names, extract Reception actor, and preserve active roleFilter tab.
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        String activeFilter = normalizeRoleFilter(request.getParameter("roleFilter"));
        try {
            // Dispatch account administration command based on submitted operation.
            String operation = request.getParameter("operation");
            if ("createDoctor".equals(operation)) {
                // Validate doctor credentials, specialty, and 5..240 minute consultation duration.
                StaffInput input = readStaffInput(request, errors,
                        "Doctor email", "docEmail", "docPassword", "Doctor full name", "docFullName");
                Long specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors, "docSpecialtyId");
                Integer minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors, "docMinutes");
                if (minutes != null && (minutes < 5 || minutes > 240)) {
                    errors.put("docMinutes", "Choose 5 to 240 minutes.");
                }
                // Preserve sticky doctor creation inputs so validation errors do not wipe the form.
                request.setAttribute("docFullName", input.fullName());
                request.setAttribute("docEmail", input.rawEmail());
                request.setAttribute("docSpecialtyId", specialtyId);
                request.setAttribute("docMinutes", minutes);
                if (!errors.isEmpty()) {
                    forwardBadRequest(request, response, actor, errors);
                    return;
                }
                // Create the DOCTOR user and linked Doctor profile, then set PRG confirmation flash.
                userService.createDoctor(actor, input.email(), input.password(), input.fullName(), specialtyId, minutes);
                Flash.put(request, "userMessage", "Doctor account created and added to Doctor Accounts.");
            } else if ("createReception".equals(operation)) {
                // Validate receptionist email, password, and full name while keeping sticky form fields.
                StaffInput input = readStaffInput(request, errors,
                        "Reception email", "recEmail", "recPassword", "Reception full name", "recFullName");
                request.setAttribute("recFullName", input.fullName());
                request.setAttribute("recEmail", input.rawEmail());
                if (!errors.isEmpty()) {
                    forwardBadRequest(request, response, actor, errors);
                    return;
                }
                // Create the RECEPTION staff account and set PRG confirmation flash.
                userService.createReceptionist(actor, input.email(), input.password(), input.fullName());
                Flash.put(request, "userMessage", "Reception account created and added to Reception Accounts.");
            } else if ("create".equals(operation)) {
                // Support generic staff creation payloads specifying either DOCTOR or RECEPTION role.
                String role = request.getParameter("role");
                StaffInput input = readStaffInput(request, errors,
                        "Email", "email", "password", "Full name", "fullName");
                Long specialtyId = null;
                Integer minutes = null;
                // Require specialty and valid consultation duration when creating a DOCTOR account.
                if ("DOCTOR".equals(role)) {
                    specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
                    minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors);
                    if (minutes != null && (minutes < 5 || minutes > 240)) {
                        errors.put("consultationMinutes", "Choose 5 to 240 minutes.");
                    }
                }
                if (!errors.isEmpty()) {
                    forwardBadRequest(request, response, actor, errors);
                    return;
                }
                // Dispatch to doctor or receptionist creation service based on verified role string.
                if ("DOCTOR".equals(role)) {
                    userService.createDoctor(actor, input.email(), input.password(), input.fullName(), specialtyId, minutes);
                } else if ("RECEPTION".equals(role)) {
                    userService.createReceptionist(actor, input.email(), input.password(), input.fullName());
                } else {
                    throw new IllegalArgumentException("Choose a staff role.");
                }
                Flash.put(request, "userMessage", "Staff account created successfully.");
            } else if ("edit".equals(operation)) {
                // Validate staff userId, full name length, and optional doctor specialty/duration fields.
                Long targetId = Forms.positiveLong(request, "userId", "staff account", errors);
                String fullName = Forms.required(request, "fullName", "Full name", errors);
                if (fullName.length() > 120) {
                    errors.put("editFullName", "Full name must be at most 120 characters.");
                }
                Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
                Integer minutes = null;
                // Validate consultation duration whenever doctor specialty metadata is included.
                if (specialtyId != null) {
                    minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors);
                    if (minutes != null && (minutes < 5 || minutes > 240)) {
                        errors.put("editMinutes", "Choose 5 to 240 minutes.");
                    }
                }
                // Reopen the inline edit row with HTTP 400 when edit validation fails.
                if (!errors.isEmpty() || targetId == null) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    request.setAttribute("errors", errors);
                    request.setAttribute("editUserId", targetId);
                    loadPage(request, actor);
                    request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
                    return;
                }
                // Persist updated staff metadata and flash confirmation.
                userService.updateStaff(actor, targetId, fullName, specialtyId, minutes);
                Flash.put(request, "userMessage", "Staff account updated successfully.");
            } else if ("active".equals(operation)) {
                // Validate target userId and apply account activation/deactivation via UserService.
                Long targetId = Forms.positiveLong(request, "userId", "staff account", errors);
                if (targetId == null) {
                    throw new IllegalArgumentException("Select a valid staff account.");
                }
                boolean active = Boolean.parseBoolean(request.getParameter("active"));
                userService.setActive(actor, targetId, active);
                Flash.put(request, "userMessage", "Staff account status updated.");
            } else {
                // Reject unrecognized operation parameter values.
                throw new IllegalArgumentException("Choose a supported account action.");
            }
            // PRG 302 redirect back to /reception/users preserving the active roleFilter tab.
            response.sendRedirect(request.getContextPath() + "/reception/users?roleFilter=" + activeFilter);
        } catch (RuntimeException failure) {
            // Map domain/duplicate/authorization exceptions to HTTP status, reload directory data, and forward.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            loadPage(request, actor);
            request.setAttribute("errors", errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
        }
    }

    /**
     * Loads staff summaries partitioned by role, doctor profile lookup metadata, inline edit
     * selection, specialty catalog, and CSRF token onto the request model.
     */
    private void loadPage(HttpServletRequest request, Actor actor) {
        // Fetch all staff accounts and partition into Doctor, Reception, and role-filtered lists.
        List<StaffUserSummary> allStaff = userService.listStaff(actor);
        String roleFilter = normalizeRoleFilter(request.getParameter("roleFilter"));
        List<StaffUserSummary> doctorStaff = allStaff.stream()
                .filter(user -> user.role() == Role.DOCTOR)
                .toList();
        List<StaffUserSummary> receptionStaff = allStaff.stream()
                .filter(user -> user.role() == Role.RECEPTION)
                .toList();
        List<StaffUserSummary> displayedStaff = allStaff.stream()
                .filter(user -> "ALL".equals(roleFilter) || user.role().name().equals(roleFilter))
                .toList();

        // Index DoctorProfileSummary records by userId so the JSP can display specialty and slot minutes.
        Map<Long, DoctorProfileSummary> doctorByUserId = new HashMap<>();
        for (DoctorProfileSummary doc : doctorService.findAllDoctorsForReception(actor)) {
            doctorByUserId.put(doc.userId(), doc);
        }

        // Resolve any requested inline edit target from query param or failed-POST editUserId attribute.
        Long editUserId = ClinicDates.parseOptionalId(request.getParameter("editId"));
        if (editUserId != null) {
            request.setAttribute("editUserId", editUserId);
        }
        Long resolvedEditId = request.getAttribute("editUserId") instanceof Long value ? value : null;
        if (resolvedEditId != null) {
            allStaff.stream()
                    .filter(u -> u.id().equals(resolvedEditId))
                    .findFirst()
                    .ifPresent(user -> request.setAttribute("editUser", user));
        }

        // Bind partitioned lists, counts, lookup maps, specialties, and CSRF token for JSP rendering.
        request.setAttribute("staff", displayedStaff);
        request.setAttribute("doctorStaff", doctorStaff);
        request.setAttribute("receptionStaff", receptionStaff);
        request.setAttribute("allStaffCount", allStaff.size());
        request.setAttribute("doctorStaffCount", doctorStaff.size());
        request.setAttribute("receptionStaffCount", receptionStaff.size());
        request.setAttribute("roleFilter", roleFilter);
        request.setAttribute("doctorByUserId", doctorByUserId);
        request.setAttribute("specialties", userService.listSpecialties(actor));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
    }

    /**
     * Reads and validates shared staff creation fields (Gmail email, password, and full name up
     * to 120 characters) using form-specific error keys.
     */
    private StaffInput readStaffInput(
            HttpServletRequest request,
            Map<String, String> errors,
            String emailLabel,
            String emailKey,
            String passwordKey,
            String nameLabel,
            String nameKey) {
        // Validate required Gmail email, password policy, and full name under form-scoped error keys.
        String rawEmail = request.getParameter("email");
        String email = Forms.requiredGmail(request, "email", emailLabel, errors, emailKey);
        String password = Forms.requiredPassword(request, "password", errors, passwordKey);
        String fullName = Forms.required(request, "fullName", nameLabel, errors, nameKey);
        // Enforce the 120-character database limit on staff display names.
        if (fullName.length() > 120) {
            errors.put(nameKey, "Full name must be at most 120 characters.");
        }
        return new StaffInput(email, rawEmail == null ? "" : rawEmail.trim(), password, fullName);
    }

    /**
     * Sets HTTP 400 Bad Request, binds field validation errors, reloads directory model data, and
     * forwards back to {@code /WEB-INF/views/reception/users.jsp}.
     */
    private void forwardBadRequest(
            HttpServletRequest request,
            HttpServletResponse response,
            Actor actor,
            Map<String, String> errors) throws ServletException, IOException {
        // Mark validation failure with HTTP 400 and reload staff tables before re-rendering users.jsp.
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("errors", errors);
        loadPage(request, actor);
        request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
    }

    /** Immutable holder for validated staff creation inputs and raw sticky email text. */
    private record StaffInput(String email, String rawEmail, String password, String fullName) {
    }

    /** Normalizes the {@code roleFilter} parameter to {@code DOCTOR}, {@code RECEPTION}, or {@code ALL}. */
    private String normalizeRoleFilter(String raw) {
        if ("DOCTOR".equalsIgnoreCase(raw)) return "DOCTOR";
        if ("RECEPTION".equalsIgnoreCase(raw)) return "RECEPTION";
        return "ALL";
    }
}
