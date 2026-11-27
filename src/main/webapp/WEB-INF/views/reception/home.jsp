<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Reception dashboard</title></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %><main><h1>Reception dashboard</h1><nav><a href="${pageContext.request.contextPath}/doctors">Book an appointment</a> · <a href="${pageContext.request.contextPath}/reception/availability">Manage availability</a> · <a href="${pageContext.request.contextPath}/reception/schedule">Schedules</a> · <a href="${pageContext.request.contextPath}/reception/users">Staff accounts</a></nav>
<c:if test="${not empty message}"><p><c:out value="${message}" /></p></c:if><h2>Appointments needing follow-up</h2>
<table><thead><tr><th>Doctor</th><th>Time</th><th>Patient</th><th>Action</th></tr></thead><tbody>
<c:forEach var="entry" items="${followUps}"><tr><td><c:out value="${entry.doctorName}" /></td><td><c:out value="${entry.startTime}" /></td><td><c:out value="${entry.patientName}" /></td><td><a href="${pageContext.request.contextPath}/reception/cancel?code=${entry.code}">Review cancellation</a></td></tr></c:forEach>
<c:if test="${empty followUps}"><tr><td colspan="4">No appointments need follow-up.</td></tr></c:if></tbody></table></main></body></html>
