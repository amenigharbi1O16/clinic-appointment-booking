<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Guided 5-step Reception desk booking workflow & printable PRG receipt | Rendered by: ReceptionBookingServlet (/reception/book) | Uses: layout/header.jspf, layout/reception-sidebar.jspf, layout/footer.jspf, app.js ([data-copy-code], [data-print-receipt]) === --%>
<c:set var="activeNav" value="reception-book" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reception Portal | Book for Patient</title>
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
                    <a href="${pageContext.request.contextPath}/reception/home">Reception Portal</a> / Book for Patient
                </div>
                <h1>Book Appointment for Patient</h1>
                <p class="page-subtitle">Walk-in and phone desk booking recorded under your reception staff account.</p>
            </div>
            <div class="table-actions no-print">
                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/reception/book?reset=true">Start Fresh</a>
                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/reception/appointments">All Appointments</a>
            </div>
        </div>

        <%-- Switch between confirmed PRG receipt card and the interactive 5-step booking form --%>
        <c:choose>
            <%-- Confirmed booking receipt state with cancellation code copy and print controls --%>
            <c:when test="${not empty confirmation}">
                <section class="card code-card">
                    <div class="alert alert-success" role="status">
                        Appointment confirmed for <strong><c:out value="${confirmation.patientName}" /></strong>
                        with <strong><c:out value="${confirmation.doctorName}" /></strong>.
                    </div>
                    <h2 style="margin-top:16px;">Patient Cancellation Code</h2>
                    <p class="page-subtitle">Share or print this 20-character code for the patient. Cancellation is permitted up to 1 hour before start.</p>
                    <div class="code-box-row">
                        <div class="code-box"><c:out value="${confirmation.code}" /></div>
                        <button class="btn btn-secondary no-print" type="button" data-copy-code="${confirmation.code}">Copy Code</button>
                        <button class="btn btn-secondary no-print" type="button" data-print-receipt="true">Print Receipt</button>
                    </div>
                    <dl class="detail-list" style="margin-top:18px;">
                        <div class="detail-item">
                            <dt>Patient</dt>
                            <dd><c:out value="${confirmation.patientName}" /></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Doctor</dt>
                            <dd>
                                <c:out value="${confirmation.doctorName}" />
                                <%-- Include doctor specialty when metadata is present --%>
                                <c:if test="${not empty confirmedDoctor}">
                                    &middot; <c:out value="${confirmedDoctor.specialty}" />
                                </c:if>
                            </dd>
                        </div>
                        <div class="detail-item">
                            <dt>Date</dt>
                            <dd><c:out value="${fn:substring(confirmation.startTime, 0, 10)}" /></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Time Window</dt>
                            <dd><c:out value="${fn:substring(confirmation.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(confirmation.endTime, 11, 16)}" /> (Africa/Tunis)</dd>
                        </div>
                    </dl>
                    <div class="form-actions no-print" style="margin-top:18px;">
                        <a class="btn btn-primary" href="${pageContext.request.contextPath}/reception/book?reset=true">Book Another Patient</a>
                        <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/appointments">View Appointments</a>
                    </div>
                </section>
            </c:when>

            <%-- Active 5-step guided booking mode --%>
            <c:otherwise>
                <%-- Progress stepper reflecting patient info, doctor, date, slot, and confirmation readiness --%>
                <div class="stepper" aria-label="Reception booking steps">
                    <div class="stepper-step ${not empty draft.patientName ? 'is-done' : 'is-current'}">
                        <span class="step-number">1</span>
                        <span>Patient Info</span>
                    </div>
                    <div class="stepper-step ${not empty doctorId ? 'is-done' : (not empty draft.patientName ? 'is-current' : '')}">
                        <span class="step-number">2</span>
                        <span>Specialty &amp; Doctor</span>
                    </div>
                    <div class="stepper-step ${not empty date ? 'is-done' : ''}">
                        <span class="step-number">3</span>
                        <span>Consultation Date</span>
                    </div>
                    <div class="stepper-step ${not empty selectedStart ? 'is-done' : (not empty doctorId ? 'is-current' : '')}">
                        <span class="step-number">4</span>
                        <span>Open Time Slot</span>
                    </div>
                    <div class="stepper-step ${not empty doctorId and not empty selectedStart and not empty draft.patientName ? 'is-current' : ''}">
                        <span class="step-number">5</span>
                        <span>Confirm Booking</span>
                    </div>
                </div>

                <%-- Display booking failure or slot lookup validation alerts --%>
                <c:if test="${not empty error}">
                    <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
                </c:if>
                <c:if test="${not empty slotError}">
                    <div class="alert alert-error" role="alert"><c:out value="${slotError}" /></div>
                </c:if>

                <%-- Step 2 & 3: GET specialty, doctor & date selector loading available slots --%>
                <section class="card">
                    <div class="card-header">
                        <h2>Step 2 &amp; 3 &mdash; Select Specialty, Doctor &amp; Date</h2>
                        <span class="badge badge-teal">Africa/Tunis</span>
                    </div>
                    <form class="form-inline" method="get" action="${pageContext.request.contextPath}/reception/book">
                        <div class="field">
                            <label for="recSpecialtyId">Specialty</label>
                            <select id="recSpecialtyId" name="specialtyId">
                                <option value="">All Specialties</option>
                                <c:forEach var="spec" items="${specialties}">
                                    <option value="${spec.id}" ${specialtyId == spec.id ? 'selected' : ''}>
                                        <c:out value="${spec.name}" />
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="recDoctorId">Doctor</label>
                            <select id="recDoctorId" name="doctorId" required>
                                <option value="">Select active doctor</option>
                                <c:forEach var="doc" items="${doctors}">
                                    <option value="${doc.id}" ${doctorId == doc.id ? 'selected' : ''}>
                                        <c:out value="${doc.fullName}" /> (<c:out value="${doc.specialty}" /> &middot; <c:out value="${doc.consultationMinutes}" />m)
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="recDate">Date</label>
                            <input id="recDate" name="date" type="date" value="${date}" required>
                        </div>
                        <button class="btn btn-secondary" type="submit">Load Slots</button>
                    </form>

                    <%-- Horizontal 14-day quick navigation tabs preserving specialty and doctor selections --%>
                    <div class="day-tabs" role="navigation" aria-label="Upcoming clinic dates">
                        <c:forEach var="tab" items="${dayTabs}">
                            <a class="day-tab ${tab.selected ? 'is-active' : ''}"
                               href="${pageContext.request.contextPath}/reception/book?date=${tab.iso}<c:if test='${not empty specialtyId}'>&amp;specialtyId=${specialtyId}</c:if><c:if test='${not empty doctorId}'>&amp;doctorId=${doctorId}</c:if>">
                                <span class="day-tab-week"><c:out value="${tab.weekday}" /></span>
                                <span class="day-tab-num"><c:out value="${tab.dayNumber}" /></span>
                                <span class="day-tab-week"><c:out value="${tab.monthShort}" /></span>
                            </a>
                        </c:forEach>
                    </div>
                </section>

                <%-- Two-column split: Step 4 slot board (left) and Step 1 & 5 patient form + confirmation (right) --%>
                <div class="split-layout">
                    <section class="card">
                        <h2>Step 4 &mdash; Pick Consultation Slot</h2>
                        <%-- Require a chosen doctor before rendering Morning/Afternoon slot chips --%>
                        <c:choose>
                            <c:when test="${empty doctorId}">
                                <div class="empty-state">
                                    <p>Choose a doctor above to display open slots for <c:out value="${date}" />.</p>
                                </div>
                            </c:when>
                            <c:when test="${not empty slotBoard}">
                                <%-- Pre-scan slotBoard to hide empty Morning/Afternoon sections --%>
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
                                                    <c:choose>
                                                        <c:when test="${slot.available}">
                                                            <a class="slot-chip ${selectedStart eq slot.startTime ? 'slot-chip--selected' : ''}"
                                                               href="${pageContext.request.contextPath}/reception/book?doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}<c:if test='${not empty specialtyId}'>&amp;specialtyId=${specialtyId}</c:if>">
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

                                <%-- Afternoon consultation slots (>= 12:00) --%>
                                <c:if test="${hasAfternoon}">
                                    <div class="slot-section">
                                        <div class="slot-section-title"><span>Afternoon</span></div>
                                        <div class="slot-board">
                                            <c:forEach var="slot" items="${slotBoard}">
                                                <c:if test="${fn:substring(slot.startTime, 11, 13) ge '12'}">
                                                    <c:choose>
                                                        <c:when test="${slot.available}">
                                                            <a class="slot-chip ${selectedStart eq slot.startTime ? 'slot-chip--selected' : ''}"
                                                               href="${pageContext.request.contextPath}/reception/book?doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}<c:if test='${not empty specialtyId}'>&amp;specialtyId=${specialtyId}</c:if>">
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
                                    <p>No consultation slots published for the selected doctor on <c:out value="${date}" />.</p>
                                </div>
                            </c:otherwise>
                        </c:choose>
                        <%-- Show startTime validation feedback when submitting without picking a slot --%>
                        <c:if test="${not empty errors.startTime}">
                            <p class="field-error" role="alert"><c:out value="${errors.startTime}" /></p>
                        </c:if>
                    </section>

                    <%-- Sticky patient capture & CSRF-protected POST booking panel --%>
                    <aside class="card sticky-summary">
                        <h2>Step 1 &amp; 5 &mdash; Patient Info &amp; Confirm</h2>
                        <%-- CSRF-protected POST form handled by ReceptionBookingServlet --%>
                        <form class="form-stack" method="post" action="${pageContext.request.contextPath}/reception/book">
                            <input type="hidden" name="_csrf" value="${csrfToken}">
                            <c:if test="${not empty specialtyId}">
                                <input type="hidden" name="specialtyId" value="${specialtyId}">
                            </c:if>
                            <input type="hidden" name="doctorId" value="${doctorId}">
                            <input type="hidden" name="date" value="${date}">
                            <input type="hidden" name="startTime" value="${selectedStart}">

                            <div class="field">
                                <label for="recPatientName">Patient full name <span class="required-mark">*</span></label>
                                <input id="recPatientName" name="patientName" type="text" maxlength="120" required
                                       placeholder="e.g. Youssef Trabelsi" value="<c:out value='${draft.patientName}' />">
                                <%-- Display field validation error for patient full name --%>
                                <c:if test="${not empty errors.patientName}">
                                    <p class="field-error" role="alert"><c:out value="${errors.patientName}" /></p>
                                </c:if>
                            </div>

                            <div class="field">
                                <label for="recPatientPhone">Phone number <span class="required-mark">*</span></label>
                                <input id="recPatientPhone" name="patientPhone" type="text" maxlength="40" required
                                       placeholder="e.g. +216 22 456 789" value="<c:out value='${draft.patientPhone}' />">
                                <%-- Display field validation error for patient phone number --%>
                                <c:if test="${not empty errors.patientPhone}">
                                    <p class="field-error" role="alert"><c:out value="${errors.patientPhone}" /></p>
                                </c:if>
                            </div>

                            <div class="field">
                                <label for="recPatientEmail">Email <span class="required-mark">*</span></label>
                                <input id="recPatientEmail" name="patientEmail" type="email" maxlength="254" required
                                       placeholder="youssef.trabelsi@gmail.com" value="<c:out value='${draft.patientEmail}' />">
                                <p class="field-hint">Gmail only (fullname@gmail.com).</p>
                                <%-- Display field validation error for patient Gmail address --%>
                                <c:if test="${not empty errors.patientEmail}">
                                    <p class="field-error" role="alert"><c:out value="${errors.patientEmail}" /></p>
                                </c:if>
                            </div>

                            <%-- Live summary reflecting currently chosen doctor and slot chip --%>
                            <dl class="detail-list" style="grid-template-columns:1fr; margin-top:4px;">
                                <div class="detail-item">
                                    <dt>Selected Doctor</dt>
                                    <dd>
                                        <c:choose>
                                            <c:when test="${not empty selectedDoctor}"><c:out value="${selectedDoctor.fullName}" /></c:when>
                                            <c:otherwise><span class="field-hint">Not selected</span></c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                                <div class="detail-item">
                                    <dt>Selected Slot</dt>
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
                                            <c:otherwise><span class="field-hint">Choose an open chip on the left</span></c:otherwise>
                                        </c:choose>
                                    </dd>
                                </div>
                            </dl>

                            <%-- Show missing doctor validation error if POST submitted before selecting a doctor --%>
                            <c:if test="${not empty errors.doctorId}">
                                <p class="field-error" role="alert"><c:out value="${errors.doctorId}" /></p>
                            </c:if>

                            <button class="btn btn-primary btn-block" type="submit">Confirm Appointment</button>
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
