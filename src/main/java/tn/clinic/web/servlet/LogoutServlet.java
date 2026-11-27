package tn.clinic.web.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.StaffSessions;

import java.io.IOException;

/** Invalidates the current session and redirects to the login page. */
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
