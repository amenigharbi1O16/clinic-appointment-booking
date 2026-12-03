<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Public consultation slot board grouped by Morning/Afternoon for a chosen doctor & date | Rendered by: SlotListServlet | Uses: layout/header.jspf, layout/footer.jspf, /book, /doctors === --%>
<c:set var="activeNav" value="slots" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Available Appointments</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container">
    <div class="page-header">
        <div>
            <div class="breadcrumb">
                <a href="${pageContext.request.contextPath}/home">Home</a> /
                <a href="${pageContext.request.contextPath}/doctors">Doctors</a> /
                Available Appointments
            </div>
            <h1>Available Appointments</h1>
            <p class="page-subtitle">Choose a doctor and day, then click an available time slot to book without creating an account.</p>
        </div>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctors">Browse All Doctors</a>
    </div>

    <%-- Inform signed-in reception staff that bookings here attribute to their desk account --%>
    <c:if test="${sessionScope.role eq 'RECEPTION'}">
        <div class="alert alert-info">
            Reception mode active: bookings created here record your reception staff attribution. You can also use the dedicated
            <a href="${pageContext.request.contextPath}/reception/book">Book for Patient</a> workflow.
        </div>
    </c:if>

    <%-- Display informational notice (e.g., past-date adjustment) or top-level validation error --%>
    <c:if test="${not empty notice}">
        <div class="alert alert-warning" role="alert"><c:out value="${notice}" /></div>
    </c:if>
    <c:if test="${not empty errors.page}">
        <div class="alert alert-error" role="alert"><c:out value="${errors.page}" /></div>
    </c:if>

    <%-- Slot search form submitting GET criteria to SlotListServlet --%>
    <section class="card">
        <form class="form-grid" method="get" action="${pageContext.request.contextPath}/slots">
            <div class="field">
                <label for="specialtyId">Specialty filter</label>
                <select id="specialtyId" name="specialtyId">
                    <option value="">All specialties</option>
                    <%-- Populate active specialty filter options --%>
                    <c:forEach var="spec" items="${specialties}">
                        <option value="${spec.id}" ${spec.id eq specialtyId ? 'selected' : ''}>
                            <c:out value="${spec.name}" />
                        </option>
                    </c:forEach>
                </select>
            </div>

            <div class="field">
                <label for="doctorId">Doctor <span class="required-mark">*</span></label>
                <select id="doctorId" name="doctorId" required>
                    <option value="">Choose a doctor</option>
                    <%-- Populate active doctors filtered by optional specialty --%>
                    <c:forEach var="doctor" items="${doctors}">
                        <option value="${doctor.id}" ${doctor.id eq doctorId ? 'selected' : ''}>
                            <c:out value="${doctor.fullName}" /> &mdash; <c:out value="${doctor.specialty}" /> (<c:out value="${doctor.consultationMinutes}" /> min)
                        </option>
                    </c:forEach>
                </select>
                <%-- Show missing or invalid doctorId validation feedback --%>
                <c:if test="${not empty errors.doctorId}">
                    <p class="field-error" role="alert"><c:out value="${errors.doctorId}" /></p>
                </c:if>
            </div>

            <div class="field">
                <label for="date">Date <span class="required-mark">*</span></label>
                <input id="date" name="date" type="date" value="${date}" required>
                <%-- Show date parsing or past-date validation feedback --%>
                <c:if test="${not empty errors.date}">
                    <p class="field-error" role="alert"><c:out value="${errors.date}" /></p>
                </c:if>
            </div>

            <div class="field">
                <label for="period">Time of day</label>
                <select id="period" name="period">
                    <option value="" ${empty period ? 'selected' : ''}>All hours</option>
                    <option value="morning" ${period eq 'morning' ? 'selected' : ''}>Morning</option>
                    <option value="afternoon" ${period eq 'afternoon' ? 'selected' : ''}>Afternoon</option>
                </select>
            </div>

            <div class="form-actions" style="grid-column: 1 / -1;">
                <button class="btn btn-primary" type="submit">Show Available Times</button>
            </div>
        </form>
    </section>

    <%-- Render slot board only once a valid active doctor is selected with zero validation errors --%>
    <c:if test="${not empty selectedDoctor and empty errors}">
        <section class="card">
            <div class="card-header">
                <div class="doctor-card-head">
                    <span class="avatar" aria-hidden="true">
                        <c:out value="${fn:substring(fn:replace(selectedDoctor.fullName, 'Dr. ', ''), 0, 2)}" />
                    </span>
                    <div>
                        <h2 style="margin:0;"><c:out value="${selectedDoctor.fullName}" /></h2>
                        <div class="slot-meta">
                            <c:out value="${selectedDoctor.specialty}" /> &middot; <c:out value="${selectedDoctor.consultationMinutes}" /> min per consultation
                        </div>
                    </div>
                </div>
                <span class="badge ${openCount > 0 ? 'badge-success' : 'badge-neutral'}">
                    <c:out value="${openCount}" /> available on <c:out value="${date}" />
                </span>
            </div>

            <%-- Quick date navigation tabs preserving doctorId and optional period filter --%>
            <div class="day-tabs" role="navigation" aria-label="Quick date selector">
                <c:forEach var="tab" items="${dayTabs}">
                    <a class="day-tab ${tab.selected ? 'is-active' : ''}"
                       href="${pageContext.request.contextPath}/slots?doctorId=${selectedDoctor.id}&amp;date=${tab.iso}<c:if test='${not empty period}'>&amp;period=${period}</c:if>">
                        <span class="day-tab-week"><c:out value="${tab.weekday}" /></span>
                        <span class="day-tab-num"><c:out value="${tab.dayNumber}" /></span>
                        <span class="day-tab-week"><c:out value="${tab.monthShort}" /></span>
                    </a>
                </c:forEach>
            </div>

            <%-- Split available/disabled slot chips into Morning and Afternoon blocks --%>
            <c:choose>
                <c:when test="${not empty slotBoard}">
                    <%-- Determine whether Morning and/or Afternoon blocks contain slots --%>
                    <c:set var="hasMorning" value="false" />
                    <c:set var="hasAfternoon" value="false" />
                    <c:forEach var="s" items="${slotBoard}">
                        <c:if test="${fn:substring(s.startTime, 11, 13) lt '12'}"><c:set var="hasMorning" value="true" /></c:if>
                        <c:if test="${fn:substring(s.startTime, 11, 13) ge '12'}"><c:set var="hasAfternoon" value="true" /></c:if>
                    </c:forEach>

                    <%-- Morning consultation slots (< 12:00) --%>
                    <c:if test="${hasMorning}">
                        <div class="slot-section">
                            <div class="slot-section-title"><span>Morning</span></div>
                            <div class="slot-board">
                                <c:forEach var="slot" items="${slotBoard}">
                                    <c:if test="${fn:substring(slot.startTime, 11, 13) lt '12'}">
                                        <%-- Open slots link to /book; booked or past slots render as disabled chips --%>
                                        <c:choose>
                                            <c:when test="${slot.available}">
                                                <a class="slot-chip"
                                                   href="${pageContext.request.contextPath}/book?doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}">
                                                    <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                    <span class="slot-chip-state">Available</span>
                                                </a>
                                            </c:when>
                                            <c:otherwise>
                                                <button type="button" class="slot-chip slot-chip--disabled" disabled aria-disabled="true">
                                                    <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                    <span class="slot-chip-state"><c:out value="${slot.statusLabel}" /></span>
                                                </button>
                                            </c:otherwise>
                                        </c:choose>
                                    </c:if>
                                </c:forEach>
                            </div>
                        </div>
                    </c:if>

                    <%-- Afternoon consultation slots (>= 12:00) --%>
                    <c:if test="${hasAfternoon}">
                        <div class="slot-section">
                            <div class="slot-section-title"><span>Afternoon</span></div>
                            <div class="slot-board">
                                <c:forEach var="slot" items="${slotBoard}">
                                    <c:if test="${fn:substring(slot.startTime, 11, 13) ge '12'}">
                                        <%-- Open slots link to /book; booked or past slots render as disabled chips --%>
                                        <c:choose>
                                            <c:when test="${slot.available}">
                                                <a class="slot-chip"
                                                   href="${pageContext.request.contextPath}/book?doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}">
                                                    <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                    <span class="slot-chip-state">Available</span>
                                                </a>
                                            </c:when>
                                            <c:otherwise>
                                                <button type="button" class="slot-chip slot-chip--disabled" disabled aria-disabled="true">
                                                    <span class="slot-chip-time"><c:out value="${fn:substring(slot.startTime, 11, 16)}" /></span>
                                                    <span class="slot-chip-state"><c:out value="${slot.statusLabel}" /></span>
                                                </button>
                                            </c:otherwise>
                                        </c:choose>
                                    </c:if>
                                </c:forEach>
                            </div>
                        </div>
                    </c:if>
                </c:when>
                <c:otherwise>
                    <div class="empty-state" style="margin-top:16px;">
                        <p>No consultation slots are available on <c:out value="${date}" /> for <c:out value="${selectedDoctor.fullName}" />.</p>
                        <p>Choose another date tab above or pick another specialist.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </c:if>

    <%-- Prompt visitor to select a doctor when none has been chosen yet --%>
    <c:if test="${empty selectedDoctor and empty errors}">
        <section class="card">
            <div class="empty-state">
                <p>Select a doctor and date above to view available and booked consultation slots.</p>
            </div>
        </section>
    </c:if>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
