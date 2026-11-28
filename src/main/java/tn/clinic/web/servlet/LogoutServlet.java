package tn.clinic.web.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.StaffSessions;

import java.io.IOException;

/**
 * Terminates authenticated staff sessions safely on POST requests.
 *
 * <p><b>MISSION:</b> Invalidate the HTTP session, actor identity, CSRF token, and drafts.<br>
 * <b>Flow:</b> POST passes {@link CsrfFilter} and {@link SecurityFilter} -> calls
 * {@link StaffSessions#invalidate} -> 302 redirect to {@code /login}.</p>
 */
@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    /** Invalidates the session so the actor, booking draft, and CSRF token are discarded. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        StaffSessions.invalidate(request);
        response.sendRedirect(request.getContextPath() + "/login");
    }
}
