import { request } from "./marketplace.js";
import { badge, setButtonBusy } from "./ui.js";

const api = "/api/marketplace/wallet";
const adminRequests = "/api/admin/withdrawals";
const feeRules = "/api/admin/fee-rules";
const status = document.querySelector(".status");
const seller = document.querySelector("[data-seller-wallet]");
const admin = document.querySelector("[data-admin-wallet]");
const money = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 2 });
const labels = { PENDING: "Chờ xử lý", APPROVED: "Đã duyệt", REJECTED: "Đã từ chối", CANCELLED: "Đã hủy",
    SALE_CREDIT: "Tiền bán hàng", WITHDRAWAL_HOLD: "Giữ tiền", WITHDRAWAL_RELEASE: "Hoàn tiền giữ",
    WITHDRAWAL_PAID: "Đã rút mô phỏng", REFUND_DEBIT: "Trừ tiền hoàn hàng", ADJUSTMENT: "Điều chỉnh" };
let busy = false;

function node(tag, text) {
    const element = document.createElement(tag);
    element.textContent = text;
    return element;
}

function showError(error) {
    status.textContent = error.message;
    status.classList.add("error");
    status.hidden = false;
}

function button(label, handler) {
    const control = node("button", label);
    control.type = "button";
    control.className = "secondary";
    control.addEventListener("click", handler);
    return control;
}

function dateTime(value) {
    if (!value) return "Không giới hạn";
    const [year, month, day, hour, minute = 0] = Array.isArray(value) ? value : value.split(/[-T:]/);
    const pad = part => String(part).padStart(2, "0");
    return `${pad(day)}/${pad(month)}/${year} ${pad(hour)}:${pad(minute)}`;
}

function rows(container, items, render, empty) {
    container.replaceChildren(...(items.length ? items.map(render) : [node("p", empty)]));
}

async function change(control, run) {
    if (busy) return;
    busy = true;
    const finish = setButtonBusy(control, "Đang xử lý…");
    status.hidden = true;
    try {
        await run();
        await load();
    } catch (error) {
        showError(error);
    } finally {
        busy = false;
        finish();
    }
}

function withdrawalRow(item) {
    const row = node("article", "");
    const owner = admin ? ` · Người bán #${item.sellerId}` : "";
    row.className = "wallet-entry";
    const date = node("p", ` · ${dateTime(item.requestedAt)}`);
    date.prepend(badge(labels[item.status], item.status));
    row.append(node("h3", `#${item.id}${owner} · ${money.format(item.amount)}`), date);
    if (item.sellerNote) row.append(node("p", item.sellerNote));
    if (item.adminNote) row.append(node("p", `Kết quả: ${item.adminNote}`));
    if (item.status !== "PENDING") return row;
    if (seller) {
        row.append(button("Hủy yêu cầu", event => change(event.currentTarget,
            () => request(`${api}/withdrawals/${item.id}`, "DELETE"))));
    } else {
        const label = node("label", "Ghi chú xử lý");
        const note = node("textarea", "");
        note.maxLength = 500;
        label.append(note);
        const decision = (control, action) => change(control, () => request(`${adminRequests}/${item.id}/decision`,
            "POST", { action, note: note.value }));
        row.append(label, button("Duyệt mô phỏng", event => decision(event.currentTarget, "APPROVE")),
            button("Từ chối", event => decision(event.currentTarget, "REJECT")));
    }
    return row;
}

function feeRow(fee) {
    const row = node("article", "");
    const percent = new Intl.NumberFormat("vi-VN", { style: "percent", maximumFractionDigits: 4 }).format(fee.rate);
    row.className = "wallet-entry";
    row.append(node("h3", `Phí ${percent}`), badge(fee.active ? "Đã bật" : "Đã ngừng", fee.active ? "ACTIVE" : "INACTIVE"),
        node("p", `${dateTime(fee.effectiveFrom)} – ${dateTime(fee.effectiveTo)}`));
    if (fee.active) row.append(button("Ngừng áp dụng", event => change(event.currentTarget,
        () => request(`${feeRules}/${fee.id}`, "DELETE"))));
    return row;
}

async function load() {
    if (seller) {
        const data = await request(api);
        seller.querySelector("[data-balance]").textContent = `Khả dụng: ${money.format(data.balance.available)} · Đang giữ: ${money.format(data.balance.held)}`;
        rows(seller.querySelector("[data-requests]"), data.withdrawals, withdrawalRow, "Chưa có yêu cầu rút.");
        rows(seller.querySelector("[data-ledger]"), data.entries, item =>
            node("p", `${labels[item.type]} · ${money.format(item.amount)} · ${dateTime(item.createdAt)}`), "Chưa có giao dịch ví.");
    } else {
        const current = admin.querySelector("[data-withdrawal-filter]").value;
        const query = current ? "?" + new URLSearchParams({ status: current }) : "";
        const [withdrawals, fees] = await Promise.all([request(adminRequests + query), request(feeRules)]);
        if (current !== admin.querySelector("[data-withdrawal-filter]").value) return;
        rows(admin.querySelector("[data-requests]"), withdrawals, withdrawalRow, "Không có yêu cầu rút.");
        rows(admin.querySelector("[data-fees]"), fees, feeRow, "Chưa có quy tắc phí.");
    }
}

const withdrawal = seller?.querySelector("[data-withdrawal-form]");
withdrawal?.addEventListener("submit", event => {
    event.preventDefault();
    change(event.submitter, async () => {
        await request(api + "/withdrawals", "POST", Object.fromEntries(new FormData(withdrawal)));
        withdrawal.reset();
    });
});
const fee = admin?.querySelector("[data-fee-form]");
fee?.addEventListener("submit", event => {
    event.preventDefault();
    const input = new FormData(fee);
    change(event.submitter, async () => {
        await request(feeRules, "POST", { rate: (Number(input.get("percent")) / 100).toFixed(6),
            effectiveFrom: input.get("effectiveFrom") || null, effectiveTo: input.get("effectiveTo") || null });
        fee.reset();
    });
});
admin?.querySelector("[data-withdrawal-filter]").addEventListener("change", () => load().catch(showError));
load().then(() => { if (!busy) status.hidden = true; }).catch(showError);
