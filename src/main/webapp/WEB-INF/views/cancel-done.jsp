<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- === MISSION: PRG cancellation completion page confirming slot release | Rendered by: CancelDoneServlet (/cancel/done) | Uses: layout/header.jspf, layout/footer.jspf, /slots, /home === --%>
<c:set var="activeNav" value="cancel" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Cancellation Complete</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container page-container--narrow">
    <%-- Confirmation status card rendered after successful PRG redirect --%>
    <section class="card">
        <div class="card-header">
            <h1>Appointment cancelled</h1>
            <span class="badge badge-danger">CANCELLED</span>
        </div>
        <div class="alert alert-success" role="status">
            Appointment cancelled successfully. <c:out value="${message}" />
        </div>
        <div class="form-actions">
            <a class="btn btn-primary" href="${pageContext.request.contextPath}/slots">Book Another Appointment</a>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/home">Back to Home</a>
        </div>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
