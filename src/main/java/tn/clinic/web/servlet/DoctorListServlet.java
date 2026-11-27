package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Forms;

import java.io.IOException;
import java.util.HashMap;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * DoctorListServlet affiche les médecins actifs publiquement.
 *
 * Flux complet :
 *
 * Browser
 *    |
 *    v
 * DoctorListServlet
 *    |
 *    v
 * DoctorService
 *    |
 *    v
 * DoctorRepository
 *    |
 *    v
 * EntityManager
 *    |
 *    v
 * H2
 *    |
 *    v
 * Doctor objects
 *    |
 *    v
 * DoctorSummary -> doctors.jsp
 */
@WebServlet("/doctors")
public class DoctorListServlet extends HttpServlet {

    /**
     * Service métier injecté par CDI.
     */
    @Inject
    private DoctorService doctorService;

    /**
     * Charge des résumés publics et transmet un token pour le formulaire de déconnexion.
     */
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        /*
         * Appel de la couche service.
         *
         * Le servlet ne touche jamais directement
         * à EntityManager.
         */
        var errors = new HashMap<String, String>();
        String selectedSpecialty = request.getParameter("specialtyId");
        Long specialtyId = null;
        if (selectedSpecialty != null && !selectedSpecialty.isBlank()) {
            specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
        }
        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        }
        request.setAttribute("doctors", errors.isEmpty()
                ? doctorService.findPublicDoctors(specialtyId)
                : java.util.List.of());
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("specialtyId", specialtyId);
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));

        /*
         * Affichage de la JSP.
         */
        request
                .getRequestDispatcher(
                        "/WEB-INF/views/doctors.jsp"
                )
                .forward(request, response);
    }
}
