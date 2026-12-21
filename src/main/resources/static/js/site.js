import { request, validatePasswordLength } from "./marketplace.js";
import { setButtonBusy } from "./ui.js";

function showNotice(output, message, isError = false) {
    output.textContent = message;
    output.hidden = !message;
    output.classList.toggle("error", isError);
    output.classList.toggle("is-success", !!message && !isError);
}


const navToggle = document.querySelector("[data-nav-toggle]");
const siteNavigation = document.getElementById("site-navigation");
if (navToggle && siteNavigation) {
    const wideLayout = matchMedia("(min-width: 54rem)");
    function setNavigation(open) {
        siteNavigation.hidden = !wideLayout.matches && !open;
        navToggle.hidden = wideLayout.matches;
        navToggle.setAttribute("aria-expanded", String(open));
    }
    navToggle.addEventListener("click", () => setNavigation(siteNavigation.hidden));
    document.querySelector(".store-header").addEventListener("keydown", event => {
        if (event.key !== "Escape" || navToggle.hidden || siteNavigation.hidden) return;
        if (event.target !== navToggle && !siteNavigation.contains(event.target)) return;
        setNavigation(false);
        navToggle.focus();
    });
    wideLayout.addEventListener("change", () => setNavigation(false));
    setNavigation(false);
}

const account = document.querySelector(".store-account");
if (account) {
    const summary = account.querySelector("summary");
    let openedByHover = false;
    summary.addEventListener("click", event => {
        if (openedByHover && account.open) event.preventDefault();
        openedByHover = false;
    });
    account.addEventListener("pointerenter", event => {
        if (event.pointerType === "mouse" && !account.open) {
            openedByHover = true;
            account.open = true;
        }
    });
    account.addEventListener("pointerleave", event => {
        if (event.pointerType === "mouse" && !account.contains(document.activeElement)) account.open = false;
    });
    account.addEventListener("focusout", event => {
        if (!account.contains(event.relatedTarget)) account.open = false;
    });
    account.addEventListener("keydown", event => {
        if (event.key !== "Escape" || !account.open) return;
        account.open = false;
        summary.focus();
    });
    document.addEventListener("pointerdown", event => {
        if (!account.contains(event.target)) account.open = false;
    });

}

const logout = document.querySelector("[data-logout]");
if (logout) {
    logout.addEventListener("click", async () => {
        logout.disabled = true;
        try {
            await request(logout.dataset.url, "POST", {});
            location.assign(logout.dataset.redirect);
        } catch (error) {
            showNotice((account || logout.parentElement).querySelector(".account-notice"), error.message, true);
            logout.disabled = false;
        }
    });
}

for (const checkbox of document.querySelectorAll("[data-show-password]")) {
    const input = document.getElementById(checkbox.getAttribute("aria-controls"));
    checkbox.checked = false;
    input.type = "password";
    checkbox.closest("label").hidden = false;
    checkbox.addEventListener("change", () => {
        input.type = checkbox.checked ? "text" : "password";
    });
    input.form?.addEventListener("reset", () => { input.type = "password"; });
}

function setPasswordVisibility(button, shown) {
    const input = document.getElementById(button.getAttribute("aria-controls"));
    input.type = shown ? "text" : "password";
    const action = shown ? "Ẩn" : "Hiện";
    button.textContent = action;
    button.setAttribute("aria-label", action + " " + button.dataset.label.toLowerCase());
}

for (const button of document.querySelectorAll("[data-password-toggle]")) {
    const input = document.getElementById(button.getAttribute("aria-controls"));
    setPasswordVisibility(button, false);
    button.hidden = false;
    input.form?.addEventListener("reset", () => setPasswordVisibility(button, false));
    button.addEventListener("click", () => setPasswordVisibility(button, input.type === "password"));
}

const passwordForm = document.querySelector("[data-password-form]");
if (passwordForm) {
    const submit = passwordForm.querySelector("button[type=submit]");
    const output = document.querySelector("[data-password-status]");
    const password = passwordForm.elements.namedItem("newPassword");
    const confirmation = passwordForm.elements.namedItem("confirmPassword");

    function validateNewPassword() {
        validatePasswordLength(password);
        confirmation.setCustomValidity(confirmation.value && confirmation.value !== password.value
            ? "Xác nhận mật khẩu mới không khớp." : "");
    }

    password.addEventListener("input", validateNewPassword);
    confirmation.addEventListener("input", validateNewPassword);
    passwordForm.addEventListener("submit", async event => {
        event.preventDefault();
        validateNewPassword();
        if (!passwordForm.reportValidity()) return;
        const finish = setButtonBusy(submit, "Đang đổi mật khẩu…");
        showNotice(output, "");
        try {
            await request(passwordForm.action, "PUT", Object.fromEntries(new FormData(passwordForm)));
            passwordForm.reset();
            passwordForm.closest("[data-password-editor]").hidden = true;
            const success = document.querySelector("[data-password-success]");
            success.hidden = false;
            success.querySelector("[tabindex]").focus();
        } catch (error) {
            showNotice(output, error.message, true);
        } finally {
            finish();
        }
    });
}

const avatarPreviews = document.querySelectorAll("[data-avatar-url]");
function showAvatar(preview, visible) {
    preview.querySelector("[data-avatar-image]").hidden = !visible;
    preview.querySelector("[data-avatar-default]").hidden = visible;
}

for (const preview of avatarPreviews) {
    const image = preview.querySelector("[data-avatar-image]");
    image.addEventListener("error", () => showAvatar(preview, false));
    if (image.complete && !image.naturalWidth) showAvatar(preview, false);
}

const avatarForm = document.querySelector("[data-avatar-form]");
if (avatarForm) {
    const submit = avatarForm.querySelector("button[type=submit]");
    const remove = avatarForm.querySelector("[data-avatar-remove]");
    const output = document.querySelector("[data-avatar-status]");

    const fileName = avatarForm.querySelector("[data-avatar-name]");
    if (fileName) {
        const picker = avatarForm.elements.namedItem("image");
        function displayFile(name) {
            fileName.textContent = name;
            fileName.hidden = submit.hidden = !name;
        }
        picker.addEventListener("change", () => {
            displayFile(picker.files[0]?.name ?? "");
            showNotice(output, "");
        });
        avatarForm.addEventListener("reset", () => displayFile(""));
    }

    async function saveAvatar(method, payload) {
        submit.disabled = remove.disabled = true;
        showNotice(output, "");
        try {
            await request(avatarForm.action, method, payload);
            const hasPhoto = method === "PUT";
            for (const preview of avatarPreviews) {
                const image = preview.querySelector("[data-avatar-image]");
                if (hasPhoto) {
                    const url = new URL(preview.dataset.avatarUrl, location.href);
                    url.searchParams.set("v", Date.now());
                    image.src = url.href;
                } else {
                    image.removeAttribute("src");
                }
                showAvatar(preview, hasPhoto);
            }
            remove.hidden = !hasPhoto;
            avatarForm.reset();
            showNotice(output, hasPhoto ? "Đã cập nhật ảnh đại diện." : "Đã gỡ ảnh đại diện.");
        } catch (error) {
            showNotice(output, error.message, true);
        } finally {
            submit.disabled = remove.disabled = false;
        }
    }

    avatarForm.addEventListener("submit", event => {
        event.preventDefault();
        saveAvatar("PUT", new FormData(avatarForm));
    });
    remove.addEventListener("click", () => saveAvatar("DELETE"));
}
