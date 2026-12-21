import { request, validatePasswordLength } from "./marketplace.js";

const send = document.querySelector("#send-code");
const form = document.querySelector("#reset");
const feedback = document.querySelector("#feedback");
let email;

send?.addEventListener("submit", async event => {
    event.preventDefault();
    const button = send.querySelector("button");
    button.disabled = true;
    const address = send.elements.email.value.trim();
    try {
        await request("/api/account/password/reset-code", "POST", {email: address});
        email = address;
        feedback.textContent = "Nếu email thuộc tài khoản nhân sự đang hoạt động, bạn sẽ nhận mã có hiệu lực 10 phút. Nhập mã tại đây.";
        form.hidden = false;
        form.elements.code.focus();
        let seconds = 60;
        button.textContent = "Gửi lại sau 60 giây";
        const timer = setInterval(() => {
            seconds--;
            button.textContent = seconds ? "Gửi lại sau " + seconds + " giây" : "Gửi lại mã";
            if (!seconds) {
                clearInterval(timer);
                button.disabled = false;
            }
        }, 1000);
    } catch (error) {
        feedback.textContent = error.message;
        button.disabled = false;
    }
});
send?.elements.email.addEventListener("input", () => {
    form.hidden = send.elements.email.value.trim() !== email;
});
form.elements.newPassword.addEventListener("input", event => validatePasswordLength(event.target));
form.addEventListener("submit", async event => {
    event.preventDefault();
    const button = form.querySelector("button[type=submit]");
    button.disabled = true;
    try {
        await request("/api/account/password/reset", "POST", {...Object.fromEntries(new FormData(form)), email});
        form.reset();
        form.hidden = true;
        document.querySelector("#staff")?.remove();
        feedback.textContent = "Đã lưu mật khẩu mới thành công.";
        document.querySelector("#continue").hidden = false;
    } catch (error) {
        feedback.textContent = error.message;
        button.disabled = false;
    }
});
