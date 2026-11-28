<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="activeNav" value="login" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Staff Portal Login</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container page-container--auth">
    <div class="page-header" style="margin-bottom:16px;">
        <div>
            <div class="breadcrumb"><a href="${pageContext.request.contextPath}/home">Home</a> / Staff Portal</div>
            <h1>
                <c:choose>
                    <c:when test="${portalMode eq 'doctor'}">Doctor Portal</c:when>
                    <c:when test="${portalMode eq 'reception'}">Reception Portal</c:when>
                    <c:otherwise>Staff Portal Sign In</c:otherwise>
                </c:choose>
            </h1>
            <p class="page-subtitle">Sign in as a clinic Doctor or Reception staff member. Patients book without an account.</p>
        </div>
    </div>

    <c:if test="${not empty signedInDashboardPath}">
        <div class="alert alert-info">
            Signed in as <strong><c:out value="${sessionScope.fullName}" /></strong> (<c:out value="${sessionScope.role}" />).
            <a href="${pageContext.request.contextPath}${signedInDashboardPath}">Open Dashboard</a>
        </div>
    </c:if>

    <section class="card">
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <form class="form-stack" method="post" action="${pageContext.request.contextPath}/login">
            <input type="hidden" name="_csrf" value="${csrfToken}">

            <div class="field">
                <label for="email">Email <span class="required-mark">*</span></label>
                <input id="email" name="email" type="email" required autocomplete="username"
                       placeholder="doctor@clinic.test" value="<c:out value='${enteredEmail}' />">
            </div>

            <div class="field">
                <label for="password">Password <span class="required-mark">*</span></label>
                <input id="password" name="password" type="password" required autocomplete="current-password"
                       placeholder="Enter your password">
            </div>

            <div class="form-actions">
                <button class="btn btn-primary btn-block" type="submit">Sign in</button>
            </div>
        </form>

        <c:if test="${demoVisible}">
            <div class="demo-box" aria-label="Development demo accounts">
                <h2>Development Demo Credentials (dev profile only)</h2>
                <div class="demo-row">
                    <span><strong>Doctor:</strong> <code>doctor@clinic.test</code> / <code>doctor123</code> (Dr. Ahmed Ben Ali)</span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="doctor@clinic.test" data-fill-password="doctor123">Fill</button>
                </div>
                <div class="demo-row">
                    <span><strong>Doctor:</strong> <code>sara@clinic.test</code> / <code>doctor123</code> (Dr. Sara Trabelsi)</span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="sara@clinic.test" data-fill-password="doctor123">Fill</button>
                </div>
                <div class="demo-row">
                    <span><strong>Doctor:</strong> <code>youssef@clinic.test</code> / <code>doctor123</code> (Dr. Youssef Gharbi)</span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="youssef@clinic.test" data-fill-password="doctor123">Fill</button>
                </div>
                <div class="demo-row">
                    <span><strong>Reception:</strong> <code>reception@clinic.test</code> / <code>reception123</code></span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="reception@clinic.test" data-fill-password="reception123">Fill</button>
                </div>
            </div>
        </c:if>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
