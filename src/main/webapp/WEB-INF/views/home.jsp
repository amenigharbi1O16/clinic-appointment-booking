<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Public clinic landing page with quick slot search, specialty cards & active doctor directory | Rendered by: HomeServlet | Uses: layout/header.jspf, layout/footer.jspf, app.js ([data-quick-search]) === --%>
<c:set var="activeNav" value="home" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Clinic Appointment Booking | Book Your Consultation</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<main class="page-container">
    <%-- Hero banner with primary public calls to action and live clinic snapshot --%>
    <section class="hero-section">
        <div>
            <span class="hero-eyebrow">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><path d="M22 4L12 14.01l-3-3"/></svg>
                Trusted clinic scheduling &middot; No account required
            </span>
            <h1 class="hero-title">Book your appointment with the right doctor</h1>
            <p class="hero-lead">
                Find a specialist, choose an available time and confirm your appointment in just a few steps.
                Receive an instant private cancellation code with zero patient sign-up required.
            </p>
            <div class="hero-actions">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/doctors">Find a Doctor</a>
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/cancel">Manage / Cancel Appointment</a>
            </div>
        </div>
        <div class="hero-visual" aria-hidden="true">
            <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 12px;">
                <strong style="font-size:0.95rem;">Live Clinic Snapshot</strong>
                <span class="badge badge-teal">Africa/Tunis</span>
            </div>
            <div class="hero-visual-row">
                <div>
                    <div style="font-weight:700; font-size:0.9rem;">Active Clinic Doctors</div>
                    <div class="slot-meta">Direct specialist scheduling</div>
                </div>
                <span class="badge badge-info"><c:out value="${doctorCount}" /> available</span>
            </div>
            <div class="hero-visual-row">
                <div>
                    <div style="font-weight:700; font-size:0.9rem;">Medical Departments</div>
                    <div class="slot-meta">Filter slots by specialty</div>
                </div>
                <span class="badge badge-info"><c:out value="${specialtyCount}" /> specialties</span>
            </div>
            <div class="hero-visual-row">
                <div>
                    <div style="font-weight:700; font-size:0.9rem;">Self-Cancellation Cutoff</div>
                    <div class="slot-meta">Using your booking code</div>
                </div>
                <span class="badge badge-success">Up to 1 hr prior</span>
            </div>
        </div>
    </section>

    <%-- Three-step patient onboarding strip --%>
    <section id="how-it-works" class="card how-it-works-card" aria-label="How booking works">
        <div class="card-header">
            <div>
                <h2>How It Works</h2>
                <p class="field-hint">Follow these three organized steps to schedule your consultation in Africa/Tunis time.</p>
            </div>
            <span class="badge badge-teal">No patient account needed</span>
        </div>
        <div class="steps-grid">
            <article class="step-card">
                <div class="step-card-top">
                    <span class="step-pill">
                        <span class="step-number">1</span>
                        <span>Step 01</span>
                    </span>
                    <span class="step-icon" aria-hidden="true">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/></svg>
                    </span>
                </div>
                <h3>Choose a specialist</h3>
                <p class="muted-desc">Pick a medical specialty or select your preferred doctor right in the search bar below.</p>
            </article>
            <article class="step-card">
                <div class="step-card-top">
                    <span class="step-pill">
                        <span class="step-number">2</span>
                        <span>Step 02</span>
                    </span>
                    <span class="step-icon" aria-hidden="true">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/></svg>
                    </span>
                </div>
                <h3>Pick a date &amp; open slot</h3>
                <p class="muted-desc">Browse Morning and Afternoon availability with real-time double-booking protection.</p>
            </article>
            <article class="step-card">
                <div class="step-card-top">
                    <span class="step-pill">
                        <span class="step-number">3</span>
                        <span>Step 03</span>
                    </span>
                    <span class="step-icon" aria-hidden="true">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                    </span>
                </div>
                <h3>Confirm &amp; save your code</h3>
                <p class="muted-desc">Enter your contact details and save your private 20-character cancellation code.</p>
            </article>
        </div>
    </section>

    <%-- Quick appointment search banner enhanced by app.js ([data-quick-search]) --%>
    <section class="search-bar-card" aria-label="Quick appointment search">
        <div class="search-bar-head">
            <div>
                <h2 style="margin:0; font-size:1.05rem;">Quick Appointment Search</h2>
                <p class="field-hint">Choose specialty or doctor, pick a date and clinic window, then search open slots.</p>
            </div>
            <span class="badge badge-info">Real-time slots</span>
        </div>
        <%-- GET search form: app.js dynamically routes to /slots when a doctor is chosen or /doctors otherwise --%>
        <form data-quick-search="true"
              data-slots-url="${pageContext.request.contextPath}/slots"
              data-doctors-url="${pageContext.request.contextPath}/doctors"
              method="get"
              action="${pageContext.request.contextPath}/slots">
            <div class="search-bar-grid">
                <div class="field">
                    <label for="quickSpecialty">Specialty</label>
                    <select id="quickSpecialty" name="specialtyId" data-quick-specialty="true">
                        <option value="">All specialties</option>
                        <%-- Populate active clinic specialties for client-side doctor filtering --%>
                        <c:forEach var="spec" items="${specialties}">
                            <option value="${spec.id}" data-specialty-name="<c:out value='${spec.name}' />">
                                <c:out value="${spec.name}" />
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="field">
                    <label for="quickDoctor">Doctor</label>
                    <select id="quickDoctor" name="doctorId" data-quick-doctor="true">
                        <option value="">Any active doctor</option>
                        <%-- Populate active doctors tagged with specialty name for app.js filtering --%>
                        <c:forEach var="doc" items="${doctors}">
                            <option value="${doc.id}" data-specialty-name="<c:out value='${doc.specialty}' />">
                                <c:out value="${doc.fullName}" /> (<c:out value="${doc.specialty}" />)
                            </option>
                        </c:forEach>
                    </select>
                </div>
                <div class="field">
                    <label for="quickDate">Date</label>
                    <input id="quickDate" name="date" type="date" value="${tomorrowDate}">
                </div>
                <div class="field">
                    <label for="quickPeriod">Available time</label>
                    <select id="quickPeriod" name="period">
                        <option value="">All clinic hours</option>
                        <option value="morning">Morning (before 12:00)</option>
                        <option value="afternoon">Afternoon (12:00 onwards)</option>
                    </select>
                </div>
                <button class="btn btn-primary" type="submit">Search Availability</button>
            </div>
        </form>
    </section>

    <%-- Medical specialties grid section --%>
    <section class="card">
        <div class="card-header">
            <h2>Find care by specialty</h2>
            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/specialties">All Specialties</a>
        </div>
        <%-- Render specialty cards when active departments exist, otherwise show empty state --%>
        <c:choose>
            <c:when test="${not empty specialtyCards}">
                <div class="cards-grid">
                    <%-- Iterate over each medical specialty card --%>
                    <c:forEach var="specialty" items="${specialtyCards}">
                        <article class="specialty-card">
                            <div>
                                <div style="display:flex; align-items:center; justify-content:space-between; gap:8px; margin-bottom:10px;">
                                    <span class="specialty-icon" aria-hidden="true">
                                        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
                                    </span>
                                    <span class="badge badge-info"><c:out value="${specialty.doctorCount}" /> doctor(s)</span>
                                </div>
                                <h3><c:out value="${specialty.name}" /></h3>
                                <p class="muted-desc"><c:out value="${specialty.description}" /></p>
                            </div>
                            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/doctors?specialtyId=${specialty.id}">
                                Browse <c:out value="${specialty.name}" />
                            </a>
                        </article>
                    </c:forEach>
                </div>
            </c:when>
            <c:otherwise>
                <div class="empty-state">
                    <p>No active specialties are available right now.</p>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

    <%-- Featured active doctors directory preview --%>
    <section class="card">
        <div class="card-header">
            <h2>Our Doctors</h2>
            <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/doctors">Full Doctor Directory</a>
        </div>
        <%-- Render active doctor cards with availability badges or fallback empty state --%>
        <c:choose>
            <c:when test="${not empty directoryDoctors}">
                <div class="cards-grid">
                    <%-- Iterate over active clinic doctors and their computed next-slot summary --%>
                    <c:forEach var="item" items="${directoryDoctors}">
                        <c:set var="doctor" value="${item.doctor}" />
                        <article class="doctor-card">
                            <div>
                                <div class="doctor-card-head">
                                    <span class="avatar" aria-hidden="true">
                                        <c:out value="${fn:substring(fn:replace(doctor.fullName, 'Dr. ', ''), 0, 2)}" />
                                    </span>
                                    <div>
                                        <h3 style="margin:0;"><c:out value="${doctor.fullName}" /></h3>
                                        <span class="badge badge-info" style="margin-top:4px;"><c:out value="${doctor.specialty}" /></span>
                                    </div>
                                </div>
                                <p class="muted-desc" style="margin-top:10px;"><c:out value="${item.description}" /></p>
                                <div class="table-actions" style="margin-top:10px;">
                                    <span class="badge badge-neutral"><c:out value="${doctor.consultationMinutes}" /> min consultation</span>
                                    <%-- Show immediate today badge, next upcoming slot timestamp, or calendar prompt --%>
                                    <c:choose>
                                        <c:when test="${item.availableToday}">
                                            <span class="badge badge-success">Available today</span>
                                        </c:when>
                                        <c:when test="${not empty item.nextAvailableTime}">
                                            <span class="badge badge-teal">Next: <c:out value="${fn:substring(item.nextAvailableTime, 0, 10)}" /> <c:out value="${fn:substring(item.nextAvailableTime, 11, 16)}" /></span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge badge-neutral">Check calendar</span>
                                        </c:otherwise>
                                    </c:choose>
                                </div>
                            </div>
                            <div class="table-actions">
                                <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/slots?doctorId=${doctor.id}&amp;date=${tomorrowDate}">View availability</a>
                                <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/doctor-profile?id=${doctor.id}">View Profile</a>
                            </div>
                        </article>
                    </c:forEach>
                </div>
            </c:when>
            <c:otherwise>
                <div class="empty-state">
                    <p>No active doctors are currently listed.</p>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</main>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
