<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Cancel appointment</title></head><body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main><h1>Cancel appointment</h1><c:if test="${not empty error}"><p role="alert"><c:out value="${error}" /></p></c:if>
<c:choose><c:when test="${receptionAction}"><p>Confirm cancellation of this reception follow-up.</p></c:when><c:otherwise><p>Enter the private code shown after booking. Online cancellation closes one hour before the start.</p></c:otherwise></c:choose>
<form method="post" action="${pageContext.request.contextPath}${receptionAction ? '/reception/cancel' : '/cancel'}">
    <input type="hidden" name="_csrf" value="${csrfToken}">
    <c:choose><c:when test="${receptionAction}"><input type="hidden" name="code" value="<c:out value='${code}' />"></c:when><c:otherwise><label for="code">Cancellation code</label><input id="code" name="code" required value="<c:out value='${code}' />"></c:otherwise></c:choose>
    <button type="submit">Confirm cancellation</button>
</form></main></body></html>
