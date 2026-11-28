package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;

import java.io.IOException;

/**
 * Renders the one-time public booking receipt following PRG completion.
 *
 * <p><b>MISSION:</b> Display the patient's 20-character bearer cancellation code safely without
 * permitting duplicate form resubmission on browser refresh.<br>
 * <b>Flow:</b> GET consumes flash {@code bookingConfirmation} (or redirects to {@code /doctors} if
 * empty) -> forwards to {@code /WEB-INF/views/book-done.jsp}.</p>
 */
@WebServlet("/book/done")
public class BookingDoneServlet extends HttpServlet {

    @Inject
    private DoctorService doctorService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Object raw = Flash.consume(request, "bookingConfirmation");
        if (!(raw instanceof BookingConfirmation confirmation)) {
            response.sendRedirect(request.getContextPath() + "/doctors");
            return;
        }
        var matchedDoctor = doctorService.findPublicDoctors().stream()
                .filter(d -> d.fullName().equals(confirmation.doctorName()))
                .findFirst()
                .orElse(null);
        request.setAttribute("confirmation", confirmation);
        request.setAttribute("confirmedDoctor", matchedDoctor);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/book-done.jsp").forward(request, response);
    }
}
