import { setButtonBusy } from "./ui.js";

const status = document.querySelector(".status");
const authForm = document.querySelector("[data-auth]");
const profileForm = document.querySelector("[data-profile]");

function showMessage(message, isError = false, isSuccess = false) {
    status.hidden = !message;
    status.textContent = message;
    status.classList.toggle("error", isError);
    status.classList.toggle("is-success", isSuccess);
}

export async function request(path, method = "GET", payload) {
    const multipart = payload instanceof FormData;
    const headers = { Accept: "application/json" };
    if (payload !== undefined && !multipart) headers["Content-Type"] = "application/json";
    if (["POST", "PUT", "PATCH", "DELETE"].includes(method.toUpperCase())) {
        const csrf = document.querySelector("[data-csrf]")?.dataset;
        if (!csrf?.csrf || new URL(path, location.href).origin !== location.origin) {
            throw new Error("Không thể xác thực yêu cầu. Vui lòng tải lại trang.");
        }
        headers[csrf.csrfHeader] = csrf.csrf;
    }
    let response;
    try {
        response = await fetch(path, {
            method,
            headers,
            body: payload === undefined || multipart ? payload : JSON.stringify(payload)
        });
    } catch {
        throw new Error("Không kết nối được với máy chủ. Vui lòng thử lại.");
    }

    if (response.status === 204) {
        return null;
    }
    const result = response.headers.get("Content-Type")?.includes("json") ? await response.json() : null;
    if (!response.ok) {
        const error = new Error(result?.message || "Yêu cầu thất bại. Vui lòng thử lại.");
        error.status = response.status;
        if (response.status === 429 && response.headers.has("Retry-After")) {
            error.message = "Vui lòng thử lại sau " + response.headers.get("Retry-After") + " giây.";
        }
        throw error;
    }
    return result;
}

function profileDate(value) {
    if (!value) {
        return "";
    }
    const [year, month, day] = Array.isArray(value) ? value.map(String) : value.split("-");
    return [day.padStart(2, "0"), month.padStart(2, "0"), year.padStart(4, "0")].join("/");
}

export function validatePasswordLength(input) {
    const tooLong = new TextEncoder().encode(input.value).length > Number(input.dataset.maxBytes);
    input.setCustomValidity(tooLong ? "Mật khẩu quá dài." : "");
}

for (const input of document.querySelectorAll("[data-max-bytes]")) {
    input.addEventListener("input", () => validatePasswordLength(input));
    input.form?.addEventListener("reset", () => input.setCustomValidity(""));
}

if (authForm) {
    const action = authForm.dataset.auth;
    const sendCode = authForm.querySelector("[data-send-code]");
    const submit = authForm.querySelector("button[type=submit]");
    const password = authForm.querySelector("[data-max-bytes]");
    let verificationRequired = false;
    if (action === "login" && new URLSearchParams(location.search).has("registered")) {
        showMessage("Đăng ký thành công. Bạn có thể đăng nhập.", false, true);
    }
    if (sendCode) {
        const email = authForm.elements.namedItem("email");
        const code = authForm.elements.namedItem("code");
        const fields = authForm.querySelector("[data-verification-fields]");
        request("/api/auth/register/options").then(options => {
            verificationRequired = options.emailVerificationRequired;
            fields.hidden = !verificationRequired;
            code.disabled = !verificationRequired;
            sendCode.disabled = !verificationRequired;
            submit.disabled = false;
        }).catch(error => showMessage(error.message, true));
        email.addEventListener("input", () => {
            code.value = "";
            showMessage("");
        });
        sendCode.addEventListener("click", async () => {
            if (!email.reportValidity()) {
                return;
            }
            const address = email.value;
            const finish = setButtonBusy(sendCode, "Đang gửi mã…");
            submit.disabled = true;
            showMessage("");
            try {
                const result = await request("/api/auth/register/code", "POST", { email: address });
                if (email.value === address) {
                    showMessage(result.message, false, true);
                    code.value = "";
                    code.focus();
                }
            } catch (error) {
                if (email.value === address) {
                    showMessage(error.message, true);
                }
            } finally {
                finish();
                submit.disabled = false;
            }
        });
    }
    authForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (password) {
            validatePasswordLength(password);
            if (!password.reportValidity()) {
                return;
            }
        }
        const finish = setButtonBusy(submit, action === "register" ? "Đang đăng ký…" : "Đang đăng nhập…");
        if (verificationRequired) {
            sendCode.disabled = true;
        }
        showMessage("");
        try {
            const payload = Object.fromEntries(new FormData(authForm));
            if (payload.linkGoogle) payload.linkGoogle = true;
            const result = await request(`/api/auth/${action}`, "POST", payload);
            const next = new URLSearchParams(location.search).get("next");
            const listingPath = typeof next === "string" && /^\/marketplace\/[0-9]+$/.test(next) ? next : null;
            const destination = result.nextPage === "/marketplace" && listingPath ? listingPath : result.nextPage;
            location.assign(action === "register" ? "/login?registered=1" : destination);
        } catch (error) {
            showMessage(error.message, true);
        } finally {
            finish();
            if (verificationRequired) {
                sendCode.disabled = false;
            }
        }
    });
}

