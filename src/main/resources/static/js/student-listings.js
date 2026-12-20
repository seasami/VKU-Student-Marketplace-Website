import { createCategoryPicker } from "./category-picker.js";
import { request } from "./marketplace.js";
import { badge, setButtonBusy } from "./ui.js";

const status = document.querySelector(".status");
const managePage = document.querySelector("[data-manage-listings]");
const savedPage = document.querySelector("[data-saved-listings]");
const currency = new Intl.NumberFormat("vi-VN", {
    style: "currency", currency: "VND", maximumFractionDigits: 2
});

function notice(message, error = false) {
    status.hidden = !message;
    status.textContent = message;
    status.classList.toggle("error", error);
    status.classList.remove("empty-state", "is-success");
}

function onError(error) {
    if (error.status === 401 || error.status === 403) location.replace("/access-denied");
    else notice(error.message, true);
}

function node(tag, text, className) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    if (text) element.textContent = text;
    return element;
}

function listingLink(item) {
    const link = node("a", item.title);
    link.href = `/marketplace/${encodeURIComponent(item.id)}`;
    return link;
}

function action(label, handler) {
    const button = node("button", label, "secondary");
    button.type = "button";
    button.addEventListener("click", async () => {
        button.disabled = true;
        try {
            await handler();
        } catch (error) {
            onError(error);
        } finally {
            button.disabled = false;
        }
    });
    return button;
}

function photo(path, alt) {
    let url;
    try {
        url = new URL(path, location.origin);
    } catch {
        return null;
    }
    if (!["https:", "http:"].includes(url.protocol)) return null;
    const image = node("img", null, "manage-photo");
    image.src = url.href;
    image.alt = alt || "";
    image.loading = "lazy";
    image.addEventListener("error", () => image.remove());
    return image;
}

