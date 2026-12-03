<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Appointment lookup & two-step cancellation review for public self-service (/cancel) and Reception desk (/reception/cancel) | Rendered by: CancelServlet | Uses: layout/header.jspf, layout/footer.jspf, app.js ([data-confirm]) === --%>
<c:set var="activeNav" value="cancel" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Cancel Appointment</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container page-container--narrow">
    <div class="page-header">
        <div>
            <div class="breadcrumb"><a href="${pageContext.request.contextPath}/home">Home</a> / Cancel Appointment</div>
            <h1>Cancel your appointment</h1>
            <p class="page-subtitle">Enter the cancellation code you received when you booked your appointment.</p>
        </div>
        <%-- Return link adapts to Reception review vs public visitor context --%>
        <c:choose>
            <c:when test="${receptionAction}">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/home">Back to Reception</a>
            </c:when>
            <c:otherwise>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/doctors">Find a Doctor</a>
            </c:otherwise>
        </c:choose>
    </div>

    <%-- Display lookup or cutoff/authorization error messages --%>
    <c:if test="${not empty error}">
        <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
    </c:if>

    <%-- Step 1: Public bearer-code lookup form (suppressed when entered via Reception action links) --%>
    <c:if test="${not receptionAction}">
        <section class="card">
            <h2>1. Look up appointment by code</h2>
            <%-- GET lookup querying CancelServlet with the 20-character cancellation code --%>
            <form class="form-inline" method="get" action="${pageContext.request.contextPath}/cancel">
                <div class="field" style="flex:1; min-width:240px;">
                    <label for="lookupCode">Cancellation code <span class="required-mark">*</span></label>
                    <input id="lookupCode" name="code" type="text" required
                           placeholder="Enter your 20-character cancellation code" value="<c:out value='${code}' />">
                </div>
                <button class="btn btn-primary" type="submit">Find Appointment</button>
            </form>
        </section>
    </c:if>

    <%-- Step 2: Masked appointment preview & cancellation confirmation when a code resolved --%>
    <c:if test="${not empty preview}">
        <section class="card">
            <div class="card-header">
                <h2><c:out value="${receptionAction ? 'Reception Cancellation Review' : '2. Appointment Summary'}" /></h2>
                <%-- Map appointment lifecycle status to semantic badge color --%>
                <c:set var="previewBadge" value="badge-neutral" />
                <c:if test="${preview.status eq 'BOOKED'}"><c:set var="previewBadge" value="badge-success" /></c:if>
                <c:if test="${preview.status eq 'RECEPTION_ACTION_REQUIRED'}"><c:set var="previewBadge" value="badge-warning" /></c:if>
                <c:if test="${preview.status eq 'RESCHEDULED'}"><c:set var="previewBadge" value="badge-info" /></c:if>
                <c:if test="${preview.status eq 'CANCELLED'}"><c:set var="previewBadge" value="badge-danger" /></c:if>
                <span class="badge ${previewBadge}">
                    <c:out value="${preview.status}" />
                </span>
            </div>

            <dl class="detail-list">
                <div class="detail-item">
                    <dt>Doctor</dt>
                    <dd><c:out value="${preview.doctorName}" /></dd>
                </div>
                <div class="detail-item">
                    <dt>Specialty</dt>
                    <dd><span class="badge badge-info"><c:out value="${preview.specialty}" /></span></dd>
                </div>
                <div class="detail-item">
                    <dt>Date</dt>
                    <dd><c:out value="${fn:substring(preview.startTime, 0, 10)}" /></dd>
                </div>
                <div class="detail-item">
                    <dt>Time</dt>
                    <dd>
                        <c:out value="${fn:substring(preview.startTime, 11, 16)}" /> &ndash;
                        <c:out value="${fn:substring(preview.endTime, 11, 16)}" /> (Africa/Tunis)
                    </dd>
                </div>
                <div class="detail-item">
                    <dt>Patient (masked)</dt>
                    <dd><c:out value="${preview.maskedPatientName}" /></dd>
                </div>
            </dl>

            <%-- Show Reception follow-up guidance, public irreversibility warning, or cutoff rejection reason --%>
            <div class="alert ${receptionAction ? 'alert-warning' : (preview.cancellable ? 'alert-warning' : 'alert-error')}" style="margin-top:18px;">
                <c:choose>
                    <c:when test="${receptionAction}">
                        Record a Reception cancellation only after the patient explicitly asks to cancel. An unanswered call leaves this appointment open for follow-up.
                    </c:when>
                    <c:when test="${preview.cancellable}">
                        <strong>Irreversible action:</strong> cancelling releases this time slot immediately and cannot be undone. (<c:out value="${preview.cutoffMessage}" />)
                    </c:when>
                    <c:otherwise>
                        <c:out value="${preview.cutoffMessage}" />
                    </c:otherwise>
                </c:choose>
            </div>

            <%-- Display replacement visit details when previewing a RESCHEDULED appointment --%>
            <c:if test="${not empty preview.rescheduledSummary}">
                <div class="alert alert-info" style="margin-top:12px;">
                    Updated appointment: <strong><c:out value="${preview.rescheduledSummary}" /></strong> (Africa/Tunis).
                </div>
            </c:if>

            <%-- Render confirmation POST form only when allowed by Reception eligibility or public 1-hour cutoff --%>
            <c:if test="${(receptionAction and receptionCancellable) or preview.cancellable}">
                <%-- CSRF-protected cancellation form triggering app.js accessible confirmation dialog --%>
                <form method="post"
                      action="${pageContext.request.contextPath}${receptionAction ? '/reception/cancel' : '/cancel'}"
                      data-confirm="${receptionAction ? 'Did the patient explicitly ask to cancel? This permanently cancels the appointment.' : 'Cancel this appointment permanently? This action cannot be undone.'}">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="code" value="<c:out value='${preview.code}' />">
                    <%-- Preserve optional return target for Reception workflows --%>
                    <c:if test="${not empty param.returnTo}">
                        <input type="hidden" name="returnTo" value="<c:out value='${param.returnTo}' />">
                    </c:if>
                    <div class="form-actions">
                        <button class="btn btn-danger" type="submit">Cancel Appointment</button>
                        <a class="btn btn-secondary" href="${pageContext.request.contextPath}${receptionAction ? '/reception/home' : '/home'}">Keep Appointment</a>
                    </div>
                </form>
            </c:if>
        </section>
    </c:if>

    <%-- Fallback Reception cancellation form when invoked directly without a preloaded preview --%>
    <c:if test="${receptionAction and empty preview}">
        <section class="card">
            <div class="alert alert-warning">
                Record a Reception cancellation only after the patient explicitly asks to cancel. An unanswered call must leave the follow-up open. Confirming cancellation overrides the 1-hour cutoff and permanently marks the appointment as CANCELLED.
            </div>
            <%-- CSRF-protected Reception cancellation form with confirmation modal guard --%>
            <form class="form-stack" method="post" action="${pageContext.request.contextPath}/reception/cancel"
                  data-confirm="Did the patient explicitly ask to cancel? This permanently cancels the appointment.">
                <input type="hidden" name="_csrf" value="${csrfToken}">
                <input type="hidden" name="code" value="<c:out value='${code}' />">
                <c:if test="${not empty param.returnTo}">
                    <input type="hidden" name="returnTo" value="<c:out value='${param.returnTo}' />">
                </c:if>
                <p>Target code: <strong><c:out value="${code}" /></strong></p>
                <div class="form-actions">
                    <button class="btn btn-danger" type="submit">Cancel Appointment</button>
                    <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/home">Keep Appointment</a>
                </div>
            </form>
        </section>
    </c:if>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
