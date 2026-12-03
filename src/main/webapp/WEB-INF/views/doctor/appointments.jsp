<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Doctor Portal own-appointments table with date & status filters | Rendered by: DoctorAppointmentsServlet (/doctor/appointments) | Uses: layout/header.jspf, layout/doctor-sidebar.jspf, layout/footer.jspf, /doctor/appointment === --%>
<c:set var="activeNav" value="doctor-appointments" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Doctor Portal | Appointments</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/doctor-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">Doctor Portal / Appointments</div>
                <h1>My Appointments</h1>
                <p class="page-subtitle">Filter consultations assigned to your account by date and lifecycle status.</p>
            </div>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctor/dashboard">Back to Dashboard</a>
        </div>

        <%-- Show invalid filter or service error alert --%>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <%-- GET filter form for date and appointment lifecycle status --%>
        <section class="card">
            <form class="form-inline" method="get" action="${pageContext.request.contextPath}/doctor/appointments">
                <div class="field">
                    <label for="apptDate">Date</label>
                    <input id="apptDate" name="date" type="date" value="${selectedDate}">
                </div>
                <div class="field">
                    <label for="apptStatus">Status</label>
                    <select id="apptStatus" name="status">
                        <option value="" ${empty selectedStatus ? 'selected' : ''}>All Statuses</option>
                        <option value="BOOKED" ${selectedStatus eq 'BOOKED' ? 'selected' : ''}>BOOKED</option>
                        <option value="RECEPTION_ACTION_REQUIRED" ${selectedStatus eq 'RECEPTION_ACTION_REQUIRED' ? 'selected' : ''}>RECEPTION_ACTION_REQUIRED</option>
                        <option value="RESCHEDULED" ${selectedStatus eq 'RESCHEDULED' ? 'selected' : ''}>RESCHEDULED</option>
                        <option value="CANCELLED" ${selectedStatus eq 'CANCELLED' ? 'selected' : ''}>CANCELLED</option>
                    </select>
                </div>
                <button class="btn btn-primary" type="submit">Apply Filters</button>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctor/appointments">Reset</a>
            </form>
        </section>

        <%-- Own-doctor consultation table (strictly scoped by DoctorAppointmentsServlet / AppointmentService) --%>
        <section class="card">
            <div class="card-header">
                <h2>Consultations</h2>
                <span class="badge badge-neutral"><c:out value="${fn:length(appointments)}" /> record(s)</span>
            </div>
            <%-- Render matching appointments table or empty-filter message --%>
            <c:choose>
                <c:when test="${not empty appointments}">
                    <div class="table-wrap">
                        <table>
                            <thead>
                            <tr>
                                <th>Date</th>
                                <th>Time</th>
                                <th>Patient</th>
                                <th>Contact</th>
                                <th>Status</th>
                                <th>Action</th>
                            </tr>
                            </thead>
                            <tbody>
                            <%-- Iterate over each consultation assigned to the signed-in doctor --%>
                            <c:forEach var="entry" items="${appointments}">
                                <tr>
                                    <td><c:out value="${fn:substring(entry.startTime, 0, 10)}" /></td>
                                    <td><strong><c:out value="${fn:substring(entry.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(entry.endTime, 11, 16)}" /></strong></td>
                                    <td><c:out value="${entry.patientName}" /></td>
                                    <td>
                                        <%-- Display available phone/email contact details or fallback label --%>
                                        <c:if test="${not empty entry.patientPhone}"><c:out value="${entry.patientPhone}" /><br></c:if>
                                        <c:if test="${not empty entry.patientEmail}"><span class="field-hint"><c:out value="${entry.patientEmail}" /></span></c:if>
                                        <c:if test="${empty entry.patientPhone and empty entry.patientEmail}"><span class="field-hint">Not provided</span></c:if>
                                    </td>
                                    <td>
                                        <%-- Map appointment status to badge color --%>
                                        <c:set var="statusBadgeClass" value="badge-neutral" />
                                        <c:if test="${entry.status eq 'BOOKED'}"><c:set var="statusBadgeClass" value="badge-success" /></c:if>
                                        <c:if test="${entry.status eq 'RECEPTION_ACTION_REQUIRED'}"><c:set var="statusBadgeClass" value="badge-warning" /></c:if>
                                        <c:if test="${entry.status eq 'RESCHEDULED'}"><c:set var="statusBadgeClass" value="badge-info" /></c:if>
                                        <c:if test="${entry.status eq 'CANCELLED'}"><c:set var="statusBadgeClass" value="badge-danger" /></c:if>
                                        <span class="badge ${statusBadgeClass}"><c:out value="${entry.status}" /></span>
                                    </td>
                                    <td>
                                        <a class="btn btn-secondary btn-sm"
                                           href="${pageContext.request.contextPath}/doctor/appointment?id=${entry.appointmentId}">View Details</a>
                                    </td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="empty-state">
                        <p>No appointments matched your current filter.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
