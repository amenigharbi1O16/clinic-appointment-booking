<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="activeNav" value="${sessionScope.role eq 'RECEPTION' ? 'reception-appointments' : 'doctor-appointments'}" />
<c:set var="backPath" value="${sessionScope.role eq 'RECEPTION' ? '/reception/appointments' : '/doctor/appointments'}" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Portal | Appointment Details</title>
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
                    <a href="${pageContext.request.contextPath}${backPath}">Appointments</a> /
                    <c:choose>
                        <c:when test="${not empty detail}">#<c:out value="${detail.appointmentId}" /></c:when>
                        <c:otherwise>Details</c:otherwise>
                    </c:choose>
                </div>
                <h1>Appointment Details</h1>
                <p class="page-subtitle">Structured consultation and patient record view.</p>
            </div>
            <div class="table-actions no-print">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}${backPath}">Back to Appointments</a>
                <c:if test="${not empty detail}">
                    <button class="btn btn-secondary" type="button" data-print-receipt="true">Print</button>
                </c:if>
            </div>
        </div>

        <c:if test="${not empty message}">
            <div class="alert alert-success" role="status"><c:out value="${message}" /></div>
        </c:if>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <c:if test="${not empty detail}">
            <c:if test="${detail.status eq 'RECEPTION_ACTION_REQUIRED'}">
                <div class="alert alert-warning" role="alert">
                    <strong>Conflict Detected (RECEPTION_ACTION_REQUIRED):</strong> doctor availability for this interval was changed or removed. This appointment is no longer marked BOOKED and requires Reception to cancel or reschedule it.
                </div>
            </c:if>
            <c:if test="${detail.status eq 'RESCHEDULED'}">
                <div class="alert alert-info" role="status">
                    This appointment was rescheduled and is no longer active.
                    <c:if test="${not empty detail.rescheduledToSummary}">
                        Updated visit: <strong><c:out value="${detail.rescheduledToSummary}" /></strong>.
                    </c:if>
                    <c:if test="${sessionScope.role eq 'RECEPTION' and not empty detail.rescheduledToId}">
                        <a href="${pageContext.request.contextPath}/reception/appointment?id=${detail.rescheduledToId}">Open Replacement Appointment #<c:out value="${detail.rescheduledToId}" /></a>
                    </c:if>
                </div>
            </c:if>

            <div class="split-layout">
                <section class="card">
                    <div class="card-header">
                        <h2>Appointment Information</h2>
                        <c:set var="detailBadge" value="badge-neutral" />
                        <c:if test="${detail.status eq 'BOOKED'}"><c:set var="detailBadge" value="badge-success" /></c:if>
                        <c:if test="${detail.status eq 'RECEPTION_ACTION_REQUIRED'}"><c:set var="detailBadge" value="badge-warning" /></c:if>
                        <c:if test="${detail.status eq 'RESCHEDULED'}"><c:set var="detailBadge" value="badge-info" /></c:if>
                        <c:if test="${detail.status eq 'CANCELLED'}"><c:set var="detailBadge" value="badge-danger" /></c:if>
                        <span class="badge ${detailBadge}">
                            <c:out value="${detail.status}" />
                        </span>
                    </div>
                    <dl class="detail-list">
                        <div class="detail-item">
                            <dt>Appointment ID</dt>
                            <dd>#<c:out value="${detail.appointmentId}" /></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Doctor</dt>
                            <dd><c:out value="${detail.doctorName}" /></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Specialty</dt>
                            <dd><span class="badge badge-info"><c:out value="${detail.specialty}" /></span></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Date</dt>
                            <dd><c:out value="${fn:substring(detail.startTime, 0, 10)}" /></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Time Window</dt>
                            <dd><c:out value="${fn:substring(detail.startTime, 11, 16)}" /> &ndash; <c:out value="${fn:substring(detail.endTime, 11, 16)}" /> (Africa/Tunis)</dd>
                        </div>
                        <div class="detail-item">
                            <dt>Booked On</dt>
                            <dd><c:out value="${fn:replace(fn:substring(detail.createdAt, 0, 16), 'T', ' ')}" /></dd>
                        </div>
                        <c:if test="${sessionScope.role eq 'RECEPTION'}">
                            <div class="detail-item">
                                <dt>Booking Channel</dt>
                                <dd>
                                    <c:choose>
                                        <c:when test="${not empty detail.bookedByName}">Reception Desk (<c:out value="${detail.bookedByName}" />)</c:when>
                                        <c:otherwise>Public Online Booking</c:otherwise>
                                    </c:choose>
                                </dd>
                            </div>
                        </c:if>
                    </dl>

                    <c:if test="${sessionScope.role eq 'RECEPTION' and not empty detail.code}">
                        <div style="margin-top:18px;">
                            <h3>Reception Cancellation Reference</h3>
                            <p class="field-hint">Only Reception staff can view the bearer cancellation code.</p>
                            <div class="code-box-row">
                                <div class="code-box"><c:out value="${detail.code}" /></div>
                                <button class="btn btn-secondary btn-sm no-print" type="button" data-copy-code="${detail.code}">Copy Code</button>
                            </div>
                        </div>
                    </c:if>
                </section>

                <section class="card">
                    <h2>Patient Information</h2>
                    <dl class="detail-list" style="grid-template-columns:1fr;">
                        <div class="detail-item">
                            <dt>Patient Full Name</dt>
                            <dd><c:out value="${detail.patientName}" /></dd>
                        </div>
                        <div class="detail-item">
                            <dt>Phone Number</dt>
                            <dd>
                                <c:choose>
                                    <c:when test="${not empty detail.patientPhone}"><c:out value="${detail.patientPhone}" /></c:when>
                                    <c:otherwise><span class="field-hint">Not provided</span></c:otherwise>
                                </c:choose>
                            </dd>
                        </div>
                        <div class="detail-item">
                            <dt>Email Address</dt>
                            <dd>
                                <c:choose>
                                    <c:when test="${not empty detail.patientEmail}"><c:out value="${detail.patientEmail}" /></c:when>
                                    <c:otherwise><span class="field-hint">Not provided</span></c:otherwise>
                                </c:choose>
                            </dd>
                        </div>
                    </dl>

                    <c:choose>
                        <c:when test="${sessionScope.role eq 'RECEPTION'}">
                            <c:if test="${detail.status eq 'BOOKED' or detail.status eq 'RECEPTION_ACTION_REQUIRED'}">
                                <div class="form-actions no-print" style="margin-top:20px;">
                                    <a class="btn btn-primary" href="${pageContext.request.contextPath}/reception/reschedule?id=${detail.appointmentId}">Reschedule Appointment</a>
                                    <c:if test="${not empty detail.code}">
                                        <form method="post" action="${pageContext.request.contextPath}/reception/cancel"
                                              data-confirm="Did the patient explicitly ask to cancel? This permanently cancels the appointment. If the patient did not answer, leave it open for follow-up.">
                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                            <input type="hidden" name="code" value="${detail.code}">
                                            <input type="hidden" name="returnTo" value="appointments">
                                            <button class="btn btn-danger" type="submit">Cancel Appointment (Reception)</button>
                                        </form>
                                    </c:if>
                                </div>
                            </c:if>
                        </c:when>
                        <c:otherwise>
                            <div class="alert alert-info" style="margin-top:18px;">
                                Doctors have read-only access to patient appointment details. Reception handles walk-in cancellations and rescheduling.
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
            </div>
        </c:if>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
