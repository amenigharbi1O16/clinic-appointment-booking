<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Available appointments</title>
<style>body{font-family:Arial,sans-serif;max-width:900px;margin:40px auto;padding:0 20px}label{display:block;margin:12px 0 4px}input,select,button{padding:8px;font:inherit}.error{color:#a40000}li{margin:10px 0}</style></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main><h1>Available appointments</h1>
<form method="get" action="${pageContext.request.contextPath}/slots">
    <label for="doctorId">Doctor</label><select id="doctorId" name="doctorId" required>
        <option value="">Choose a doctor</option>
        <c:forEach var="doctor" items="${doctors}"><option value="${doctor.id}" ${doctor.id eq doctorId ? 'selected' : ''}><c:out value="${doctor.fullName}" /> — <c:out value="${doctor.specialty}" /></option></c:forEach>
    </select>
    <label for="date">Date</label><input id="date" name="date" type="date" value="${date}" required>
    <button type="submit">Show times</button>
</form>
<c:forEach var="message" items="${errors.values()}"><p class="error"><c:out value="${message}" /></p></c:forEach>
<c:if test="${not empty slots}"><h2>Open times</h2><ul><c:forEach var="slot" items="${slots}">
    <li><c:out value="${slot.startTime}" /> — <c:out value="${slot.endTime}" />
        <a href="${pageContext.request.contextPath}/book?doctorId=${slot.doctorId}&amp;date=${date}&amp;start=${slot.startTime}">Book</a></li>
</c:forEach></ul></c:if>
<c:if test="${empty slots and not empty doctorId and empty errors}"><p>No open times for this date.</p></c:if>
</main></body></html>
