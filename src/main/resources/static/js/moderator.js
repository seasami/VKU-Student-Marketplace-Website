import { formatDate } from "./dates.js";
import { request } from "./marketplace.js";

const root = document.querySelector("[data-moderator]");
const moderator = root.dataset.moderator === "true";
const output = root.querySelector("[data-rows]");
const summary = root.querySelector("[data-summary]");
const recent = root.querySelector("[data-recent]");
const status = root.querySelector("[data-status]");
const search = root.querySelector("input[type=search]");
const dialog = root.querySelector("dialog");
const form = dialog.querySelector("form");
const create = root.querySelector("[data-create]");
const api = "/api/moderation/";
const states = {
    ACTIVE: "Hoạt động", HIDDEN: "Đã ẩn", LOCKED: "Đã khóa", DISABLED: "Vô hiệu hóa",
    PENDING: "Chờ tiếp nhận", OPEN: "Chờ tiếp nhận", IN_PROGRESS: "Đang xử lý", ESCALATED: "Đã chuyển Admin",
    DISMISSED: "Đã bác bỏ", RESOLVED: "Đã giải quyết", CLOSED: "Đã đóng"
};
const kinds = { STAFF_REPORT: "Báo cáo nhân sự", REPORT: "Báo cáo", SUPPORT: "Hỗ trợ", DISPUTE: "Tranh chấp" };
const penalties = { LOCK: "Khóa tạm thời", WARN: "Cảnh cáo", REMIND: "Nhắc nhở", HIDE_REVIEW: "Ẩn đánh giá", HIDE_PRODUCT: "Ẩn tin đăng" };
const workActions = {
    REPORT_CLAIM: "Tiếp nhận báo cáo", REPORT_ASSIGN: "Phân công báo cáo", REPORT_ESCALATED: "Chuyển báo cáo cho Admin",
    REPORT_RESOLVED: "Giải quyết báo cáo", REPORT_DISMISSED: "Bác bỏ báo cáo",
    DISPUTE_CLAIM: "Nhận xác minh tranh chấp", DISPUTE_ASSIGN: "Phân công tranh chấp",
    DISPUTE_REQUEST: "Yêu cầu bằng chứng", DISPUTE_ESCALATED: "Gửi đề xuất xử lý tranh chấp",
    SUPPORT_ASSIGN: "Phân công hỗ trợ", SUPPORT_CLAIM: "Tiếp nhận hỗ trợ",
    SUPPORT_RESOLVE: "Giải quyết phiếu", SUPPORT_CLOSE: "Đóng phiếu", MOD_REVOKE: "Thu hồi quyết định"
};
const casePages = ["overview","reports","disputes","mine","done","sent","assign"];
const completed = row => ["RESOLVED","DISMISSED","CLOSED"].includes(row.status);
const urgent = row => row.overdue || ["HIGH","URGENT"].includes(row.priority);
let page, version = 0, rows = [], team = [], submitAction;

function el(tag, text, css) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (css) node.className = css;
    return node;
}

function link(text, href) {
    const a = el("a",text,"secondary");
    a.href = href;
    return a;
}

function field(label, name, type, options) {
    const wrap = el("label",label);
    const input = el(options ? "select" : type === "textarea" ? "textarea" : "input");
    input.name = name;
    input.required = true;
    if (options) {
        for (const [value,text] of options) input.add(new Option(text,value));
    } else {
        if (type !== "textarea") input.type = type;
        input.maxLength = type === "textarea" ? 500 : 100;
        if (type === "password") {
            input.autocomplete = "new-password";
            input.minLength = 8;
            input.addEventListener("input", () => input.setCustomValidity(
                new TextEncoder().encode(input.value).length > 72 ? "Mật khẩu quá dài." : ""));
        }
    }
    wrap.append(input);
    return wrap;
}

function openForm(title, fields, action) {
    form.querySelector("h2").textContent = title;
    form.querySelector("[data-fields]").replaceChildren(...fields);
    form.querySelector("[role=alert]").textContent = "";
    submitAction = action;
    dialog.showModal();
}

form.querySelector("[data-close]").onclick = () => dialog.close();
form.onsubmit = async event => {
    event.preventDefault();
    const button = form.querySelector("[type=submit]");
    button.disabled = true;
    try {
        await submitAction(Object.fromEntries(new FormData(form)));
        dialog.close();
        document.dispatchEvent(new Event("marketplace-notifications-changed"));
        await load();
    } catch (error) {
        form.querySelector("[role=alert]").textContent = error.message;
    } finally {
        button.disabled = false;
    }
};
create.onclick = () => openForm("Tạo kiểm duyệt viên", [
    field("Tên đăng nhập","username","text"), field("Email","email","email"),
    field("Mật khẩu · Tối thiểu 8 ký tự","password","password")
], data => request("/api/admin/accounts","POST",{...data,role:"MODERATOR"}));

function button(text, run) {
    const node = el("button",text,"secondary");
    node.type = "button";
    node.onclick = run;
    return node;
}

