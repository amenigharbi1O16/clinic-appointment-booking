<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
    <%@ taglib prefix="c" uri="jakarta.tags.core" %>
        <%-- === MISSION: HTTP 404 Not Found error page for missing routes or inactive records | Rendered by: Container error-page mapping in WEB-INF/web.xml (triggered by Servlets such as DoctorProfileServlet) | Uses: layout/header.jspf, layout/footer.jspf, /home, /doctors === --%>
        <!DOCTYPE html>
        <html lang="en">

        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>404 Not Found | Clinic Appointment Booking</title>
            <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
        </head>

        <body>
            <%@ include file="/WEB-INF/views/layout/header.jspf" %>
                <main class="page-container page-container--narrow">
                    <%-- Missing-resource card with public directory recovery links --%>
                    <section class="card">
                        <span class="badge badge-warning">HTTP 404</span>
                        <h1 style="margin-top: 10px;">Page or Resource Not Found</h1>
                        <p class="page-subtitle" style="margin: 10px 0 18px;">
                            The requested clinic page or record does not exist or is no longer available.
                        </p>
                        <div class="form-actions">
                            <a class="btn btn-primary" href="${pageContext.request.contextPath}/home">Back to Home</a>
                            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctors">Browse
                                Doctors</a>
                        </div>
                    </section>
                </main>
                <%@ include file="/WEB-INF/views/layout/footer.jspf" %>
        </body>

        </html>