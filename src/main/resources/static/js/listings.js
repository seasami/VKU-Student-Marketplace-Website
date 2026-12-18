import { request } from "./marketplace.js";

const conditions = {
    NEW: "Mới", LIKE_NEW: "Như mới", GOOD: "Tốt",
    FAIR: "Đã qua sử dụng", FOR_PARTS: "Dùng lấy linh kiện"
};
const currency = new Intl.NumberFormat("vi-VN", {
    style: "currency", currency: "VND", maximumFractionDigits: 2
});
const status = document.querySelector(".status");
const filters = document.querySelector("[data-listing-filters]");
const detail = document.querySelector("[data-listing-detail]");

function showStatus(message, isError = false) {
    status.hidden = !message;
    status.textContent = message;
    status.classList.toggle("error", isError);
}

function handleError(error) {
    if (error.status === 401 || error.status === 403) {
        location.replace("/access-denied");
        return;
    }
    showStatus(error.message, true);
}

function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text != null) node.textContent = text;
    return node;
}

function listingImage(image, title, loading = "lazy") {
    const figure = element("div", "listing-image");
    const placeholder = element("span", "listing-image-placeholder", "Chưa có ảnh");
    figure.append(placeholder);
    if (!image?.path) return figure;

    let url;
    try {
        url = new URL(image.path, location.origin);
    } catch {
        return figure;
    }
    if (url.protocol !== "https:" && url.protocol !== "http:") return figure;
    const photo = element("img");
    photo.alt = image.alt || title;
    photo.loading = loading;
    photo.addEventListener("load", () => { placeholder.hidden = true; });
    photo.addEventListener("error", () => { photo.remove(); });
    figure.append(photo);
    photo.src = url.href;
    return figure;
}

function listUrl(params) {
    const query = params.toString();
    return `/marketplace${query ? "?" + query : ""}`;
}

function listingCard(listing, params) {
    const card = element("a", "listing-card");
    const detailQuery = params.toString() ? "?" + new URLSearchParams({ from: params }) : "";
    card.href = `/marketplace/${encodeURIComponent(listing.id)}${detailQuery}`;
    const body = element("div", "listing-card-body");
    body.append(
        element("p", "listing-meta", `${listing.category} · ${conditions[listing.condition] || listing.condition}`),
        element("h3", "listing-title", listing.title),
        element("p", "listing-price", currency.format(listing.price))
    );
    card.append(listingImage(listing.image, listing.title), body);
    return card;
}

if (filters) {
    const search = document.querySelector(".store-search");
    const searchField = search.elements.namedItem("q");
    const results = document.querySelector("[data-listings]");
    const pagination = document.querySelector("[data-pagination]");
    const categoryField = filters.elements.namedItem("category");
    const previous = pagination.querySelector("[data-prev]");
    const next = pagination.querySelector("[data-next]");
    const pageNumber = pagination.querySelector("[data-page-number]");
    let requestNumber = 0;

    function setCategories(categories, selected) {
        categoryField.replaceChildren(new Option("Tất cả danh mục", ""));
        const byId = new Map(categories.map(category => [category.id, category]));
        const collator = new Intl.Collator("vi");
        const options = categories.map(category => {
            const parent = byId.get(category.parentId);
            return new Option(parent ? `${parent.name} › ${category.name}` : category.name, category.id);
        });
        options.sort((left, right) => collator.compare(left.text, right.text));
        categoryField.append(...options);
        categoryField.value = selected || "";
    }

    function setPageLink(anchor, params, page, shown) {
        anchor.hidden = !shown;
        if (shown) {
            const linkParams = new URLSearchParams(params);
            if (page === 1) linkParams.delete("page");
            else linkParams.set("page", page);
            anchor.href = listUrl(linkParams);
        }
    }

    async function loadListings() {
        const currentRequest = ++requestNumber;
        const params = new URLSearchParams(location.search);
        searchField.value = params.get("q") || "";
        for (const field of filters.querySelectorAll("input, select")) {
            field.value = params.get(field.name) || "";
        }
        results.replaceChildren();
        pagination.hidden = true;
        showStatus("Đang tải tin đăng…");
        try {
            const response = await request(`/api/marketplace/listings?${params}`);
            if (currentRequest !== requestNumber) return;
            setCategories(response.categories, params.get("category"));
            results.replaceChildren(...response.listings.map(listing => listingCard(listing, params)));
            pageNumber.textContent = `Trang ${response.page}`;
            setPageLink(previous, params, response.page - 1, response.page > 1);
            setPageLink(next, params, response.page + 1, response.hasNext);
            pagination.hidden = response.page === 1 && !response.hasNext;
            showStatus(response.listings.length ? "" : "Không có tin đăng phù hợp với bộ lọc.");
        } catch (error) {
            if (currentRequest === requestNumber) handleError(error);
        }
    }

    function applyFilters() {
        const params = new URLSearchParams();
        for (const [name, value] of new FormData(filters)) {
            if (value.trim()) params.set(name, value.trim());
        }
        const url = listUrl(params);
        if (location.pathname === "/") {
            location.assign(url);
            return;
        }
        history.pushState(null, "", url);
        loadListings();
    }

    filters.addEventListener("submit", event => {
        event.preventDefault();
        applyFilters();
    });
    search.addEventListener("submit", event => {
        event.preventDefault();
        if (!filters.reportValidity()) return;
        filters.elements.namedItem("q").value = searchField.value;
        applyFilters();
    });
    addEventListener("popstate", loadListings);
    loadListings();
}

