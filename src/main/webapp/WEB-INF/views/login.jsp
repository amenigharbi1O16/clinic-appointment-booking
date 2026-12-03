<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- === MISSION: Staff portal authentication form (Doctor & Reception) with dev-profile-only demo quick-fill hints | Rendered by: LoginServlet (/login) | Uses: layout/header.jspf, layout/footer.jspf, app.js ([data-fill-email]) === --%>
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
                <%-- Tailor heading based on optional ?portal=doctor|reception query parameter --%>
                <c:choose>
                    <c:when test="${portalMode eq 'doctor'}">Doctor Portal</c:when>
                    <c:when test="${portalMode eq 'reception'}">Reception Portal</c:when>
                    <c:otherwise>Staff Portal Sign In</c:otherwise>
                </c:choose>
            </h1>
            <p class="page-subtitle">Sign in as a clinic Doctor or Reception staff member. Patients book without an account.</p>
        </div>
    </div>

    <%-- Offer quick redirect link when visitor already has an active staff session --%>
    <c:if test="${not empty signedInDashboardPath}">
        <div class="alert alert-info">
            Signed in as <strong><c:out value="${sessionScope.fullName}" /></strong> (<c:out value="${sessionScope.role}" />).
            <a href="${pageContext.request.contextPath}${signedInDashboardPath}">Open Dashboard</a>
        </div>
    </c:if>

    <%-- Staff sign-in card --%>
    <section class="card">
        <%-- Display authentication failure message (HTTP 401 back to login view) --%>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <%-- CSRF-protected POST credentials form handled by LoginServlet --%>
        <form class="form-stack" method="post" action="${pageContext.request.contextPath}/login">
            <input type="hidden" name="_csrf" value="${csrfToken}">

            <div class="field">
                <label for="email">Email <span class="required-mark">*</span></label>
                <input id="email" name="email" type="email" required autocomplete="username"
                       placeholder="fullname@gmail.com" value="<c:out value='${enteredEmail}' />">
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

        <%-- Render development demo credentials helper strictly when dev profile sets demoVisible=true --%>
        <c:if test="${demoVisible}">
            <div class="demo-box" aria-label="Development demo accounts">
                <h2>Development Demo Credentials (dev profile only)</h2>
                <div class="demo-row">
                    <span><strong>Doctor:</strong> <code>ahmed.benali@gmail.com</code> / <code>Doctor@123</code> (Dr. Ahmed Ben Ali)</span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="ahmed.benali@gmail.com" data-fill-password="Doctor@123">Fill</button>
                </div>
                <div class="demo-row">
                    <span><strong>Doctor:</strong> <code>sara.trabelsi@gmail.com</code> / <code>Doctor@123</code> (Dr. Sara Trabelsi)</span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="sara.trabelsi@gmail.com" data-fill-password="Doctor@123">Fill</button>
                </div>
                <div class="demo-row">
                    <span><strong>Doctor:</strong> <code>youssef.gharbi@gmail.com</code> / <code>Doctor@123</code> (Dr. Youssef Gharbi)</span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="youssef.gharbi@gmail.com" data-fill-password="Doctor@123">Fill</button>
                </div>
                <div class="demo-row">
                    <span><strong>Reception:</strong> <code>reception.staff@gmail.com</code> / <code>Recept@123</code></span>
                    <button type="button" class="btn btn-secondary btn-sm" data-fill-email="reception.staff@gmail.com" data-fill-password="Recept@123">Fill</button>
                </div>
            </div>
        </c:if>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
