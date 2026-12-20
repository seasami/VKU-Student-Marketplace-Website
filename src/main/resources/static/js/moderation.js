import { request } from "./marketplace.js";
import { showReview, inspect } from "./admin-review.js";
import { badge } from "./ui.js";

const reportForm = document.querySelector("[data-report-form]");
const adminPanel = document.querySelector("[data-admin-panel]");
const statuses = {
    ESCALATED: "Đã chuyển Admin", PENDING: "Chờ xử lý", IN_PROGRESS: "Đang xử lý", RESOLVED: "Đã xử lý", DISMISSED: "Bác bỏ",
    ACTIVE: "Hoạt động", INACTIVE: "Ngừng hoạt động", LOCKED: "Đã khóa", DISABLED: "Đã vô hiệu hóa",
    DRAFT: "Bản nháp", HIDDEN: "Đã ẩn", SOLD: "Đã bán", REMOVED: "Đã gỡ"
};
const targetTypes = { PRODUCT: "Tin đăng", USER: "Tài khoản", MESSAGE: "Tin nhắn", REVIEW: "Đánh giá" };
const roles = { STUDENT: "Sinh viên", MODERATOR: "Kiểm duyệt viên", ADMIN: "Quản trị viên" };
const money = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND" });

function node(tag, content, className) {
    const element = document.createElement(tag);
    if (content != null) element.textContent = content;
    if (className) element.className = className;
    return element;
}

function notify(area, message, isError = false) {
    area.hidden = !message;
    area.textContent = message;
    area.classList.toggle("error", isError);
}

function dateTime(value) {
    const parts = Array.isArray(value) ? value : value.split(/[-T:]/);
    const [year, month, day, hour, minute = "00"] = parts.map(part => String(part).padStart(2, "0"));
    return `${day}/${month}/${year} · ${hour}:${minute}`;
}

function button(label, onClick) {
    const element = node("button", label, "secondary");
    element.type = "button";
    element.addEventListener("click", onClick);
    return element;
}

function tableRow(title, label, code, ...lines) {
    const row = node("tr");
    const details = node("td", null, "admin-row-details");
    details.append(node("h2", title), ...lines.map(line => node("p", line)));
    const state = node("td");
    state.append(badge(label || code, code));
    const actions = node("td");
    row.append(details, state, actions);
    return { row, details, actions };
}

if (reportForm) {
    const status = document.querySelector(".report-layout .status");
    const type = reportForm.elements.namedItem("type");
    const submit = reportForm.querySelector('button[type="submit"]');
    const params = new URLSearchParams(location.search);
    if (Object.hasOwn(targetTypes, params.get("type"))) type.value = params.get("type");
    for (const fieldName of ["username", "productId", "messageId", "reviewId"]) {
        reportForm.elements.namedItem(fieldName).value = params.get(fieldName) ?? "";
    }

    function showTarget() {
        for (const field of reportForm.querySelectorAll("[data-target]")) {
            field.hidden = field.dataset.target !== type.value;
            field.querySelector("input").disabled = field.hidden;
        }
    }

    type.addEventListener("change", showTarget);
    showTarget();
    reportForm.addEventListener("submit", async event => {
        event.preventDefault();
        if (submit.disabled) return;
        const payload = Object.fromEntries(new FormData(reportForm));
        submit.disabled = true;
        notify(status, "Đang gửi báo cáo…");
        try {
            const result = await request("/api/marketplace/reports", "POST", payload);
            reportForm.elements.namedItem("reason").value = "";
            reportForm.elements.namedItem("details").value = "";
            notify(status, `Đã gửi báo cáo #${result.id}.`);
        } catch (error) {
            notify(status, error.message, true);
        } finally {
            submit.disabled = false;
        }
    });
}

