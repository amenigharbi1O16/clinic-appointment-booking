package tn.clinic.web.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Exposes a lightweight plain-text health probe for verifying server and WAR startup.
 *
 * <p><b>MISSION:</b> Allow automated deployment checks to confirm Undertow/servlet readiness.<br>
 * <b>Flow:</b> GET {@code /ping} -> responds HTTP 200 {@code text/plain} {@code pong}.</p>
 */
@WebServlet("/ping")
public class PingServlet extends HttpServlet {
    /** Returns a plain-text liveness response used to check the deployed web context. */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        resp.getWriter().write("pong");
    }
}
