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
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Authenticates clinic staff users ({@link Role#DOCTOR} and {@link Role#RECEPTION}) against
 * BCrypt-hashed credentials via {@link AuthService}, rotates the HTTP session ID and anti-CSRF
 * token via {@link StaffSessions}, and routes each role into its isolated portal.
 *
 * Route mapping:
 *   - {@code GET /login} (optional {@code ?portal=doctor|reception} UI hint) -> renders
 *     {@code /WEB-INF/views/login.jsp}.
 *   - {@code POST /login} -> authenticates via {@link AuthService#authenticate}, establishes rotated
 *     session via {@link StaffSessions#establish}, and redirects PRG to {@code /doctor/dashboard}
 *     or {@code /reception/home} (or returns HTTP 401 back to {@code login.jsp}).
 *
 * Collaborators:
 *   - Services & security: {@link AuthService}, {@link UserService}, {@link Actor}, {@link Role}, {@link User}
 *   - Utilities: {@link StaffSessions}, {@link CsrfTokens}, {@link DemoSettings}
 *   - Rendered view: {@code /WEB-INF/views/login.jsp}
 */
@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    @Inject private AuthService authService;
    @Inject private UserService userService;

    /**
     * Renders the staff login page, checking whether an active staff session already exists so a
     * direct link to their portal dashboard can be offered, and exposing the runtime
     * {@code demoVisible} toggle and session CSRF token.
     *
     * @param request  incoming HTTP GET request
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Inspect existing session without creating one prematurely unless ensuring the CSRF token below.
        HttpSession session = request.getSession(false);
        Object candidate = session == null ? null : session.getAttribute("actor");
        // Offer a quick portal return link when an active staff user revisits /login.
        if (candidate instanceof Actor actor && userService.isActiveActor(actor)) {
            request.setAttribute("signedInDashboardPath", dashboardPath(actor.role()));
        }
        // Sanitize optional portal hint, provision CSRF secret for the login POST, and load demo flag.
        request.setAttribute("portalMode", sanitizePortal(request.getParameter("portal")));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.setAttribute("demoVisible", DemoSettings.isDemoVisible());
        // Forward to the staff login JSP view.
        request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
    }

    /**
     * Verifies staff credentials via {@link AuthService#authenticate}, rotates session and CSRF
     * tokens upon success and redirects to the role-appropriate dashboard, or returns HTTP 401
     * back to {@code /WEB-INF/views/login.jsp} on invalid credentials or inactive accounts.
     *
     * @param request  incoming HTTP POST request (CSRF-verified by {@link tn.clinic.web.filter.CsrfFilter})
     * @param response outgoing HTTP response
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        String email = request.getParameter("email");
        String password = request.getParameter("password");

        // Verify normalized email, active account status, and BCrypt password hash.
        User user = authService.authenticate(email, password);
        // Reject unknown emails, inactive accounts, or mismatched passwords with a single generic 401 message.
        if (user == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            request.setAttribute("error", "Invalid email address or password.");
            request.setAttribute("enteredEmail", email == null ? "" : email.trim());
            request.setAttribute("portalMode", sanitizePortal(request.getParameter("portal")));
            request.setAttribute("demoVisible", DemoSettings.isDemoVisible());
            // Forward back to login.jsp preserving trimmed email without retaining the password.
            request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
            return;
        }

        // Rotate JSESSIONID + CSRF secret and store non-sensitive staff identity attributes.
        StaffSessions.establish(request, user);
        // Redirect PRG into the authenticated Doctor or Reception portal dashboard.
        response.sendRedirect(request.getContextPath() + dashboardPath(user.getRole()));
    }

    /**
     * Whitelists optional {@code portal} UI query parameter values ({@code "doctor"} or
     * {@code "reception"}) to prevent unvalidated values from reaching the view.
     *
     * @param portal raw {@code portal} parameter
     * @return {@code "doctor"}, {@code "reception"}, or {@code ""}
     */
    private String sanitizePortal(String portal) {
        if ("doctor".equalsIgnoreCase(portal)) return "doctor";
        if ("reception".equalsIgnoreCase(portal)) return "reception";
        return "";
    }

    /**
     * Resolves the landing route for an authenticated staff member's {@link Role}.
     *
     * @param role verified staff role
     * @return {@code "/doctor/dashboard"} for {@link Role#DOCTOR} or {@code "/reception/home"} for {@link Role#RECEPTION}
     */
    private String dashboardPath(Role role) {
        return role == Role.DOCTOR ? "/doctor/dashboard" : "/reception/home";
    }
}