if (managePage) {
    const api = "/api/marketplace/my-listings";
    const editor = managePage.querySelector("[data-listing-editor]");
    const editorTitle = managePage.querySelector("[data-editor-title]");
    const newButton = managePage.querySelector("[data-new-listing]");
    const form = managePage.querySelector("[data-listing-form]");
    const categoryPicker = createCategoryPicker(form.querySelector("[data-category-control]"));
    const copy = managePage.querySelector("[data-existing-images]");
    const list = managePage.querySelector("[data-my-listings]");
    const files = form.elements.namedItem("images");
    const submit = form.querySelector("button[type=submit]");
    const cancel = form.querySelector("[data-cancel-listing]");
    const labels = {
        DRAFT: "Bản nháp", ACTIVE: "Đang bán", HIDDEN: "Đã ẩn", SOLD: "Đã bán", RESERVED: "Đang giữ chỗ"
    };
    let selectedId = null;
    let imageCount = 0;

    async function showImages(id) {
        const images = await request(`${api}/${encodeURIComponent(id)}/images`);
        if (selectedId !== id) return;
        imageCount = images.length;
        copy.replaceChildren(...images.map(image => photo(image.path, image.alt)).filter(Boolean));
    }

    function edit(item) {
        selectedId = item?.id ?? null;
        imageCount = 0;
        form.reset();
        categoryPicker.setValue(item?.categoryId);
        files.required = !item;
        copy.replaceChildren();
        form.elements.namedItem("stock").value = item?.stock ?? 1;
        if (item) {
            for (const name of ["title", "description", "price", "condition"]) {
                form.elements.namedItem(name).value = item[name];
            }
            showImages(item.id).catch(onError);
        }
        editorTitle.textContent = item ? "Sửa tin đăng" : "Đăng tin mới";
        editor.hidden = false;
        form.elements.namedItem("title").focus();
    }

    async function changeStatus(item, target) {
        if (target === "SOLD" && !confirm("Đánh dấu tin này là đã bán?")) return;
        await request(`${api}/${encodeURIComponent(item.id)}/status`, "PUT", { status: target });
        if (selectedId === item.id && target === "SOLD") editor.hidden = true;
        await load();
        notice(`Đã chuyển tin sang trạng thái “${labels[target]}”.`);
    }

    function row(item) {
        const article = node("article", null, "card manage-row");
        const meta = node("div");
        const title = node("h2");
        title.append(item.status === "ACTIVE" && item.stock > 0 ? listingLink(item) : item.title);
        meta.append(title, badge(labels[item.status] || item.status, item.status),
            node("p", `${currency.format(item.price)} · Còn ${item.stock}`, "listing-meta"));
        article.append(meta);
        if (item.editable) {
            const actions = node("div", null, "marketplace-actions");
            actions.append(action("Sửa", () => edit(item)));
            if (item.status === "ACTIVE") actions.append(action("Ẩn tin", () => changeStatus(item, "HIDDEN")));
            if (item.status !== "ACTIVE" && item.stock > 0) actions.append(action("Hiện lại", () => changeStatus(item, "ACTIVE")));
            actions.append(action("Đánh dấu đã bán", () => changeStatus(item, "SOLD")));
            article.append(actions);
        }
        return article;
    }

    async function load() {
        const data = await request(api);
        categoryPicker.setCategories(data.categories);
        list.replaceChildren(...data.listings.map(row));
        newButton.disabled = false;
        notice(data.listings.length ? "" : "Bạn chưa đăng tin nào.");
        status.classList.toggle("empty-state", !data.listings.length);
    }

    newButton.addEventListener("click", () => edit(null));
    cancel.addEventListener("click", () => { categoryPicker.close(); editor.hidden = true; newButton.focus(); });
    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (!categoryPicker.reportValidity()) return;
        const selectedFiles = Array.from(files.files);
        if (imageCount + selectedFiles.length > 5 || selectedFiles.some(file => file.size > 5 * 1024 * 1024)) {
            notice("Mỗi tin có tối đa 5 ảnh, mỗi ảnh không quá 5 MB.", true);
            return;
        }
        const payload = Object.fromEntries(new FormData(form));
        delete payload.images;
        payload.stock = Number(payload.stock);
        const finish = setButtonBusy(submit, "Đang lưu tin…");
        cancel.disabled = newButton.disabled = true;
        let saved = false;
        try {
            if (selectedId) {
                await request(`${api}/${encodeURIComponent(selectedId)}`, "PUT", payload);
                saved = true;
                for (const file of selectedFiles) {
                    const upload = new FormData();
                    upload.set("image", file);
                    await request(`${api}/${encodeURIComponent(selectedId)}/images`, "POST", upload);
                }
            } else {
                const upload = new FormData();
                upload.set("listing", new Blob([JSON.stringify(payload)], { type: "application/json" }));
                for (const file of selectedFiles) upload.append("images", file);
                await request(api, "POST", upload);
            }
            editor.hidden = true;
            try {
                await load();
                notice("Đã lưu tin đăng.");
                status.classList.add("is-success");
            } catch (error) {
                notice(`Đã lưu tin đăng. Chưa tải lại được danh sách. ${error.message}`, true);
            }
        } catch (error) {
            if (!saved || error.status === 401 || error.status === 403) onError(error);
            else {
                files.value = "";
                editorTitle.textContent = "Sửa tin đăng";
                await load().catch(onError);
                await showImages(selectedId).catch(onError);
                notice(`Đã lưu tin. Chưa hoàn tất tải ảnh. ${error.message}`, true);
            }
        } finally {
            finish();
            cancel.disabled = newButton.disabled = false;
        }
    });
    load().then(() => {
        if (new URLSearchParams(location.search).get("create") !== "true") return;
        history.replaceState(null, "", location.pathname);
        edit(null);
    }).catch(onError);
}

if (savedPage) {
    const api = "/api/marketplace/favorites";
    const list = savedPage.querySelector("[data-favorite-list]");
    async function load() {
        const saved = await request(api);
        list.replaceChildren(...saved.map(item => {
            const row = node("article", null, "card manage-row");
            const body = node("div");
            const title = node("h2");
            title.append(item.available ? listingLink(item) : item.title);
            body.append(title, node("p", item.available ? currency.format(item.price) : "Tin không còn khả dụng", "listing-meta"));
            const image = item.imagePath ? photo(item.imagePath, item.title) : null;
            if (image) row.append(image);
            row.append(body, action("Bỏ yêu thích", async () => {
                await request(`${api}/${encodeURIComponent(item.id)}`, "DELETE");
                await load();
            }));
            return row;
        }));
        notice(saved.length ? "" : "Bạn chưa lưu tin yêu thích nào.");
        status.classList.toggle("empty-state", !saved.length);
    }
    load().catch(onError);
}
