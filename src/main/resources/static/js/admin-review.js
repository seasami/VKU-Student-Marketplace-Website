import { formatDate, localDateField } from "./dates.js";
import { request } from "./marketplace.js";

const panel = document.querySelector("[data-review-panel]");
const period = panel?.querySelector("[data-period]");
const query = panel?.querySelector("[data-query]");
const output = panel?.querySelector("[data-review-output]");
const status = panel?.querySelector("[data-review-status]");
const dialog = document.querySelector("[data-inspector]");
const body = dialog?.querySelector("[data-inspector-body]");
const paths = [...document.querySelectorAll("[data-review]")];
const api = "/api/admin/";
const numbers = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });
const states = {
    PENDING_SELLER: "Chờ người bán", PENDING_PAYMENT: "Chờ thanh toán", REJECTED: "Từ chối",
    PAID_COD: "Đã trả COD", PAID_BANK_TRANSFER: "Đã chuyển khoản", AWAITING_CONFIRMATION: "Chờ xác nhận",
    COMPLETED: "Hoàn tất", CANCELLED: "Đã hủy", DISPUTED: "Tranh chấp", EXPIRED: "Hết hạn"
};
const values = {
    ...states, ACTIVE: "Hoạt động", LOCKED: "Đã khóa", DISABLED: "Vô hiệu hóa",
    BANK_TRANSFER: "Chuyển khoản", PAID: "Đã trả", REFUNDED: "Đã hoàn tiền", STUDENT: "Sinh viên",
    MODERATOR: "Kiểm duyệt viên", ADMIN: "Quản trị viên", COMPLETE: "Phân xử hoàn tất", DISMISS: "Bác tranh chấp", REFUND: "Hoàn tiền mô phỏng",
    COD_RETURN: "Đối soát COD", RESOLVED: "Đã xử lý", PENDING: "Đang chờ", DISMISSED: "Bác bỏ", IN_PROGRESS: "Đang xử lý"
};
const labels = {
    id: "Mã đơn", product: "Sản phẩm", buyer: "Người mua", seller: "Người bán", status: "Trạng thái",
    method: "Thanh toán", amount: "Tổng (đ)", quantity: "SL", created: "Thời điểm", price: "Đơn giá (đ)",
    accepted: "Chấp nhận", paid: "Đã trả lúc", completed: "Hoàn thành", completedBy: "Mã Admin phân xử",
    buyerConfirmed: "Người mua xác nhận", sellerConfirmed: "Người bán xác nhận", cancellation: "Lý do hủy",
    payment: "Giao dịch", fee: "Phí (đ)", net: "Thực nhận dự kiến (đ)", actor: "Người thực hiện", actorId: "Mã Admin",
    action: "Thao tác", target: "Đối tượng", detail: "Nội dung", note: "Ghi chú", disputeId: "Mã vụ việc",
    evidenceRequest: "Yêu cầu bổ sung", recommendation: "Đề xuất kiểm duyệt", evidence: "Bằng chứng", reason: "Lý do", decision: "Quyết định", resolution: "Kết quả", decided: "Ngày xử lý",
    adminName: "Quản trị viên", stock: "Hoàn kho", username: "Tài khoản", role: "Vai trò", email: "Email",
    untilDate: "Khóa đến", fullName: "Họ tên", phone: "Điện thoại", dob: "Ngày sinh", gender: "Giới tính",
    studentCode: "Mã sinh viên", faculty: "Khoa", major: "Ngành", bio: "Tiểu sử", adminCode: "Mã Admin", moderatorCode: "Mã kiểm duyệt viên",
    department: "Bộ phận", title: "Nội dung"
};
let active, page, version = 0, inspection = 0;
const date = d => [d.getFullYear(), String(d.getMonth()+1).padStart(2,"0"), String(d.getDate()).padStart(2,"0")].join("-");
const actions = {
    REPORT_CLAIM: "Tiếp nhận báo cáo", REPORT_ASSIGN: "Phân công báo cáo", REPORT_ESCALATED: "Chuyển báo cáo cho Admin",
    DISPUTE_CLAIM: "Nhận xác minh tranh chấp", DISPUTE_ASSIGN: "Phân công tranh chấp", DISPUTE_EVIDENCE: "Bổ sung bằng chứng",
    DISPUTE_REQUEST: "Yêu cầu bằng chứng", DISPUTE_ESCALATED: "Đề xuất xử lý tranh chấp", SUPPORT_ASSIGN: "Phân công hỗ trợ",
    MOD_REVOKE: "Thu hồi quyết định", MOD_REMIND: "Nhắc nhở", MOD_WARN: "Cảnh cáo", MOD_LOCK: "Khóa tạm thời",
    MOD_HIDE_REVIEW: "Ẩn đánh giá", MOD_HIDE_PRODUCT: "Ẩn tin đăng",
    ACCOUNT_CREATE: "Cấp tài khoản", ACCOUNT_STATUS: "Đổi trạng thái tài khoản", ACCOUNT_UNLOCK: "Tự động mở khóa",
    ACCOUNT_DELETE: "Xóa tài khoản", LISTING_STATUS: "Kiểm duyệt tin", CATEGORY_CREATE: "Tạo danh mục",
    CATEGORY_UPDATE: "Cập nhật danh mục", CATEGORY_DELETE: "Xóa danh mục", SUPPORT_CLAIM: "Tiếp nhận hỗ trợ",
    SUPPORT_RESOLVE: "Giải quyết hỗ trợ", SUPPORT_CLOSE: "Đóng phiếu", FEE_CREATE: "Thêm phí", FEE_DISABLE: "Ngừng áp dụng phí",
    REPORT_IN_PROGRESS: "Tiếp nhận báo cáo", REPORT_RESOLVED: "Xử lý báo cáo", REPORT_DISMISSED: "Bác báo cáo",
    WITHDRAWAL_APPROVE: "Duyệt rút tiền", WITHDRAWAL_REJECT: "Từ chối rút tiền", DISPUTE_COMPLETE: "Phân xử hoàn tất",
    DISPUTE_DISMISS: "Bác tranh chấp", DISPUTE_REFUND: "Hoàn chuyển khoản", DISPUTE_COD_RETURN: "Đối soát COD"
};
const display = (key, value) => {
    if (key === "action" && Object.hasOwn(actions,value)) return actions[value];
    if (value == null) return "—";
    if (["created","accepted","paid","completed","buyerConfirmed","sellerConfirmed","untilDate","dob","decided","Kỳ"].includes(key)) return formatDate(value);
    if (typeof value === "number" && !["Mã","actorId","target","completedBy"].includes(key)) return numbers.format(value);
    if (["status","Trạng thái","method","role","decision","payment"].includes(key) && Object.hasOwn(values,value)) return values[value];
    return value;
};

