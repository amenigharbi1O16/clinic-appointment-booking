<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Clinic specialties</title></head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main>
    <h1>Specialties</h1>
    <ul>
        <c:forEach var="specialty" items="${specialties}">
            <li><a href="${pageContext.request.contextPath}/doctors?specialtyId=${specialty.id}"><c:out value="${specialty.name}" /></a></li>
        </c:forEach>
        <c:if test="${empty specialties}"><li>No specialties are listed yet.</li></c:if>
    </ul>
</main>
</body>
</html>
