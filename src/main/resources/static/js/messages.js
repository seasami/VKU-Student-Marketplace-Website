import { request } from "./marketplace.js";
import { icon, setButtonBusy } from "./ui.js";

const api = "/api/marketplace/conversations";
const id = new URLSearchParams(location.search).get("conversation");
const path = `${api}/${encodeURIComponent(id)}`;
const list = document.querySelector("[data-conversation-list]");
const thread = document.querySelector("[data-conversation]");
const chat = thread.querySelector("[data-messages]");
const form = thread.querySelector("[data-message-form]");
const body = form.elements.namedItem("body");
const submit = form.querySelector('button[type="submit"]');
const status = document.querySelector(".status");
const picker = form.elements.namedItem("image");
const preview = form.querySelector(".image-preview");
const choose = form.querySelector("[data-choose]");
let previewUrl;
let threadList = "";
let lastMessage;
let lastReadThrough;
let pendingRefresh;

function element(tag, text, className) {
    const node = document.createElement(tag);
    node.textContent = text;
    if (className) node.className = className;
    return node;
}

function showError(error) {
    if (error.status === 401) {
        location.replace("/login");
        return;
    }
    status.textContent = error.message;
    status.classList.add("error");
    status.hidden = false;
}

function dateTime(value) {
    const parts = Array.isArray(value) ? value : value.split(/[-T:]/);
    const [year, month, day, hour, minute = "00"] = parts.map(part => String(part).padStart(2, "0"));
    return `${day}/${month}/${year} · ${hour}:${minute}`;
}

function avatar(conversation) {
    const node = element("span",conversation.counterparty.slice(0,1).toUpperCase(),"inbox-avatar");
    node.setAttribute("aria-hidden","true");
    if (conversation.avatar) {
        const image = new Image();
        image.alt = "";
        image.onload = () => node.replaceChildren(image);
        image.src = api + "/" + conversation.id + "/avatar";
    }
    return node;
}

async function loadList() {
    const conversations = await request(api);
    const nextList = JSON.stringify(conversations);
    if (nextList === threadList) return;
    threadList = nextList;
    const links = conversations.map(conversation => {
        const link = element("a","");
        const info = element("span","","thread-info");
        info.append(element("strong",conversation.counterparty),element("small",conversation.preview || conversation.title));
        if (conversation.latest) info.append(element("time",dateTime(conversation.latest)));
        link.append(avatar(conversation),info);
        link.title = conversation.title;
        link.href = "/marketplace/messages?" + new URLSearchParams({ conversation: conversation.id });
        if (conversation.id === id) link.setAttribute("aria-current", "page");
        if (conversation.unreadCount > 0) {
            const count = element("span", String(conversation.unreadCount), "conversation-unread");
            count.setAttribute("aria-label", `${conversation.unreadCount} tin chưa đọc`);
            link.append(count);
        }
        return link;
    });
    list.replaceChildren(...(links.length ? links : [element("p", "Bạn chưa có cuộc trò chuyện nào.", "empty-state")]));
    document.querySelector("[data-conversation-placeholder]").hidden = id !== null || !links.length;
}

