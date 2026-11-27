<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Appointment schedule</title></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %><main><h1>Appointment schedule</h1><c:if test="${not empty error}"><p role="alert"><c:out value="${error}" /></p></c:if>
<form method="get" action="${pageContext.request.contextPath}${sessionScope.role eq 'RECEPTION' ? '/reception/schedule' : '/doctor/schedule'}">
<c:if test="${sessionScope.role eq 'RECEPTION'}"><label>Doctor <select name="doctorId" required><option value="">Choose doctor</option><c:forEach var="doctor" items="${doctors}"><option value="${doctor.id}" ${doctor.id eq doctorId ? 'selected' : ''}><c:out value="${doctor.fullName}" /></option></c:forEach></select></label></c:if>
<label>Date <input type="date" name="date" value="${date}" required></label><button>Show schedule</button></form>
<table><thead><tr><th>Time</th><th>Doctor</th><th>Patient</th><th>Contact</th><th>Status</th><th>Follow-up</th></tr></thead><tbody>
<c:forEach var="entry" items="${entries}"><tr><td><c:out value="${entry.startTime}" /></td><td><c:out value="${entry.doctorName}" /></td><td><c:out value="${entry.patientName}" /></td><td><c:out value="${entry.patientPhone}" /> <c:out value="${entry.patientEmail}" /></td><td><c:out value="${entry.status}" /></td><td><c:if test="${entry.receptionActionRequired}">Needs reception</c:if></td></tr></c:forEach>
<c:if test="${empty entries}"><tr><td colspan="6">No appointments for this date.</td></tr></c:if></tbody></table></main></body></html>
