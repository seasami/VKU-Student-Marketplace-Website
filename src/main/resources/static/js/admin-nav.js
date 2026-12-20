const nav = document.querySelector(".admin-nav");
const menu = nav.querySelector(".admin-menu");
const dashboard = document.querySelector("[data-admin-panel]");

const account = document.querySelector(".admin-toolbar .store-account");
const inbox = document.querySelector(".admin-toolbar .notification-menu");
account.addEventListener("toggle", () => { if (account.open) inbox.open = false; });
inbox.addEventListener("toggle", () => { if (inbox.open) account.open = false; });

function toggleMenu(open) {
    menu.setAttribute("aria-expanded", String(open));
}

menu.addEventListener("click", () => toggleMenu(menu.getAttribute("aria-expanded") !== "true"));
nav.addEventListener("keydown", event => {
    if (event.key === "Escape" && menu.getAttribute("aria-expanded") === "true") {
        toggleMenu(false);
        menu.focus();
    }
});

for (const group of nav.querySelectorAll("details")) {
    const key = "admin.nav." + group.dataset.group;
    try {
        group.open = localStorage.getItem(key) === "true";
        group.addEventListener("toggle", () => {
            try {
                localStorage.setItem(key, String(group.open));
            } catch (error) {
                console.warn("Không lưu được trạng thái menu.", error);
            }
        });
    } catch (error) {
        console.warn("Không đọc được trạng thái menu.", error);
    }
}

function expandCurrent() {
    const group = nav.querySelector('[aria-current="page"]')?.closest("details");
    if (group) group.open = true;
}

if (dashboard) {
    for (const link of nav.querySelectorAll("[data-review], [data-tab]")) link.href = link.hash;
    window.addEventListener("hashchange", () => {
        expandCurrent();
        window.scrollTo(0, 0);
    });
    nav.addEventListener("click", event => {
        if (event.target.closest("a")) toggleMenu(false);
    });
}
expandCurrent();