async function loadThread() {
    const result = await request(path);
    const conversation = result.thread;
    const heading = thread.querySelector(".thread-heading");
    if (!heading.querySelector(".inbox-avatar")) heading.querySelector("div").before(avatar(conversation));
    heading.querySelector("h2").textContent = conversation.counterparty;
    heading.querySelector("[data-product]").textContent = conversation.title;
    form.hidden = !conversation.canMessage;
    thread.querySelector("[data-conversation-closed]").hidden = conversation.canMessage;
    const newest = result.messages.at(-1)?.id ?? null;
    if (newest !== lastMessage) {
        const newMessages = lastMessage == null ? result.messages :
            result.messages.slice(result.messages.findIndex(item => item.id === lastMessage) + 1);
        const scrollToEnd = lastMessage == null || chat.scrollHeight - chat.scrollTop - chat.clientHeight < 24
            || newMessages.at(-1)?.mine;
        if (lastMessage == null || !result.messages.some(item => item.id === lastMessage)) chat.replaceChildren();
        for (const item of newMessages) {
            const bubble = element("article","",item.mine ? "mine" : "");
            if (item.hasImage) {
                const image = new Image();
                image.alt = "Ảnh tin nhắn";
                image.onload = () => {
                    if (scrollToEnd && bubble === chat.lastElementChild) chat.scrollTop = chat.scrollHeight;
                };
                image.src = "/api/marketplace/messages/" + item.id + "/image";
                bubble.append(image);
            }
            if (item.body) bubble.append(element("p",item.body));
            bubble.append(element("time",dateTime(item.sentAt)));
            if (!item.mine) {
                bubble.classList.add("message-reportable");
                const link = element("a", "", "secondary message-report-action");
                link.href = "/marketplace/report?" + new URLSearchParams({ type: "MESSAGE", messageId: item.id });
                link.setAttribute("aria-label", "Báo cáo tin nhắn");
                link.title = "Báo cáo tin nhắn";
                link.append(icon("flag"));
                bubble.append(link);
            }
            chat.append(bubble);
        }
        if (!result.messages.length) chat.append(element("p", "Chưa có tin nhắn."));
        thread.hidden = false;
        if (scrollToEnd) chat.scrollTop = chat.scrollHeight;
        lastMessage = newest;
    }

    const atEnd = chat.scrollHeight - chat.scrollTop - chat.clientHeight < 24;
    if (newest && newest !== lastReadThrough && conversation.unreadCount > 0 && !document.hidden && atEnd) {
        await request(`${path}/read`, "PUT", { throughMessageId: newest });
        lastReadThrough = newest;
        document.dispatchEvent(new Event("marketplace-notifications-changed"));
    }
}

function refresh() {
    if (!pendingRefresh) {
        const updateThread = id === null ? Promise.resolve() : loadThread();
        const updateList = updateThread.then(loadList, loadList);
        pendingRefresh = Promise.allSettled([updateThread, updateList])
            .then(results => {
                const failed = results.find(result => result.status === "rejected");
                if (failed) showError(failed.reason);
                else status.hidden = true;
            })
            .finally(() => { pendingRefresh = null; });
    }
    return pendingRefresh;
}

function clearImage() {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;
    preview.querySelector("img").removeAttribute("src");
    preview.hidden = true;
    picker.value = "";
    body.required = true;
}

choose.onclick = () => picker.click();
preview.querySelector("button").onclick = clearImage;
picker.onchange = () => {
    const file = picker.files[0];
    if (!file) return clearImage();
    if (!["image/jpeg","image/png"].includes(file.type) || file.size > 5 * 1024 * 1024) {
        clearImage();
        showError(new Error("Chọn ảnh JPEG hoặc PNG tối đa 5 MB."));
        return;
    }
    status.hidden = true;
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = URL.createObjectURL(file);
    preview.querySelector("img").src = previewUrl;
    preview.hidden = false;
    body.required = false;
};

body.addEventListener("keydown", event => {
    if (event.key !== "Enter" || event.isComposing || event.shiftKey ||
            event.ctrlKey || event.altKey || event.metaKey) return;
    event.preventDefault();
    if (!submit.disabled) form.requestSubmit(submit);
});

form.addEventListener("submit", async event => {
    event.preventDefault();
    const value = body.value;
    const file = picker.files[0];
    if (submit.disabled) return;
    choose.disabled = preview.querySelector("button").disabled = true;
    const finish = setButtonBusy(submit, "Đang gửi…");
    status.hidden = true;
    try {
        await request(`${path}/messages`, "POST", file ? new FormData(form) : { body: value });
        if (file) clearImage();
        if (body.value === value) body.value = "";
        await pendingRefresh;
        await refresh();
    } catch (error) {
        showError(error);
    } finally {
        choose.disabled = preview.querySelector("button").disabled = false;
        finish();
    }
});

refresh();
setInterval(() => { if (!document.hidden) refresh(); }, 5000);
document.addEventListener("visibilitychange", () => { if (!document.hidden) refresh(); });
document.addEventListener("marketplace-notifications-read", refresh);
