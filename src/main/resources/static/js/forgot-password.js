import { request } from "./marketplace.js";

const send = document.querySelector("#send-code");
const reset = document.querySelector("#reset");
const feedback = document.querySelector("#feedback");
const title = document.querySelector("#recovery-title");
const instructions = document.querySelector("#instructions");
const initialText = instructions.textContent;
const resend = document.querySelector("#resend");
const editEmail = document.querySelector("#edit-email");
const save = reset.querySelector("button[type=submit]");
let email;
let timer;

function showStep(text, description) {
    title.textContent = text;
    document.title = text + " · VKU Marketplace";
    instructions.textContent = description;
    feedback.hidden = true;
}

function showError(error) {
    feedback.textContent = error.message;
    feedback.classList.add("error");
    feedback.hidden = false;
}

if (send) {
    const submit = send.querySelector("button");
    const address = send.elements.email;

    function startCountdown() {
        const deadline = Date.now() + 60000;
        function tick() {
            const remaining = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
            const wait = "Gửi lại sau " + remaining + " giây";
            submit.disabled = remaining > 0;
            resend.disabled = submit.disabled || save.disabled;
            submit.textContent = remaining ? wait : "Gửi mã xác nhận";
            resend.textContent = remaining ? wait : "Gửi lại mã";
            if (!remaining) clearInterval(timer);
        }
        timer = setInterval(tick, 1000);
        tick();
    }

    async function sendCode() {
        const value = address.value.trim();
        address.readOnly = submit.disabled = resend.disabled = editEmail.disabled = save.disabled = true;
        feedback.hidden = true;
        try {
            await request("/api/account/password/reset-code", "POST", { email: value });
            email = value;
            showStep("Đặt lại mật khẩu", "Nếu tài khoản đang hoạt động, bạn sẽ nhận mã gồm 6 chữ số tại " + email + ". Mã có hiệu lực 10 phút.");
            send.hidden = true;
            reset.hidden = false;
            reset.elements.code.value = "";
            reset.elements.code.focus();
            save.disabled = false;
            startCountdown();
        } catch (error) {
            showError(error);
            submit.disabled = resend.disabled = false;
        } finally {
            address.readOnly = editEmail.disabled = save.disabled = false;
        }
    }

    send.addEventListener("submit", event => {
        event.preventDefault();
        if (!submit.disabled) sendCode();
    });
    resend.addEventListener("click", sendCode);
    editEmail.addEventListener("click", () => {
        reset.reset();
        reset.hidden = true;
        send.hidden = false;
        showStep("Quên mật khẩu?", initialText);
        address.focus();
    });
}

reset.addEventListener("submit", async event => {
    event.preventDefault();
    if (save.disabled) return;
    save.disabled = true;
    if (editEmail) editEmail.disabled = true;
    if (resend) resend.disabled = true;
    feedback.hidden = true;
    try {
        await request("/api/account/password/reset", "POST", { ...Object.fromEntries(new FormData(reset)), email });
        clearInterval(timer);
        reset.reset();
        reset.hidden = true;
        showStep("Đã đặt lại mật khẩu", "Mật khẩu mới của bạn đã được lưu thành công.");
        document.querySelector(".auth-back").hidden = true;
        const next = document.querySelector("#continue");
        next.hidden = false;
        next.focus();
    } catch (error) {
        showError(error);
        save.disabled = false;
        if (editEmail) editEmail.disabled = false;
        if (resend) resend.disabled = send.querySelector("button").disabled;
    }
});
