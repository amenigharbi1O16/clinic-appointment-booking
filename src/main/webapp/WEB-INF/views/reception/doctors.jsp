<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Reception Portal doctors directory & today's live coverage cards (windows, booked count, open slots) | Rendered by: ReceptionDoctorsServlet (/reception/doctors) | Uses: layout/header.jspf, layout/reception-sidebar.jspf, layout/footer.jspf, /reception/schedule, /reception/availability, /reception/book === --%>
<c:set var="activeNav" value="reception-doctors" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reception Portal | Doctors Directory</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/reception-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">Reception Portal / Doctors</div>
                <h1>Clinic Doctors &amp; Today's Coverage</h1>
                <p class="page-subtitle">Real-time overview of doctor availability windows, booked consultations, and open slots on <c:out value="${todayDate}" />.</p>
            </div>
            <div class="table-actions">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/reception/book">Book for Patient</a>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/users?roleFilter=DOCTOR">Manage Doctor Accounts</a>
            </div>
        </div>

        <%-- Display overview loading error if present --%>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <%-- Render doctor coverage cards grid or empty-directory prompt --%>
        <c:choose>
            <c:when test="${not empty doctorOverviews}">
                <div class="cards-grid">
                    <%-- Iterate over each doctor account and today's computed slot/appointment counts --%>
                    <c:forEach var="row" items="${doctorOverviews}">
                        <c:set var="doc" value="${row.profile}" />
                        <article class="card doctor-card">
                            <div class="doctor-card-head">
                                <span class="avatar" aria-hidden="true">
                                    <c:out value="${fn:substring(fn:replace(doc.fullName, 'Dr. ', ''), 0, 2)}" />
                                </span>
                                <div>
                                    <h3><c:out value="${doc.fullName}" /></h3>
                                    <div class="field-hint"><c:out value="${doc.email}" /></div>
                                </div>
                            </div>
                            <div class="table-actions">
                                <span class="badge badge-info"><c:out value="${doc.specialty}" /></span>
                                <span class="badge badge-neutral"><c:out value="${doc.consultationMinutes}" /> min slot</span>
                                <span class="badge ${doc.active ? 'badge-success' : 'badge-neutral'}">
                                    <c:out value="${doc.active ? 'ACTIVE' : 'INACTIVE'}" />
                                </span>
                            </div>
                            <dl class="detail-list" style="grid-template-columns: repeat(3, minmax(0, 1fr));">
                                <div class="detail-item">
                                    <dt>Windows Today</dt>
                                    <dd><c:out value="${row.todayAvailabilityCount}" /></dd>
                                </div>
                                <div class="detail-item">
                                    <dt>Booked Today</dt>
                                    <dd><c:out value="${row.todayAppointmentsCount}" /></dd>
                                </div>
                                <div class="detail-item">
                                    <dt>Open Slots</dt>
                                    <dd><c:out value="${row.todayOpenSlotsCount}" /></dd>
                                </div>
                            </dl>
                            <div class="table-actions">
                                <a class="btn btn-secondary btn-sm"
                                   href="${pageContext.request.contextPath}/reception/schedule?doctorId=${doc.doctorId}&amp;date=${todayDate}">View Schedule</a>
                                <a class="btn btn-secondary btn-sm"
                                   href="${pageContext.request.contextPath}/reception/availability?doctorId=${doc.doctorId}&amp;date=${todayDate}">Availability</a>
                                <%-- Suppress direct desk booking button when doctor account is INACTIVE --%>
                                <c:if test="${doc.active}">
                                    <a class="btn btn-primary btn-sm"
                                       href="${pageContext.request.contextPath}/reception/book?doctorId=${doc.doctorId}">Book for Patient</a>
                                </c:if>
                            </div>
                        </article>
                    </c:forEach>
                </div>
            </c:when>
            <c:otherwise>
                <div class="card empty-state">
                    <p>No doctor accounts found.</p>
                    <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/reception/users">Create Doctor Account</a>
                </div>
            </c:otherwise>
        </c:choose>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
