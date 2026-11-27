<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Book an appointment</title>
<style>body{font-family:Arial,sans-serif;max-width:680px;margin:40px auto;padding:0 20px}label{display:block;margin:12px 0 4px}input,button{padding:9px;font:inherit}.error{color:#a40000}</style></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main><h1>Book an appointment</h1>
<c:if test="${not empty doctor}"><p>Doctor: <c:out value="${doctor.fullName}" /> (<c:out value="${doctor.specialty}" />)</p></c:if>
<p>Selected time: <c:out value="${draft.startTime}" /></p>
<c:if test="${not empty error}"><p class="error"><c:out value="${error}" /></p></c:if>
<c:if test="${not empty errors.booking}"><p class="error"><c:out value="${errors.booking}" /></p></c:if>
<form method="post" action="${pageContext.request.contextPath}/book">
    <input type="hidden" name="_csrf" value="${csrfToken}">
    <label for="patientName">Patient name</label><input id="patientName" name="patientName" maxlength="120" required value="<c:out value='${draft.patientName}' />">
    <c:if test="${not empty errors.patientName}"><p class="error"><c:out value="${errors.patientName}" /></p></c:if>
    <label for="patientPhone">Phone (optional)</label><input id="patientPhone" name="patientPhone" maxlength="40" value="<c:out value='${draft.patientPhone}' />">
    <c:if test="${not empty errors.patientPhone}"><p class="error"><c:out value="${errors.patientPhone}" /></p></c:if>
    <label for="patientEmail">Email (optional)</label><input id="patientEmail" name="patientEmail" type="email" maxlength="254" value="<c:out value='${draft.patientEmail}' />">
    <c:if test="${not empty errors.patientEmail}"><p class="error"><c:out value="${errors.patientEmail}" /></p></c:if>
    <button type="submit">Confirm booking</button>
</form></main></body></html>
