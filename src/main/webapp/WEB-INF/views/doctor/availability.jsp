<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="activeNav" value="${sessionScope.role eq 'RECEPTION' ? 'reception-availability' : 'doctor-availability'}" />
<c:set var="availabilityAction" value="${sessionScope.role eq 'RECEPTION' ? '/reception/availability' : '/doctor/availability'}" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Portal | Availability Management</title>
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
                        <c:when test="${sessionScope.role eq 'RECEPTION'}">Reception Portal / Availability</c:when>
                        <c:otherwise>Doctor Portal / My Availability</c:otherwise>
                    </c:choose>
                </div>
                <h1>Manage Availability Periods</h1>
                <p class="page-subtitle">Define working hours in Africa/Tunis time. Consultation slots are computed dynamically inside each period.</p>
            </div>
            <a class="btn btn-secondary"
               href="${pageContext.request.contextPath}${sessionScope.role eq 'RECEPTION' ? '/reception/schedule' : '/doctor/schedule'}?date=${date}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">View Schedule</a>
        </div>

        <c:if test="${not empty message}">
            <div class="alert alert-success" role="status"><c:out value="${message}" /></div>
        </c:if>
        <c:if test="${not empty errors.page}">
            <div class="alert alert-error" role="alert"><c:out value="${errors.page}" /></div>
        </c:if>
        <c:if test="${not empty errors.operation}">
            <div class="alert alert-error" role="alert"><c:out value="${errors.operation}" /></div>
        </c:if>

        <section class="card">
            <div class="card-header">
                <h2>Select Date<c:if test="${sessionScope.role eq 'RECEPTION'}"> &amp; Doctor</c:if></h2>
                <form class="form-inline" method="get" action="${pageContext.request.contextPath}${availabilityAction}">
                    <c:if test="${sessionScope.role eq 'RECEPTION'}">
                        <div class="field">
                            <label for="filterDoctorId">Doctor</label>
                            <select id="filterDoctorId" name="doctorId" required>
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
                        <label for="filterDate">Date</label>
                        <input id="filterDate" name="date" type="date" value="${date}" required>
                    </div>
                    <button class="btn btn-secondary btn-sm" type="submit">Load Day</button>
                </form>
            </div>

            <div class="day-tabs" role="navigation" aria-label="Upcoming dates">
                <c:forEach var="tab" items="${dayTabs}">
                    <a class="day-tab ${tab.selected ? 'is-active' : ''}"
                       href="${pageContext.request.contextPath}${availabilityAction}?date=${tab.iso}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">
                        <span class="day-tab-week"><c:out value="${tab.weekday}" /></span>
                        <span class="day-tab-num"><c:out value="${tab.dayNumber}" /></span>
                        <span class="day-tab-week"><c:out value="${tab.monthShort}" /></span>
                    </a>
                </c:forEach>
            </div>
        </section>

        <c:if test="${not empty editSlot}">
            <section class="card" aria-label="Edit availability window">
                <div class="card-header">
                    <h2>Edit Availability Period (#<c:out value="${editSlot.id}" />)</h2>
                    <a class="btn btn-secondary btn-sm"
                       href="${pageContext.request.contextPath}${availabilityAction}?date=${date}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">Cancel Edit</a>
                </div>
                <form class="form-inline" method="post" action="${pageContext.request.contextPath}${availabilityAction}">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="operation" value="edit">
                    <input type="hidden" name="slotId" value="${editSlot.id}">
                    <c:if test="${sessionScope.role eq 'RECEPTION' and not empty doctorId}">
                        <input type="hidden" name="doctorId" value="${doctorId}">
                    </c:if>
                    <div class="field">
                        <label for="editDate">Date</label>
                        <input id="editDate" name="date" type="date" value="${fn:substring(editSlot.startTime, 0, 10)}" required>
                    </div>
                    <div class="field">
                        <label for="editStartClock">Start time</label>
                        <input id="editStartClock" name="startClock" type="time" required
                               value="${not empty startClock ? startClock : fn:substring(editSlot.startTime, 11, 16)}">
                        <c:if test="${not empty errors.startTime}">
                            <p class="field-error" role="alert"><c:out value="${errors.startTime}" /></p>
                        </c:if>
                    </div>
                    <div class="field">
                        <label for="editEndClock">End time</label>
                        <input id="editEndClock" name="endClock" type="time" required
                               value="${not empty endClock ? endClock : fn:substring(editSlot.endTime, 11, 16)}">
                        <c:if test="${not empty errors.endTime}">
                            <p class="field-error" role="alert"><c:out value="${errors.endTime}" /></p>
                        </c:if>
                    </div>
                    <button class="btn btn-primary" type="submit">Save Changes</button>
                </form>
            </section>
        </c:if>

        <section class="card">
            <h2>Add New Availability Period</h2>
            <p class="field-hint" style="margin-bottom:14px;">Overlapping periods or windows outside active clinic hours are automatically rejected by the server.</p>
            <form class="form-grid" method="post" action="${pageContext.request.contextPath}${availabilityAction}">
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <input type="hidden" name="operation" value="add">
                <c:if test="${sessionScope.role eq 'RECEPTION'}">
                    <div class="field">
                        <label for="addDoctorId">Doctor <span class="required-mark">*</span></label>
                        <select id="addDoctorId" name="doctorId" required>
                            <option value="">Select active doctor</option>
                            <c:forEach var="doc" items="${doctors}">
                                <option value="${doc.id}" ${doctorId == doc.id ? 'selected' : ''}>
                                    <c:out value="${doc.fullName}" /> (<c:out value="${doc.specialty}" />)
                                </option>
                            </c:forEach>
                        </select>
                        <c:if test="${not empty errors.doctorId}">
                            <p class="field-error" role="alert"><c:out value="${errors.doctorId}" /></p>
                        </c:if>
                    </div>
                </c:if>
                <div class="field">
                    <label for="addDate">Date <span class="required-mark">*</span></label>
                    <input id="addDate" name="date" type="date" value="${date}" required>
                </div>
                <div class="field">
                    <label for="addStartClock">Start time <span class="required-mark">*</span></label>
                    <input id="addStartClock" name="startClock" type="time" value="${not empty startClock and empty editSlot ? startClock : '09:00'}" required>
                    <c:if test="${not empty errors.startTime and empty editSlot}">
                        <p class="field-error" role="alert"><c:out value="${errors.startTime}" /></p>
                    </c:if>
                </div>
                <div class="field">
                    <label for="addEndClock">End time <span class="required-mark">*</span></label>
                    <input id="addEndClock" name="endClock" type="time" value="${not empty endClock and empty editSlot ? endClock : '12:00'}" required>
                    <c:if test="${not empty errors.endTime and empty editSlot}">
                        <p class="field-error" role="alert"><c:out value="${errors.endTime}" /></p>
                    </c:if>
                </div>
                <div class="form-actions" style="grid-column: 1 / -1;">
                    <button class="btn btn-primary" type="submit">Add Availability Period</button>
                </div>
            </form>
        </section>

        <section class="card">
            <div class="card-header">
                <h2>Availability Windows on <c:out value="${date}" /></h2>
                <span class="badge badge-info"><c:out value="${fn:length(periods)}" /> period(s)</span>
            </div>
            <c:choose>
                <c:when test="${sessionScope.role eq 'RECEPTION' and empty doctorId}">
                    <div class="empty-state">
                        <p>Select a doctor above to view or edit their availability periods.</p>
                    </div>
                </c:when>
                <c:when test="${not empty periods}">
                    <div class="table-wrap">
                        <table>
                            <thead>
                            <tr>
                                <th>Date</th>
                                <th>Start</th>
                                <th>End</th>
                                <th>Actions</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach var="period" items="${periods}">
                                <tr>
                                    <td><c:out value="${fn:substring(period.startTime, 0, 10)}" /></td>
                                    <td><strong><c:out value="${fn:substring(period.startTime, 11, 16)}" /></strong></td>
                                    <td><strong><c:out value="${fn:substring(period.endTime, 11, 16)}" /></strong></td>
                                    <td>
                                        <div class="table-actions">
                                            <a class="btn btn-secondary btn-sm"
                                               href="${pageContext.request.contextPath}${availabilityAction}?date=${date}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>&amp;editId=${period.id}">Edit</a>
                                            <form method="post" action="${pageContext.request.contextPath}${availabilityAction}"
                                                  data-confirm="Remove this availability window? Booked appointments inside it will remain flagged for review.">
                                                <input type="hidden" name="_csrf" value="${csrfToken}">
                                                <input type="hidden" name="operation" value="remove">
                                                <input type="hidden" name="slotId" value="${period.id}">
                                                <input type="hidden" name="date" value="${date}">
                                                <c:if test="${sessionScope.role eq 'RECEPTION' and not empty doctorId}">
                                                    <input type="hidden" name="doctorId" value="${doctorId}">
                                                </c:if>
                                                <button class="btn btn-danger btn-sm" type="submit">Remove</button>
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
                        <p>No availability periods defined for <c:out value="${date}" />.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>

        <c:if test="${not empty upcomingPeriods}">
            <section class="card">
                <div class="card-header">
                    <h2>All Upcoming Availability Periods</h2>
                    <span class="badge badge-neutral"><c:out value="${fn:length(upcomingPeriods)}" /> scheduled</span>
                </div>
                <div class="table-wrap">
                    <table>
                        <thead>
                        <tr>
                            <th>Date</th>
                            <th>Window</th>
                            <th>Actions</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="up" items="${upcomingPeriods}">
                            <tr>
                                <td><c:out value="${fn:substring(up.startTime, 0, 10)}" /></td>
                                <td><c:out value="${fn:substring(up.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(up.endTime, 11, 16)}" /></td>
                                <td>
                                    <div class="table-actions">
                                        <a class="btn btn-secondary btn-sm"
                                           href="${pageContext.request.contextPath}${availabilityAction}?date=${fn:substring(up.startTime, 0, 10)}<c:if test='${sessionScope.role eq \"RECEPTION\" and not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>&amp;editId=${up.id}">Edit</a>
                                        <form method="post" action="${pageContext.request.contextPath}${availabilityAction}"
                                              data-confirm="Remove this upcoming availability window?">
                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                            <input type="hidden" name="operation" value="remove">
                                            <input type="hidden" name="slotId" value="${up.id}">
                                            <input type="hidden" name="date" value="${date}">
                                            <c:if test="${sessionScope.role eq 'RECEPTION' and not empty doctorId}">
                                                <input type="hidden" name="doctorId" value="${doctorId}">
                                            </c:if>
                                            <button class="btn btn-danger btn-sm" type="submit">Remove</button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </section>
        </c:if>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
