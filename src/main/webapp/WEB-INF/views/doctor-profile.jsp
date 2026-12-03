<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Public doctor profile displaying bio, 14-day tabs & Morning/Afternoon bookable slot chips | Rendered by: DoctorProfileServlet | Uses: layout/header.jspf, layout/footer.jspf, /book === --%>
<c:set var="activeNav" value="doctors" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Doctor Profile | <c:out value="${doctor.fullName}" /></title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container">
    <div class="page-header">
        <div class="doctor-card-head">
            <span class="avatar avatar--lg" aria-hidden="true">
                <c:out value="${fn:substring(fn:replace(doctor.fullName, 'Dr. ', ''), 0, 2)}" />
            </span>
            <div>
                <div class="breadcrumb">
                    <a href="${pageContext.request.contextPath}/home">Home</a> /
                    <a href="${pageContext.request.contextPath}/doctors">Doctors</a> /
                    Public Profile
                </div>
                <h1><c:out value="${doctor.fullName}" /></h1>
                <div class="table-actions" style="margin-top:6px;">
                    <span class="badge badge-info"><c:out value="${doctor.specialty}" /></span>
                    <span class="badge badge-neutral"><c:out value="${doctor.consultationMinutes}" /> min consultation</span>
                    <span class="badge badge-teal">Africa/Tunis</span>
                </div>
            </div>
        </div>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctors">Back to Doctors</a>
    </div>

    <%-- Public clinical summary card --%>
    <section class="card" style="margin-top:16px;">
        <p class="page-subtitle" style="margin:0;"><c:out value="${doctorDescription}" /></p>
    </section>

    <%-- Date selector and Morning/Afternoon consultation slot board --%>
    <section class="card">
        <div class="card-header">
            <h2>Select a Date</h2>
            <%-- GET jump-to-date selector preserving doctor id --%>
            <form class="form-inline" method="get" action="${pageContext.request.contextPath}/doctor-profile">
                <input type="hidden" name="id" value="${doctor.id}">
                <div class="field" style="min-width:165px;">
                    <label for="profileDate">Jump to date</label>
                    <input id="profileDate" type="date" name="date" value="${date}">
                </div>
                <button class="btn btn-secondary btn-sm" type="submit">Load Day</button>
            </form>
        </div>

        <%-- Quick horizontal date strip for upcoming clinic days --%>
        <div class="day-tabs" role="navigation" aria-label="Upcoming dates">
            <c:forEach var="tab" items="${dayTabs}">
                <a class="day-tab ${tab.selected ? 'is-active' : ''}"
                   href="${pageContext.request.contextPath}/doctor-profile?id=${doctor.id}&amp;date=${tab.iso}">
                    <span class="day-tab-week"><c:out value="${tab.weekday}" /></span>
                    <span class="day-tab-num"><c:out value="${tab.dayNumber}" /></span>
                    <span class="day-tab-week"><c:out value="${tab.monthShort}" /></span>
                </a>
            </c:forEach>
        </div>

        <div class="card-header" style="margin-top:20px;">
            <h3>Consultation Slots on <c:out value="${date}" /></h3>
            <span class="badge ${openCount > 0 ? 'badge-success' : 'badge-neutral'}">
                <c:out value="${openCount}" /> available
            </span>
        </div>

        <%-- Render Morning and Afternoon slot sections when availability windows exist for the date --%>
        <c:choose>
            <c:when test="${not empty slotBoard}">
                <%-- Pre-scan slots to hide empty Morning or Afternoon headings --%>
                <c:set var="hasMorning" value="false" />
                <c:set var="hasAfternoon" value="false" />
                <c:forEach var="s" items="${slotBoard}">
                    <c:if test="${fn:substring(s.startTime, 11, 13) lt '12'}"><c:set var="hasMorning" value="true" /></c:if>
                    <c:if test="${fn:substring(s.startTime, 11, 13) ge '12'}"><c:set var="hasAfternoon" value="true" /></c:if>
                </c:forEach>

                <%-- Morning slots (before 12:00 Africa/Tunis) --%>
                <c:if test="${hasMorning}">
                    <div class="slot-section">
                        <div class="slot-section-title"><span>Morning</span></div>
                        <div class="slot-board">
                            <c:forEach var="slot" items="${slotBoard}">
                                <c:if test="${fn:substring(slot.startTime, 11, 13) lt '12'}">
                                    <%-- Available slots link directly to /book; booked/past slots render disabled --%>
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

                <%-- Afternoon slots (12:00 onwards Africa/Tunis) --%>
                <c:if test="${hasAfternoon}">
                    <div class="slot-section">
                        <div class="slot-section-title"><span>Afternoon</span></div>
                        <div class="slot-board">
                            <c:forEach var="slot" items="${slotBoard}">
                                <c:if test="${fn:substring(slot.startTime, 11, 13) ge '12'}">
                                    <%-- Available slots link directly to /book; booked/past slots render disabled --%>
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
                <div class="empty-state">
                    <p>No consultation hours are declared for <c:out value="${date}" />.</p>
                    <p>Select another day above or view the <a href="${pageContext.request.contextPath}/doctors">full doctor list</a>.</p>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
