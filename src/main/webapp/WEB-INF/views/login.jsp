<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Sign in</title>
    <style>
        body { font-family: Arial, sans-serif; max-width: 640px; margin: 48px auto; padding: 0 20px; }
        header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 32px; }
        header a { color: inherit; text-decoration: none; font-weight: bold; }
        form.login { display: grid; gap: 12px; max-width: 420px; }
        input, button { padding: 10px; font: inherit; }
        .error { color: #a40000; margin-bottom: 16px; }
        .demo { margin-top: 28px; padding: 16px; background: #f3f4f6; }
    </style>
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main>
    <h1>Sign in</h1>
    <c:if test="${not empty error}">
        <p class="error"><c:out value="${error}" /></p>
    </c:if>
    <form class="login" method="post"
          action="${pageContext.request.contextPath}/login">
        <input type="hidden" name="_csrf" value="${csrfToken}">
        <label for="email">Staff email</label>
        <input id="email" name="email" type="email" required autocomplete="username">
        <label for="password">Password</label>
        <input id="password" name="password" type="password" required autocomplete="current-password">
        <button type="submit">Sign in</button>
    </form>
    <c:if test="${demoVisible}">
    <section class="demo" aria-label="Development demo accounts">
        <h2>Development demo accounts</h2>
        <p>Doctor: doctor@clinic.test / doctor123</p>
        <p>Reception: reception@clinic.test / reception123</p>
    </section>
    </c:if>
</main>
</body>
</html>
