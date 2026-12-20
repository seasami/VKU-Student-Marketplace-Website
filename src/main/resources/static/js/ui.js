const svgNamespace = "http://www.w3.org/2000/svg";

export function icon(name) {
    const svg = document.createElementNS(svgNamespace, "svg");
    svg.classList.add("icon");
    svg.setAttribute("aria-hidden", "true");
    svg.setAttribute("focusable", "false");
    const use = document.createElementNS(svgNamespace, "use");
    use.setAttribute("href", `/images/icons.svg#${name}`);
    svg.append(use);
    return svg;
}

const statusTones = {
    ACTIVE: "positive", COMPLETED: "positive", RESOLVED: "positive", APPROVED: "positive",
    PAID: "positive", PAID_COD: "positive", PAID_BANK_TRANSFER: "positive", SOLD: "positive", ACCEPTED: "positive",
    PENDING: "pending", IN_PROGRESS: "pending", REQUESTED: "pending", AWAITING_CONFIRMATION: "pending",
    PAYMENT_PENDING: "pending", PENDING_PAYMENT: "pending", PENDING_SELLER: "pending", DISPUTED: "pending", RESERVED: "pending", OPEN: "pending",
    CANCELLED: "negative", REJECTED: "negative", REMOVED: "negative", LOCKED: "negative",
    DISABLED: "negative", EXPIRED: "negative", DISMISSED: "negative", FAILED: "negative"
};

export function styleBadge(element, status) {
    element.classList.add("badge");
    element.dataset.tone = statusTones[status] || "neutral";
    return element;
}

export function badge(label, status) {
    const element = document.createElement("span");
    element.textContent = label;
    return styleBadge(element, status);
}

export function setButtonBusy(button, message) {
    const label = button.textContent;
    button.disabled = true;
    button.setAttribute("aria-busy", "true");
    button.textContent = message;
    return () => {
        button.textContent = label;
        button.disabled = false;
        button.removeAttribute("aria-busy");
    };
}
