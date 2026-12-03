<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Reception Portal appointment rescheduling workflow selecting a new active doctor, date & slot | Rendered by: ReceptionRescheduleServlet (/reception/reschedule) | Uses: layout/header.jspf, layout/reception-sidebar.jspf, layout/footer.jspf, app.js ([data-confirm]) === --%>
<c:set var="activeNav" value="reception-appointments" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reception Portal | Reschedule Appointment</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/reception-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">
                    <a href="${pageContext.request.contextPath}/reception/home">Reception Portal</a> /
                    <a href="${pageContext.request.contextPath}/reception/appointment?id=${detail.appointmentId}">Appointment #<c:out value="${detail.appointmentId}" /></a> /
                    Reschedule
                </div>
                <h1>Reschedule Patient Appointment</h1>
                <p class="page-subtitle">Apply the new slot directly to this patient's appointment. The superseded slot will become RESCHEDULED and no longer active.</p>
            </div>
            <div class="table-actions">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/appointment?id=${detail.appointmentId}">Back to Detail</a>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/home">Dashboard</a>
            </div>
        </div>

        <%-- Display validation or reschedule conflict error alerts --%>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>
        <c:if test="${not empty slotError}">
            <div class="alert alert-error" role="alert"><c:out value="${slotError}" /></div>
        </c:if>

        <%-- Original appointment summary card --%>
        <section class="card">
            <div class="card-header">
                <h2>Current Patient &amp; Appointment</h2>
                <%-- Map original appointment status to badge color --%>
                <c:set var="origBadge" value="badge-neutral" />
                <c:if test="${detail.status eq 'BOOKED'}"><c:set var="origBadge" value="badge-success" /></c:if>
                <c:if test="${detail.status eq 'RECEPTION_ACTION_REQUIRED'}"><c:set var="origBadge" value="badge-warning" /></c:if>
                <c:if test="${detail.status eq 'RESCHEDULED'}"><c:set var="origBadge" value="badge-info" /></c:if>
                <c:if test="${detail.status eq 'CANCELLED'}"><c:set var="origBadge" value="badge-danger" /></c:if>
                <span class="badge ${origBadge}"><c:out value="${detail.status}" /></span>
            </div>
            <dl class="detail-list">
                <div class="detail-item">
                    <dt>Patient</dt>
                    <dd><c:out value="${detail.patientName}" /></dd>
                </div>
                <div class="detail-item">
                    <dt>Phone / Email</dt>
                    <dd>
                        <c:out value="${not empty detail.patientPhone ? detail.patientPhone : 'No phone'}" />
                        <c:if test="${not empty detail.patientEmail}"> &middot; <c:out value="${detail.patientEmail}" /></c:if>
                    </dd>
                </div>
                <div class="detail-item">
                    <dt>Original Doctor</dt>
                    <dd><c:out value="${detail.doctorName}" /> (<c:out value="${detail.specialty}" />)</dd>
                </div>
                <div class="detail-item">
                    <dt>Original Time</dt>
                    <dd>
                        <c:out value="${fn:substring(detail.startTime, 0, 10)}" /> &middot;
                        <c:out value="${fn:substring(detail.startTime, 11, 16)}" /> &ndash;
                        <c:out value="${fn:substring(detail.endTime, 11, 16)}" />
                    </dd>
                </div>
            </dl>
        </section>

        <%-- Suppress rescheduling UI when appointment is past, CANCELLED, or already RESCHEDULED --%>
        <c:choose>
            <c:when test="${not reschedulable}">
                <section class="card">
                    <div class="alert alert-warning" role="status">
                        <c:choose>
                            <c:when test="${passed}">
                                This appointment has already passed and cannot be rescheduled.
                            </c:when>
                            <c:otherwise>
                                This appointment is currently <strong><c:out value="${detail.status}" /></strong> and cannot be rescheduled.
                            </c:otherwise>
                        </c:choose>
                        <%-- Link directly to the replacement appointment if already rescheduled --%>
                        <c:if test="${not empty detail.rescheduledToId}">
                            See <a href="${pageContext.request.contextPath}/reception/appointment?id=${detail.rescheduledToId}">Replacement Appointment #<c:out value="${detail.rescheduledToId}" /></a>.
                        </c:if>
                    </div>
                </section>
            </c:when>
            <%-- Active rescheduling steps when appointment is eligible --%>
            <c:otherwise>
                <%-- Step 1: GET target specialty, active doctor, and date selector --%>
                <section class="card">
                    <div class="card-header">
                        <h2>Step 1 &mdash; Choose Target Doctor &amp; Date</h2>
                        <span class="badge badge-teal">Africa/Tunis</span>
                    </div>
                    <form class="form-inline" method="get" action="${pageContext.request.contextPath}/reception/reschedule">
                        <input type="hidden" name="id" value="${detail.appointmentId}">
                        <div class="field">
                            <label for="reschSpecialtyId">Specialty</label>
                            <select id="reschSpecialtyId" name="specialtyId">
                                <option value="">All Specialties</option>
                                <c:forEach var="spec" items="${specialties}">
                                    <option value="${spec.id}" ${specialtyId == spec.id ? 'selected' : ''}>
                                        <c:out value="${spec.name}" />
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="reschDoctorId">Target Doctor</label>
                            <select id="reschDoctorId" name="doctorId" required>
                                <option value="">Select active doctor</option>
                                <c:forEach var="doc" items="${doctors}">
                                    <option value="${doc.id}" ${doctorId == doc.id ? 'selected' : ''}>
                                        <c:out value="${doc.fullName}" /> (<c:out value="${doc.specialty}" /> &middot; <c:out value="${doc.consultationMinutes}" />m)
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="reschDate">Date</label>
                            <input id="reschDate" name="date" type="date" value="${date}" required>
                        </div>
                        <button class="btn btn-secondary" type="submit">Load Slots</button>
                    </form>

                    <%-- Quick 14-day navigation tabs preserving appointment id, specialty, and target doctor --%>
                    <div class="day-tabs" role="navigation" aria-label="Upcoming dates">
                        <c:forEach var="tab" items="${dayTabs}">
                            <a class="day-tab ${tab.selected ? 'is-active' : ''}"
                               href="${pageContext.request.contextPath}/reception/reschedule?id=${detail.appointmentId}&amp;date=${tab.iso}<c:if test='${not empty specialtyId}'>&amp;specialtyId=${specialtyId}</c:if><c:if test='${not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">
                                <span class="day-tab-week"><c:out value="${tab.weekday}" /></span>
                                <span class="day-tab-num"><c:out value="${tab.dayNumber}" /></span>
                                <span class="day-tab-week"><c:out value="${tab.monthShort}" /></span>
                            </a>
                        </c:forEach>
                    </div>
                </section>

                <%-- Two-column split: Step 2 slot board (left) and Step 3 confirmation summary (right) --%>
                <div class="split-layout">
                    <section class="card">
                        <h2>Step 2 &mdash; Pick Open Replacement Slot</h2>
                        <c:choose>
                            <c:when test="${not empty slotBoard}">
                                <%-- Pre-scan slotBoard for Morning and Afternoon slots --%>
                                <c:set var="hasMorning" value="false" />
                                <c:set var="hasAfternoon" value="false" />
                                <c:forEach var="s" items="${slotBoard}">
                                    <c:if test="${fn:substring(s.startTime, 11, 13) lt '12'}"><c:set var="hasMorning" value="true" /></c:if>
                                    <c:if test="${fn:substring(s.startTime, 11, 13) ge '12'}"><c:set var="hasAfternoon" value="true" /></c:if>
                                </c:forEach>
                                <%-- Morning replacement slots (< 12:00) --%>
                                <c:if test="${hasMorning}">
                                    <div class="slot-section">
                                        <div class="slot-section-title"><span>Morning</span></div>
                                        <div class="slot-board">
                                            <c:forEach var="slot" items="${slotBoard}">
                                                <c:if test="${fn:substring(slot.startTime, 11, 13) lt '12'}">
                                                    <c:choose>
                                                        <c:when test="${slot.available}">
                                                            <a class="slot-chip ${selectedStart eq slot.startTime ? 'slot-chip--selected' : ''}"
                                                               href="${pageContext.request.contextPath}/reception/reschedule?id=${detail.appointmentId}&amp;doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}<c:if test='${not empty specialtyId}'>&amp;specialtyId=${specialtyId}</c:if>">
                                                                <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                                <span class="slot-chip-state">${selectedStart eq slot.startTime ? 'Selected' : 'Available'}</span>
                                                            </a>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <span class="slot-chip slot-chip--disabled" aria-disabled="true">
                                                                <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                                <span class="slot-chip-state"><c:out value="${slot.statusLabel}" /></span>
                                                            </span>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </c:if>
                                            </c:forEach>
                                        </div>
                                    </div>
                                </c:if>
                                <%-- Afternoon replacement slots (>= 12:00) --%>
                                <c:if test="${hasAfternoon}">
                                    <div class="slot-section">
                                        <div class="slot-section-title"><span>Afternoon</span></div>
                                        <div class="slot-board">
                                            <c:forEach var="slot" items="${slotBoard}">
                                                <c:if test="${fn:substring(slot.startTime, 11, 13) ge '12'}">
                                                    <c:choose>
                                                        <c:when test="${slot.available}">
                                                            <a class="slot-chip ${selectedStart eq slot.startTime ? 'slot-chip--selected' : ''}"
                                                               href="${pageContext.request.contextPath}/reception/reschedule?id=${detail.appointmentId}&amp;doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}<c:if test='${not empty specialtyId}'>&amp;specialtyId=${specialtyId}</c:if>">
                                                                <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                                <span class="slot-chip-state">${selectedStart eq slot.startTime ? 'Selected' : 'Available'}</span>
                                                            </a>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <span class="slot-chip slot-chip--disabled" aria-disabled="true">
                                                                <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                                <span class="slot-chip-state"><c:out value="${slot.statusLabel}" /></span>
                                                            </span>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </c:if>
                                            </c:forEach>
                                        </div>
                                    </div>
                                </c:if>
                            </c:when>
                            <c:otherwise>
                                <div class="empty-state">
                                    <p>No consultation slots published for the chosen doctor on <c:out value="${date}" />.</p>
                                </div>
                            </c:otherwise>
                        </c:choose>
                        <%-- Show slot selection validation error if submitted without a selected startTime --%>
                        <c:if test="${not empty errors.startTime}">
                            <p class="field-error" role="alert"><c:out value="${errors.startTime}" /></p>
                        </c:if>
                    </section>

                    <%-- Sticky Step 3 confirmation panel --%>
                    <aside class="card sticky-summary">
                        <h2>Step 3 &mdash; Confirm Reschedule</h2>
                        <%-- CSRF-protected POST reschedule form guarded by app.js confirmation dialog --%>
                        <form class="form-stack" method="post" action="${pageContext.request.contextPath}/reception/reschedule"
                              data-confirm="Confirm rescheduling this patient to the newly chosen slot? Appointment #${detail.appointmentId} will become RESCHEDULED and the new slot will become BOOKED.">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <input type="hidden" name="appointmentId" value="${detail.appointmentId}">
                            <c:if test="${not empty specialtyId}"><input type="hidden" name="specialtyId" value="${specialtyId}"></c:if>
                            <input type="hidden" name="doctorId" value="${doctorId}">
                            <input type="hidden" name="date" value="${date}">
                            <input type="hidden" name="startTime" value="${selectedStart}">

                            <dl class="detail-list" style="grid-template-columns:1fr;">
                                <div class="detail-item">
                                    <dt>Patient</dt>
                                    <dd><c:out value="${detail.patientName}" /></dd>
                                </div>
                                <div class="detail-item">
                                    <dt>New Doctor</dt>
                                    <dd>
                                        <c:choose>
                                            <c:when test="${not empty selectedDoctor}"><c:out value="${selectedDoctor.fullName}" /></c:when>
                                            <c:otherwise><span class="field-hint">Choose an active doctor</span></c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                                <div class="detail-item">
                                    <dt>New Date &amp; Time</dt>
                                    <dd>
                                        <c:choose>
                                            <c:when test="${not empty selectedSlot}">
                                                <c:out value="${date}" /> &middot;
                                                <c:out value="${fn:substring(selectedSlot.startTime, 11, 16)}" /> &ndash;
                                                <c:out value="${fn:substring(selectedSlot.endTime, 11, 16)}" />
                                            </c:when>
                                            <c:when test="${not empty selectedStart}">
                                                <c:out value="${date}" /> &middot; <c:out value="${fn:substring(selectedStart, 11, 16)}" />
                                            </c:when>
                                            <c:otherwise><span class="field-hint">Select an open slot on the left</span></c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                            </dl>

                            <button class="btn btn-primary btn-block" type="submit">Confirm Reschedule</button>
                        </form>
                    </aside>
                </div>
            </c:otherwise>
        </c:choose>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