function element(tag, text, css) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (css) node.className = css;
    return node;
}

function button(label, run) {
    const node = element("button",label,"secondary");
    node.type = "button";
    node.addEventListener("click",run);
    return node;
}

function card(title) {
    const section = element("section",null,"card review-card");
    section.append(element("h2",title));
    return section;
}

function table(rows, orders = false) {
    const wrap = element("div",null,"review-scroll");
    if (!rows.length) return element("p","Chưa có dữ liệu trong mục này.");
    const grid = element("table",null,"review-grid");
    const head = grid.createTHead().insertRow();
    const keys = Object.keys(rows[0]);
    if (orders) head.append(element("th","Chi tiết"));
    for (const key of keys) head.append(element("th",labels[key] || key));
    const cells = grid.createTBody();
    for (const row of rows) {
        const line = cells.insertRow();
        if (orders) line.insertCell().append(button("Xem đơn", () => inspect("orders",row.id)));
        for (const key of keys) line.insertCell().textContent = display(key,row[key]);
    }
    wrap.append(grid);
    return wrap;
}

function chart(rows, metric) {
    const chart = element("div",null,"review-chart");
    const max = Math.max(1,...rows.map(row => Number(row[metric])));
    for (const row of rows) {
        const [key] = Object.keys(row);
        const bar = element("meter");
        bar.max = max;
        bar.value = row[metric];
        const line = element("div");
        const caption = display(key,row[key]) + " · " + metric + " " + numbers.format(row[metric]);
        bar.setAttribute("aria-label",caption);
        line.append(element("span",caption),bar);
        chart.append(line);
    }
    return chart;
}

