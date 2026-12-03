<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Reception Portal operations dashboard displaying clinic KPIs, availability conflict follow-up queue & today's active visits | Rendered by: ReceptionHomeServlet (/reception/home) | Uses: layout/header.jspf, layout/reception-sidebar.jspf, layout/footer.jspf, app.js ([data-confirm]) === --%>
<c:set var="activeNav" value="reception-home" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reception Portal | Dashboard</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/reception-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">Reception Portal / Operations Overview</div>
                <h1>Reception Desk Dashboard</h1>
                <p class="page-subtitle">Monitor active clinic consultations, handle walk-in bookings, and resolve availability conflicts.</p>
            </div>
            <div class="table-actions">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/reception/book">Book for Patient</a>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/appointments">All Appointments</a>
            </div>
        </div>

        <%-- Display flash confirmation message after cancellation/reschedule PRG redirects --%>
        <c:if test="${not empty message}">
            <div class="alert alert-success" role="status"><c:out value="${message}" /></div>
        </c:if>

        <%-- Clinic-wide operations KPI summary grid --%>
        <section class="stats-grid" aria-label="Clinic operations summary">
            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Today's Booked</span>
                    <span class="stat-icon" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${stats.todayAppointmentsCount}" /></div>
                <div class="stat-meta">Confirmed visits on <c:out value="${todayDate}" /></div>
            </div>

            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Upcoming Booked</span>
                    <span class="stat-icon stat-icon--teal" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${stats.upcomingAppointmentsCount}" /></div>
                <div class="stat-meta">Across <c:out value="${stats.activeDoctorsCount}" /> active doctors</div>
            </div>

            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Action Required</span>
                    <span class="stat-icon" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><path d="M12 9v4M12 17h.01"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${stats.followUpsCount}" /></div>
                <div class="stat-meta"><c:out value="${stats.cancelledAppointmentsCount}" /> cancelled &middot; <c:out value="${stats.rescheduledAppointmentsCount}" /> rescheduled</div>
            </div>

            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Registered Staff</span>
                    <span class="stat-icon stat-icon--teal" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${registeredStaffCount}" /></div>
                <div class="stat-meta"><c:out value="${stats.activeDoctorsCount}" /> active doctor accounts</div>
            </div>
        </section>

        <%-- RECEPTION_ACTION_REQUIRED conflict queue resulting from doctor availability changes or deactivations --%>
        <section class="card">
            <div class="card-header">
                <div>
                    <h2>Conflicts Requiring Reception Action</h2>
                    <p class="field-hint">Doctor availability no longer covers these appointments, including periods the doctor removed. Contact each patient. If they do not answer, leave the follow-up open; record a cancellation only when the patient explicitly asks to cancel.</p>
                </div>
                <span class="badge ${not empty followUps ? 'badge-warning' : 'badge-success'}">
                    <c:out value="${fn:length(followUps)}" /> conflict(s)
                </span>
            </div>
            <%-- Render pending follow-up conflict table or clear-queue confirmation --%>
            <c:choose>
                <c:when test="${not empty followUps}">
                    <div class="table-wrap">
                        <table>
                            <thead>
                            <tr>
                                <th>Appointment code</th>
                                <th>Original Time</th>
                                <th>Doctor</th>
                                <th>Patient &amp; Contact</th>
                                <th>Status</th>
                                <th>Actions</th>
                            </tr>
                            </thead>
                            <tbody>
                            <%-- Iterate over conflicted visits awaiting patient callback and reschedule/cancel resolution --%>
                            <c:forEach var="fu" items="${followUps}">
                                <tr>
                                    <td><strong><c:out value="${fu.code}" /></strong></td>
                                    <td>
                                        <strong><c:out value="${fn:substring(fu.startTime, 0, 10)}" /></strong><br>
                                        <span class="field-hint"><c:out value="${fn:substring(fu.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(fu.endTime, 11, 16)}" /></span>
                                    </td>
                                    <td>
                                        <c:out value="${fu.doctorName}" /><br>
                                        <span class="field-hint"><c:out value="${fu.specialty}" /></span>
                                        <%-- Badge inactive doctors so Reception knows to reschedule with another specialist --%>
                                        <c:if test="${not fu.doctorActive}">
                                            <span class="badge badge-neutral">Inactive</span>
                                        </c:if>
                                    </td>
                                    <td>
                                        <strong><c:out value="${fu.patientName}" /></strong><br>
                                        <c:if test="${not empty fu.patientPhone}"><span class="field-hint"><c:out value="${fu.patientPhone}" /></span><br></c:if>
                                        <c:if test="${not empty fu.patientEmail}"><span class="field-hint"><c:out value="${fu.patientEmail}" /></span></c:if>
                                    </td>
                                    <td><span class="badge badge-warning">RECEPTION_ACTION_REQUIRED</span></td>
                                    <td>
                                        <div class="table-actions">
                                            <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/reception/reschedule?id=${fu.appointmentId}">Reschedule</a>
                                            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/reception/appointment?id=${fu.appointmentId}">Details</a>
                                            <%-- CSRF-protected cancellation form guarded by app.js confirmation modal --%>
                                            <form method="post" action="${pageContext.request.contextPath}/reception/cancel"
                                                  data-confirm="Did the patient explicitly ask to cancel? Confirming permanently cancels this appointment.">
                                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                                <input type="hidden" name="code" value="${fu.code}">
                                                <button class="btn btn-danger btn-sm" type="submit">Cancel</button>
                                            </form>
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
                        <p>All upcoming BOOKED appointments match current doctor availability. No conflicts require action.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>

        <%-- Today's active BOOKED consultations across all clinic doctors --%>
        <section class="card">
            <div class="card-header">
                <h2>Today's Active Appointments (<c:out value="${todayDate}" />)</h2>
                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/reception/appointments?date=${todayDate}&amp;status=BOOKED">Open Filtered List</a>
            </div>
            <%-- Render today's active visits table or prompt to book a walk-in patient --%>
            <c:choose>
                <c:when test="${not empty todayAppointments}">
                    <div class="table-wrap">
                        <table>
                            <thead>
                            <tr>
                                <th>Time</th>
                                <th>Doctor</th>
                                <th>Patient</th>
                                <th>Phone / Contact</th>
                                <th>Status</th>
                                <th>Actions</th>
                            </tr>
                            </thead>
                            <tbody>
                            <%-- Iterate over today's clinic-wide BOOKED appointments --%>
                            <c:forEach var="entry" items="${todayAppointments}">
                                <tr>
                                    <td><strong><c:out value="${fn:substring(entry.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(entry.endTime, 11, 16)}" /></strong></td>
                                    <td><c:out value="${entry.doctorName}" /></td>
                                    <td><c:out value="${entry.patientName}" /></td>
                                    <td>
                                        <c:if test="${not empty entry.patientPhone}"><c:out value="${entry.patientPhone}" /><br></c:if>
                                        <c:if test="${not empty entry.patientEmail}"><span class="field-hint"><c:out value="${entry.patientEmail}" /></span></c:if>
                                        <c:if test="${empty entry.patientPhone and empty entry.patientEmail}"><span class="field-hint">Not provided</span></c:if>
                                    </td>
                                    <td><span class="badge badge-success"><c:out value="${entry.status}" /></span></td>
                                    <td>
                                        <div class="table-actions">
                                            <a class="btn btn-secondary btn-sm"
                                               href="${pageContext.request.contextPath}/reception/appointment?id=${entry.appointmentId}">View Details</a>
                                            <a class="btn btn-secondary btn-sm"
                                               href="${pageContext.request.contextPath}/reception/schedule?doctorId=${entry.doctorId}&amp;date=${todayDate}">Schedule</a>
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
                        <p>No active BOOKED consultations for <c:out value="${todayDate}" />.</p>
                        <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/reception/book">Book for Patient</a>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
