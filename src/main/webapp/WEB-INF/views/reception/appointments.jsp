<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Clinic-wide Reception appointments console with multi-criteria search & past-visit reschedule suppression | Rendered by: ReceptionAppointmentsServlet (/reception/appointments) | Uses: layout/header.jspf, layout/reception-sidebar.jspf, layout/footer.jspf, /reception/appointment, /reception/reschedule === --%>
<c:set var="activeNav" value="reception-appointments" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reception Portal | Appointments</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/reception-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">Reception Portal / Appointments</div>
                <h1>Clinic Appointments</h1>
                <p class="page-subtitle">Filter clinic-wide appointments by doctor, date, time window, lifecycle status, or patient contact.</p>
            </div>
            <a class="btn btn-primary" href="${pageContext.request.contextPath}/reception/book">Book for Patient</a>
        </div>

        <%-- Flash success message or filter error banner --%>
        <c:if test="${not empty message}">
            <div class="alert alert-success" role="status"><c:out value="${message}" /></div>
        </c:if>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <%-- Multi-field GET search/filter bar (doctor, date, time-of-day, status, patient query, conflicts-only) --%>
        <section class="card">
            <form class="form-grid" method="get" action="${pageContext.request.contextPath}/reception/appointments">
                <div class="field">
                    <label for="recApptDoctor">Doctor</label>
                    <select id="recApptDoctor" name="doctorId">
                        <option value="">All Doctors</option>
                        <%-- Populate all clinic doctors for cross-doctor filtering --%>
                        <c:forEach var="doc" items="${doctors}">
                            <option value="${doc.doctorId}" ${selectedDoctorId == doc.doctorId ? 'selected' : ''}>
                                <c:out value="${doc.fullName}" /> &mdash; <c:out value="${doc.specialty}" />
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="field">
                    <label for="recApptDate">Date</label>
                    <input id="recApptDate" name="date" type="date" value="${selectedDate}">
                </div>
                <div class="field">
                    <label for="recTimeFilter">Time of Day</label>
                    <select id="recTimeFilter" name="timeFilter">
                        <option value="" ${empty timeFilter ? 'selected' : ''}>All Hours</option>
                        <option value="morning" ${timeFilter eq 'morning' ? 'selected' : ''}>Morning (Before 12:00)</option>
                        <option value="afternoon" ${timeFilter eq 'afternoon' ? 'selected' : ''}>Afternoon (12:00+)</option>
                    </select>
                </div>
                <div class="field">
                    <label for="recApptStatus">Status</label>
                    <select id="recApptStatus" name="status">
                        <option value="" ${empty selectedStatus ? 'selected' : ''}>All Statuses</option>
                        <option value="BOOKED" ${selectedStatus eq 'BOOKED' ? 'selected' : ''}>BOOKED</option>
                        <option value="RECEPTION_ACTION_REQUIRED" ${selectedStatus eq 'RECEPTION_ACTION_REQUIRED' ? 'selected' : ''}>RECEPTION_ACTION_REQUIRED</option>
                        <option value="RESCHEDULED" ${selectedStatus eq 'RESCHEDULED' ? 'selected' : ''}>RESCHEDULED</option>
                        <option value="CANCELLED" ${selectedStatus eq 'CANCELLED' ? 'selected' : ''}>CANCELLED</option>
                    </select>
                </div>
                <div class="field">
                    <label for="recSearch">Search Patient</label>
                    <input id="recSearch" name="q" type="text" maxlength="100"
                           placeholder="Name, phone, or email" value="<c:out value='${searchQuery}' />">
                </div>
                <div class="field" style="justify-content:flex-end;">
                    <label class="checkbox-row" for="followUpOnly">
                        <input id="followUpOnly" name="followUpOnly" type="checkbox" value="true" ${followUpOnly ? 'checked' : ''}>
                        <span>Conflicts / Action Required only</span>
                    </label>
                </div>
                <div class="form-actions" style="grid-column: 1 / -1;">
                    <button class="btn btn-primary" type="submit">Apply Filters</button>
                    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/appointments">Reset Filters</a>
                </div>
            </form>
        </section>

        <%-- Clinic-wide matching appointments table --%>
        <section class="card">
            <div class="card-header">
                <h2>Matching Appointments</h2>
                <span class="badge badge-neutral"><c:out value="${fn:length(appointments)}" /> appointment(s)</span>
            </div>
            <%-- Render matching rows or empty-filter message --%>
            <c:choose>
                <c:when test="${not empty appointments}">
                    <div class="table-wrap">
                        <table>
                            <thead>
                            <tr>
                                <th>Date &amp; Time</th>
                                <th>Doctor</th>
                                <th>Patient</th>
                                <th>Contact</th>
                                <th>Status</th>
                                <th>Actions</th>
                            </tr>
                            </thead>
                            <tbody>
                            <%-- Iterate over filtered appointments across the clinic --%>
                            <c:forEach var="entry" items="${appointments}">
                                <tr>
                                    <td>
                                        <strong><c:out value="${fn:substring(entry.startTime, 0, 10)}" /></strong><br>
                                        <span class="field-hint">
                                            <c:out value="${fn:substring(entry.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(entry.endTime, 11, 16)}" />
                                        </span>
                                    </td>
                                    <td><c:out value="${entry.doctorName}" /></td>
                                    <td><c:out value="${entry.patientName}" /></td>
                                    <td>
                                        <c:if test="${not empty entry.patientPhone}"><c:out value="${entry.patientPhone}" /><br></c:if>
                                        <c:if test="${not empty entry.patientEmail}"><span class="field-hint"><c:out value="${entry.patientEmail}" /></span></c:if>
                                        <c:if test="${empty entry.patientPhone and empty entry.patientEmail}"><span class="field-hint">Not provided</span></c:if>
                                    </td>
                                    <td>
                                        <%-- Map appointment lifecycle status to semantic badge color --%>
                                        <c:set var="recBadge" value="badge-neutral" />
                                        <c:if test="${entry.status eq 'BOOKED'}"><c:set var="recBadge" value="badge-success" /></c:if>
                                        <c:if test="${entry.status eq 'RECEPTION_ACTION_REQUIRED'}"><c:set var="recBadge" value="badge-warning" /></c:if>
                                        <c:if test="${entry.status eq 'RESCHEDULED'}"><c:set var="recBadge" value="badge-info" /></c:if>
                                        <c:if test="${entry.status eq 'CANCELLED'}"><c:set var="recBadge" value="badge-danger" /></c:if>
                                        <span class="badge ${recBadge}"><c:out value="${entry.status}" /></span>
                                    </td>
                                    <td>
                                        <div class="table-actions">
                                            <a class="btn btn-secondary btn-sm"
                                               href="${pageContext.request.contextPath}/reception/appointment?id=${entry.appointmentId}">View Details</a>
                                            <%-- Suppress Reschedule button on past, CANCELLED, or already RESCHEDULED rows via server-computed map --%>
                                            <c:if test="${reschedulableById[entry.appointmentId]}">
                                                <a class="btn btn-primary btn-sm"
                                                   href="${pageContext.request.contextPath}/reception/reschedule?id=${entry.appointmentId}">Reschedule</a>
                                            </c:if>
                                        </div>
                                    </td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="empty-state">
                        <p>No appointments matched your filters.</p>
                        <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/reception/appointments">Show All</a>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
