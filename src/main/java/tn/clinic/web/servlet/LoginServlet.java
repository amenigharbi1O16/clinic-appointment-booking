package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.model.User;
import tn.clinic.service.AuthService;
import tn.clinic.web.util.DemoSettings;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.StaffSessions;

import java.io.IOException;

/** Translates the login form into an AuthService call and a web session. */
@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    @Inject
    private AuthService authService;

    /** Creates the anonymous form session, exposes a CSRF token, and displays the login JSP. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.setAttribute("demoVisible", DemoSettings.isDemoVisible());
        request.getRequestDispatcher("/WEB-INF/views/login.jsp")
                .forward(request, response);
    }

    /** Authenticates staff, renews the session ID, stores an Actor, and redirects after success. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        String email = request.getParameter("email");
        String password = request.getParameter("password");

        User user = authService.authenticate(email, password);
        if (user == null) {
            request.setAttribute("error", "Invalid email address or password.");
            request.setAttribute("demoVisible", DemoSettings.isDemoVisible());
            request.getRequestDispatcher("/WEB-INF/views/login.jsp")
                    .forward(request, response);
            return;
        }

        // Both the Web form and REST login use one session-creation routine, so role/session
        // attributes, session-fixation protection and CSRF rotation stay consistent.
        StaffSessions.establish(request, user);

        // Post/Redirect/Get prevents browser refresh from resubmitting login.
        response.sendRedirect(request.getContextPath() + "/doctors");
    }
}
