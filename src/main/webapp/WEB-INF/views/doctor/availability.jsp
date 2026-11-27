<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Availability</title></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %><main><h1>Availability periods</h1>
<c:forEach var="message" items="${errors.values()}"><p role="alert"><c:out value="${message}" /></p></c:forEach>
<form method="get" action="${pageContext.request.contextPath}${sessionScope.role eq 'RECEPTION' ? '/reception/availability' : '/doctor/availability'}">
    <c:if test="${sessionScope.role eq 'RECEPTION'}"><label>Doctor <select name="doctorId" required><option value="">Choose doctor</option><c:forEach var="doctor" items="${doctors}"><option value="${doctor.id}" ${doctor.id eq doctorId ? 'selected' : ''}><c:out value="${doctor.fullName}" /></option></c:forEach></select></label></c:if>
    <label>Date <input type="date" name="date" value="${date}" required></label><button>Show periods</button>
</form>
<h2>Add a period</h2><form method="post" action="${pageContext.request.contextPath}${sessionScope.role eq 'RECEPTION' ? '/reception/availability' : '/doctor/availability'}">
    <input type="hidden" name="_csrf" value="${csrfToken}"><input type="hidden" name="operation" value="add"><input type="hidden" name="date" value="${date}">
    <c:if test="${sessionScope.role eq 'RECEPTION'}"><label>Doctor ID <input name="doctorId" type="number" min="1" value="${doctorId}" required></label></c:if>
    <label>Starts <input type="datetime-local" name="startTime" value="<c:out value='${startTime}' />" required></label><c:if test="${not empty errors.startTime}"><p role="alert"><c:out value="${errors.startTime}" /></p></c:if>
    <label>Ends <input type="datetime-local" name="endTime" value="<c:out value='${endTime}' />" required></label><c:if test="${not empty errors.endTime}"><p role="alert"><c:out value="${errors.endTime}" /></p></c:if><button>Add availability</button>
</form>
<h2>Existing periods</h2><ul><c:forEach var="period" items="${periods}"><li><c:out value="${period.startTime}" /> – <c:out value="${period.endTime}" />
<form method="post" action="${pageContext.request.contextPath}${sessionScope.role eq 'RECEPTION' ? '/reception/availability' : '/doctor/availability'}"><input type="hidden" name="_csrf" value="${csrfToken}"><input type="hidden" name="operation" value="remove"><input type="hidden" name="date" value="${date}"><input type="hidden" name="doctorId" value="${doctorId}"><input type="hidden" name="slotId" value="${period.id}"><button>Remove</button></form></li></c:forEach></ul>
</main></body></html>
