package tn.clinic.web.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.CsrfTokens;

import java.io.IOException;

/** Displays the one-time message created by the public cancellation POST. */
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
