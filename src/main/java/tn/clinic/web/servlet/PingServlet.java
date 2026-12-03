package tn.clinic.web.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Exposes a lightweight plain-text health probe for verifying WildFly/Undertow WAR deployment
 * and Servlet readiness without database or session overhead.
 *
 * Route mapping:
 *   - {@code GET /ping} -> responds HTTP 200 {@code text/plain;charset=UTF-8} with body {@code pong}.
 */
@WebServlet("/ping")
public class PingServlet extends HttpServlet {

    /**
     * Writes a plain-text {@code "pong"} liveness response confirming the web context is active.
     *
     * @param req  incoming HTTP GET probe request
     * @param resp outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        // Respond directly with plain-text UTF-8 liveness marker without creating an HTTP session.
        resp.setContentType("text/plain;charset=UTF-8");
        resp.getWriter().write("pong");
    }
}
