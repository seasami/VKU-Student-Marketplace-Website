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

function orderTone(state) {
    switch (state) {
        case "PENDING_SELLER":
        case "PENDING_PAYMENT": return "pending";
        case "COMPLETED": return "success";
        case "DISPUTED":
        case "CANCELLED":
        case "REJECTED":
        case "EXPIRED": return "danger";
        default: return "active";
    }
}

function historyItem(event) {
    const row = text("li", "");
    const paid = event.status === "PAID_COD" || event.status === "PAID_BANK_TRANSFER";
    row.dataset.tone = orderTone(event.status);
    const marker = text("span", row.dataset.tone === "danger" ? (event.status === "DISPUTED" ? "!" : "×") : "✓");
    marker.className = "history-marker";
    marker.setAttribute("aria-hidden", "true");
    const label = paid ? "Đã thanh toán mô phỏng" : statuses[event.status] || event.status;
    row.append(marker, text("strong", label), text("time", dateTime(event.at)));
    if (paid) {
        row.append(text("p", event.status === "PAID_COD" ? "Phương thức: Tiền mặt (COD)" : "Phương thức: Chuyển khoản"));
    }
    if (event.note && !(paid && event.note === "Thanh toán mô phỏng")) {
        row.append(text("p", event.note));
    }
    return row;
}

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
    const filters = list.querySelector(".order-filters");
    const tabs = list.querySelectorAll("[data-tab]");
    const groups = {
        pending: ["PENDING_SELLER", "PENDING_PAYMENT"],
        active: ["PAID_COD", "PAID_BANK_TRANSFER", "AWAITING_CONFIRMATION", "DISPUTED"],
        completed: ["COMPLETED"],
        cancelled: ["CANCELLED", "REJECTED", "EXPIRED"]
    };

    function orderRow(order, reviewing) {
        const row = document.createElement("article");
        row.className = "card manage-row";
        const body = document.createElement("div");
        const path = "/marketplace/orders/" + encodeURIComponent(order.id);
        const meta = text("p", "Mã đơn #" + order.id + " · " + order.counterparty + " · " + money.format(order.amount));
        meta.className = "listing-meta";
        body.append(text("h2", order.title), meta);
        row.append(body);
        if (reviewing) {
            const review = order.writtenReview;
            const stars = text("p", "★".repeat(review.score) + "☆".repeat(5 - review.score));
            stars.className = "review-score";
            stars.setAttribute("aria-label", review.score + " trên 5 sao");
            body.append(stars, text("time", dateTime(review.createdAt)));
            if (review.comment) body.append(text("p", review.comment));
        } else {
            const state = badge(statuses[order.status] || order.status, order.status);
            state.dataset.tone = orderTone(order.status);
            row.append(state);
        }
        const link = text("a", "Xem chi tiết");
        link.href = path;
        row.append(link);
        if (!reviewing && order.status === "COMPLETED" && !order.reviewed) {
            const rate = text("a", "Đánh giá");
            rate.href = path + "#order-review";
            rate.className = "secondary";
            row.append(rate);
        }
        return row;
    }

    function render(orders) {
        const params = new URLSearchParams(location.search);
        const tab = [...tabs].find(item => item.dataset.tab === params.get("tab")) || tabs[0];
        for (const item of tabs) {
            if (item === tab) item.setAttribute("aria-current", "page");
            else item.removeAttribute("aria-current");
        }
        const reviewing = tab.dataset.tab === "reviews";
        filters.hidden = reviewing;
        const filter = Object.hasOwn(groups, params.get("status")) ? params.get("status") : "all";
        for (const button of filters.children) {
            button.setAttribute("aria-pressed", String(button.dataset.filter === filter));
        }
        const role = tab.dataset.tab === "sell" ? "SELLER" : "BUYER";
        const visible = reviewing
            ? orders.filter(order => order.writtenReview).sort((a, b) =>
                dateTimeKey(b.writtenReview.createdAt).localeCompare(dateTimeKey(a.writtenReview.createdAt)))
            : orders.filter(order => order.role === role && (filter === "all" || groups[filter].includes(order.status)));
        list.querySelector("[data-orders]").replaceChildren(...visible.map(order => orderRow(order, reviewing)));
        notify(visible.length ? "" : reviewing ? "Bạn chưa viết đánh giá nào." : "Không có đơn hàng phù hợp.");
        status.classList.toggle("empty-state", !visible.length);
    }

    function dateTimeKey(value) {
        return Array.isArray(value) ? value.map(n => String(n).padStart(2, "0")).join("-") : value;
    }

    request(api).then(orders => {
        filters.addEventListener("click", event => {
            const button = event.target.closest("[data-filter]");
            if (!button) return;
            const url = new URL(location.href);
            url.searchParams.set("status", button.dataset.filter);
            history.pushState(null, "", url);
            render(orders);
        });
        addEventListener("popstate", () => render(orders));
        render(orders);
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
                bubble.append(meta);
                if (item.hasImage) {
                    const image = new Image();
                    image.src = "/api/marketplace/messages/" + item.id + "/image";
                    image.alt = "Ảnh tin nhắn";
                    image.onload = () => { if (scrollToEnd) chat.scrollTop = chat.scrollHeight; };
                    bubble.append(image);
                }
                if (item.body) bubble.append(text("p", item.body));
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
        orderState.dataset.tone = orderTone(order.status);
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
        timeline.replaceChildren(...result.history.map(historyItem));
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
        if (location.hash === "#order-review" && !reviewSection.hidden) {
            reviewSection.scrollIntoView();
            history.replaceState(null, "", location.pathname + location.search);
        }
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
