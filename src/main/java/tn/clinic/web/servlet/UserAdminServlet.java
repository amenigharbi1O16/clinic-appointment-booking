package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.security.Actor;
import tn.clinic.service.UserService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.util.regex.Pattern;

/** Provides receptionist-only staff creation and account activation controls. */
@WebServlet("/reception/users")
public class UserAdminServlet extends HttpServlet {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Inject private UserService userService;

    /** Loads password-free staff summaries and specialty choices for the page. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        loadPage(request, actor);
        request.setAttribute("message", Flash.consume(request, "userMessage"));
        request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
    }

    /** Creates an account or changes active status; every operation is re-authorized by UserService. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new java.util.HashMap<String, String>();
        try {
            String operation = request.getParameter("operation");
            if ("create".equals(operation)) {
                String role = request.getParameter("role");
                String email = Forms.required(request, "email", "Email", errors);
                String password = request.getParameter("password");
                String fullName = Forms.required(request, "fullName", "Full name", errors);
                if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
                    errors.put("email", "Enter a valid email address.");
                }
                if (password == null || password.length() < 10 || password.length() > 72) errors.put("password", "Password must contain 10 to 72 characters.");
                if (fullName.length() > 120) errors.put("fullName", "Full name must be at most 120 characters.");
                Long specialtyId = null;
                Integer minutes = null;
                if ("DOCTOR".equals(role)) {
                    specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
                    minutes = Forms.integer(request, "consultationMinutes", "consultation length", errors);
                    if (minutes != null && (minutes < 5 || minutes > 240)) errors.put("consultationMinutes", "Choose 5 to 240 minutes.");
                }
                if (!errors.isEmpty()) {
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
                Flash.put(request, "userMessage", "Staff account created.");
            } else if ("active".equals(operation)) {
                Long targetId = Long.valueOf(request.getParameter("userId"));
                boolean active = Boolean.parseBoolean(request.getParameter("active"));
                userService.setActive(actor, targetId, active);
                Flash.put(request, "userMessage", "Staff account status updated.");
            } else {
                throw new IllegalArgumentException("Choose a supported account action.");
            }
            response.sendRedirect(request.getContextPath() + "/reception/users");
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            loadPage(request, actor);
            request.setAttribute("errors", errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/users.jsp").forward(request, response);
        }
    }

    /** Sets all page data in one place so GET and validation-error POST render the same view. */
    private void loadPage(HttpServletRequest request, Actor actor) {
        request.setAttribute("staff", userService.listStaff(actor));
        request.setAttribute("specialties", userService.listSpecialties(actor));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
    }
}
