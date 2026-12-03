<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- === MISSION: Reception Portal staff account admin console (create Doctor/Reception users, edit profiles & toggle active state) | Rendered by: UserAdminServlet (/reception/users) | Uses: layout/header.jspf, layout/reception-sidebar.jspf, layout/footer.jspf, app.js ([data-confirm]) === --%>
<c:set var="activeNav" value="reception-users" />
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reception Portal | Staff &amp; User Management</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/style.css">
</head>
<body>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="portal-shell">
    <%@ include file="/WEB-INF/views/layout/reception-sidebar.jspf" %>
    <main class="portal-main">
        <div class="page-header">
            <div>
                <div class="breadcrumb">Reception Portal / User Management</div>
                <h1>Doctor &amp; Reception Accounts</h1>
                <p class="page-subtitle">Create new Doctor and Receptionist accounts via dedicated forms. All changes persist directly to the database and appear immediately in their lists.</p>
            </div>
            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/reception/doctors">Doctors Coverage</a>
        </div>

        <%-- Flash success message or top-level account operation error --%>
        <c:if test="${not empty message}">
            <div class="alert alert-success" role="status"><c:out value="${message}" /></div>
        </c:if>
        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert"><c:out value="${error}" /></div>
        </c:if>

        <%-- Inline edit panel displayed only when ?editId selects a staff account --%>
        <c:if test="${not empty editUser}">
            <section class="card" aria-label="Edit staff account">
                <div class="card-header">
                    <div>
                        <h2>Edit Staff Account &mdash; <c:out value="${editUser.fullName}" /></h2>
                        <p class="field-hint"><c:out value="${editUser.email}" /> &middot; <c:out value="${editUser.role}" /></p>
                    </div>
                    <a class="btn btn-secondary btn-sm" href="${pageContext.request.contextPath}/reception/users?roleFilter=${roleFilter}">Cancel Edit</a>
                </div>
                <%-- CSRF-protected POST update form (operation=edit) preserving active roleFilter tab --%>
                <form class="form-grid" method="post" action="${pageContext.request.contextPath}/reception/users">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="operation" value="edit">
                    <input type="hidden" name="roleFilter" value="${roleFilter}">
                    <input type="hidden" name="userId" value="${editUser.id}">
                    <div class="field">
                        <label for="editFullName">Full Name <span class="required-mark">*</span></label>
                        <input id="editFullName" name="fullName" type="text" maxlength="120" required value="<c:out value='${editUser.fullName}' />">
                        <%-- Show fullName validation error during edit --%>
                        <c:if test="${not empty errors.editFullName}">
                            <p class="field-error" role="alert"><c:out value="${errors.editFullName}" /></p>
                        </c:if>
                    </div>
                    <%-- Expose specialty and consultation duration fields only when editing a DOCTOR account --%>
                    <c:if test="${editUser.role eq 'DOCTOR'}">
                        <c:set var="editDocProfile" value="${doctorByUserId[editUser.id]}" />
                        <div class="field">
                            <label for="editSpecialtyId">Medical Specialty <span class="required-mark">*</span></label>
                            <select id="editSpecialtyId" name="specialtyId" required>
                                <c:forEach var="spec" items="${specialties}">
                                    <option value="${spec.id}" ${editUser.specialty eq spec.name ? 'selected' : ''}>
                                        <c:out value="${spec.name}" />
                                    </option>
                                </c:forEach>
                            </select>
                        </div>
                        <div class="field">
                            <label for="editMinutes">Consultation Minutes <span class="required-mark">*</span></label>
                            <input id="editMinutes" name="consultationMinutes" type="number" min="5" max="240" required
                                   value="${not empty editDocProfile ? editDocProfile.consultationMinutes : 30}">
                            <%-- Show consultationMinutes validation error during doctor edit --%>
                            <c:if test="${not empty errors.editMinutes}">
                                <p class="field-error" role="alert"><c:out value="${errors.editMinutes}" /></p>
                            </c:if>
                        </div>
                    </c:if>
                    <div class="form-actions" style="grid-column: 1 / -1;">
                        <button class="btn btn-primary" type="submit">Save Staff Changes</button>
                    </div>
                </form>
            </section>
        </c:if>

        <%-- Side-by-side dedicated account creation cards (Doctor vs Reception) --%>
        <div class="cards-two-col">
            <section class="card" aria-label="Create new doctor account">
                <div class="card-header">
                    <div>
                        <h2>Create Doctor Account</h2>
                        <p class="field-hint">Creates login credentials plus a clinical specialty profile.</p>
                    </div>
                    <span class="badge badge-info">DOCTOR</span>
                </div>
                <%-- CSRF-protected POST creation form (operation=createDoctor) handled by UserAdminServlet --%>
                <form class="form-stack" method="post" action="${pageContext.request.contextPath}/reception/users">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="operation" value="createDoctor">
                    <input type="hidden" name="roleFilter" value="${roleFilter}">
                    <div class="field">
                        <label for="docFullName">Doctor Full Name <span class="required-mark">*</span></label>
                        <input id="docFullName" name="fullName" type="text" maxlength="120" required
                               placeholder="e.g. Dr. Sami Kallel" value="<c:out value='${docFullName}' />">
                        <c:if test="${not empty errors.docFullName}">
                            <p class="field-error" role="alert"><c:out value="${errors.docFullName}" /></p>
                        </c:if>
                    </div>
                    <div class="field">
                        <label for="docEmail">Doctor Email <span class="required-mark">*</span></label>
                        <input id="docEmail" name="email" type="email" maxlength="254" required
                               placeholder="sami.kallel@gmail.com" value="<c:out value='${docEmail}' />">
                        <p class="field-hint">Gmail address only (fullname@gmail.com).</p>
                        <c:if test="${not empty errors.docEmail}">
                            <p class="field-error" role="alert"><c:out value="${errors.docEmail}" /></p>
                        </c:if>
                    </div>
                    <div class="field">
                        <label for="docPassword">Initial Password <span class="required-mark">*</span></label>
                        <input id="docPassword" name="password" type="password" minlength="8" maxlength="72" required placeholder="Min. 8 chars (A-Z, 0-9, symbol)">
                        <p class="field-hint">8 to 72 characters, with uppercase, number, and special character.</p>
                        <c:if test="${not empty errors.docPassword}">
                            <p class="field-error" role="alert"><c:out value="${errors.docPassword}" /></p>
                        </c:if>
                    </div>
                    <div class="form-grid">
                        <div class="field">
                            <label for="docSpecialtyId">Specialty <span class="required-mark">*</span></label>
                            <select id="docSpecialtyId" name="specialtyId" required>
                                <option value="">Choose specialty</option>
                                <c:forEach var="spec" items="${specialties}">
                                    <option value="${spec.id}" ${docSpecialtyId == spec.id ? 'selected' : ''}>
                                        <c:out value="${spec.name}" />
                                    </option>
                                </c:forEach>
                            </select>
                            <c:if test="${not empty errors.docSpecialtyId}">
                                <p class="field-error" role="alert"><c:out value="${errors.docSpecialtyId}" /></p>
                            </c:if>
                        </div>
                        <div class="field">
                            <label for="docMinutes">Duration (min) <span class="required-mark">*</span></label>
                            <input id="docMinutes" name="consultationMinutes" type="number" min="5" max="240" required
                                   value="${not empty docMinutes ? docMinutes : 30}">
                            <c:if test="${not empty errors.docMinutes}">
                                <p class="field-error" role="alert"><c:out value="${errors.docMinutes}" /></p>
                            </c:if>
                        </div>
                    </div>
                    <div class="form-actions">
                        <button class="btn btn-primary" type="submit">Create Doctor Account</button>
                    </div>
                </form>
            </section>

            <section class="card" aria-label="Create new reception account">
                <div class="card-header">
                    <div>
                        <h2>Create Reception Account</h2>
                        <p class="field-hint">Grants front-desk booking, conflict resolution, and staff admin access.</p>
                    </div>
                    <span class="badge badge-teal">RECEPTION</span>
                </div>
                <%-- CSRF-protected POST creation form (operation=createReception) handled by UserAdminServlet --%>
                <form class="form-stack" method="post" action="${pageContext.request.contextPath}/reception/users">
                    <input type="hidden" name="_csrf" value="${csrfToken}">
                    <input type="hidden" name="operation" value="createReception">
                    <input type="hidden" name="roleFilter" value="${roleFilter}">
                    <div class="field">
                        <label for="recFullName">Receptionist Full Name <span class="required-mark">*</span></label>
                        <input id="recFullName" name="fullName" type="text" maxlength="120" required
                               placeholder="e.g. Nadia Mansouri" value="<c:out value='${recFullName}' />">
                        <c:if test="${not empty errors.recFullName}">
                            <p class="field-error" role="alert"><c:out value="${errors.recFullName}" /></p>
                        </c:if>
                    </div>
                    <div class="field">
                        <label for="recEmail">Reception Email <span class="required-mark">*</span></label>
                        <input id="recEmail" name="email" type="email" maxlength="254" required
                               placeholder="nadia.mansouri@gmail.com" value="<c:out value='${recEmail}' />">
                        <p class="field-hint">Gmail address only (fullname@gmail.com).</p>
                        <c:if test="${not empty errors.recEmail}">
                            <p class="field-error" role="alert"><c:out value="${errors.recEmail}" /></p>
                        </c:if>
                    </div>
                    <div class="field">
                        <label for="recPassword">Initial Password <span class="required-mark">*</span></label>
                        <input id="recPassword" name="password" type="password" minlength="8" maxlength="72" required placeholder="Min. 8 chars (A-Z, 0-9, symbol)">
                        <p class="field-hint">8 to 72 characters, with uppercase, number, and special character.</p>
                        <c:if test="${not empty errors.recPassword}">
                            <p class="field-error" role="alert"><c:out value="${errors.recPassword}" /></p>
                        </c:if>
                    </div>
                    <div class="form-actions" style="margin-top:12px;">
                        <button class="btn btn-primary" type="submit">Create Reception Account</button>
                    </div>
                </form>
            </section>
        </div>

        <%-- Role filter tab strip controlling which staff list sections render below --%>
        <section class="card">
            <div class="card-header">
                <h2>User Management Lists</h2>
                <div class="tab-strip" style="margin-bottom:0;" role="navigation" aria-label="Filter staff lists">
                    <a class="tab-pill ${roleFilter eq 'ALL' ? 'is-active' : ''}"
                       href="${pageContext.request.contextPath}/reception/users?roleFilter=ALL">All (<c:out value="${allStaffCount}" />)</a>
                    <a class="tab-pill ${roleFilter eq 'DOCTOR' ? 'is-active' : ''}"
                       href="${pageContext.request.contextPath}/reception/users?roleFilter=DOCTOR">Doctors (<c:out value="${doctorStaffCount}" />)</a>
                    <a class="tab-pill ${roleFilter eq 'RECEPTION' ? 'is-active' : ''}"
                       href="${pageContext.request.contextPath}/reception/users?roleFilter=RECEPTION">Reception (<c:out value="${receptionStaffCount}" />)</a>
                </div>
            </div>
        </section>

        <%-- Render Doctor accounts table when ALL or DOCTOR tab is selected --%>
        <c:if test="${roleFilter eq 'ALL' or roleFilter eq 'DOCTOR'}">
            <section class="card" aria-label="Doctor accounts list">
                <div class="card-header">
                    <h2>Doctor Accounts</h2>
                    <span class="badge badge-info"><c:out value="${doctorStaffCount}" /> doctor(s)</span>
                </div>
                <div class="table-wrap">
                    <table>
                        <thead>
                        <tr>
                            <th>Doctor Name</th>
                            <th>Email</th>
                            <th>Specialty &amp; Duration</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                        </thead>
                        <tbody>
                        <%-- Iterate over registered Doctor staff accounts --%>
                        <c:forEach var="user" items="${doctorStaff}">
                            <c:set var="docMeta" value="${doctorByUserId[user.id]}" />
                            <tr>
                                <td><strong><c:out value="${user.fullName}" /></strong></td>
                                <td><c:out value="${user.email}" /></td>
                                <td>
                                    <span class="badge badge-info"><c:out value="${user.specialty}" /></span>
                                    <c:if test="${not empty docMeta}">
                                        &middot; <c:out value="${docMeta.consultationMinutes}" /> min
                                    </c:if>
                                </td>
                                <td>
                                    <span class="badge ${user.active ? 'badge-success' : 'badge-neutral'}">
                                        <c:out value="${user.active ? 'ACTIVE' : 'INACTIVE'}" />
                                    </span>
                                </td>
                                <td>
                                    <div class="table-actions">
                                        <a class="btn btn-secondary btn-sm"
                                           href="${pageContext.request.contextPath}/reception/users?roleFilter=${roleFilter}&amp;editId=${user.id}">Edit</a>
                                        <c:if test="${not empty user.doctorId}">
                                            <a class="btn btn-secondary btn-sm"
                                               href="${pageContext.request.contextPath}/reception/schedule?doctorId=${user.doctorId}">Schedule</a>
                                        </c:if>
                                        <%-- CSRF-protected active/inactive toggle guarded by app.js confirmation modal --%>
                                        <form method="post" action="${pageContext.request.contextPath}/reception/users"
                                              data-confirm="${user.active ? 'Deactivate this doctor account? Future BOOKED visits will move to RECEPTION_ACTION_REQUIRED.' : 'Reactivate this doctor account?'}">
                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                            <input type="hidden" name="operation" value="active">
                                            <input type="hidden" name="roleFilter" value="${roleFilter}">
                                            <input type="hidden" name="userId" value="${user.id}">
                                            <input type="hidden" name="active" value="${!user.active}">
                                            <button class="btn ${user.active ? 'btn-danger' : 'btn-primary'} btn-sm" type="submit">
                                                <c:out value="${user.active ? 'Deactivate' : 'Activate'}" />
                                            </button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </section>
        </c:if>

        <%-- Render Reception accounts table when ALL or RECEPTION tab is selected --%>
        <c:if test="${roleFilter eq 'ALL' or roleFilter eq 'RECEPTION'}">
            <section class="card" aria-label="Reception accounts list">
                <div class="card-header">
                    <h2>Reception Accounts</h2>
                    <span class="badge badge-teal"><c:out value="${receptionStaffCount}" /> receptionist(s)</span>
                </div>
                <div class="table-wrap">
                    <table>
                        <thead>
                        <tr>
                            <th>Staff Member</th>
                            <th>Email</th>
                            <th>Access Role</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                        </thead>
                        <tbody>
                        <%-- Iterate over registered Reception staff accounts --%>
                        <c:forEach var="user" items="${receptionStaff}">
                            <tr>
                                <td><strong><c:out value="${user.fullName}" /></strong></td>
                                <td><c:out value="${user.email}" /></td>
                                <td><span class="badge badge-teal">RECEPTION</span></td>
                                <td>
                                    <span class="badge ${user.active ? 'badge-success' : 'badge-neutral'}">
                                        <c:out value="${user.active ? 'ACTIVE' : 'INACTIVE'}" />
                                    </span>
                                </td>
                                <td>
                                    <div class="table-actions">
                                        <a class="btn btn-secondary btn-sm"
                                           href="${pageContext.request.contextPath}/reception/users?roleFilter=${roleFilter}&amp;editId=${user.id}">Edit</a>
                                        <%-- CSRF-protected active/inactive toggle guarded by app.js confirmation modal --%>
                                        <form method="post" action="${pageContext.request.contextPath}/reception/users"
                                              data-confirm="${user.active ? 'Deactivate this reception account?' : 'Reactivate this reception account?'}">
                                            <input type="hidden" name="_csrf" value="${csrfToken}">
                                            <input type="hidden" name="operation" value="active">
                                            <input type="hidden" name="roleFilter" value="${roleFilter}">
                                            <input type="hidden" name="userId" value="${user.id}">
                                            <input type="hidden" name="active" value="${!user.active}">
                                            <button class="btn ${user.active ? 'btn-danger' : 'btn-primary'} btn-sm" type="submit">
                                                <c:out value="${user.active ? 'Deactivate' : 'Activate'}" />
                                            </button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </section>
        </c:if>
    </main>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
</body>
</html>
