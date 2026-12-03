<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Public medical departments directory listing specialties and active doctor counts | Rendered by: SpecialtyListServlet | Uses: layout/header.jspf, layout/footer.jspf, /doctors === --%>
<c:set var="activeNav" value="specialties" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Specialties</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container">
    <div class="page-header">
        <div>
            <div class="breadcrumb"><a href="${pageContext.request.contextPath}/home">Home</a> / Specialties</div>
            <h1>Find Care by Specialty</h1>
            <p class="page-subtitle">Choose a medical department to see doctors accepting appointments.</p>
        </div>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctors">All Doctors</a>
    </div>

    <%-- Medical departments grid card --%>
    <section class="card">
        <div class="card-header">
            <h2>Medical Departments</h2>
            <span class="badge badge-info"><c:out value="${fn:length(specialtyCards)}" /> department(s)</span>
        </div>
        <%-- Render active specialty cards or empty directory notice --%>
        <c:choose>
            <c:when test="${not empty specialtyCards}">
                <div class="cards-grid">
                    <%-- Iterate over each specialty with active doctor count and filtered /doctors link --%>
                    <c:forEach var="specialty" items="${specialtyCards}">
                        <article class="specialty-card">
                            <div>
                                <div style="display:flex; align-items:center; justify-content:space-between; gap:8px; margin-bottom:10px;">
                                    <span class="specialty-icon" aria-hidden="true">
                                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
                                    </span>
                                    <span class="badge badge-info"><c:out value="${specialty.doctorCount}" /> doctor(s)</span>
                                </div>
                                <h2><c:out value="${specialty.name}" /></h2>
                                <p class="muted-desc"><c:out value="${specialty.description}" /></p>
                            </div>
                            <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/doctors?specialtyId=${specialty.id}">
                                View Doctors
                            </a>
                        </article>
                    </c:forEach>
                </div>
            </c:when>
            <c:otherwise>
                <div class="empty-state">
                    <p>No active specialties are currently available.</p>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
