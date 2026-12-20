import { request } from "./marketplace.js";
import { badge, setButtonBusy } from "./ui.js";

const api = "/api/marketplace/support";
const id = new URLSearchParams(location.search).get("id");
const path = `${api}/${encodeURIComponent(id)}`;
const actions = `/api/admin/support/${encodeURIComponent(id)}/actions`;
const filter = document.querySelector("[data-ticket-filter]");
const panel = document.querySelector("[data-ticket]");
const status = document.querySelector(".status");
const reply = panel.querySelector("[data-reply-form]");
const resolve = panel.querySelector("[data-resolve-form]");
const claim = panel.querySelector('[data-ticket-action="CLAIM"]');
const close = panel.querySelector('[data-ticket-action="CLOSE"]');
const labels = { OPEN: "Mới", IN_PROGRESS: "Đang xử lý", RESOLVED: "Đã giải quyết", CLOSED: "Đã đóng",
    LOW: "Thấp", NORMAL: "Bình thường", HIGH: "Cao", URGENT: "Khẩn" };
let busy = false;
let listVersion = 0;

function show(message) {
    status.textContent = message;
    status.hidden = !message;
    status.classList.toggle("error", !!message);
}

async function loadList() {
    const version = ++listVersion;
    const query = filter.value ? "?" + new URLSearchParams({ status: filter.value }) : "";
    const tickets = await request(api + query);
    if (version !== listVersion) return;
    const links = tickets.map(ticket => {
        const link = document.createElement("a");
        link.append(`#${ticket.id} · ${ticket.subject} `, badge(labels[ticket.status], ticket.status));
        link.href = "/marketplace/support?" + new URLSearchParams({ id: ticket.id });
        if (ticket.id === id) link.setAttribute("aria-current", "page");
        return link;
    });
    document.querySelector("[data-tickets]").replaceChildren(...(links.length ? links : ["Không có phiếu hỗ trợ."]));
}

async function loadTicket() {
    if (!id) return;
    const data = await request(path);
    panel.querySelector("[data-ticket-title]").textContent = data.ticket.subject;
    panel.querySelector("[data-ticket-status]").replaceChildren(
        badge(labels[data.ticket.status], data.ticket.status), ` · Ưu tiên: ${labels[data.ticket.priority]}`);
    panel.querySelector("[data-ticket-description]").textContent = data.description;
    const result = panel.querySelector("[data-resolution]");
    result.hidden = !data.resolutionNote;
    result.textContent = data.resolutionNote ? `Kết quả: ${data.resolutionNote}` : "";
    panel.querySelector("[data-replies]").replaceChildren(...data.replies.map(item => {
        const bubble = document.createElement("p");
        bubble.className = item.mine ? "order-message mine" : "order-message";
        bubble.textContent = `${item.mine ? "Bạn" : "Phản hồi"}: ${item.body}`;
        return bubble;
    }));
    reply.hidden = !data.canReply;
    claim.hidden = !data.canClaim;
    resolve.hidden = !data.canResolve;
    close.hidden = !data.canClose;
    panel.hidden = false;
}

async function change(control, run, refresh = true) {
    if (busy) return;
    busy = true;
    const finish = setButtonBusy(control, "Đang xử lý…");
    show("");
    try {
        await run();
        if (refresh) await Promise.all([loadList(), loadTicket()]);
    } catch (error) {
        show(error.message);
    } finally {
        busy = false;
        finish();
    }
}

const create = document.querySelector("[data-create-ticket]");
create?.addEventListener("submit", event => {
    event.preventDefault();
    change(event.submitter, async () => {
        const result = await request(api, "POST", Object.fromEntries(new FormData(create)));
        location.assign("/marketplace/support?" + new URLSearchParams({ id: result.id }));
    }, false);
});
reply.addEventListener("submit", event => {
    event.preventDefault();
    change(event.submitter, async () => {
        await request(path + "/messages", "POST", Object.fromEntries(new FormData(reply)));
        reply.reset();
    });
});
resolve.addEventListener("submit", event => {
    event.preventDefault();
    change(event.submitter, async () => {
        await request(actions, "POST", { action: "RESOLVE", note: resolve.elements.note.value });
        resolve.reset();
    });
});
for (const button of [claim, close]) {
    button.addEventListener("click", () => change(button, () => request(actions, "POST", { action: button.dataset.ticketAction })));
}
filter.addEventListener("change", () => loadList().catch(error => show(error.message)));
Promise.all([loadList(), loadTicket()]).then(() => show("")).catch(error => show(error.message));
