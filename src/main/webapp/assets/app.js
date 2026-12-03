/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Progressive-enhancement client script loaded at the end of every JSP via
 * /WEB-INF/views/layout/footer.jspf. Coordinates shared UI behaviors without
 * requiring third-party frameworks:
 *   - Responsive navigation drawer toggle in layout/header.jspf ([data-nav-toggle])
 *   - Conditional doctor-field toggling for role-select forms ([data-role-toggle])
 *   - Quick appointment search doctor filtering & route switching in home.jsp
 *   - Accessible confirmation dialog modal in layout/footer.jspf for destructive POST forms
 *   - Dev-only demo login quick-fill buttons in login.jsp ([data-fill-email])
 *   - Clipboard code copy & print triggers in receipts and daily schedules
 */

/** Bootstraps all progressive-enhancement listeners once the DOM is ready. */
document.addEventListener("DOMContentLoaded", () => {
    // 1. Mobile navigation toggle (layout/header.jspf)
    const navToggle = document.querySelector("[data-nav-toggle]");
    const navMenu = document.querySelector("[data-nav-menu]");
    // Wire click listener only when both header toggle and drawer elements exist.
    if (navToggle && navMenu) {
        /** Toggles mobile drawer visibility and keeps aria-expanded synchronized. */
        navToggle.addEventListener("click", () => {
            const open = navMenu.classList.toggle("is-open");
            navToggle.setAttribute("aria-expanded", String(open));
        });
    }

    // 2. Role-toggle helper: reveal and enable doctor fields only when role is DOCTOR
    const roleSelect = document.querySelector("[data-role-toggle]");
    const doctorFields = document.querySelector("[data-doctor-fields]");
    // Activate dynamic visibility and disabled state only on forms declaring role toggles.
    if (roleSelect && doctorFields) {
        /** Synchronizes visibility and form-submission participation of doctor-only inputs. */
        const syncDoctorFields = () => {
            const isDoctor = roleSelect.value === "DOCTOR";
            doctorFields.classList.toggle("is-hidden", !isDoctor);
            // Disable hidden fields so non-DOCTOR submissions do not send stale doctor values.
            doctorFields.querySelectorAll("select, input").forEach((input) => {
                input.disabled = !isDoctor;
            });
        };
        roleSelect.addEventListener("change", syncDoctorFields);
        syncDoctorFields();
    }

    // 3. Quick Booking Search (home.jsp): filter doctors by specialty and route form action
    const searchForm = document.querySelector("[data-quick-search]");
    // Enhance quick-search form when rendered on the public home page.
    if (searchForm) {
        const specialtySelect = searchForm.querySelector("[data-quick-specialty]");
        const doctorSelect = searchForm.querySelector("[data-quick-doctor]");
        // Filter doctor options dynamically when both specialty and doctor dropdowns exist.
        if (specialtySelect && doctorSelect) {
            // Preserve all concrete doctor options after the default "Any active doctor" option.
            const allOptions = Array.from(doctorSelect.querySelectorAll("option")).slice(1);
            /** Hides/disables doctors outside the chosen specialty and clears invalid selection. */
            const filterDoctors = () => {
                const chosenSpecialty = specialtySelect.value;
                allOptions.forEach((opt) => {
                    const matches = !chosenSpecialty || opt.getAttribute("data-specialty-name") === chosenSpecialty;
                    opt.hidden = !matches;
                    opt.disabled = !matches;
                });
                const selectedOpt = doctorSelect.selectedOptions[0];
                // Reset selected doctor if the specialty change disabled the previous choice.
                if (selectedOpt && selectedOpt.disabled) {
                    doctorSelect.value = "";
                }
            };
            specialtySelect.addEventListener("change", filterDoctors);
            filterDoctors();
        }
        /** Routes GET submission to /slots when a doctor is picked, or /doctors directory otherwise. */
        searchForm.addEventListener("submit", () => {
            const docVal = doctorSelect ? doctorSelect.value : "";
            const slotsUrl = searchForm.getAttribute("data-slots-url");
            const doctorsUrl = searchForm.getAttribute("data-doctors-url");
            // Specific doctor chosen -> load /slots availability board directly.
            if (docVal && slotsUrl) {
                searchForm.setAttribute("action", slotsUrl);
            // No specific doctor chosen -> route to filterable /doctors directory.
            } else if (!docVal && doctorsUrl) {
                searchForm.setAttribute("action", doctorsUrl);
            }
        });
    }

    // 4. Accessible confirmation dialog modal (layout/footer.jspf) for destructive POST actions
    const modal = document.querySelector("[data-confirm-modal]");
    const modalMessage = document.querySelector("[data-confirm-message]");
    const modalApprove = document.querySelector("[data-confirm-approve]");
    const modalCancel = document.querySelector("[data-confirm-cancel]");
    let pendingForm = null;

    /** Hides the confirmation modal and clears any pending form reference. */
    const closeConfirmModal = () => {
        // Guard against missing modal markup on partial views.
        if (!modal) return;
        modal.classList.add("is-hidden");
        pendingForm = null;
    };

    // Bind approve, cancel, backdrop-click, and Escape handlers when modal markup is present.
    if (modal && modalMessage && modalApprove && modalCancel) {
        /** Marks the pending form as confirmed and resumes native POST submission. */
        modalApprove.addEventListener("click", () => {
            const target = pendingForm;
            closeConfirmModal();
            // Mark form confirmed to bypass interception on the programmatic submit() call.
            if (target) {
                target.setAttribute("data-confirmed", "true");
                target.submit();
            }
        });
        modalCancel.addEventListener("click", closeConfirmModal);
        /** Closes the modal when clicking outside the dialog card on the dimmed backdrop. */
        modal.addEventListener("click", (event) => {
            if (event.target === modal) closeConfirmModal();
        });
        /** Closes the active modal on Escape key press for keyboard accessibility. */
        document.addEventListener("keydown", (event) => {
            if (event.key === "Escape" && !modal.classList.contains("is-hidden")) {
                closeConfirmModal();
            }
        });
    }

    // Intercept any form carrying data-confirm (cancellation, availability removal, deactivation, reschedule).
    document.querySelectorAll("form[data-confirm]").forEach((form) => {
        /** Prompts user via the accessible modal (or native confirm fallback) before submitting. */
        form.addEventListener("submit", (event) => {
            // Allow programmatic re-submission once the user approves the modal dialog.
            if (form.getAttribute("data-confirmed") === "true") {
                return;
            }
            const message = form.getAttribute("data-confirm");
            // Skip confirmation prompt if the attribute is empty.
            if (!message) return;
            // Prefer the accessible custom dialog modal over window.confirm when available.
            if (modal && modalMessage && modalApprove) {
                event.preventDefault();
                pendingForm = form;
                modalMessage.textContent = message;
                modal.classList.remove("is-hidden");
                modalApprove.focus();
            // Fallback to native browser confirm when modal markup is absent.
            } else if (!window.confirm(message)) {
                event.preventDefault();
            }
        });
    });

    // 5. Demo credential quick-fill helper (rendered on login.jsp only in dev profile)
    document.querySelectorAll("[data-fill-email]").forEach((btn) => {
        /** Populates the login email and password fields from the clicked demo button. */
        btn.addEventListener("click", () => {
            const emailInput = document.getElementById("email");
            const passInput = document.getElementById("password");
            // Populate inputs only if present in the current DOM.
            if (emailInput) emailInput.value = btn.getAttribute("data-fill-email") || "";
            if (passInput) passInput.value = btn.getAttribute("data-fill-password") || "";
        });
    });

    // 6. Copy cancellation code button & Print receipt/schedule trigger
    document.querySelectorAll("[data-copy-code]").forEach((btn) => {
        /** Copies the 20-character cancellation code to clipboard with temporary button feedback. */
        btn.addEventListener("click", async () => {
            const code = btn.getAttribute("data-copy-code") || "";
            // Ignore empty code attributes defensively.
            if (!code) return;
            try {
                await navigator.clipboard.writeText(code);
                const original = btn.textContent;
                btn.textContent = "Copied";
                setTimeout(() => { btn.textContent = original; }, 1600);
            } catch (ignored) { /* Clipboard API may be unavailable on non-HTTPS origins. */ }
        });
    });

    // Bind browser print dialog to receipt and daily schedule print buttons.
    document.querySelectorAll("[data-print-receipt]").forEach((btn) => {
        /** Opens the browser print view styled via @media print in assets/style.css. */
        btn.addEventListener("click", () => window.print());
    });
});
