<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Public appointment booking confirmation form capturing patient details for a chosen slot | Rendered by: BookingServlet (/book) | Uses: layout/header.jspf, layout/footer.jspf, PRG redirect to /book/done === --%>
<c:set var="activeNav" value="slots" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Confirm Appointment</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container">
    <div class="page-header">
        <div>
            <div class="breadcrumb">
                <a href="${pageContext.request.contextPath}/home">Home</a> /
                <a href="${pageContext.request.contextPath}/slots?doctorId=${draft.doctorId}&amp;date=${draft.date}">Available Appointments</a> /
                Confirm Booking
            </div>
            <h1>Book an Appointment</h1>
            <p class="page-subtitle">Enter patient contact details below. No patient account is required.</p>
        </div>
        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/slots?doctorId=${draft.doctorId}&amp;date=${draft.date}">Change Slot</a>
    </div>

    <%-- Inform Reception users that bookings created here record their staff attribution --%>
    <c:if test="${sessionScope.role eq 'RECEPTION'}">
        <div class="alert alert-info">
            Reception staff mode: this booking will be recorded under your signed-in reception account.
        </div>
    </c:if>

    <%-- Two-column booking split: patient contact form on left, sticky slot summary on right --%>
    <div class="split-layout">
        <section class="card">
            <h2>Patient Details</h2>
            <div class="alert alert-info" style="margin-bottom:16px;">
                Patients do not need a login account. Once confirmed, you will receive a private 20-character cancellation code.
            </div>

            <%-- Display booking conflict or slot-level validation errors --%>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
            </c:if>
            <c:if test="${not empty errors.booking}">
                <div class="alert alert-error" role="alert"><c:out value="${errors.booking}" /></div>
            </c:if>

            <%-- CSRF-protected POST booking form handled by BookingServlet (redirects via PRG on success) --%>
            <form class="form-stack" method="post" action="${pageContext.request.contextPath}/book">
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <input type="hidden" name="doctorId" value="${draft.doctorId}">
                <input type="hidden" name="startTime" value="${draft.startTime}">

                <div class="field">
                    <label for="patientName">Patient name <span class="required-mark">*</span></label>
                    <input id="patientName" name="patientName" type="text" maxlength="120" required
                           placeholder="e.g. Amira Ben Salem" value="<c:out value='${draft.patientName}' />">
                    <%-- Show field validation error for patient full name --%>
                    <c:if test="${not empty errors.patientName}">
                        <p class="field-error" role="alert"><c:out value="${errors.patientName}" /></p>
                    </c:if>
                </div>

                <div class="field">
                    <label for="patientPhone">Phone number <span class="required-mark">*</span></label>
                    <input id="patientPhone" name="patientPhone" type="text" maxlength="40" required
                           placeholder="e.g. +216 20 123 456" value="<c:out value='${draft.patientPhone}' />">
                    <%-- Show field validation error for patient phone number --%>
                    <c:if test="${not empty errors.patientPhone}">
                        <p class="field-error" role="alert"><c:out value="${errors.patientPhone}" /></p>
                    </c:if>
                </div>

                <div class="field">
                    <label for="patientEmail">Email <span class="required-mark">*</span></label>
                    <input id="patientEmail" name="patientEmail" type="email" maxlength="254" required
                           placeholder="e.g. amira.bensalem@gmail.com" value="<c:out value='${draft.patientEmail}' />">
                    <p class="field-hint">Use a valid Gmail address (fullname@gmail.com).</p>
                    <%-- Show field validation error for patient Gmail address --%>
                    <c:if test="${not empty errors.patientEmail}">
                        <p class="field-error" role="alert"><c:out value="${errors.patientEmail}" /></p>
                    </c:if>
                </div>

                <div class="form-actions">
                    <button class="btn btn-primary" type="submit">Confirm Appointment</button>
                    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/slots?doctorId=${draft.doctorId}&amp;date=${draft.date}">Back to Slots</a>
                </div>
            </form>
        </section>

        <%-- Sticky summary card showing selected doctor, time, and 1-hour cancellation rule --%>
        <aside class="card sticky-summary" aria-label="Appointment summary">
            <h2>Appointment summary</h2>
            <dl class="detail-list" style="grid-template-columns: 1fr;">
                <%-- Show doctor metadata when resolved by BookingServlet --%>
                <c:if test="${not empty doctor}">
                    <div class="detail-item">
                        <dt>Doctor</dt>
                        <dd><c:out value="${doctor.fullName}" /></dd>
                    </div>
                    <div class="detail-item">
                        <dt>Specialty</dt>
                        <dd><span class="badge badge-info"><c:out value="${doctor.specialty}" /></span></dd>
                    </div>
                    <div class="detail-item">
                        <dt>Duration</dt>
                        <dd><c:out value="${doctor.consultationMinutes}" /> minutes</dd>
                    </div>
                </c:if>
                <div class="detail-item">
                    <dt>Date</dt>
                    <dd><c:out value="${fn:substring(draft.startTime, 0, 10)}" /></dd>
                </div>
                <div class="detail-item">
                    <dt>Time</dt>
                    <dd><c:out value="${fn:substring(draft.startTime, 11, 16)}" /> (Africa/Tunis)</dd>
                </div>
                <div class="detail-item">
                    <dt>Cancellation Rule</dt>
                    <dd>Free online cancellation up to 1 hour before start time with your code.</dd>
                </div>
            </dl>
        </aside>
    </div>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