function recentActivity(section) {
    request(api + "audit?page=1").then(({ items }) => {
        const rows = items.slice(0, 5).map(({ created, actor, action }) => ({ created, actor, action }));
        section.append(table(rows));
    }).catch(error => section.append(element("p", error.message)));
}

function overview(data) {
    const current = data.sections["Hiện tại"][0];
    const periodStats = data.sections["Trong kỳ"][0];
    const sales = data.sections["Giao dịch hoàn thành"][0];
    const days = data.sections["Biến động giao dịch"];
    status.textContent = "30 ngày gần nhất · " + formatDate(data.from) + " – " + formatDate(data.to);
    const summary = element("div", null, "admin-summary");
    for (const [label, value, unit] of [
        ["Giá trị giao dịch", sales["GMV (đ)"], " ₫"],
        ["Phí sàn", sales["Phí sàn (đ)"], " ₫"],
        ["Đơn tạo mới", periodStats["Đơn tạo mới"], ""],
        ["Tỷ lệ thành công", periodStats["Thành công (%)"], "%"]
    ]) {
        const item = element("div", label);
        item.append(element("strong", numbers.format(value) + unit));
        summary.append(item);
    }

    const trend = card("Giá trị giao dịch hoàn tất");
    if (days.length) {
        const bars = element("div", null, "admin-bars");
        const amounts = new Map(days.map(row => [row["Kỳ"], row["GMV (đ)"]]));
        const max = Math.max(1, ...amounts.values());
        const day = new Date(data.from + "T00:00:00");
        for (let i = 0; i < 30; i++, day.setDate(day.getDate() + 1)) {
            const amount = amounts.get(date(day)) ?? 0;
            const bar = element("span");
            bar.title = formatDate(date(day)) + " · " + numbers.format(amount) + " ₫";
            bar.setAttribute("role", "img");
            bar.setAttribute("aria-label", bar.title);
            bar.style.height = (amount / max * 100) + "%";
            bars.append(bar);
        }
        const axis = element("div", null, "admin-axis");
        axis.append(element("span", formatDate(data.from)), element("span", formatDate(data.to)));
        trend.append(element("p", "Cao nhất trong ngày · " + numbers.format(Math.max(...amounts.values())) + " ₫"), bars, axis);
    } else {
        trend.append(element("p", "Chưa có giao dịch hoàn tất trong 30 ngày qua."));
    }
    const report = element("a", "Xem báo cáo thống kê");
    report.href = "#statistics";
    trend.append(report);

    const queue = card("Cần xử lý");
    for (const [key, href] of [["Báo cáo chờ", "#reports"], ["Tranh chấp", "#disputes"],
        ["Phiếu hỗ trợ", "/marketplace/support"], ["Chờ rút tiền", "/marketplace/wallet"]]) {
        const link = element("a", key, "admin-line");
        link.href = href;
        link.append(element("strong", numbers.format(current[key])));
        queue.append(link);
    }
    const totals = card("Toàn hệ thống");
    for (const key of ["Tài khoản", "Sinh viên", "Đang khóa", "Tin đăng", "Tổng đơn"]) {
        const line = element("div", key, "admin-line");
        line.append(element("strong", numbers.format(current[key])));
        totals.append(line);
    }
    const activity = card("Hoạt động gần đây");
    recentActivity(activity);
    output.append(summary, trend, queue, activity, totals);
}

