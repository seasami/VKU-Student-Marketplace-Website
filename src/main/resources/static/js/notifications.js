import { formatDate } from "./dates.js";
import { request } from "./marketplace.js";
import { icon } from "./ui.js";

const menu = document.querySelector("[data-notification-menu]");
const api = menu.dataset.api;
const toggle = menu.querySelector("summary");
const count = menu.querySelector("[data-notification-count]");
const list = menu.querySelector("[data-notification-list]");
const status = menu.querySelector("[data-notification-status]");
const readAll = menu.querySelector("[data-notification-read-all]");
const clock = new Intl.DateTimeFormat("vi-VN", { dateStyle: "short", timeStyle: "short" });
let requestVersion = 0;
let unreadCount = 0;
let markingAll = false;

function showStatus(message) {
    status.textContent = message;
    status.hidden = !message;
}

function itemLink(item) {
    const row = document.createElement("li");
    const link = document.createElement("a");
    link.className = "notification-item";
    link.href = item.path;
    link.classList.toggle("is-unread", item.unread);
    const text = document.createElement("span");
    text.className = "notification-item-text";
    const title = document.createElement("strong");
    title.textContent = item.title;
    const product = document.createElement("small");
    product.textContent = item.detail ?? item.product;
    const timestamp = document.createElement("small");
    const sentAt = Array.isArray(item.createdAt)
        ? new Date(item.createdAt[0], item.createdAt[1] - 1, ...item.createdAt.slice(2, 6))
        : new Date(item.createdAt);
    timestamp.textContent = menu.closest(".admin-toolbar") ? formatDate(item.createdAt) : clock.format(sentAt);
    text.append(title, product, timestamp);
    if (!menu.closest(".admin-toolbar")) link.append(icon(item.kind === "MESSAGE" ? "message" : "package"));
    link.append(text);
    if (item.unread) {
        const marker = document.createElement("span");
        marker.className = "notification-new";
        marker.textContent = "Mới";
        link.append(marker);
        link.addEventListener("click", async event => {
            if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
            event.preventDefault();
            try {
                await request(`${api}/${item.kind}/${item.id}/read`, "PUT");
                menu.open = false;
                if (link.pathname === location.pathname && link.search === location.search) refresh();
                location.assign(link.href);
            } catch (error) {
                showStatus(error.message);
            }
        });
    }
    row.append(link);
    return row;
}

async function refresh() {
    const version = ++requestVersion;
    try {
        const data = await request(api);
        if (version !== requestVersion) return;
        unreadCount = data.unreadCount;
        count.hidden = unreadCount === 0;
        count.textContent = unreadCount > 99 ? "99+" : String(unreadCount);
        toggle.setAttribute("aria-label", unreadCount ? `Thông báo, ${unreadCount} chưa đọc` : "Thông báo");
        readAll.disabled = unreadCount === 0 || markingAll;
        if (!list.contains(document.activeElement)) list.replaceChildren(...data.items.map(itemLink));
        showStatus(data.items.length ? "" : "Bạn chưa có thông báo.");
    } catch (error) {
        if (version === requestVersion) showStatus(error.message);
    }
}

readAll.addEventListener("click", async () => {
    if (markingAll) return;
    markingAll = true;
    readAll.disabled = true;
    toggle.focus();
    try {
        await request(`${api}/read`, "PUT");
        await refresh();
        document.dispatchEvent(new Event("marketplace-notifications-read"));
    } catch (error) {
        showStatus(error.message);
    } finally {
        markingAll = false;
        readAll.disabled = unreadCount === 0;
    }
});

menu.addEventListener("toggle", () => { if (menu.open) refresh(); });
menu.addEventListener("keydown", event => {
    if (event.key !== "Escape" || !menu.open) return;
    menu.open = false;
    toggle.focus();
});
document.addEventListener("pointerdown", event => {
    if (menu.open && !event.composedPath().includes(menu)) menu.open = false;
});
document.addEventListener("marketplace-notifications-changed", refresh);
document.addEventListener("visibilitychange", () => { if (!document.hidden) refresh(); });
setInterval(() => { if (!document.hidden) refresh(); }, 30000);
refresh();
