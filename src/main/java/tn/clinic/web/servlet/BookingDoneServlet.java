package tn.clinic.web.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;

import java.io.IOException;

/** Shows one-time confirmation data after a successful reservation redirect. */
@WebServlet("/book/done")
public class BookingDoneServlet extends HttpServlet {

    /** Consumes the confirmation once so refresh does not expose it indefinitely. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Object confirmation = Flash.consume(request, "bookingConfirmation");
        if (confirmation == null) {
            response.sendRedirect(request.getContextPath() + "/doctors");
            return;
        }
        request.setAttribute("confirmation", confirmation);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/book-done.jsp").forward(request, response);
    }
}