if (profileForm) {
    const basePath = `/api/${profileForm.dataset.profile}`;
    let userId;

    function handleProfileError(error) {
        if (error.status === 401 || error.status === 403) {
            location.replace("/access-denied");
            return;
        }
        showMessage(error.message, true);
    }

    async function loadProfile() {
        try {
            const result = profileForm.dataset.onboarding === "true"
                ? { userId: "google" }
                : await request(basePath + "/me");
            userId = result.userId;
            for (const field of profileForm.querySelectorAll("input, select, textarea")) {
                const value = result.profile?.[field.name];
                field.value = field.name === "dob" ? profileDate(value) : (value ?? "");
            }
            profileForm.querySelector("fieldset").disabled = false;
            showMessage("");
        } catch (error) {
            handleProfileError(error);
        }
    }

    profileForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const submit = profileForm.querySelector("button[type=submit]");
        submit.disabled = true;
        showMessage("");
        try {
            const payload = Object.fromEntries(new FormData(profileForm));
            const result = await request(`${basePath}/${encodeURIComponent(userId)}/profile`, "PUT", payload);
            if (result.nextPage) {
                location.assign(result.nextPage);
                return;
            }
            showMessage(result.message);
        } catch (error) {
            handleProfileError(error);
        } finally {
            submit.disabled = false;
        }
    });
    loadProfile();
}

for (const opener of document.querySelectorAll('.account-settings [aria-haspopup="dialog"]')) {
    const dialog = document.getElementById(opener.getAttribute("aria-controls"));
    const form = dialog.querySelector("form");
    const close = dialog.querySelector("[data-close-dialog]");
    opener.addEventListener("click", () => dialog.showModal());
    close.addEventListener("click", () => dialog.close());
    dialog.addEventListener("close", () => {
        form.reset();
        for (const field of form.querySelectorAll("input")) field.setCustomValidity("");
        const notice = dialog.querySelector("[data-password-status]");
        if (notice) {
            notice.hidden = true;
            dialog.querySelector("[data-password-editor]").hidden = false;
            dialog.querySelector("[data-password-success]").hidden = true;
        }
    });
}

const rename = document.querySelector("[data-rename]");
if (rename) {
    const field = rename.elements.namedItem("username");
    const button = rename.querySelector("button");
    const hint = document.querySelector("[data-rename-hint]");
    const opener = document.querySelector('[aria-controls="rename-dialog"]');
    const notice = rename.querySelector(".hint");
    opener.addEventListener("click", () => { notice.textContent = hint.textContent; });
    async function username(save) {
        button.disabled = true;
        try {
            const result = await request("/api/students/me/username", save ? "PUT" : "GET",
                save ? { username: field.value.trim() } : undefined);
            opener.disabled = Boolean(result.nextChange);
            hint.textContent = result.nextChange
                ? "Có thể đổi tên từ " + result.nextChange + "."
                : "Được đổi tên người dùng 30 ngày một lần.";
            if (save) location.reload();
        } catch (error) {
            (save ? notice : hint).textContent = error.message;
        } finally {
            button.disabled = false;
        }
    }
    rename.addEventListener("submit", event => {
        event.preventDefault();
        username(true);
    });
    username(false);
}
