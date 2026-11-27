<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Doctors</title>
    <style>
        body { font-family: Arial, sans-serif; margin: 40px auto; max-width: 960px; padding: 0 20px; }
        header { display: flex; justify-content: space-between; align-items: center; gap: 16px; margin-bottom: 32px; }
        header a { color: inherit; text-decoration: none; font-weight: bold; }
        header form { margin: 0; }
        table { width: 100%; border-collapse: collapse; }
        th, td { border: 1px solid #ccc; padding: 10px; text-align: left; }
        th { background: #f5f5f5; }
    </style>
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main>
    <h1>Doctors</h1>
    <form method="get" action="${pageContext.request.contextPath}/doctors">
        <label for="specialtyId">Browse by specialty</label>
        <select id="specialtyId" name="specialtyId">
            <option value="">All specialties</option>
            <c:forEach var="specialty" items="${specialties}">
                <option value="${specialty.id}" ${specialty.id eq specialtyId ? 'selected' : ''}>
                    <c:out value="${specialty.name}" />
                </option>
            </c:forEach>
        </select>
        <button type="submit">Filter doctors</button>
        <a href="${pageContext.request.contextPath}/specialties">Browse all specialties</a>
    </form>
    <c:if test="${not empty errors.specialtyId}"><p role="alert"><c:out value="${errors.specialtyId}" /></p></c:if>
    <table>
        <thead>
        <tr><th>Name</th><th>Specialty</th><th>Consultation length</th><th>Profile</th><th>Booking</th></tr>
        </thead>
        <tbody>
        <c:forEach var="doctor" items="${doctors}">
            <tr>
                <td><c:out value="${doctor.fullName}" /></td>
                <td><c:out value="${doctor.specialty}" /></td>
                <td><c:out value="${doctor.consultationMinutes}" /> minutes</td>
                <td><a href="${pageContext.request.contextPath}/doctor-profile?id=${doctor.id}">View profile</a></td>
                <td><a href="${pageContext.request.contextPath}/slots?doctorId=${doctor.id}">Available times</a></td>
            </tr>
        </c:forEach>
        <c:if test="${empty doctors}">
            <tr><td colspan="5">No doctors match this selection.</td></tr>
        </c:if>
        </tbody>
    </table>
</main>
</body>
</html>