function action(kind, id, code, label, extra = {}) {
    return button(label, () => {
        const fields = [];
        if (code === "ASSIGN" && !extra.assignee) fields.push(field("Người phụ trách","assignee",null,team
            .filter(member => member.status === "ACTIVE").map(member => [member.id,member.username])));
        if (code === "LOCK") fields.push(field("Thời hạn","days",null,[1,3,7].map(n => [n,n+" ngày"])));
        if (code !== "CLAIM") fields.push(field("Lý do hoặc nội dung xử lý","note","textarea"));
        openForm(label + " · #" + id, fields, data => request(api + kind + "/" + id,"POST",{action:code,...data,...extra}));
    });
}

function caseRow(row, card, controls) {
    if (urgent(row) && !completed(row)) card.classList.add("urgent");
    card.append(el("h2",kinds[row.kind] + " #" + row.id + " · " + row.title),
        el("small",[states[row.status],row.handler || "Chưa phân công",formatDate(row.created),row.assigned && "Tiếp nhận: "+formatDate(row.assigned),
            row.priority === "URGENT" ? "Khẩn cấp" : row.priority === "HIGH" ? "Ưu tiên cao" : "",
            row.overdue && !completed(row) ? "Quá 24 giờ" : ""].filter(Boolean).join(" · ")),
        el("p",row.kind === "REPORT" ? row.detail.replace(/^(USER|PRODUCT|REVIEW|MESSAGE) · /, (_,type) => ({USER:"Tài khoản",PRODUCT:"Tin đăng",REVIEW:"Đánh giá",MESSAGE:"Tin nhắn"})[type]+" · ") : row.detail));
    if (row.proposal && !row.detail.includes(row.proposal)) card.append(el("p","Đề xuất đã gửi: "+row.proposal));
    if (row.kind === "SUPPORT") controls.append(link("Mở phiếu","/marketplace/support?id="+row.id));
    if (completed(row) || row.proposal) return;
    const add = (code,label) => controls.append(action(row.kind,row.id,code,label));
    if (row.kind === "STAFF_REPORT") {
        controls.append(link("Mở báo cáo","/admin#reports"));
        return;
    }
    if (!moderator) {
        add("ASSIGN","Phân công");
        controls.append(action(row.kind,row.id,"ASSIGN","Tiếp quản",{assignee:root.dataset.actor}));
        if (row.kind !== "SUPPORT") controls.append(link("Mở mục xử lý",row.kind === "REPORT" ? "/admin#reports" : "/admin#disputes"));
    } else if (!row.owner) {
        add("CLAIM","Tiếp nhận");
    } else if (row.mine && row.status === "IN_PROGRESS") {
        if (row.kind === "REPORT") {
            add("RESOLVED","Giải quyết");
            add("DISMISSED","Bác bỏ");
            add("ESCALATED","Chuyển Admin");
        }
        if (row.kind === "DISPUTE") {
            add("REQUEST","Yêu cầu thêm bằng chứng");
            add("ESCALATED","Gửi đề xuất cho Admin");
        }
    }
}

function render(row, section = page) {
    const card = el("article",null,"card");
    const controls = el("div",null,"work-controls");
    const heading = text => card.append(el("h2",text));
    const info = (...parts) => card.append(el("p",parts.filter(Boolean).join(" · ")));
    const penalty = (kind,code) => controls.append(action(kind,row.id,code,penalties[code]));
    if (casePages.includes(section)) caseRow(row,card,controls);
    if (section === "accounts" || section === "team") {
        heading(row.username + " · #" + row.id);
        info(states[row.status],formatDate(row.locked_until),row.fullname,row.moderator_code,row.department);
        if (section === "accounts") {
            penalty("ACCOUNT","REMIND");
            penalty("ACCOUNT","WARN");
            if (row.status === "ACTIVE") penalty("ACCOUNT","LOCK");
            controls.append(link("Lịch sử xử phạt","/moderator?student="+row.id+"#history"));
        } else {
            for (const [value,label] of [["ACTIVE","Mở khóa"],["LOCKED","Khóa"],["DISABLED","Vô hiệu hóa"]]) {
                if (row.status !== value) controls.append(button(label, () => openForm(label+" · "+row.username,
                    [field("Lý do","reason","textarea")],data=>request("/api/admin/accounts/"+row.id+"/status","PUT",{...data,status:value}))));
            }
        }
    }
    if (section === "products") {
        heading("#"+row.id+" · "+row.title);
        info(row.username,states[row.status],row.description);
        if (row.status === "ACTIVE") {
            controls.append(link("Xem tin","/marketplace/"+row.id));
            penalty("PRODUCT","HIDE_PRODUCT");
        }
    }
    if (section === "reviews") {
        heading("Đánh giá #"+row.id+" · "+row.rating+"/5");
        info(row.username,row.comment,row.hidden ? "Đã ẩn" : "");
        if (!row.hidden) penalty("REVIEW","HIDE_REVIEW");
    }
    if (section === "history") {
        heading("#"+row.id+" · "+penalties[row.action_type]+" · "+row.username);
        info("Đối tượng #"+row.target_id,row.actor_name,formatDate(row.created_at),row.detail,
            row.expires_at && "Hết hạn "+formatDate(row.expires_at),row.revoked_at && "Đã thu hồi "+formatDate(row.revoked_at),row.revoke_reason);
        if (!moderator && !row.revoked_at) controls.append(action("PENALTY",row.id,"REVOKE","Thu hồi"));
    }
    if (section === "performance") {
        heading(row.username);
        info("Đang xử lý: "+row.working,"Đã chuyển: "+row.escalated,"Đã xử lý: "+row.completed,
            "Hôm nay: "+row.today,"Trung bình: "+(row.minutes == null ? "—" : row.minutes+" phút"));
    }
    if (section === "audit") {
        heading(row.actor_name+" · "+(workActions[row.action_name] || penalties[row.action_name.replace(/^MOD_/,"")] || row.action_name)+" #"+row.target_id);
        info(formatDate(row.created_at),row.detail);
    }
    card.append(controls);
    return card;
}

