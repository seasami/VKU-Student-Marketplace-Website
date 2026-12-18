import { request } from "./marketplace.js";

const api = "/api/marketplace/cart";
const status = document.querySelector(".status");
const list = document.querySelector("[data-cart-items]");
const money = new Intl.NumberFormat("vi-VN", { style: "currency", currency: "VND", maximumFractionDigits: 2 });
let busy = false;

function node(tag, text, className) {
    const element = document.createElement(tag);
    element.textContent = text;
    if (className) element.className = className;
    return element;
}

function fail(error) {
    if (error.status === 401) {
        location.assign("/login");
        return;
    }
    status.textContent = error.message;
    status.classList.add("error");
    status.hidden = false;
}

async function change(control, operation, reload = true) {
    if (busy) return;
    busy = true;
    control.disabled = true;
    status.hidden = true;
    try {
        await operation();
        if (reload) await load();
    } catch (error) {
        fail(error);
    } finally {
        control.disabled = false;
        busy = false;
    }
}

function render(item) {
    const path = `${api}/${encodeURIComponent(item.productId)}`;
    const card = node("article", "", "card");
    const title = node("h2", "");
    if (item.available) {
        const link = node("a", item.title);
        link.href = `/marketplace/${encodeURIComponent(item.productId)}`;
        title.append(link);
    } else {
        title.textContent = item.title;
    }
    card.append(title, node("p", `${item.seller} · ${money.format(item.price)} / sản phẩm`));
    card.append(node("p", item.available ? `Trong giỏ: ${item.quantity} · Còn: ${item.stock}` : "Tin không còn khả dụng."));
    const remove = node("button", "Bỏ khỏi giỏ", "secondary");
    remove.type = "button";
    remove.addEventListener("click", () => change(remove, () => request(path, "DELETE")));
    if (!item.available) {
        card.append(remove);
        return card;
    }
    const form = node("form", "", "order-form");
    const quantityLabel = node("label", "Số lượng");
    const quantity = node("input", "");
    Object.assign(quantity, { type: "number", min: 1, max: item.stock, value: item.quantity, required: true });
    quantityLabel.append(quantity);
    const paymentLabel = node("label", "Thanh toán mô phỏng");
    const method = node("select", "");
    method.append(new Option("Tiền mặt (COD)", "COD"), new Option("Chuyển khoản", "BANK_TRANSFER"));
    paymentLabel.append(method);
    const controls = node("div", "", "marketplace-actions");
    const save = node("button", "Lưu số lượng", "secondary");
    save.type = "submit";
    const checkout = node("button", "Gửi yêu cầu mua");
    checkout.type = "button";
    checkout.disabled = item.quantity > item.stock;
    quantity.addEventListener("input", () => {
        checkout.disabled = quantity.valueAsNumber !== item.quantity || item.quantity > item.stock;
    });
    form.addEventListener("submit", event => {
        event.preventDefault();
        change(save, () => request(path, "PUT", { quantity: quantity.valueAsNumber }));
    });
    checkout.addEventListener("click", () => change(checkout, async () => {
        const order = await request(path + "/checkout", "POST", { paymentMethod: method.value });
        location.assign(`/marketplace/orders/${encodeURIComponent(order.id)}`);
    }, false));
    controls.append(save, checkout, remove);
    form.append(quantityLabel, paymentLabel, controls);
    card.append(form);
    return card;
}

async function load() {
    const items = await request(api);
    list.replaceChildren(...(items.length ? items.map(render) : [node("p", "Giỏ hàng đang trống.")]));
}

load().catch(fail);
