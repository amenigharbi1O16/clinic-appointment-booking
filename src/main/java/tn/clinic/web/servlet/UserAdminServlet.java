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
import java.util.regex.Pattern;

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
 * Flow:
 *   GET  /reception/users -> UserService.listStaff + DoctorService.findAllDoctorsForReception -> reception/users.jsp
 *   POST /reception/users (createDoctor|createReception|create|edit|active) -> UserService -> 302 PRG /reception/users
 */
@WebServlet("/reception/users")
public class UserAdminServlet extends HttpServlet {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Inject private UserService userService;
    @Inject private DoctorService doctorService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        loadPage(request, actor);
        request.setAttribute("message", Flash.consume(request, "userMessage"));
        request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        String activeFilter = normalizeRoleFilter(request.getParameter("roleFilter"));
        try {
            String operation = request.getParameter("operation");
            if ("createDoctor".equals(operation)) {
                String email = Forms.required(request, "email", "Doctor email", errors, "docEmail");
                String password = request.getParameter("password");
                String fullName = Forms.required(request, "fullName", "Doctor full name", errors, "docFullName");
                if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
                    errors.put("docEmail", "Enter a valid doctor email address.");
                }
                if (password == null || password.length() < 10 || password.length() > 72) {
                    errors.put("docPassword", "Password must contain 10 to 72 characters.");
                }
                if (fullName.length() > 120) {
                    errors.put("docFullName", "Full name must be at most 120 characters.");
                }
                Long specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors, "docSpecialtyId");
                Integer minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors, "docMinutes");
                if (minutes != null && (minutes < 5 || minutes > 240)) {
                    errors.put("docMinutes", "Choose 5 to 240 minutes.");
                }
                request.setAttribute("docFullName", fullName);
                request.setAttribute("docEmail", email);
                request.setAttribute("docSpecialtyId", specialtyId);
                request.setAttribute("docMinutes", minutes);
                if (!errors.isEmpty()) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    request.setAttribute("errors", errors);
                    loadPage(request, actor);
                    request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
                    return;
                }
                userService.createDoctor(actor, email, password, fullName, specialtyId, minutes);
                Flash.put(request, "userMessage", "Doctor account created and added to Doctor Accounts.");
            } else if ("createReception".equals(operation)) {
                String email = Forms.required(request, "email", "Reception email", errors, "recEmail");
                String password = request.getParameter("password");
                String fullName = Forms.required(request, "fullName", "Reception full name", errors, "recFullName");
                if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
                    errors.put("recEmail", "Enter a valid reception email address.");
                }
                if (password == null || password.length() < 10 || password.length() > 72) {
                    errors.put("recPassword", "Password must contain 10 to 72 characters.");
                }
                if (fullName.length() > 120) {
                    errors.put("recFullName", "Full name must be at most 120 characters.");
                }
                request.setAttribute("recFullName", fullName);
                request.setAttribute("recEmail", email);
                if (!errors.isEmpty()) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    request.setAttribute("errors", errors);
                    loadPage(request, actor);
                    request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
                    return;
                }
                userService.createReceptionist(actor, email, password, fullName);
                Flash.put(request, "userMessage", "Reception account created and added to Reception Accounts.");
            } else if ("create".equals(operation)) {
                String role = request.getParameter("role");
                String email = Forms.required(request, "email", "Email", errors);
                String password = request.getParameter("password");
                String fullName = Forms.required(request, "fullName", "Full name", errors);
                if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
                    errors.put("email", "Enter a valid email address.");
                }
                if (password == null || password.length() < 10 || password.length() > 72) {
                    errors.put("password", "Password must contain 10 to 72 characters.");
                }
                if (fullName.length() > 120) {
                    errors.put("fullName", "Full name must be at most 120 characters.");
                }
                Long specialtyId = null;
                Integer minutes = null;
                if ("DOCTOR".equals(role)) {
                    specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
                    minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors);
                    if (minutes != null && (minutes < 5 || minutes > 240)) {
                        errors.put("consultationMinutes", "Choose 5 to 240 minutes.");
                    }
                }
                if (!errors.isEmpty()) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    request.setAttribute("errors", errors);
                    loadPage(request, actor);
                    request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
                    return;
                }
                if ("DOCTOR".equals(role)) {
                    userService.createDoctor(actor, email, password, fullName, specialtyId, minutes);
                } else if ("RECEPTION".equals(role)) {
                    userService.createReceptionist(actor, email, password, fullName);
                } else {
                    throw new IllegalArgumentException("Choose a staff role.");
                }
                Flash.put(request, "userMessage", "Staff account created successfully.");
            } else if ("edit".equals(operation)) {
                Long targetId = Forms.positiveLong(request, "userId", "staff account", errors);
                String fullName = Forms.required(request, "fullName", "Full name", errors);
                if (fullName.length() > 120) {
                    errors.put("editFullName", "Full name must be at most 120 characters.");
                }
                Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
                Integer minutes = null;
                if (specialtyId != null) {
                    minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors);
                    if (minutes != null && (minutes < 5 || minutes > 240)) {
                        errors.put("editMinutes", "Choose 5 to 240 minutes.");
                    }
                }
                if (!errors.isEmpty() || targetId == null) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    request.setAttribute("errors", errors);
                    request.setAttribute("editUserId", targetId);
                    loadPage(request, actor);
                    request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
                    return;
                }
                userService.updateStaff(actor, targetId, fullName, specialtyId, minutes);
                Flash.put(request, "userMessage", "Staff account updated successfully.");
            } else if ("active".equals(operation)) {
                Long targetId = Forms.positiveLong(request, "userId", "staff account", errors);
                if (targetId == null) {
                    throw new IllegalArgumentException("Select a valid staff account.");
                }
                boolean active = Boolean.parseBoolean(request.getParameter("active"));
                userService.setActive(actor, targetId, active);
                Flash.put(request, "userMessage", "Staff account status updated.");
            } else {
                throw new IllegalArgumentException("Choose a supported account action.");
            }
            response.sendRedirect(request.getContextPath() + "/reception/users?roleFilter=" + activeFilter);
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            loadPage(request, actor);
            request.setAttribute("errors", errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
        }
    }

    private void loadPage(HttpServletRequest request, Actor actor) {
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

        Map<Long, DoctorProfileSummary> doctorByUserId = new HashMap<>();
        for (DoctorProfileSummary doc : doctorService.findAllDoctorsForReception(actor)) {
            doctorByUserId.put(doc.userId(), doc);
        }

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

    private String normalizeRoleFilter(String raw) {
        if ("DOCTOR".equalsIgnoreCase(raw)) return "DOCTOR";
        if ("RECEPTION".equalsIgnoreCase(raw)) return "RECEPTION";
        return "ALL";
    }
}