function filter() {
    const term = search.value.trim().toLocaleLowerCase("vi");
    const matches = rows.filter(row => !term || Object.values(row).some(value=>String(value ?? "").toLocaleLowerCase("vi").includes(term)));
    status.textContent = matches.length ? matches.length+" kết quả" : "Không có dữ liệu phù hợp.";
    output.replaceChildren(...matches.map(row => render(row)));
}

function metrics(items) {
    const grid = el("div",null,"admin-summary");
    for (const [label,value] of items) {
        const box = el("div",label);
        box.append(el("strong",value));
        grid.append(box);
    }
    return grid;
}

async function load() {
    const current = ++version;
    if (dialog.open) dialog.close();
    const links = [...document.querySelectorAll("#admin-links a")].filter(a => a.pathname === location.pathname);
    const tabs = root.querySelector(".work-tabs");
    const work = moderator && ["#mine", "#done", "#sent"].includes(location.hash);
    const selected = links.find(a => a.hash === (work ? "#mine" : location.hash)) || links[0];
    page = (work ? location.hash : selected.hash).slice(1);
    tabs.hidden = !work;
    for (const tab of tabs.children) {
        if (tab.hash === location.hash) tab.setAttribute("aria-current", "page");
        else tab.removeAttribute("aria-current");
    }
    for (const a of links) a.removeAttribute("aria-current");
    selected.setAttribute("aria-current","page");
    const group = selected.closest("details");
    if (group) group.open = true;
    root.querySelector("h1").textContent = selected.textContent.trim();
    create.hidden = root.querySelector("[data-manage]").hidden = page !== "team";
    summary.replaceChildren();
    recent.replaceChildren();
    if (moderator && page === "audit") summary.append(el("p","Các thao tác kiểm duyệt bạn đã thực hiện, theo thứ tự mới nhất trước."));
    output.replaceChildren();
    rows = [];
    status.textContent = "Đang tải…";
    try {
        const [data,staff,performance,log] = await Promise.all([
            request(api+(casePages.includes(page) && page !== "sent" ? "cases" : page)),
            page === "assign" ? request(api+"team") : [],
            page === "overview" ? request(api+"performance") : [],
            page === "overview" ? request(api+"audit") : []
        ]);
        if (current !== version) return;
        team = staff;
        const student = new URLSearchParams(location.search).get("student");
        rows = data.filter(row => {
            switch (page) {
                case "overview": return !completed(row) && row.status !== "ESCALATED" && (!row.owner || row.mine);
                case "assign": return !completed(row);
                case "reports": return row.kind === "REPORT";
                case "disputes": return row.kind === "DISPUTE";
                case "mine": return row.mine && row.status === "IN_PROGRESS";
                case "done": return row.mine && completed(row);
                case "sent": return true;
                case "history": return !student || String(row.student_id) === student;
                default: return true;
            }
        });
        if (page === "overview") {
            const count = kind => rows.filter(row=>row.kind===kind).length;
            const stats = performance[0];
            summary.append(metrics([["Báo cáo",count("REPORT")],["Phiếu hỗ trợ",count("SUPPORT")],
                ["Tranh chấp",count("DISPUTE")],["Quá 24 giờ",rows.filter(row=>row.overdue).length]]),
                metrics([["Đã xử lý hôm nay",stats.today],["Đang phụ trách",stats.working],
                    ["Đã chuyển Admin",stats.escalated],["Trung bình (phút)",stats.minutes ?? "—"]]),
                el("h2","Công việc cần xử lý"));
            rows.sort((a,b)=>Number(urgent(b))-Number(urgent(a)) || a.created.localeCompare(b.created));
            recent.append(el("h2","Hoạt động gần đây"),...log.slice(0,5).map(row=>render(row,"audit")));
            if (!log.length) recent.append(el("p","Chưa có hoạt động."));
        }
        filter();
    } catch (error) {
        if (current === version) status.textContent = error.message;
    }
}
search.addEventListener("input",filter);
root.querySelector("[data-refresh]").onclick = load;
window.addEventListener("hashchange", () => {
    search.value = "";
    document.querySelector(".admin-menu").setAttribute("aria-expanded","false");
    window.scrollTo(0,0);
    load();
});
load();