if (detail) {
    const id = location.pathname.split("/").at(-1);
    const favoriteButton = detail.querySelector("[data-favorite-button]");
    const favoritePath = `/api/marketplace/favorites/${encodeURIComponent(id)}`;
    const purchase = detail.querySelector("[data-purchase-form]");
    const addToCart = purchase?.querySelector("[data-add-to-cart]");
    const chatButton = detail.querySelector("[data-start-chat]");
    const loginUrl = "/login?" + new URLSearchParams({ next: location.pathname });
    for (const link of detail.querySelectorAll("[data-guest-purchase], [data-guest-message]")) link.href = loginUrl;
    const returnFilters = new URLSearchParams(new URLSearchParams(location.search).get("from") || "");
    detail.querySelector("[data-back-to-list]").href = listUrl(returnFilters);
    document.querySelector(".store-search input").value = returnFilters.get("q") || "";

    function renderGallery(images, title) {
        const gallery = detail.querySelector("[data-gallery]");
        const preview = element("div", "store-gallery-preview");
        preview.append(listingImage(images[0], title, "eager"));
        gallery.replaceChildren(preview);
        if (images.length < 2) return;

        const thumbnails = element("div", "store-thumbnails");
        let activeThumbnail;
        images.forEach((image, index) => {
            const button = element("button", "store-thumbnail");
            button.type = "button";
            button.setAttribute("aria-label", `Xem ảnh ${index + 1}`);
            button.setAttribute("aria-pressed", String(index === 0));
            if (index === 0) activeThumbnail = button;
            const thumbnail = listingImage(image, title);
            thumbnail.setAttribute("aria-hidden", "true");
            button.append(thumbnail);
            button.addEventListener("click", () => {
                if (activeThumbnail === button) return;
                activeThumbnail.setAttribute("aria-pressed", "false");
                button.setAttribute("aria-pressed", "true");
                activeThumbnail = button;
                preview.replaceChildren(listingImage(image, title, "eager"));
            });
            thumbnails.append(button);
        });
        gallery.append(thumbnails);
    }

    function addFact(list, label, value) {
        if (value == null || value === "") return;
        list.append(element("dt", null, label), element("dd", null, value));
    }

    function readableDate(value) {
        if (!value) return "";
        const [year, month, day] = Array.isArray(value) ? value.map(String) : value.split("-");
        return `${day.padStart(2, "0")}/${month.padStart(2, "0")}/${year}`;
    }

    function renderFavorite(saved) {
        favoriteButton.setAttribute("aria-pressed", String(saved));
        favoriteButton.textContent = saved ? "Bỏ yêu thích" : "Lưu vào yêu thích";
    }

    favoriteButton?.addEventListener("click", async () => {
        const saved = favoriteButton.getAttribute("aria-pressed") === "true";
        favoriteButton.disabled = true;
        try {
            await request(favoritePath, saved ? "DELETE" : "PUT");
            renderFavorite(!saved);
            showStatus("");
        } catch (error) {
            handleError(error);
        } finally {
            favoriteButton.disabled = false;
        }
    });

    purchase?.addEventListener("submit", async event => {
        event.preventDefault();
        const submit = purchase.querySelector("button[type=submit]");
        const fields = new FormData(purchase);
        submit.disabled = true;
        try {
            const order = await request("/api/marketplace/orders", "POST", {
                productId: id, quantity: Number(fields.get("quantity")), paymentMethod: fields.get("paymentMethod")
            });
            location.assign(`/marketplace/orders/${encodeURIComponent(order.id)}`);
        } catch (error) {
            if (error.status === 401) location.assign(loginUrl);
            else handleError(error);
        } finally {
            submit.disabled = false;
        }
    });

    chatButton?.addEventListener("click", async () => {
        chatButton.disabled = true;
        try {
            const thread = await request("/api/marketplace/conversations", "POST", { productId: id });
            location.assign("/marketplace/messages?" + new URLSearchParams({ conversation: thread.id }));
        } catch (error) {
            if (error.status === 401) location.assign(loginUrl);
            else showStatus(error.message, true);
        } finally {
            chatButton.disabled = false;
        }
    });

    addToCart?.addEventListener("click", async () => {
        const quantity = purchase.elements.namedItem("quantity");
        if (!quantity.reportValidity()) return;
        addToCart.disabled = true;
        try {
            await request(`/api/marketplace/cart/${encodeURIComponent(id)}`, "PUT", { quantity: quantity.valueAsNumber });
            showStatus("Đã lưu tin vào giỏ hàng.");
        } catch (error) {
            if (error.status === 401) location.assign(loginUrl);
            else showStatus(error.message, true);
        } finally {
            addToCart.disabled = false;
        }
    });

    async function loadDetail() {
        try {
            const response = await request(`/api/marketplace/listings/${encodeURIComponent(id)}`);
            const listing = response.listing;
            const listingReport = detail.querySelector("[data-report-listing]");
            const sellerReport = detail.querySelector("[data-report-seller]");
            if (!response.ownListing && listingReport) {
                listingReport.href = "/marketplace/report?" + new URLSearchParams({ type: "PRODUCT", productId: listing.id });
                sellerReport.href = "/marketplace/report?" + new URLSearchParams({ type: "USER", username: response.seller });
                listingReport.hidden = sellerReport.hidden = false;
            }
            if (chatButton) chatButton.hidden = response.ownListing;
            document.title = `${listing.title} · VKU Student Marketplace`;
            detail.querySelector("[data-category]").textContent = listing.category;
            detail.querySelector("[data-title]").textContent = listing.title;
            detail.querySelector("[data-price]").textContent = currency.format(listing.price);
            detail.querySelector("[data-description]").textContent = response.description;
            const gallery = response.images.length ? response.images : [listing.image];
            renderGallery(gallery, listing.title);
            const facts = detail.querySelector("[data-facts]");
            addFact(facts, "Tình trạng", conditions[listing.condition] || listing.condition);
            addFact(facts, "Người bán", response.seller);
            addFact(facts, "Còn lại", response.stock);
            addFact(facts, "Đăng ngày", readableDate(response.postedOn));
            if (response.details) {
                const fields = response.details;
                const extra = detail.querySelector("[data-extra-facts]");
                addFact(extra, "Thương hiệu", fields.brand);
                addFact(extra, "Mẫu", fields.model);
                addFact(extra, "Năm mua", fields.purchaseYear);
                addFact(extra, "Ghi chú tình trạng", fields.conditionNotes);
                addFact(extra, "Khu vực hẹn gặp", fields.meetUpArea);
                if (fields.specifications) {
                    const specs = JSON.parse(fields.specifications);
                    if (specs && typeof specs === "object" && !Array.isArray(specs)) {
                        for (const [name, value] of Object.entries(specs)) {
                            addFact(extra, name, typeof value === "object" && value !== null ? JSON.stringify(value) : value);
                        }
                    }
                }
                detail.querySelector("[data-specifications]").hidden = !extra.childElementCount;
            }
            detail.querySelector("[data-article]").hidden = false;
            if (purchase && !response.ownListing) {
                purchase.elements.namedItem("quantity").max = response.stock;
                purchase.hidden = false;
            }
            showStatus("");
            if (favoriteButton) {
                try {
                    const favorite = await request(favoritePath);
                    renderFavorite(favorite.saved);
                    favoriteButton.disabled = false;
                } catch (error) {
                    showStatus(error.message, true);
                }
            }
        } catch (error) {
            handleError(error);
        }
    }

    loadDetail();
}