function statistics(data, params) {
    status.textContent = formatDate(data.from) + " → " + formatDate(data.to) + " · Tỷ lệ thành công tính trên đơn tạo trong kỳ. GMV và phí tính theo ngày hoàn tất.";
    for (const link of period.querySelectorAll("[data-format]")) {
        link.href = api + "statistics?" + params + "&format=" + link.dataset.format;
        link.hidden = false;
    }
    for (const [title, rows] of Object.entries(data.sections)) {
        const section = card(title);
        if (["Hiện tại","Trong kỳ","Giao dịch hoàn thành","Hoàn trả"].includes(title)) {
            const metrics = element("div",null,"review-metrics");
            for (const [key,value] of Object.entries(rows[0])) {
                const item = element("div",key);
                item.append(element("strong",numbers.format(value)));
                metrics.append(item);
            }
            section.append(metrics);
        } else {
            const metric = { "Biến động giao dịch": "GMV (đ)", "Trạng thái đơn tạo trong kỳ": "Số đơn", "Tin mới theo danh mục": "Số tin" }[title];
            if (metric && rows.length) section.append(chart(rows,metric));
            section.append(table(rows));
        }
        output.append(section);
    }
}

async function load() {
    const current = ++version;
    output.replaceChildren();
    status.textContent = "Đang tải…";
    for (const link of period.querySelectorAll("[data-format]")) link.hidden = true;
    try {
        const stats = query.hidden;
        const params = new URLSearchParams(new FormData(stats ? period : query));
        if (active === "overview") {
            const today = new Date();
            params.set("to", date(today));
            today.setDate(today.getDate() - 29);
            params.set("from", date(today));
            params.set("interval", "day");
        }
        if (active === "audit" && params.get("q")) {
            const match = Object.entries(actions).find(([,label]) => label.toLowerCase() === params.get("q").trim().toLowerCase());
            if (match) params.set("q",match[0]);
        }
        if (!stats) params.set("page",page);
        const result = await request(api + (stats ? "statistics" : active) + "?" + params);
        if (current !== version) return;
        if (active === "overview") return overview(result);
        if (stats) return statistics(result,params);
        status.textContent = "Trang " + page + " · " + result.items.length + " kết quả";
        const previous = button("Trang trước", () => { page--; load(); });
        const next = button("Trang sau", () => { page++; load(); });
        previous.disabled = page === 1;
        next.disabled = !result.more;
        const nav = element("div",null,"marketplace-actions");
        nav.append(previous,next);
        const list = card(active === "audit" ? "Lịch sử thao tác" : "Danh sách giao dịch");
        list.append(table(result.items,active !== "audit"));
        output.append(list,nav);
    } catch (error) {
        if (current === version) status.textContent = error.message;
    }
}

export function showReview(section) {
    ++version;
    dialog.close();
    panel.hidden = !section;
    for (const tab of paths) tab.removeAttribute("aria-current");
    if (!section) return;
    const tab = paths.find(item => item.dataset.review === section) || paths[0];
    tab.setAttribute("aria-current","page");
    document.querySelector("[data-admin-section]").textContent = tab.textContent;
    active = tab.dataset.review;
    page = 1;
    query.hidden = ["overview","statistics"].includes(active);
    period.hidden = active !== "statistics";
    output.classList.toggle("admin-overview", active === "overview");
    query.elements.q.value = "";
    query.elements.q.placeholder = active === "audit" ? "Admin, thao tác, đối tượng" : "Mã đơn, sản phẩm, người mua, người bán";
    const select = query.elements.status;
    select.closest("label").hidden = active === "audit";
    select.replaceChildren(new Option("Tất cả",""),...Object.entries(states).map(([id,name]) => new Option(name,id)));
    if (active === "disputes") select.value = "DISPUTED";
    load();
}

