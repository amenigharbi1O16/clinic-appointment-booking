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
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays the single-use confirmation page after a public patient appointment cancellation
 * completes via Post/Redirect/Get (PRG), avoiding duplicate POST submissions on browser refresh.
 *
 * Route mapping:
 *   - {@code GET /cancel/done}
 *
 * Collaborators:
 *   - Utilities: {@link Flash}, {@link CsrfTokens}
 *   - Rendered view: {@code /WEB-INF/views/cancel-done.jsp}
 */
@WebServlet("/cancel/done")
public class CancelDoneServlet extends HttpServlet {

    /**
     * Consumes the one-time {@code cancelMessage} flash attribute (supplying a safe fallback when
     * visited directly) and forwards to {@code /WEB-INF/views/cancel-done.jsp}.
     *
     * @param request  incoming HTTP GET request after PRG redirect from {@link CancelServlet}
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Consume one-time flash message placed by CancelServlet on public cancellation.
        Object message = Flash.consume(request, "cancelMessage");
        // Provide a neutral fallback notice if the page is refreshed or opened directly.
        request.setAttribute("message", message == null ? "No recent cancellation." : message);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the cancellation confirmation JSP view.
        request.getRequestDispatcher("/WEB-INF/views/cancel-done.jsp").forward(request, response);
    }
}
