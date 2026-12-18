import { request } from "./marketplace.js";

const api = "/api/marketplace/conversations";
const id = new URLSearchParams(location.search).get("conversation");
const path = `${api}/${encodeURIComponent(id)}`;
const list = document.querySelector("[data-conversation-list]");
const thread = document.querySelector("[data-conversation]");
const chat = thread.querySelector("[data-messages]");
const form = thread.querySelector("[data-message-form]");
const status = document.querySelector(".status");
let threadList = "";
let lastMessage;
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

async function loadList() {
    const conversations = await request(api);
    const nextList = JSON.stringify(conversations);
    if (nextList === threadList) return;
    threadList = nextList;
    const links = conversations.map(conversation => {
        const link = element("a", `${conversation.counterparty} · ${conversation.title}`);
        link.href = "/marketplace/messages?" + new URLSearchParams({ conversation: conversation.id });
        if (conversation.id === id) link.setAttribute("aria-current", "page");
        return link;
    });
    list.replaceChildren(...(links.length ? links : [element("p", "Bạn chưa có cuộc trò chuyện nào.")]));
}

async function loadThread() {
    const result = await request(path);
    const conversation = result.thread;
    thread.querySelector("h2").textContent = `${conversation.counterparty} · ${conversation.title}`;
    form.hidden = !conversation.canMessage;
    thread.querySelector("[data-conversation-closed]").hidden = conversation.canMessage;
    const newest = result.messages.at(-1)?.id ?? null;
    if (newest !== lastMessage) {
        const newMessages = lastMessage == null ? result.messages :
            result.messages.slice(result.messages.findIndex(item => item.id === lastMessage) + 1);
        const scrollToEnd = lastMessage == null || chat.scrollHeight - chat.scrollTop - chat.clientHeight < 24
            || newMessages.at(-1)?.mine;
        if (lastMessage == null) chat.replaceChildren();
        for (const item of newMessages) {
            const bubble = element("article", "", item.mine ? "order-message mine" : "order-message");
            bubble.append(element("span", `${item.mine ? "Bạn" : conversation.counterparty} · ${dateTime(item.sentAt)}`, "hint"),
                element("p", item.body));
            if (!item.mine) {
                const link = element("a", "Báo cáo tin nhắn");
                link.href = "/marketplace/report?" + new URLSearchParams({ type: "MESSAGE", messageId: item.id });
                bubble.append(link);
            }
            chat.append(bubble);
        }
        if (!result.messages.length) chat.append(element("p", "Chưa có tin nhắn."));
        thread.hidden = false;
        if (scrollToEnd) chat.scrollTop = chat.scrollHeight;
        lastMessage = newest;
    }
}

function refresh() {
    if (!pendingRefresh) {
        pendingRefresh = Promise.allSettled(id === null ? [loadList()] : [loadList(), loadThread()])
            .then(results => {
                const failed = results.find(result => result.status === "rejected");
                if (failed) showError(failed.reason);
            })
            .finally(() => { pendingRefresh = null; });
    }
    return pendingRefresh;
}

form.addEventListener("submit", async event => {
    event.preventDefault();
    const body = form.elements.namedItem("body");
    const value = body.value;
    const submit = form.querySelector("button");
    if (submit.disabled) return;
    submit.disabled = true;
    status.hidden = true;
    try {
        await request(`${path}/messages`, "POST", { body: value });
        if (body.value === value) body.value = "";
        await pendingRefresh;
        await refresh();
    } catch (error) {
        showError(error);
    } finally {
        submit.disabled = false;
    }
});

refresh();
setInterval(() => { if (!document.hidden) refresh(); }, 5000);