function decision(order, disputeId) {
    const form = element("form",null,"card moderation-form");
    const cod = order.method === "COD";
    const choice = element("select");
    choice.required = true;
    choice.setAttribute("aria-label","Quyết định");
    choice.append(new Option("Chọn quyết định",""),new Option("Bác tranh chấp, tiếp tục giao dịch","DISMISS"),
        new Option("Hoàn tất, ghi nhận doanh số","COMPLETE"),
        new Option(cod ? "Hủy đơn, xác nhận hai bên tự đối soát COD" : "Hủy đơn và hoàn chuyển khoản mô phỏng",cod ? "COD_RETURN" : "REFUND"));
    const stock = element("label");
    const returned = element("input");
    returned.type = "checkbox";
    stock.append(returned,"Đã xác minh người bán nhận lại hàng. Hoàn kho nếu đã giữ hàng.");
    stock.hidden = true;
    choice.onchange = () => {
        returned.checked = false;
        stock.hidden = !["REFUND","COD_RETURN"].includes(choice.value);
    };
    const note = element("textarea");
    note.placeholder = "Giải thích quyết định cho hai bên";
    note.setAttribute("aria-label",note.placeholder);
    note.required = true;
    note.maxLength = 450;
    const send = element("button","Xác nhận phân xử");
    const notice = element("p");
    notice.setAttribute("role","status");
    form.append(element("h2","Phân xử tranh chấp"),choice,stock,note,send,notice);
    form.onsubmit = async event => {
        event.preventDefault();
        if (send.disabled || !confirm("Áp dụng quyết định cho đơn #" + order.id + "?")) return;
        send.disabled = true;
        try {
            await request(api + "orders/" + order.id + "/decision","POST",
                {disputeId, action: choice.value, note: note.value, returned: returned.checked});
            if (form.isConnected) dialog.close();
            if (!panel.hidden) load();
        } catch (error) {
            notice.textContent = error.message;
            send.disabled = false;
        }
    };
    return form;
}

export async function inspect(type,id) {
    const current = ++inspection;
    body.replaceChildren(element("p","Đang tải…"));
    if (!dialog.open) dialog.showModal();
    try {
        const data = await request(api + type + "/" + id);
        if (current !== inspection) return;
        const details = card(data.order ? "Đơn hàng #" + id : "Hồ sơ #" + id);
        const list = element("dl");
        for (const [key,value] of Object.entries(data.order || data.account)) {
            if (value == null) continue;
            list.append(element("dt",labels[key] || key),element("dd",display(key,value)));
        }
        details.append(list);
        body.replaceChildren(details);
        const groups = data.order ? { "Tranh chấp": data.disputes, "Lịch sử giao dịch": data.history }
            : { "Lịch sử vi phạm": data.violations, "Báo cáo liên quan (chưa chắc là vi phạm)": data.reports, "Lịch sử giao dịch": data.orders };
        for (const [title,rows] of Object.entries(groups)) {
            const section = card(title);
            section.append(table(rows,rows === data.orders));
            body.append(section);
        }
        if (data.order?.status === "DISPUTED" && data.disputes[0]?.disputeId) {
            body.append(decision(data.order,data.disputes[0].disputeId));
        }
        dialog.scrollTop = 0;
    } catch (error) {
        if (current === inspection) body.replaceChildren(element("p",error.message));
    }
}

if (panel) {
    const today = new Date();
    period.elements.to.value = date(today);
    today.setDate(today.getDate() - 29);
    period.elements.from.value = date(today);
    localDateField(period.elements.from);
    localDateField(period.elements.to);
    period.oninput = () => {
        for (const link of period.querySelectorAll("[data-format]")) link.hidden = true;
    };
    for (const form of [period,query]) form.onsubmit = event => {
        event.preventDefault();
        page = 1;
        load();
    };
}
