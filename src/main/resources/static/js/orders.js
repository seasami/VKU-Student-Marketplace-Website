import { request } from "./marketplace.js";

const api = "/api/marketplace/orders";
const status = document.querySelector(".status");
const list = document.querySelector("[data-order-list]");
const detail = document.querySelector("[data-order-detail]");
const money = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND" });
const statuses = {
    PENDING_SELLER: "Chờ người bán", REJECTED: "Đã từ chối", PENDING_PAYMENT: "Chờ thanh toán mô phỏng",
    PAID_COD: "Đã mô phỏng thanh toán tiền mặt", PAID_BANK_TRANSFER: "Đã mô phỏng chuyển khoản",
    AWAITING_CONFIRMATION: "Chờ hai bên xác nhận", COMPLETED: "Hoàn tất", CANCELLED: "Đã hủy",
    DISPUTED: "Đang tranh chấp", EXPIRED: "Đã hết hạn"
};
const actions = {
    ACCEPT: "Chấp nhận", REJECT: "Từ chối", CANCEL: "Hủy giao dịch", PAY: "Thanh toán mô phỏng",
    START_CONFIRMATION: "Bắt đầu xác nhận giao nhận", CONFIRM: "Xác nhận giao nhận"
};

function text(tag, value) {
    const node = document.createElement(tag);
    node.textContent = value;
    return node;
}

function notify(message, isError = false) {
    status.hidden = !message;
    status.textContent = message;
    status.classList.toggle("error", isError);
}

function report(error) {
    if (error.status === 401 || error.status === 403) location.replace("/access-denied");
    else notify(error.message, true);
}

function dateTime(value) {
    const parts = Array.isArray(value) ? value : value.split(/[-T:]/);
    const [year, month, day, hour, minute] = parts.map(part => String(part).padStart(2, "0"));
    return `${day}/${month}/${year} · ${hour}:${minute}`;
}

if (list) {
    request(api).then(orders => {
        const rows = orders.map(order => {
            const row = document.createElement("article");
            row.className = "card manage-row";
            const body = document.createElement("div");
            const heading = text("h2", "");
            const link = text("a", order.title);
            link.href = `/marketplace/orders/${encodeURIComponent(order.id)}`;
            heading.append(link);
            const meta = text("p", `${order.role === "BUYER" ? "Mua" : "Bán"} · ${order.counterparty} · ${money.format(order.amount)}`);
            meta.className = "listing-meta";
            body.append(heading, meta);
            row.append(body, text("span", statuses[order.status] || order.status));
            return row;
        });
        list.querySelector("[data-orders]").replaceChildren(...rows);
        notify(orders.length ? "" : "Bạn chưa có giao dịch nào.");
    }).catch(report);
}

if (detail) {
    const id = location.pathname.split("/").at(-1);
    const path = `${api}/${encodeURIComponent(id)}`;
    const area = detail.querySelector("[data-order-content]");
    const buttons = detail.querySelector("[data-trade-actions]");
    const cancel = detail.querySelector("[data-cancel-form]");
    const message = detail.querySelector("[data-message-form]");
    const review = detail.querySelector("[data-review-form]");
    const reload = detail.querySelector("[data-reload]");
    const reviewSection = detail.querySelector("[data-review-section]");
    let busy = false;

    async function execute(run) {
        if (busy) return;
        busy = true;
        reload.disabled = true;
        try {
            await run();
            await load();
        } catch (error) {
            report(error);
        } finally {
            busy = false;
            reload.disabled = false;
        }
    }

    function actionButton(code) {
        const button = text("button", actions[code]);
        button.type = "button";
        if (code === "CANCEL" || code === "REJECT") button.className = "secondary";
        button.addEventListener("click", () => {
            if (busy) return;
            if (code === "CANCEL") {
                cancel.hidden = false;
                cancel.elements.namedItem("reason").focus();
                return;
            }
            execute(() => request(`${path}/actions`, "POST", { action: code }));
        });
        return button;
    }

    async function load() {
        const result = await request(path);
        const order = result.order;
        detail.querySelector("[data-order-title]").textContent = order.title;
        detail.querySelector("[data-trade-status]").textContent = statuses[order.status] || order.status;
        const facts = detail.querySelector("[data-trade-facts]");
        const values = [
            [order.role === "BUYER" ? "Người bán" : "Người mua", order.counterparty],
            ["Số lượng", order.quantity], ["Tổng tiền", money.format(order.amount)],
            ["Thanh toán mô phỏng", order.paymentMethod === "COD" ? "Tiền mặt (COD)" : "Chuyển khoản"]
        ];
        if (order.status === "AWAITING_CONFIRMATION" || order.status === "COMPLETED") {
            values.push(["Người mua", result.buyerConfirmed ? "Đã xác nhận" : "Chưa xác nhận"],
                ["Người bán", result.sellerConfirmed ? "Đã xác nhận" : "Chưa xác nhận"]);
        }
        facts.replaceChildren(...values.flatMap(([label, value]) => [text("dt", label), text("dd", value)]));
        buttons.replaceChildren(...result.actions.filter(action => action in actions).map(actionButton));
        if (!result.actions.includes("CANCEL")) cancel.hidden = true;
        const timeline = detail.querySelector("[data-history]");
        timeline.replaceChildren(...result.history.map(event => {
            const row = text("li", "");
            row.append(text("strong", statuses[event.status] || event.status));
            const meta = text("p", `${dateTime(event.at)}${event.note ? " · " + event.note : ""}`);
            meta.className = "hint";
            row.append(meta);
            return row;
        }));
        const chat = detail.querySelector("[data-messages]");
        chat.replaceChildren(...result.messages.map(item => {
            const bubble = text("article", "");
            bubble.className = item.mine ? "order-message mine" : "order-message";
            const meta = text("span", `${item.mine ? "Bạn" : order.counterparty} · ${dateTime(item.at)}`);
            meta.className = "hint";
            bubble.append(meta, text("p", item.body));
            return bubble;
        }));
        if (!result.messages.length) chat.append(text("p", "Chưa có tin nhắn."));
        chat.scrollTop = chat.scrollHeight;
        message.hidden = !result.canMessage;
        detail.querySelector("[data-chat-closed]").hidden = result.canMessage;
        const existing = detail.querySelector("[data-saved-review]");
        const canReview = result.actions.includes("REVIEW");
        reviewSection.hidden = !(result.rating || canReview);
        review.hidden = !canReview;
        existing.hidden = !result.rating;
        if (result.rating) {
            existing.textContent = `${result.rating.score}/5 sao${result.rating.comment ? " · " + result.rating.comment : ""}`;
        }
        area.hidden = false;
        notify("");
    }

    function submit(form, suffix, payload) {
        form.addEventListener("submit", event => {
            event.preventDefault();
            if (busy) return;
            const button = form.querySelector("button[type=submit]");
            button.disabled = true;
            execute(async () => {
                await request(`${path}/${suffix}`, "POST", payload(new FormData(form)));
                form.reset();
            }).finally(() => { button.disabled = false; });
        });
    }

    submit(cancel, "actions", data => ({ action: "CANCEL", reason: data.get("reason") }));
    submit(message, "messages", data => ({ body: data.get("body") }));
    submit(review, "review", data => ({ rating: Number(data.get("rating")), comment: data.get("comment") }));
    detail.querySelector("[data-close-cancel]").addEventListener("click", () => { cancel.hidden = true; });
    reload.addEventListener("click", () => execute(() => {}));
    execute(() => {});
}
