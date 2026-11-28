document.addEventListener("DOMContentLoaded", () => {
    // 1. Mobile navigation toggle
    const navToggle = document.querySelector("[data-nav-toggle]");
    const navMenu = document.querySelector("[data-nav-menu]");
    if (navToggle && navMenu) {
        navToggle.addEventListener("click", () => {
            const open = navMenu.classList.toggle("is-open");
            navToggle.setAttribute("aria-expanded", String(open));
        });
    }

    // 2. Reception User Create form: show doctor specialty & consultation duration only for DOCTOR
    const roleSelect = document.querySelector("[data-role-toggle]");
    const doctorFields = document.querySelector("[data-doctor-fields]");
    if (roleSelect && doctorFields) {
        const syncDoctorFields = () => {
            const isDoctor = roleSelect.value === "DOCTOR";
            doctorFields.classList.toggle("is-hidden", !isDoctor);
            doctorFields.querySelectorAll("select, input").forEach((input) => {
                input.disabled = !isDoctor;
            });
        };
        roleSelect.addEventListener("change", syncDoctorFields);
        syncDoctorFields();
    }

    // 3. Quick Booking Search: filter doctors dynamically by selected specialty and route cleanly
    const searchForm = document.querySelector("[data-quick-search]");
    if (searchForm) {
        const specialtySelect = searchForm.querySelector("[data-quick-specialty]");
        const doctorSelect = searchForm.querySelector("[data-quick-doctor]");
        if (specialtySelect && doctorSelect) {
            const allOptions = Array.from(doctorSelect.querySelectorAll("option")).slice(1);
            const filterDoctors = () => {
                const chosenSpecialty = specialtySelect.value;
                allOptions.forEach((opt) => {
                    const matches = !chosenSpecialty || opt.getAttribute("data-specialty-name") === chosenSpecialty;
                    opt.hidden = !matches;
                    opt.disabled = !matches;
                });
                const selectedOpt = doctorSelect.selectedOptions[0];
                if (selectedOpt && selectedOpt.disabled) {
                    doctorSelect.value = "";
                }
            };
            specialtySelect.addEventListener("change", filterDoctors);
            filterDoctors();
        }
        searchForm.addEventListener("submit", () => {
            const docVal = doctorSelect ? doctorSelect.value : "";
            const slotsUrl = searchForm.getAttribute("data-slots-url");
            const doctorsUrl = searchForm.getAttribute("data-doctors-url");
            if (docVal && slotsUrl) {
                searchForm.setAttribute("action", slotsUrl);
            } else if (!docVal && doctorsUrl) {
                searchForm.setAttribute("action", doctorsUrl);
            }
        });
    }

    // 4. Accessible confirmation dialog modal for destructive/irreversible POST actions
    const modal = document.querySelector("[data-confirm-modal]");
    const modalMessage = document.querySelector("[data-confirm-message]");
    const modalApprove = document.querySelector("[data-confirm-approve]");
    const modalCancel = document.querySelector("[data-confirm-cancel]");
    let pendingForm = null;

    const closeConfirmModal = () => {
        if (!modal) return;
        modal.classList.add("is-hidden");
        pendingForm = null;
    };

    if (modal && modalMessage && modalApprove && modalCancel) {
        modalApprove.addEventListener("click", () => {
            const target = pendingForm;
            closeConfirmModal();
            if (target) {
                target.setAttribute("data-confirmed", "true");
                target.submit();
            }
        });
        modalCancel.addEventListener("click", closeConfirmModal);
        modal.addEventListener("click", (event) => {
            if (event.target === modal) closeConfirmModal();
        });
        document.addEventListener("keydown", (event) => {
            if (event.key === "Escape" && !modal.classList.contains("is-hidden")) {
                closeConfirmModal();
            }
        });
    }

    document.querySelectorAll("form[data-confirm]").forEach((form) => {
        form.addEventListener("submit", (event) => {
            if (form.getAttribute("data-confirmed") === "true") {
                return;
            }
            const message = form.getAttribute("data-confirm");
            if (!message) return;
            if (modal && modalMessage && modalApprove) {
                event.preventDefault();
                pendingForm = form;
                modalMessage.textContent = message;
                modal.classList.remove("is-hidden");
                modalApprove.focus();
            } else if (!window.confirm(message)) {
                event.preventDefault();
            }
        });
    });

    // 5. Demo credential quick-fill helper (rendered only in dev profile)
    document.querySelectorAll("[data-fill-email]").forEach((btn) => {
        btn.addEventListener("click", () => {
            const emailInput = document.getElementById("email");
            const passInput = document.getElementById("password");
            if (emailInput) emailInput.value = btn.getAttribute("data-fill-email") || "";
            if (passInput) passInput.value = btn.getAttribute("data-fill-password") || "";
        });
    });

    // 6. Copy cancellation code button & Print receipt trigger
    document.querySelectorAll("[data-copy-code]").forEach((btn) => {
        btn.addEventListener("click", async () => {
            const code = btn.getAttribute("data-copy-code") || "";
            if (!code) return;
            try {
                await navigator.clipboard.writeText(code);
                const original = btn.textContent;
                btn.textContent = "Copied";
                setTimeout(() => { btn.textContent = original; }, 1600);
            } catch (ignored) { /* Clipboard API may be unavailable on non-HTTPS origins. */ }
        });
    });

    document.querySelectorAll("[data-print-receipt]").forEach((btn) => {
        btn.addEventListener("click", () => window.print());
    });
});
