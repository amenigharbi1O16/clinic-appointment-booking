package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Forms;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;

/** Presents a doctor's open appointment candidates for one selected clinic day. */
@WebServlet("/slots")
public class SlotListServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private tn.clinic.service.ClinicConfig clinicConfig;

    /** Loads active public doctors and, when selected, the selected doctor's open slots. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        Long doctorId = Forms.positiveLong(request, "doctorId", "doctor", errors);
        String dateText = request.getParameter("date");
        LocalDate date;
        try {
            date = dateText == null || dateText.isBlank()
                    ? clinicConfig.now().toLocalDate().plusDays(1)
                    : LocalDate.parse(dateText);
        } catch (RuntimeException exception) {
            date = null;
            errors.put("date", "Choose a valid date.");
        }
        request.setAttribute("doctors", doctorService.findPublicDoctors());
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("date", date);
        request.setAttribute("errors", errors);
        if (doctorId != null && date != null && errors.isEmpty()) {
            try {
                request.setAttribute("slots", slotService.findOpenSlots(doctorId, date));
            } catch (RuntimeException failure) {
                errors.put("page", tn.clinic.web.util.WebErrors.message(failure));
                response.setStatus(tn.clinic.web.util.WebErrors.status(failure));
                request.setAttribute("errors", errors);
            }
        }
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/slots.jsp").forward(request, response);
    }
}
