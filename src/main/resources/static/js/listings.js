import { createCategoryPicker } from "./category-picker.js";
import { request } from "./marketplace.js";
import { badge, icon, setButtonBusy } from "./ui.js";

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
    status.classList.remove("empty-state", "is-success");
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
    photo.decoding = "async";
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
        element("p", "listing-meta", listing.category),
        element("h3", "listing-title", listing.title),
        element("p", "listing-price", currency.format(listing.price)),
        badge(conditions[listing.condition] || listing.condition, listing.condition === "NEW" ? "ACTIVE" : "")
    );
    card.append(listingImage(listing.image, listing.title), body);
    return card;
}

if (filters) {
    if (location.pathname === "/index" && location.hash === "#tin-dang") {
        history.replaceState(history.state, "", location.pathname + location.search);
    }

    const search = document.querySelector(".store-search");
    const searchField = search.elements.namedItem("q");
    const results = document.querySelector("[data-listings]");
    const sort = document.querySelector("[data-sort]");
    const pagination = document.querySelector("[data-pagination]");
    const categoryPicker = createCategoryPicker(filters.querySelector("[data-category-control]"));
    const previous = pagination.querySelector("[data-prev]");
    const next = pagination.querySelector("[data-next]");
    const pageNumber = pagination.querySelector("[data-page-number]");
    const categorySection = document.querySelector("[data-category-section]");
    const categoryLinks = categorySection?.querySelector("[data-category-links]");
    const resultCount = document.querySelector("[data-result-count]");
    const chips = document.querySelector("[data-filter-chips]");
    const favoriteNotice = document.querySelector("[data-favorite-notice]");
    const filterSlot = document.querySelector("[data-filter-slot]");
    const drawer = document.querySelector("[data-filter-drawer]");
    const openFilters = document.querySelector("[data-open-filters]");
    const closeFilters = filters.querySelector("[data-close-filters]");
    const wideFilters = matchMedia("(min-width: 54rem)");
    const favoritesPath = "/api/marketplace/favorites";
    let requestNumber = 0;
    let savedIds;
    let favoriteLoad;
    const pendingFavorites = new Set();
    const favoriteControls = new Map();

    function updateFilterMode() {
        const asDrawer = !!categorySection || !wideFilters.matches;
        if (!asDrawer && drawer.open) drawer.close();
        filterSlot.toggleAttribute("data-drawer-mode", asDrawer);
        openFilters.hidden = !asDrawer;
    }

    openFilters.addEventListener("click", () => {
        drawer.append(filters);
        closeFilters.hidden = false;
        drawer.showModal();
        closeFilters.focus();
    });
    closeFilters.addEventListener("click", () => drawer.close());
    drawer.addEventListener("close", () => {
        categoryPicker.close();
        filterSlot.append(filters);
        closeFilters.hidden = true;
        if (!openFilters.hidden) openFilters.focus();
        else filters.querySelector("select").focus();
    });
    if (typeof drawer.showModal === "function") {
        wideFilters.addEventListener("change", updateFilterMode);
        updateFilterMode();
    }
    function categoryIcon(name) {
        const normalized = name.toLocaleLowerCase("vi-VN");
        const groups = [
            [/sách|giáo trình|học tập|tài liệu/, "book"],
            [/điện tử|máy tính|điện thoại|công nghệ/, "device"],
            [/gia dụng|đồ dùng|nội thất/, "lamp"],
            [/xe|di chuyển|phương tiện/, "bike"],
            [/thời trang|túi|phụ kiện/, "bag"],
            [/thể thao|giải trí/, "tag"]
        ];
        return groups.find(([pattern]) => pattern.test(normalized))?.[1] || "package";
    }

    function renderCategoryLinks(categories) {
        if (!categoryLinks) return;
        const roots = categories.filter(category => category.parentId == null);
        categoryLinks.replaceChildren(...roots.map(category => {
            const link = element("a", "category-link");
            link.href = listUrl(new URLSearchParams({ category: category.id }));
            link.append(icon(categoryIcon(category.name)), element("span", null, category.name));
            return link;
        }));
        categorySection.hidden = !roots.length;
    }

    function renderChips(params) {
        const labels = {
            q: value => `Từ khóa: ${value}`,
            category: value => categoryPicker.nameFor(value) || value,
            condition: value => `Tình trạng: ${conditions[value] || value}`,
            minPrice: value => `Từ ${currency.format(value)}`,
            maxPrice: value => `Đến ${currency.format(value)}`
        };
        const active = [];
        for (const [key, labelFor] of Object.entries(labels)) {
            const value = params.get(key);
            if (!value) continue;
            const target = new URLSearchParams(params);
            target.delete(key);
            target.delete("page");
            const label = labelFor(value);
            const chip = element("a", "filter-chip");
            chip.href = listUrl(target);
            chip.setAttribute("aria-label", `Bỏ bộ lọc ${key === "category" ? "danh mục " : ""}${label}`);
            chip.append(element("span", "filter-chip-label", label), icon("close"));
            active.push(chip);
        }
        chips.replaceChildren(...active);
        chips.hidden = !active.length;
    }

    function createTile(listing, params) {
        const card = listingCard(listing, params);
        if (!savedIds) return card;

        const tile = element("article", "product-tile");
        const favorite = element("button", "secondary product-favorite");
        favorite.type = "button";
        favorite.append(icon("heart"));

        function syncFavorite() {
            const saved = savedIds.has(listing.id);
            const label = `${saved ? "Bỏ yêu thích" : "Lưu yêu thích"}: ${listing.title}`;
            favorite.setAttribute("aria-label", label);
            favorite.setAttribute("aria-pressed", String(saved));
            favorite.title = label;
            favorite.disabled = pendingFavorites.has(listing.id);
        }

        favorite.addEventListener("click", async () => {
            if (pendingFavorites.has(listing.id)) return;
            const saved = savedIds.has(listing.id);
            pendingFavorites.add(listing.id);
            syncFavorite();
            try {
                await request(`${favoritesPath}/${encodeURIComponent(listing.id)}`, saved ? "DELETE" : "PUT");
                if (saved) savedIds.delete(listing.id);
                else savedIds.add(listing.id);
                favoriteNotice.textContent = `${saved ? "Đã bỏ yêu thích" : "Đã lưu yêu thích"}: ${listing.title}`;
            } catch (error) {
                showStatus(error.message, true);
            } finally {
                pendingFavorites.delete(listing.id);
                syncFavorite();
                const current = favoriteControls.get(listing.id);
                if (current !== syncFavorite) current?.();
            }
        });
        favoriteControls.set(listing.id, syncFavorite);
        syncFavorite();
        tile.append(card, favorite);
        return tile;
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
        if (sort) sort.value = params.get("sort") || "newest";
        searchField.value = params.get("q") || "";
        for (const field of filters.querySelectorAll("input, select")) {
            field.value = params.get(field.name) || "";
        }
        favoriteControls.clear();
        results.replaceChildren();
        results.setAttribute("aria-busy", "true");
        resultCount.hidden = chips.hidden = true;
        pagination.hidden = true;
        showStatus("Đang tải tin đăng…");
        try {
            const response = await request(`/api/marketplace/listings?${params}`);
            if (currentRequest !== requestNumber) return;
            categoryPicker.setCategories(response.categories, params.get("category"));
            renderCategoryLinks(response.categories);
            renderChips(params);
            if (results.dataset.allowFavorites === "true" && !savedIds) {
                favoriteLoad ??= request(favoritesPath).then(items => new Set(items.map(item => item.id)))
                    .catch(() => null);
                savedIds = await favoriteLoad;
                if (currentRequest !== requestNumber) return;
                if (!savedIds) favoriteLoad = undefined;
            }
            results.replaceChildren(...response.listings.map(listing => createTile(listing, params)));
            resultCount.textContent = `${response.listings.length} tin trên trang này`;
            resultCount.hidden = false;
            pageNumber.textContent = `Trang ${response.page}`;
            setPageLink(previous, params, response.page - 1, response.page > 1);
            setPageLink(next, params, response.page + 1, response.hasNext);
            pagination.hidden = response.page === 1 && !response.hasNext;
            showStatus(response.listings.length ? "" : "Không có tin đăng phù hợp với bộ lọc.");
            status.classList.toggle("empty-state", !response.listings.length);
            if (response.listings.length && results.dataset.allowFavorites === "true" && !savedIds) {
                showStatus("Chưa tải được trạng thái yêu thích. Tải lại trang để thử lại.", true);
            }
        } catch (error) {
            if (currentRequest === requestNumber) handleError(error);
        } finally {
            if (currentRequest === requestNumber) results.removeAttribute("aria-busy");
        }
    }

    function applyFilters() {
        if (drawer.open) drawer.close();
        const params = new URLSearchParams();
        for (const [name, value] of new FormData(filters)) {
            if (value.trim()) params.set(name, value.trim());
        }
        if (sort && sort.value !== "newest") params.set("sort", sort.value);
        const url = listUrl(params);
        if (categorySection) {
            location.assign(url);
            return;
        }
        history.pushState(null, "", url);
        loadListings();
    }

    sort?.addEventListener("change", () => {
        const params = new URLSearchParams(location.search);
        params.delete("page");
        if (sort.value === "newest") params.delete("sort");
        else params.set("sort", sort.value);
        history.pushState(null, "", listUrl(params));
        loadListings();
    });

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

function readableDate(value) {
    if (!value) return "";
    const [year, month, day] = Array.isArray(value) ? value.map(String) : value.split("-");
    return `${day.padStart(2, "0")}/${month.padStart(2, "0")}/${year}`;
}

function sellerRating(reviews) {
    return reviews.total
        ? "★ " + reviews.average.toLocaleString("vi-VN", { minimumFractionDigits: 1 }) + "/5 · " + reviews.total + " đánh giá"
        : "Chưa có đánh giá";
}

function showSellerReviews(sellerId, initial) {
    const section = document.querySelector("[data-reviews]");
    const list = section.querySelector("[data-review-items]");
    const more = section.querySelector("[data-all-reviews]");
    const error = section.querySelector("[data-review-error]");
    const summary = section.querySelector("[data-review-summary]");
    const score = document.querySelector("[data-seller-score]");

    function render(reviews) {
        score.textContent = sellerRating(reviews);
        summary.textContent = score.textContent;
        list.replaceChildren();
        for (const review of reviews.items) {
            const item = element("article", "buyer-review");
            const heading = element("div", "review-heading");
            const stars = element("span", "review-score", "★".repeat(review.rating) + "☆".repeat(5 - review.rating));
            stars.setAttribute("aria-label", review.rating + " trên 5 sao");
            heading.append(element("strong", null, review.buyer), stars, element("time", null, readableDate(review.date)));
            item.append(heading);
            if (review.comment) item.append(element("p", null, review.comment));
            list.append(item);
        }
        more.hidden = reviews.total <= reviews.items.length;
        section.hidden = false;
    }

    more.addEventListener("click", async () => {
        const finish = setButtonBusy(more, "Đang tải…");
        error.hidden = true;
        try {
            render(await request("/api/marketplace/sellers/" + encodeURIComponent(sellerId) + "/reviews"));
        } catch (failure) {
            error.textContent = failure.message;
            error.hidden = false;
        } finally {
            finish();
        }
    });
    render(initial);
}

const sellerPage = document.querySelector("[data-seller-page]");
if (sellerPage) {
    const { profileTab } = sellerPage.dataset;
    const sellerId = sellerPage.dataset.sellerId || location.pathname.split("/").at(-1);
    request("/api/marketplace/sellers/" + encodeURIComponent(sellerId)).then(response => {
        document.title = (profileTab ? "Hồ sơ của tôi" : response.seller) + " · VKU Student Marketplace";
        if (profileTab === "reviews") {
            showSellerReviews(sellerId, response.reviews);
            showStatus("");
            return;
        }
        sellerPage.querySelector("[data-seller-name]").textContent = response.seller;
        const grid = sellerPage.querySelector("[data-seller-listings]");
        if (!response.listings.length) grid.append(element("p", "hint", "Bạn chưa có tin đăng công khai."));
        for (const item of response.listings) {
            const card = listingCard(item.listing, new URLSearchParams());
            card.href += "?seller=" + encodeURIComponent(sellerId);
            if (item.sold) card.append(element("span", "sold-label", "Đã bán"));
            grid.append(card);
        }
        sellerPage.querySelector("[data-seller-content]").hidden = false;
        if (profileTab === "selling") {
            const score = sellerPage.querySelector("[data-seller-score]");
            const link = element("a", null, sellerRating(response.reviews));
            link.href = "/student-profile/reviews";
            score.replaceChildren(link);
        } else {
            showSellerReviews(sellerId, response.reviews);
        }
        showStatus("");
        if (location.hash === "#reviews") document.getElementById("reviews").scrollIntoView();
    }).catch(handleError);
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


    function renderFavorite(saved) {
        favoriteButton.setAttribute("aria-pressed", String(saved));
        favoriteButton.title = saved ? "Bỏ yêu thích" : "Lưu vào yêu thích";
        favoriteButton.setAttribute("aria-label", favoriteButton.title);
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
        const finish = setButtonBusy(submit, "Đang gửi yêu cầu…");
        try {
            const order = await request("/api/marketplace/orders", "POST", {
                productId: id, quantity: Number(fields.get("quantity")), paymentMethod: fields.get("paymentMethod")
            });
            location.assign(`/marketplace/orders/${encodeURIComponent(order.id)}`);
        } catch (error) {
            if (error.status === 401) location.assign(loginUrl);
            else handleError(error);
        } finally {
            finish();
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
            status.classList.add("is-success");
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
            facts.lastElementChild.replaceChildren(badge(conditions[listing.condition] || listing.condition));
            const sellerLink = detail.querySelector("[data-seller]");
            sellerLink.textContent = response.seller;
            sellerLink.href = "/marketplace/sellers/" + encodeURIComponent(response.sellerId);
            if (new URLSearchParams(location.search).get("seller") === response.sellerId) {
                const back = detail.querySelector("[data-back-to-list]");
                back.href = sellerLink.href;
                back.textContent = "← Tin đăng của " + response.seller;
            }
            showSellerReviews(response.sellerId, response.reviews);
            detail.querySelector("[data-seller-avatar]").textContent = response.seller.trim().charAt(0).toUpperCase();
            if (response.sold) {
                detail.querySelector("[data-sold]").hidden = false;
                for (const control of detail.querySelectorAll("[data-guest-purchase], [data-guest-message], [data-start-chat], [data-favorite-button], [data-report-listing]")) {
                    control.hidden = true;
                }
            } else {
                addFact(facts, "Còn lại", response.stock);
            }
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
            if (purchase && !response.ownListing && !response.sold) {
                purchase.elements.namedItem("quantity").max = response.stock;
                purchase.hidden = false;
            }
            showStatus("");
            if (favoriteButton && !response.sold) {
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
