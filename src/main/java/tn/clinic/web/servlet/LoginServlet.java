package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.security.Actor;
import tn.clinic.service.AuthService;
import tn.clinic.service.UserService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.DemoSettings;
import tn.clinic.web.util.StaffSessions;

import java.io.IOException;

/**
 * Authenticates staff users (`DOCTOR` and `RECEPTION`) and establishes secure server sessions.
 *
 * <p><b>MISSION:</b> Verify BCrypt credentials through {@link AuthService}, rotate session ID +
 * CSRF token via {@link StaffSessions}, and route each staff role into its isolated portal.<br>
 * <b>Flow:</b> GET renders {@code login.jsp} -> POST authenticates via {@link AuthService} ->
 * {@link StaffSessions#establish} -> 302 redirect to {@code /doctor/dashboard} or
 * {@code /reception/home} (or 401 back to {@code login.jsp}).</p>
 */
@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    @Inject private AuthService authService;
    @Inject private UserService userService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object candidate = session == null ? null : session.getAttribute("actor");
        if (candidate instanceof Actor actor && userService.isActiveActor(actor)) {
            request.setAttribute("signedInDashboardPath", dashboardPath(actor.role()));
        }
        request.setAttribute("portalMode", sanitizePortal(request.getParameter("portal")));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.setAttribute("demoVisible", DemoSettings.isDemoVisible());
        request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        String email = request.getParameter("email");
        String password = request.getParameter("password");

        User user = authService.authenticate(email, password);
        if (user == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            request.setAttribute("error", "Invalid email address or password.");
            request.setAttribute("enteredEmail", email == null ? "" : email.trim());
            request.setAttribute("portalMode", sanitizePortal(request.getParameter("portal")));
            request.setAttribute("demoVisible", DemoSettings.isDemoVisible());
            request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
            return;
        }

        StaffSessions.establish(request, user);
        response.sendRedirect(request.getContextPath() + dashboardPath(user.getRole()));
    }

    private String sanitizePortal(String portal) {
        if ("doctor".equalsIgnoreCase(portal)) return "doctor";
        if ("reception".equalsIgnoreCase(portal)) return "reception";
        return "";
    }

    private String dashboardPath(Role role) {
        return role == Role.DOCTOR ? "/doctor/dashboard" : "/reception/home";
    }
}
