<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
    <%@ taglib prefix="c" uri="jakarta.tags.core" %>
        <%-- === MISSION: HTTP 403 Forbidden error page for role mismatches or CSRF rejections | Rendered by: Container error-page mapping in WEB-INF/web.xml (triggered by SecurityFilter / CsrfFilter) | Uses: layout/header.jspf, layout/footer.jspf, /home, /login === --%>
        <!DOCTYPE html>
        <html lang="en">

        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>403 Forbidden | Clinic Appointment Booking</title>
            <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
        </head>

        <body>
            <%@ include file="/WEB-INF/views/layout/header.jspf" %>
                <main class="page-container page-container--narrow">
                    <%-- Authorization failure card with recovery links --%>
                    <section class="card">
                        <span class="badge badge-danger">HTTP 403</span>
                        <h1 style="margin-top: 10px;">Access Forbidden</h1>
                        <p class="page-subtitle" style="margin: 10px 0 18px;">
                            You are not authorized to access this resource or perform this action with your current
                            role.
                        </p>
                        <div class="form-actions">
                            <a class="btn btn-primary" href="${pageContext.request.contextPath}/home">Back to Home</a>
                            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/login">Staff Sign
                                In</a>
                        </div>
                    </section>
                </main>
                <%@ include file="/WEB-INF/views/layout/footer.jspf" %>
        </body>

        </html>