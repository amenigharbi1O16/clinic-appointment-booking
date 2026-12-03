<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Public active doctor directory with specialty, date, duration & open-slot filters | Rendered by: DoctorListServlet | Uses: layout/header.jspf, layout/footer.jspf, /slots, /doctor-profile === --%>
<c:set var="activeNav" value="doctors" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Our Doctors</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container">
    <div class="page-header">
        <div>
            <div class="breadcrumb"><a href="${pageContext.request.contextPath}/home">Home</a> / Find a Doctor</div>
            <h1>Our Doctors</h1>
            <p class="page-subtitle">Filter active medical specialists by department, target date, open availability, and consultation duration.</p>
        </div>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/specialties">Browse Specialties</a>
    </div>

    <%-- Highlight reception-assisted booking option when viewed during an active Reception session --%>
    <c:if test="${sessionScope.role eq 'RECEPTION'}">
        <div class="alert alert-info">
            Reception session active: you can book directly from here or use the guided <a href="${pageContext.request.contextPath}/reception/book">Book for Patient</a> workflow.
        </div>
    </c:if>

    <%-- Directory filter card submitting GET query params to DoctorListServlet --%>
    <section class="card">
        <form class="form-grid" method="get" action="${pageContext.request.contextPath}/doctors">
            <div class="field">
                <label for="specialtyId">Specialty</label>
                <select id="specialtyId" name="specialtyId">
                    <option value="">All specialties</option>
                    <%-- Populate active specialty filter choices --%>
                    <c:forEach var="specialty" items="${specialties}">
                        <option value="${specialty.id}" ${specialty.id eq specialtyId ? 'selected' : ''}>
                            <c:out value="${specialty.name}" />
                        </option>
                    </c:forEach>
                </select>
                <%-- Display invalid specialty query validation message --%>
                <c:if test="${not empty errors.specialtyId}">
                    <p class="field-error" role="alert"><c:out value="${errors.specialtyId}" /></p>
                </c:if>
            </div>

            <div class="field">
                <label for="date">Date</label>
                <input id="date" name="date" type="date" value="${selectedDate}">
                <%-- Display invalid date format validation message --%>
                <c:if test="${not empty errors.date}">
                    <p class="field-error" role="alert"><c:out value="${errors.date}" /></p>
                </c:if>
            </div>

            <div class="field">
                <label for="duration">Consultation duration</label>
                <select id="duration" name="duration">
                    <option value="" ${empty duration ? 'selected' : ''}>Any duration</option>
                    <option value="short" ${duration eq 'short' ? 'selected' : ''}>20 min or less</option>
                    <option value="standard" ${duration eq 'standard' ? 'selected' : ''}>25 to 35 min</option>
                    <option value="extended" ${duration eq 'extended' ? 'selected' : ''}>40 min or longer</option>
                </select>
            </div>

            <div class="field">
                <label>Availability</label>
                <label class="checkbox-row">
                    <input type="checkbox" name="availableOnly" value="true" ${availableOnly ? 'checked' : ''}>
                    <span>Has open slots on selected date</span>
                </label>
            </div>

            <div class="form-actions" style="grid-column: 1 / -1;">
                <button class="btn btn-primary" type="submit">Apply Filters</button>
                <%-- Show reset link only when at least one filter is active --%>
                <c:if test="${not empty specialtyId or availableOnly or not empty duration}">
                    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctors">Reset Filters</a>
                </c:if>
            </div>
        </form>
    </section>

    <%-- Filtered active doctor cards section --%>
    <section class="card">
        <div class="card-header">
            <h2>Active Specialists for <c:out value="${selectedDate}" /></h2>
            <span class="badge badge-info"><c:out value="${fn:length(directoryDoctors)}" /> doctor(s)</span>
        </div>
        <%-- Render matching doctors grid or empty-filter message --%>
        <c:choose>
            <c:when test="${not empty directoryDoctors}">
                <div class="cards-grid">
                    <%-- Iterate over each filtered doctor directory card --%>
                    <c:forEach var="item" items="${directoryDoctors}">
                        <c:set var="doctor" value="${item.doctor}" />
                        <article class="doctor-card">
                            <div>
                                <div class="doctor-card-head">
                                    <span class="avatar" aria-hidden="true">
                                        <c:out value="${fn:substring(fn:replace(doctor.fullName, 'Dr. ', ''), 0, 2)}" />
                                    </span>
                                    <div>
                                        <h3 style="margin:0;"><c:out value="${doctor.fullName}" /></h3>
                                        <span class="badge badge-info" style="margin-top:4px;"><c:out value="${doctor.specialty}" /></span>
                                    </div>
                                </div>
                                <p class="muted-desc" style="margin-top:10px;"><c:out value="${item.description}" /></p>
                                <div class="table-actions" style="margin-top:12px;">
                                    <span class="badge badge-neutral"><c:out value="${doctor.consultationMinutes}" /> min consultation</span>
                                    <%-- Flag doctors accepting appointments today --%>
                                    <c:if test="${item.availableToday}">
                                        <span class="badge badge-success">Available today</span>
                                    </c:if>
                                    <%-- Summarize open slot count for the selected target date --%>
                                    <c:choose>
                                        <c:when test="${item.openSlotCountOnDate > 0}">
                                            <span class="badge badge-teal"><c:out value="${item.openSlotCountOnDate}" /> open on <c:out value="${selectedDate}" /></span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge badge-neutral">No open slots on <c:out value="${selectedDate}" /></span>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                                <%-- Display earliest upcoming open slot timestamp if one exists --%>
                                <c:if test="${not empty item.nextAvailableTime}">
                                    <div class="slot-meta" style="margin-top:8px;">
                                        Next slot: <strong><c:out value="${fn:substring(item.nextAvailableTime, 0, 10)}" /> at <c:out value="${fn:substring(item.nextAvailableTime, 11, 16)}" /></strong>
                                    </div>
                                </c:if>
                            </div>
                            <div class="table-actions">
                                <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/slots?doctorId=${doctor.id}&amp;date=${selectedDate}">Book Appointment</a>
                                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/doctor-profile?id=${doctor.id}&amp;date=${selectedDate}">View Profile</a>
                            </div>
                        </article>
                    </c:forEach>
                </div>
            </c:when>
            <c:otherwise>
                <div class="empty-state">
                    <p>No active doctors match your current specialty, date, or duration criteria.</p>
                    <p><a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/doctors">Show All Doctors</a></p>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
