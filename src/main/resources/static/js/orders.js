import { request } from "./marketplace.js";
import { badge, styleBadge } from "./ui.js";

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
            row.append(body, badge(statuses[order.status] || order.status, order.status));
            return row;
        });
        list.querySelector("[data-orders]").replaceChildren(...rows);
        notify(orders.length ? "" : "Bạn chưa có giao dịch nào.");
        status.classList.toggle("empty-state", !orders.length);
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
    const transfer = detail.querySelector("[data-transfer-form]");
    const issueCode = transfer.querySelector("[data-issue-code]");
    const issuedCode = transfer.querySelector("[data-issued-code]");
    const reload = detail.querySelector("[data-reload]");
    const reviewSection = detail.querySelector("[data-review-section]");
    let busy = false;
    let chatVersion = 0;
    let polling = false;
    let messageCount = -1;

    async function execute(run) {
        if (busy) return;
        busy = true;
        chatVersion++;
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

    function renderChat(result) {
        const chat = detail.querySelector("[data-messages]");
        if (messageCount !== result.messages.length) {
            const scrollToEnd = messageCount < 0 || chat.scrollHeight - chat.scrollTop - chat.clientHeight < 24
                || result.messages.at(-1)?.mine;
            chat.replaceChildren(...result.messages.map(item => {
                const bubble = text("article", "");
                bubble.className = item.mine ? "order-message mine" : "order-message";
                const meta = text("span", `${item.mine ? "Bạn" : result.order.counterparty} · ${dateTime(item.at)}`);
                meta.className = "hint";
                bubble.append(meta, text("p", item.body));
                if (!item.mine) {
                    const link = text("a", "Báo cáo tin nhắn");
                    link.href = "/marketplace/report?" + new URLSearchParams({ type: "MESSAGE", messageId: item.id });
                    bubble.append(link);
                }
                return bubble;
            }));
            if (!result.messages.length) chat.append(text("p", "Chưa có tin nhắn."));
            if (scrollToEnd) chat.scrollTop = chat.scrollHeight;
            messageCount = result.messages.length;
        }
        message.hidden = !result.canMessage;
        detail.querySelector("[data-chat-closed]").hidden = result.canMessage;
    }

    async function load() {
        const result = await request(path);
        const order = result.order;
        detail.querySelector("[data-order-title]").textContent = order.title;
        const orderState = styleBadge(detail.querySelector("[data-trade-status]"), order.status);
        orderState.textContent = statuses[order.status] || order.status;
        const evidence = detail.querySelector("[data-evidence]");
        evidence.hidden = true;
        if (order.status === "DISPUTED") {
            const [pending] = await request(path + "/evidence");
            if (pending) {
                evidence.querySelector("[data-evidence-question]").textContent = pending.question;
                evidence.hidden = false;
            }
        }
        detail.querySelector("[data-dispute]").hidden = order.status !== "AWAITING_CONFIRMATION";
        const facts = detail.querySelector("[data-trade-facts]");
        const values = [
            [order.role === "BUYER" ? "Người bán" : "Người mua", order.counterparty],
            ["Số lượng", order.quantity], ["Tổng tiền", money.format(order.amount)],
            ["Thanh toán mô phỏng", order.paymentMethod === "COD" ? "Tiền mặt (COD)" : "Chuyển khoản"]
        ];
        if (order.status === "PENDING_PAYMENT" && order.paymentDueAt) {
            values.push(["Hạn thanh toán", dateTime(order.paymentDueAt)]);
        }
        if (order.status === "COMPLETED" && !(result.buyerConfirmed && result.sellerConfirmed)) {
            values.push(["Kết quả", "Hoàn tất theo quyết định của quản trị viên"]);
        } else if (order.status === "AWAITING_CONFIRMATION" || order.status === "COMPLETED") {
            values.push(["Người mua", result.buyerConfirmed ? "Đã xác nhận" : "Chưa xác nhận"],
                ["Người bán", result.sellerConfirmed ? "Đã xác nhận" : "Chưa xác nhận"]);
        }
        facts.replaceChildren(...values.flatMap(([label, value]) => [text("dt", label), text("dd", value)]));
        const transferPending = order.paymentMethod === "BANK_TRANSFER" && result.actions.includes("PAY");
        transfer.hidden = !transferPending;
        if (!transferPending) issuedCode.textContent = "";
        buttons.replaceChildren(...result.actions.filter(action => action in actions && !(action === "PAY" && transferPending))
            .map(actionButton));
        if (result.payment?.status === "REFUNDED") {
            facts.append(text("dt", "Đã hoàn chuyển khoản mô phỏng"), text("dd", money.format(result.payment.amount)));
        } else if (result.payment) {
            const fees = [["Phí mô phỏng", money.format(result.payment.feeAmount)],
                [order.status === "COMPLETED" ? "Người bán thực nhận" : "Người bán dự kiến nhận", money.format(result.payment.sellerNetAmount)]];
            facts.append(...fees.flatMap(([label, value]) => [text("dt", label), text("dd", value)]));
        }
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
        renderChat(result);
        const existing = detail.querySelector("[data-saved-review]");
        const received = detail.querySelector("[data-received-review]");
        const canReview = result.actions.includes("REVIEW");
        reviewSection.hidden = !(result.rating || result.receivedRating || canReview);
        review.hidden = !canReview;
        existing.hidden = !result.rating;
        received.hidden = !result.receivedRating;
        for (const [target, rating, label] of [[existing, result.rating, "Bạn đã đánh giá"],
            [received, result.receivedRating, "Đánh giá bạn nhận được"]]) {
            if (rating) target.textContent = `${label}: ${rating.score}/5 sao${rating.comment ? " · " + rating.comment : ""}`;
        }
        if (result.receivedRating) {
            const link = text("a", "Báo cáo đánh giá");
            link.href = "/marketplace/report?" + new URLSearchParams({ type: "REVIEW", reviewId: result.receivedRating.id });
            received.append(" ", link);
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

    submit(detail.querySelector("[data-evidence]"), "evidence", data => Object.fromEntries(data));
    submit(detail.querySelector("[data-dispute] form"), "disputes", data => Object.fromEntries(data));
    submit(cancel, "actions", data => ({ action: "CANCEL", reason: data.get("reason") }));
    submit(transfer, "actions", data => ({ action: "PAY", paymentCode: data.get("paymentCode") }));
    submit(message, "messages", data => ({ body: data.get("body") }));
    submit(review, "review", data => ({ rating: Number(data.get("rating")), comment: data.get("comment") }));
    detail.querySelector("[data-close-cancel]").addEventListener("click", () => { cancel.hidden = true; });
    reload.addEventListener("click", () => execute(() => {}));
    issueCode.addEventListener("click", () => {
        if (busy) return;
        issueCode.disabled = true;
        execute(async () => {
            const result = await request(path + "/payment-code", "POST");
            issuedCode.textContent = `Mã: ${result.code} · Hết hạn ${dateTime(result.expiresAt)}`;
            transfer.elements.paymentCode.focus();
        }).finally(() => { issueCode.disabled = false; });
    });
    execute(() => {});
    setInterval(async () => {
        if (document.hidden || area.hidden || busy || polling) return;
        const version = chatVersion;
        polling = true;
        try {
            const result = await request(path);
            if (version === chatVersion) renderChat(result);
        } catch (error) {
            if (version === chatVersion && (error.status === 401 || error.status === 403)) report(error);
        } finally {
            polling = false;
        }
    }, 5000);
}
