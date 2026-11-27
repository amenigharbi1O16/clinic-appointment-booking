<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Booking confirmed</title></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main><h1>Appointment confirmed</h1>
<p>Patient: <c:out value="${confirmation.patientName}" /></p><p>Doctor: <c:out value="${confirmation.doctorName}" /></p>
<p>Time: <c:out value="${confirmation.startTime}" /></p>
<p>Keep this cancellation code safe: <strong><c:out value="${confirmation.code}" /></strong></p>
<p><a href="${pageContext.request.contextPath}/cancel?code=${confirmation.code}">Cancel this appointment</a></p>
</main></body></html>
