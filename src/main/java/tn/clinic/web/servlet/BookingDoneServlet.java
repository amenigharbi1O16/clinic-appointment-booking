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
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Renders the single-use public booking receipt after Post/Redirect/Get (PRG) completion of
 * {@link BookingServlet}, displaying the patient's 20-character bearer cancellation code safely
 * without permitting duplicate form resubmissions on browser refresh.
 *
 * Route mapping:
 *   - {@code GET /book/done}
 *
 * Collaborators:
 *   - Services & domain: {@link DoctorService}, {@link BookingConfirmation}
 *   - Utilities: {@link Flash}, {@link CsrfTokens}
 *   - Rendered view & fallback: {@code /WEB-INF/views/book-done.jsp}, redirect to {@code /doctors}
 */
@WebServlet("/book/done")
public class BookingDoneServlet extends HttpServlet {

    @Inject
    private DoctorService doctorService;

    /**
     * Consumes the one-time {@code bookingConfirmation} flash payload (redirecting to {@code /doctors}
     * if missing or refreshed) and forwards to {@code /WEB-INF/views/book-done.jsp}.
     *
     * @param request  incoming HTTP GET request after PRG redirect from {@link BookingServlet}
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Consume one-time flash receipt so refreshing /book/done cannot replay confirmation data.
        Object raw = Flash.consume(request, "bookingConfirmation");
        // Redirect to public doctor directory if navigated directly or refreshed after consumption.
        if (!(raw instanceof BookingConfirmation confirmation)) {
            response.sendRedirect(request.getContextPath() + "/doctors");
            return;
        }
        // Look up doctor summary metadata (photo/specialty badge) matching the confirmed doctor name.
        var matchedDoctor = doctorService.findPublicDoctors().stream()
                .filter(d -> d.fullName().equals(confirmation.doctorName()))
                .findFirst()
                .orElse(null);
        // Bind confirmation receipt, matched doctor card metadata, and CSRF token for page links.
        request.setAttribute("confirmation", confirmation);
        request.setAttribute("confirmedDoctor", matchedDoctor);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the one-time booking confirmation JSP view.
        request.getRequestDispatcher("/WEB-INF/views/book-done.jsp").forward(request, response);
    }
}
