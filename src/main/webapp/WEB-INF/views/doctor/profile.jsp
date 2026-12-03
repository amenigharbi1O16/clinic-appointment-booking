<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Read-only Doctor Portal profile showing clinical specialty, duration & account status | Rendered by: DoctorOwnProfileServlet (/doctor/profile) | Uses: layout/header.jspf, layout/doctor-sidebar.jspf, layout/footer.jspf === --%>
<c:set var="activeNav" value="doctor-profile" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Doctor Portal | Profile</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/doctor-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div class="doctor-card-head">
                <span class="avatar avatar--lg" aria-hidden="true">
                    <c:out value="${not empty profile ? fn:substring(fn:replace(profile.fullName, 'Dr. ', ''), 0, 2) : 'DR'}" />
                </span>
                <div>
                    <div class="breadcrumb">Doctor Portal / Profile</div>
                    <h1><c:out value="${not empty profile ? profile.fullName : sessionScope.fullName}" /></h1>
                    <p class="page-subtitle">Review your clinical directory details and portal configuration.</p>
                </div>
            </div>
            <div class="table-actions">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/doctor/availability">Manage Availability</a>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctor/schedule">My Schedule</a>
            </div>
        </div>

        <%-- Display profile lookup error if doctor record could not be loaded --%>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <%-- Render clinical account metadata card when doctor profile is present --%>
        <c:if test="${not empty profile}">
            <section class="card">
                <div class="card-header">
                    <h2>Doctor Account Details</h2>
                    <span class="badge ${profile.active ? 'badge-success' : 'badge-neutral'}">
                        <c:out value="${profile.active ? 'ACTIVE' : 'INACTIVE'}" />
                    </span>
                </div>
                <dl class="detail-list">
                    <div class="detail-item">
                        <dt>Full Name</dt>
                        <dd><c:out value="${profile.fullName}" /></dd>
                    </div>
                    <div class="detail-item">
                        <dt>Sign-In Email</dt>
                        <dd><c:out value="${profile.email}" /></dd>
                    </div>
                    <div class="detail-item">
                        <dt>Medical Specialty</dt>
                        <dd><span class="badge badge-info"><c:out value="${profile.specialty}" /></span></dd>
                    </div>
                    <div class="detail-item">
                        <dt>Consultation Duration</dt>
                        <dd><c:out value="${profile.consultationMinutes}" /> minutes</dd>
                    </div>
                    <div class="detail-item">
                        <dt>Clinic Timezone</dt>
                        <dd>Africa/Tunis</dd>
                    </div>
                    <div class="detail-item">
                        <dt>Portal Scope</dt>
                        <dd>Own Availability, Schedule &amp; Appointments Only</dd>
                    </div>
                </dl>
                <div class="alert alert-info" style="margin-top:16px;">
                    Specialty assignments, consultation durations, and account activation status are managed by Reception Staff.
                </div>
            </section>
        </c:if>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
