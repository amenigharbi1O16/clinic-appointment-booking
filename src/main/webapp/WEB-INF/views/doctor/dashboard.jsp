<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Doctor Portal overview showing KPI summary cards, conflict alerts & today's chronological timeline | Rendered by: DoctorDashboardServlet (/doctor/dashboard) | Uses: layout/header.jspf, layout/doctor-sidebar.jspf, layout/footer.jspf === --%>
<c:set var="activeNav" value="doctor-dashboard" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Doctor Portal | Dashboard</title>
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
                    <div class="breadcrumb">Doctor Portal / Overview</div>
                    <h1><c:out value="${greeting}" />, <c:out value="${not empty profile ? profile.fullName : sessionScope.fullName}" /></h1>
                    <%-- Render specialty, slot duration, and timezone metadata badges when doctor profile loaded --%>
                    <c:if test="${not empty profile}">
                        <div class="table-actions" style="margin-top:6px;">
                            <span class="badge badge-info"><c:out value="${profile.specialty}" /></span>
                            <span class="badge badge-neutral"><c:out value="${profile.consultationMinutes}" /> min consultation</span>
                            <span class="badge badge-teal"><c:out value="${todayDate}" /> &middot; Africa/Tunis</span>
                        </div>
                    </c:if>
                </div>
            </div>
            <div class="table-actions">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/doctor/availability">Manage Availability</a>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctor/schedule?date=${todayDate}">Daily Schedule</a>
            </div>
        </div>

        <%-- Show service/loading error if dashboard stats failed to load --%>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>
        <%-- Conflict alert when availability edits pushed existing BOOKED visits to RECEPTION_ACTION_REQUIRED --%>
        <c:if test="${not empty stats and stats.conflictAppointmentsCount > 0}">
            <div class="alert alert-warning" role="status">
                <strong><c:out value="${stats.conflictAppointmentsCount}" /> appointment(s) marked RECEPTION_ACTION_REQUIRED:</strong>
                because your availability changed, they are no longer shown as BOOKED and are queued for Reception to cancel or reschedule.
                <a href="${pageContext.request.contextPath}/doctor/appointments?status=RECEPTION_ACTION_REQUIRED">Inspect Affected Records</a>
            </div>
        </c:if>

        <%-- KPI summary cards: today's visits, next patient, open slots today, upcoming booked count --%>
        <section class="stats-grid" aria-label="Today at a glance">
            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Today's Appointments</span>
                    <span class="stat-icon" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${stats.todayAppointmentsCount}" /></div>
                <div class="stat-meta">Booked consultations on <c:out value="${todayDate}" /></div>
            </div>

            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Next Appointment</span>
                    <span class="stat-icon stat-icon--teal" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>
                    </span>
                </div>
                <div class="stat-value">
                    <%-- Show next booked start clock or "None" when queue is empty --%>
                    <c:choose>
                        <c:when test="${not empty stats.nextAppointment}">
                            <c:out value="${fn:substring(stats.nextAppointment.startTime, 11, 16)}" />
                        </c:when>
                        <c:otherwise>None</c:otherwise>
                    </c:choose>
                </div>
                <div class="stat-meta">
                    <%-- Show next patient name and date or empty-queue notice --%>
                    <c:choose>
                        <c:when test="${not empty stats.nextAppointment}">
                            <c:out value="${stats.nextAppointment.patientName}" /> &middot;
                            <c:out value="${fn:substring(stats.nextAppointment.startTime, 0, 10)}" />
                        </c:when>
                        <c:otherwise>No upcoming consultations queued</c:otherwise>
                    </c:choose>
                </div>
            </div>

            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Open Slots Today</span>
                    <span class="stat-icon stat-icon--teal" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${openSlotsTodayCount}" /></div>
                <div class="stat-meta"><c:out value="${stats.activeAvailabilityCount}" /> active availability periods</div>
            </div>

            <div class="stat-card">
                <div class="stat-top">
                    <span class="stat-label">Upcoming Booked</span>
                    <span class="stat-icon" aria-hidden="true">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                    </span>
                </div>
                <div class="stat-value"><c:out value="${stats.upcomingAppointmentsCount}" /></div>
                <div class="stat-meta">Future confirmed patient visits</div>
            </div>
        </section>

        <%-- Chronological daily timeline combining BOOKED visits, AVAILABLE slots, and BREAK gaps --%>
        <section class="card">
            <div class="card-header">
                <div>
                    <h2>Today's Chronological Schedule (<c:out value="${todayDate}" />)</h2>
                    <p class="field-hint">Shows booked consultations, open bookable slots, and breaks inside your availability.</p>
                </div>
                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/doctor/schedule?date=${todayDate}">Open Full Calendar</a>
            </div>

            <%-- Render timeline entries when declared availability or appointments exist today --%>
            <c:choose>
                <c:when test="${not empty timeline}">
                    <div class="timeline">
                        <%-- Iterate over chronological timeline segments (BOOKED, AVAILABLE, BREAK) --%>
                        <c:forEach var="item" items="${timeline}">
                            <c:choose>
                                <%-- Booked patient visit row with link to read-only detail view --%>
                                <c:when test="${item.kind eq 'BOOKED'}">
                                    <div class="timeline-item timeline-item--booked">
                                        <div class="timeline-time">
                                            <c:out value="${fn:substring(item.startTime, 11, 16)}" /> &ndash;
                                            <c:out value="${fn:substring(item.endTime, 11, 16)}" />
                                        </div>
                                        <div>
                                            <strong><c:out value="${item.patientName}" /></strong>
                                            <div class="field-hint">
                                                <c:out value="${item.durationMinutes}" /> min consultation
                                                <c:if test="${not empty item.patientPhone}"> &middot; <c:out value="${item.patientPhone}" /></c:if>
                                                <c:if test="${item.receptionActionRequired}"> &middot; Reception follow-up pending</c:if>
                                            </div>
                                        </div>
                                        <div class="table-actions">
                                            <span class="badge badge-info"><c:out value="${item.status}" /></span>
                                            <a class="btn btn-secondary btn-sm"
                                               href="${pageContext.request.contextPath}/doctor/appointment?id=${item.appointmentId}">View Details</a>
                                        </div>
                                    </div>
                                </c:when>
                                <%-- Open bookable slot inside active availability --%>
                                <c:when test="${item.kind eq 'AVAILABLE'}">
                                    <div class="timeline-item timeline-item--available">
                                        <div class="timeline-time">
                                            <c:out value="${fn:substring(item.startTime, 11, 16)}" /> &ndash;
                                            <c:out value="${fn:substring(item.endTime, 11, 16)}" />
                                        </div>
                                        <div>
                                            <strong><c:out value="${item.label}" /></strong>
                                            <div class="field-hint"><c:out value="${item.durationMinutes}" /> min window open for patient booking</div>
                                        </div>
                                        <span class="badge badge-teal">Available</span>
                                    </div>
                                </c:when>
                                <%-- Unbookable gap or break between availability periods --%>
                                <c:otherwise>
                                    <div class="timeline-item timeline-item--break">
                                        <div class="timeline-time">
                                            <c:out value="${fn:substring(item.startTime, 11, 16)}" /> &ndash;
                                            <c:out value="${fn:substring(item.endTime, 11, 16)}" />
                                        </div>
                                        <div>
                                            <strong><c:out value="${item.label}" /></strong>
                                            <div class="field-hint"><c:out value="${item.durationMinutes}" /> min interval</div>
                                        </div>
                                        <span class="badge badge-neutral">Break</span>
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </c:forEach>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="empty-state">
                        <p>No availability windows or consultations scheduled for <c:out value="${todayDate}" />.</p>
                        <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/doctor/availability?date=${todayDate}">Add Availability Window</a>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