if (adminPanel) {
    const tabs = [...document.querySelectorAll(".admin-nav [data-tab]")];
    const status = adminPanel.querySelector(".status");
    const results = adminPanel.querySelector("[data-admin-results]");
    const search = adminPanel.querySelector("[data-admin-search]");
    const reportFilter = adminPanel.querySelector("[data-report-filter]");
    const reportStatus = reportFilter.querySelector("select");
    const newItem = adminPanel.querySelector("[data-new-item]");
    const categoryEditor = adminPanel.querySelector("[data-category-editor]");
    const categoryForm = categoryEditor.querySelector("form");
    const accountEditor = adminPanel.querySelector("[data-account-editor]");
    const accountForm = accountEditor.querySelector("form");
    let activeTab;
    let rows = [];
    let requestVersion = 0;
    let loaded = false;
    let busy = false;
    let categoryId;

    function closeEditors() {
        categoryEditor.hidden = accountEditor.hidden = true;
    }

    function openCategory(category) {
        closeEditors();
        categoryId = category?.id;
        categoryEditor.querySelector("h2").textContent = category ? "Sửa danh mục" : "Thêm danh mục";
        const fields = categoryForm.elements;
        categoryForm.reset();
        fields.parentId.replaceChildren(new Option("Danh mục gốc", ""), ...rows
            .filter(parent => parent.id !== categoryId)
            .map(parent => new Option(parent.name, parent.id)));
        fields.name.value = category?.name ?? "";
        fields.parentId.value = category?.parentId ?? "";
        fields.description.value = category?.description ?? "";
        fields.status.value = category?.status ?? "ACTIVE";
        categoryEditor.hidden = false;
        fields.name.focus();
    }

    async function change(path, method, payload, message, onSuccess) {
        if (busy) return;
        busy = true;
        notify(status, "Đang lưu thay đổi…");
        try {
            await request(path, method, payload);
            onSuccess?.();
            if (activeTab) await load(message);
        } catch (error) {
            notify(status, error.message, true);
        } finally {
            busy = false;
        }
    }

    function reportRow(report) {
        const path = `/api/admin/reports/${report.id}`;
        const { row, details, actions: actionsCell } = tableRow(`Báo cáo #${report.id}`, statuses[report.status], report.status,
            `${targetTypes[report.type]} #${report.targetId}${report.target ? ` · ${report.target}` : ""}`,
            `Người gửi: ${report.reporter} · ${dateTime(report.createdAt)}`, `Lý do: ${report.reason}`);
        if (report.details) details.append(node("p", report.details, "case-detail"));
        if (report.handler) details.append(node("p", `Người xử lý: ${report.handler}`));
        if (report.handledAt) details.append(node("p", `Thời điểm xử lý: ${dateTime(report.handledAt)}`));
        if (report.resolutionNote) details.append(node("p", `Kết quả: ${report.resolutionNote}`, "case-detail"));
        if (["PENDING", "IN_PROGRESS", "ESCALATED"].includes(report.status)) {
            const form = node("form", null, "report-resolution");
            const outcome = node("label", "Trạng thái xử lý");
            const select = node("select");
            select.append(new Option(statuses.RESOLVED, "RESOLVED"), new Option(statuses.DISMISSED, "DISMISSED"));
            outcome.append(select);
            const noteLabel = node("label", "Kết quả xử lý");
            const note = node("textarea");
            note.required = true;
            note.maxLength = 500;
            note.rows = 3;
            noteLabel.append(note);
            const actions = node("div", null, "marketplace-actions");
            const save = node("button", "Lưu kết quả");
            save.type = "submit";
            actions.append(save);
            if (report.status === "PENDING") {
                actions.append(button("Bắt đầu xử lý", () => change(path, "PUT", { status: "IN_PROGRESS" }, "Đã bắt đầu xử lý báo cáo.")));
            }
            form.append(outcome, noteLabel, actions);
            form.addEventListener("submit", event => {
                event.preventDefault();
                change(path, "PUT", { status: select.value, note: note.value }, "Đã lưu kết quả xử lý báo cáo.");
            });
            actionsCell.append(form);
        }
        return row;
    }

    function categoryRow(category) {
        const parent = rows.find(item => item.id === category.parentId);
        const { row, details, actions: actionsCell } = tableRow(category.name, statuses[category.status], category.status,
            `#${category.id} · ${parent?.name ?? "Danh mục gốc"}`);
        if (category.description) details.append(node("p", category.description));
        const actions = node("div", null, "marketplace-actions");
        actions.append(button("Sửa", () => openCategory(category)), button("Xóa", () => {
            if (confirm(`Xóa danh mục ${category.name}?`)) {
                change(`/api/admin/categories/${category.id}`, "DELETE", undefined, "Đã xóa danh mục.", closeEditors);
            }
        }));
        actionsCell.append(actions);
        return row;
    }

    function accountRow(account) {
        const { row, actions: actionsCell } = tableRow(account.username, statuses[account.status], account.status,
            `#${account.id} · ${account.email}`, roles[account.role]);
        actionsCell.append(button("Chi tiết", () => inspect("accounts", account.id)));
        if (account.current) {
            actionsCell.append(node("p", "Tài khoản đang dùng"));
            return row;
        }
        const actions = node("div", null, "marketplace-actions");
        const select = node("select");
        select.setAttribute("aria-label", `Trạng thái của ${account.username}`);
        for (const code of ["ACTIVE", "LOCKED", "DISABLED"]) select.append(new Option(statuses[code], code));
        select.value = account.status;
        const path = `/api/admin/accounts/${account.id}`;
        const duration = node("select");
        duration.setAttribute("aria-label", "Thời hạn khóa");
        duration.append(new Option("Vô thời hạn", ""), ...[1,3,7,30].map(n => new Option(n + " ngày", n)));
        const reason = node("textarea");
        reason.placeholder = "Lý do khóa tài khoản";
        reason.setAttribute("aria-label", reason.placeholder);
        reason.maxLength = 500;
        const toggle = () => { duration.hidden = reason.hidden = select.value !== "LOCKED"; };
        select.addEventListener("change", toggle);
        toggle();
        actions.append(select, duration, reason, button("Lưu trạng thái", () => {
            const payload = { status: select.value };
            if (select.value === "LOCKED") {
                payload.days = Number(duration.value) || null;
                payload.reason = reason.value.trim();
                if (!payload.reason) return reason.focus();
            }
            change(path + "/status", "PUT", payload, "Đã lưu trạng thái tài khoản.");
        }));
        if (account.status === "DISABLED") {
            actions.append(button("Xóa tài khoản", () => {
                if (confirm(`Xóa tài khoản ${account.username}?`)) {
                    change(path, "DELETE", undefined, "Đã xóa tài khoản.");
                }
            }));
        }
        actionsCell.append(actions);
        return row;
    }

    function listingRow(listing) {
        const statusLabel = listing.status === "ACTIVE" ? "Đang hiển thị" : statuses[listing.status];
        const { row, actions: actionsCell } = tableRow(listing.title, statusLabel, listing.status,
            `#${listing.id} · ${listing.seller} · ${listing.category}`,
            `${money.format(listing.price)} · Tồn kho: ${listing.stock}`);
        const actions = node("div", null, "marketplace-actions");
        const setStatus = (code, reason) => change(`/api/admin/listings/${listing.id}/status`, "PUT",
            { status: code, reason }, "Đã lưu trạng thái tin đăng.");
        if (listing.status === "ACTIVE") actions.append(button("Ẩn tin", () => setStatus("HIDDEN")));
        if (listing.status === "HIDDEN" && listing.stock > 0) actions.append(button("Hiện lại", () => setStatus("ACTIVE")));
        if (listing.status !== "REMOVED") {
            const reason = node("textarea");
            reason.placeholder = "Lý do gỡ tin";
            reason.setAttribute("aria-label",reason.placeholder);
            reason.maxLength = 500;
            reason.hidden = true;
            const remove = button("Gỡ tin", () => {
                if (reason.hidden) {
                    reason.hidden = false;
                    remove.textContent = "Xác nhận gỡ tin";
                    cancel.hidden = false;
                    reason.focus();
                } else if (reason.value.trim()) {
                    setStatus("REMOVED",reason.value.trim());
                } else reason.focus();
            });
            const cancel = button("Hủy", () => {
                cancel.hidden = reason.hidden = true;
                remove.textContent = "Gỡ tin";
            });
            cancel.hidden = true;
            actions.append(reason,remove,cancel);
        }
        if (actions.childElementCount) actionsCell.append(actions);
        return row;
    }

    const renderers = { reports: reportRow, categories: categoryRow, accounts: accountRow, listings: listingRow };

    function render() {
        if (!loaded) return;
        const query = search.value.trim().toLocaleLowerCase("vi-VN");
        const matches = rows.filter(row => Object.values(row).some(value => value != null
            && String(statuses[value] ?? targetTypes[value] ?? roles[value] ?? value).toLocaleLowerCase("vi-VN").includes(query)));
        if (!matches.length) {
            results.replaceChildren(node("p", query ? "Không có kết quả phù hợp." : "Chưa có dữ liệu trong mục này.", "empty-state"));
            return;
        }
        const region = node("div", null, "admin-table-wrap");
        region.tabIndex = 0;
        region.setAttribute("role", "region");
        region.setAttribute("aria-labelledby", "admin-section-title");
        const table = node("table", null, "admin-table");
        table.setAttribute("aria-labelledby", "admin-section-title");
        const headings = table.createTHead().insertRow();
        for (const label of ["Thông tin", "Trạng thái", "Thao tác"]) {
            const heading = node("th", label);
            heading.scope = "col";
            headings.append(heading);
        }
        table.createTBody().append(...matches.map(renderers[activeTab]));
        region.append(table);
        results.replaceChildren(region);
    }

    async function load(message = "") {
        const version = ++requestVersion;
        loaded = false;
        newItem.disabled = true;
        results.replaceChildren();
        notify(status, "Đang tải dữ liệu…");
        const filter = activeTab === "reports" && reportStatus.value
            ? `?${new URLSearchParams({ status: reportStatus.value })}` : "";
        try {
            const data = await request(`/api/admin/${activeTab}${filter}`);
            if (version !== requestVersion) return;
            rows = data;
            loaded = true;
            newItem.disabled = false;
            render();
            notify(status, message);
        } catch (error) {
            if (version === requestVersion) {
                const prefix = message ? `${message} Chưa tải lại được danh sách. ` : "";
                notify(status, prefix + error.message, true);
            }
        }
    }

    function activateTab() {
        const hash = location.hash.slice(1);
        ++requestVersion;
        closeEditors();
        const advanced = !tabs.some(tab => tab.dataset.tab === hash);
        results.hidden = status.hidden = adminPanel.querySelector("[data-basic-toolbar]").hidden = advanced;
        for (const tab of tabs) tab.removeAttribute("aria-current");
        showReview(advanced ? hash || "overview" : null);
        if (advanced) {
            activeTab = null;
            return;
        }
        activeTab = tabs.some(tab => tab.dataset.tab === hash) ? hash : "reports";
        for (const tab of tabs) {
            if (tab.dataset.tab === activeTab) {
                tab.setAttribute("aria-current", "page");
                adminPanel.querySelector("[data-admin-section]").textContent = tab.textContent.trim();
            } else tab.removeAttribute("aria-current");
        }
        closeEditors();
        search.value = "";
        reportFilter.hidden = activeTab !== "reports";
        newItem.hidden = activeTab !== "categories" && activeTab !== "accounts";
        newItem.textContent = activeTab === "categories" ? "Thêm danh mục" : "Thêm tài khoản";
        load();
    }

    for (const tab of tabs) {
        tab.addEventListener("click", () => {
            if (location.hash === tab.hash) load();
        });
    }
    for (const close of adminPanel.querySelectorAll("[data-close-editor]")) close.addEventListener("click", closeEditors);
    newItem.addEventListener("click", () => {
        if (busy) return;
        if (activeTab === "categories") {
            openCategory();
        } else {
            closeEditors();
            accountForm.reset();
            accountEditor.hidden = false;
            accountForm.elements.username.focus();
        }
    });
    categoryForm.addEventListener("submit", event => {
        event.preventDefault();
        const payload = Object.fromEntries(new FormData(categoryForm));
        const path = categoryId ? `/api/admin/categories/${categoryId}` : "/api/admin/categories";
        change(path, categoryId ? "PUT" : "POST", payload, "Đã lưu danh mục.", closeEditors);
    });
    accountForm.addEventListener("submit", event => {
        event.preventDefault();
        change("/api/admin/accounts", "POST", Object.fromEntries(new FormData(accountForm)), "Đã tạo tài khoản.", () => {
            accountForm.reset();
            closeEditors();
        });
    });
    search.addEventListener("input", render);
    reportStatus.addEventListener("change", () => load());
    window.addEventListener("hashchange", activateTab);
    activateTab();
}
