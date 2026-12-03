<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: PRG booking confirmation receipt displaying appointment details & 20-char cancellation code | Rendered by: BookingDoneServlet (/book/done) | Uses: layout/header.jspf, layout/footer.jspf, app.js ([data-copy-code], [data-print-receipt]) === --%>
<c:set var="activeNav" value="slots" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Appointment Confirmed</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container page-container--narrow">
    <%-- Printable confirmation receipt card --%>
    <section class="card">
        <div class="card-header">
            <div style="display:flex; align-items:center; gap:12px;">
                <span class="stat-icon" style="width:42px; height:42px; background:var(--success-bg); color:var(--success-text);" aria-hidden="true">
                    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M20 6L9 17l-5-5"/></svg>
                </span>
                <div>
                    <h1 style="margin:0;">Appointment confirmed</h1>
                    <p class="page-subtitle" style="margin:2px 0 0;">Your consultation slot has been reserved.</p>
                </div>
            </div>
            <span class="badge badge-success">BOOKED</span>
        </div>

        <%-- Confirmed consultation summary fields --%>
        <dl class="detail-list">
            <div class="detail-item">
                <dt>Doctor</dt>
                <dd><c:out value="${confirmation.doctorName}" /></dd>
            </div>
            <%-- Include specialty badge when doctor metadata was resolved --%>
            <c:if test="${not empty confirmedDoctor}">
                <div class="detail-item">
                    <dt>Specialty</dt>
                    <dd><span class="badge badge-info"><c:out value="${confirmedDoctor.specialty}" /></span></dd>
                </div>
            </c:if>
            <div class="detail-item">
                <dt>Date</dt>
                <dd><c:out value="${fn:substring(confirmation.startTime, 0, 10)}" /></dd>
            </div>
            <div class="detail-item">
                <dt>Time</dt>
                <dd>
                    <c:out value="${fn:substring(confirmation.startTime, 11, 16)}" /> &ndash;
                    <c:out value="${fn:substring(confirmation.endTime, 11, 16)}" /> (Africa/Tunis)
                </dd>
            </div>
            <div class="detail-item">
                <dt>Patient name</dt>
                <dd><c:out value="${confirmation.patientName}" /></dd>
            </div>
        </dl>

        <%-- Highlighted bearer cancellation code with clipboard copy helper --%>
        <div class="code-card">
            <h2 style="margin:0 0 6px; font-size:1.05rem;">Your cancellation code</h2>
            <p class="muted-desc">Keep this code. You will need it if you want to cancel this appointment (up to 1 hour before start).</p>
            <div class="code-box-row">
                <div class="code-box"><c:out value="${confirmation.code}" /></div>
                <button type="button" class="btn btn-secondary btn-sm no-print" data-copy-code="<c:out value='${confirmation.code}' />">Copy Code</button>
            </div>
        </div>

        <%-- Receipt print and next-step navigation links (hidden on print) --%>
        <div class="form-actions no-print" style="margin-top:20px;">
            <button type="button" class="btn btn-primary" data-print-receipt="true">Print appointment</button>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/slots">Book another appointment</a>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/home">Back to Home</a>
            <%-- Provide direct shortcut back to Reception list when booked by signed-in Reception staff --%>
            <c:if test="${sessionScope.role eq 'RECEPTION'}">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/appointments">Reception Appointments</a>
            </c:if>
        </div>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
