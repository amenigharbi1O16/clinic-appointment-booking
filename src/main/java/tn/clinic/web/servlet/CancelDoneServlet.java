package tn.clinic.web.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.CsrfTokens;

import java.io.IOException;

/**
 * Displays the one-time confirmation message after public appointment cancellation.
 *
 * <p><b>MISSION:</b> Confirm cancellation cleanly via PRG without repeating POST requests.<br>
 * <b>Flow:</b> GET consumes flash {@code cancelMessage} -> forwards to
 * {@code /WEB-INF/views/cancel-done.jsp}.</p>
 */
@WebServlet("/cancel/done")
public class CancelDoneServlet extends HttpServlet {

    /** Consumes the cancellation message and renders the completed result. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Object message = Flash.consume(request, "cancelMessage");
        request.setAttribute("message", message == null ? "No recent cancellation." : message);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/cancel-done.jsp").forward(request, response);
    }
}
