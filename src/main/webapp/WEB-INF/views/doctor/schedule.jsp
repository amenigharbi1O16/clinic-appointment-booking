<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="activeNav" value="${sessionScope.role eq 'RECEPTION' ? 'reception-schedule' : 'doctor-schedule'}" />
<c:set var="scheduleAction" value="${sessionScope.role eq 'RECEPTION' ? '/reception/schedule' : '/doctor/schedule'}" />
<c:set var="detailPath" value="${sessionScope.role eq 'RECEPTION' ? '/reception/appointment' : '/doctor/appointment'}" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Portal | Daily Schedule</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <c:choose>
        <c:when test="${sessionScope.role eq 'RECEPTION'}">
            <%@ include file="/WEB-INF/views/layout/reception-sidebar.jspf" %>
        </c:when>
        <c:otherwise>
            <%@ include file="/WEB-INF/views/layout/doctor-sidebar.jspf" %>
        </c:otherwise>
    </c:choose>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">
                    <c:choose>
                        <c:when test="${sessionScope.role eq 'RECEPTION'}">Reception Portal / Schedules</c:when>
                        <c:otherwise>Doctor Portal / My Schedule</c:otherwise>
                    </c:choose>
                </div>
                <h1>Daily Schedule</h1>
                <p class="page-subtitle">Review appointments, open consultation slots, and scheduled breaks for <c:out value="${date}" />.</p>
            </div>
            <div class="table-actions no-print">
                <a class="btn btn-secondary btn-sm"
                   href="${pageContext.request.contextPath}${scheduleAction}?date=${prevDate}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">Previous Day</a>
                <a class="btn btn-secondary btn-sm"
                   href="${pageContext.request.contextPath}${scheduleAction}?date=${todayDate}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">Today</a>
                <a class="btn btn-secondary btn-sm"
                   href="${pageContext.request.contextPath}${scheduleAction}?date=${nextDate}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">Next Day</a>
                <button class="btn btn-secondary btn-sm" type="button" data-print-receipt="true">Print Schedule</button>
            </div>
        </div>

        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <section class="card no-print">
            <div class="card-header">
                <h2>Choose Day<c:if test="${sessionScope.role eq 'RECEPTION'}"> &amp; Doctor</c:if></h2>
                <form class="form-inline" method="get" action="${pageContext.request.contextPath}${scheduleAction}">
                    <c:if test="${sessionScope.role eq 'RECEPTION'}">
                        <div class="field">
                            <label for="schedDoctorId">Doctor</label>
                            <select id="schedDoctorId" name="doctorId" required>
                                <option value="">Choose doctor</option>
                                <c:forEach var="doc" items="${doctors}">
                                    <option value="${doc.id}" ${doctorId == doc.id ? 'selected' : ''}>
                                        <c:out value="${doc.fullName}" /> &mdash; <c:out value="${doc.specialty}" />
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                    </c:if>
                    <div class="field">
                        <label for="schedDate">Date</label>
                        <input id="schedDate" name="date" type="date" value="${date}" required>
                    </div>
                    <button class="btn btn-primary btn-sm" type="submit">Load Schedule</button>
                </form>
            </div>

            <div class="day-tabs" role="navigation" aria-label="Upcoming dates">
                <c:forEach var="tab" items="${dayTabs}">
                    <a class="day-tab ${tab.selected ? 'is-active' : ''}"
                       href="${pageContext.request.contextPath}${scheduleAction}?date=${tab.iso}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">
                        <span class="day-tab-week"><c:out value="${tab.weekday}" /></span>
                        <span class="day-tab-num"><c:out value="${tab.dayNumber}" /></span>
                        <span class="day-tab-week"><c:out value="${tab.monthShort}" /></span>
                    </a>
                </c:forEach>
            </div>
        </section>

        <section class="card">
            <div class="card-header">
                <h2>Declared Availability Windows</h2>
                <a class="btn btn-secondary btn-sm no-print"
                   href="${pageContext.request.contextPath}${sessionScope.role eq 'RECEPTION' ? '/reception/availability' : '/doctor/availability'}?date=${date}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">Edit Availability</a>
            </div>
            <c:choose>
                <c:when test="${not empty periods}">
                    <div class="table-actions">
                        <c:forEach var="p" items="${periods}">
                            <span class="badge badge-teal">
                                <c:out value="${fn:substring(p.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(p.endTime, 11, 16)}" />
                            </span>
                        </c:forEach>
                    </div>
                </c:when>
                <c:otherwise>
                    <p class="muted-desc" style="margin:0;">No availability windows recorded for <c:out value="${date}" />.</p>
                </c:otherwise>
            </c:choose>
        </section>

        <section class="card">
            <div class="card-header">
                <h2>Timeline for <c:out value="${date}" /></h2>
                <span class="badge badge-neutral"><c:out value="${fn:length(entries)}" /> appointment(s) &middot; <c:out value="${fn:length(openSlots)}" /> open</span>
            </div>
            <c:choose>
                <c:when test="${sessionScope.role eq 'RECEPTION' and empty doctorId}">
                    <div class="empty-state">
                        <p>Select a doctor above to display their daily schedule.</p>
                    </div>
                </c:when>
                <c:when test="${not empty timeline}">
                    <div class="timeline">
                        <c:forEach var="item" items="${timeline}">
                            <c:choose>
                                <c:when test="${item.kind eq 'BOOKED'}">
                                    <div class="timeline-item timeline-item--booked">
                                        <div class="timeline-time">
                                            <c:out value="${fn:substring(item.startTime, 11, 16)}" /> &ndash;
                                            <c:out value="${fn:substring(item.endTime, 11, 16)}" />
                                        </div>
                                        <div>
                                            <strong><c:out value="${item.patientName}" /></strong>
                                            <div class="field-hint">
                                                <c:out value="${item.durationMinutes}" /> min
                                                <c:if test="${not empty item.patientPhone}"> &middot; <c:out value="${item.patientPhone}" /></c:if>
                                                <c:if test="${not empty item.patientEmail}"> &middot; <c:out value="${item.patientEmail}" /></c:if>
                                            </div>
                                        </div>
                                        <div class="table-actions">
                                            <span class="badge badge-info"><c:out value="${item.status}" /></span>
                                            <a class="btn btn-secondary btn-sm no-print"
                                               href="${pageContext.request.contextPath}${detailPath}?id=${item.appointmentId}">View Details</a>
                                        </div>
                                    </div>
                                </c:when>
                                <c:when test="${item.kind eq 'AVAILABLE'}">
                                    <div class="timeline-item timeline-item--available">
                                        <div class="timeline-time">
                                            <c:out value="${fn:substring(item.startTime, 11, 16)}" /> &ndash;
                                            <c:out value="${fn:substring(item.endTime, 11, 16)}" />
                                        </div>
                                        <div>
                                            <strong><c:out value="${item.label}" /></strong>
                                            <div class="field-hint"><c:out value="${item.durationMinutes}" /> min consultation available</div>
                                        </div>
                                        <span class="badge badge-teal">Available</span>
                                    </div>
                                </c:when>
                                <c:otherwise>
                                    <div class="timeline-item timeline-item--break">
                                        <div class="timeline-time">
                                            <c:out value="${fn:substring(item.startTime, 11, 16)}" /> &ndash;
                                            <c:out value="${fn:substring(item.endTime, 11, 16)}" />
                                        </div>
                                        <div>
                                            <strong><c:out value="${item.label}" /></strong>
                                            <div class="field-hint"><c:out value="${item.durationMinutes}" /> min gap</div>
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
                        <p>No appointments scheduled for this day.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>

        <section class="card">
            <div class="card-header">
                <h2>Booked Appointments List</h2>
                <span class="badge badge-info"><c:out value="${fn:length(entries)}" /> total</span>
            </div>
            <c:choose>
                <c:when test="${not empty entries}">
                    <div class="table-wrap">
                        <table>
                            <thead>
                            <tr>
                                <th>Time</th>
                                <th>Patient</th>
                                <th>Contact</th>
                                <th>Status</th>
                                <th class="no-print">Action</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="entry" items="${entries}">
                                <tr>
                                    <td><strong><c:out value="${fn:substring(entry.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(entry.endTime, 11, 16)}" /></strong></td>
                                    <td><c:out value="${entry.patientName}" /></td>
                                    <td>
                                        <c:if test="${not empty entry.patientPhone}"><c:out value="${entry.patientPhone}" /><br></c:if>
                                        <c:if test="${not empty entry.patientEmail}"><span class="field-hint"><c:out value="${entry.patientEmail}" /></span></c:if>
                                        <c:if test="${empty entry.patientPhone and empty entry.patientEmail}"><span class="field-hint">Not provided</span></c:if>
                                    </td>
                                    <td>
                                        <span class="badge ${entry.status eq 'BOOKED' ? 'badge-success' : 'badge-danger'}"><c:out value="${entry.status}" /></span>
                                        <c:if test="${entry.receptionActionRequired}">
                                            <span class="badge badge-warning">Follow-up</span>
                                        </c:if>
                                    </td>
                                    <td class="no-print">
                                        <a class="btn btn-secondary btn-sm"
                                           href="${pageContext.request.contextPath}${detailPath}?id=${entry.appointmentId}">View Details</a>
                                    </td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="empty-state">
                        <p>No appointments scheduled for this day.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
