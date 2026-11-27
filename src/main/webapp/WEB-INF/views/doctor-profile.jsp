<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Doctor profile</title></head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main>
    <h1><c:out value="${doctor.fullName}" /></h1>
    <dl>
        <dt>Specialty</dt><dd><c:out value="${doctor.specialty}" /></dd>
        <dt>Consultation length</dt><dd><c:out value="${doctor.consultationMinutes}" /> minutes</dd>
    </dl>
    <a href="${pageContext.request.contextPath}/slots?doctorId=${doctor.id}">View availability</a>
</main>
</body>
</html>
