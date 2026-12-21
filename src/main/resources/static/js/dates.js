const pad = value => String(value).padStart(2, "0");

// SQL timestamps and LocalDateTime values are already in the site's local time.
export function formatDate(value) {
    if (!value) return value;
    const parts = Array.isArray(value) ? value : String(value).match(
        /^(\d{4})-(\d{2})(?:-(\d{2})(?:[T ](\d{2}):(\d{2})(?::\d{2}(?:\.\d+)?)?)?)?$/
    )?.slice(1);
    if (!parts) return value;
    const [year, month, day, hour, minute] = parts;
    if (!day) return pad(month) + "/" + year;
    const time = hour == null ? "" : pad(hour) + ":" + pad(minute ?? 0) + " ";
    return time + pad(day) + "/" + pad(month) + "/" + year;
}

// Keep the named, native field for ISO submission and its calendar for picking dates.
export function localDateField(input) {
    const withTime = input.type === "datetime-local";
    const wrapper = document.createElement("span");
    wrapper.className = "local-date";
    const text = document.createElement("input");
    text.placeholder = withTime ? "HH:mm dd/MM/yyyy" : "dd/MM/yyyy";
    text.required = input.required;
    text.maxLength = text.placeholder.length;
    text.autocomplete = "off";
    const picker = document.createElement("button");
    picker.type = "button";
    picker.setAttribute("aria-label", "Chọn ngày · " + input.parentElement.textContent.trim());
    picker.innerHTML = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M7 2v6m10-6v6M3 11h18"/></svg>';
    input.before(wrapper);
    wrapper.append(text, input, picker);
    input.tabIndex = -1;
    input.required = false;
    input.setAttribute("aria-label", picker.getAttribute("aria-label"));
    const sync = () => {
        text.value = formatDate(input.value);
        text.setCustomValidity("");
    };
    input.addEventListener("input", sync);
    input.addEventListener("change", sync);
    input.form.addEventListener("reset", () => queueMicrotask(sync));
    picker.onclick = () => {
        if (input.showPicker) input.showPicker();
        else text.focus();
    };
    text.addEventListener("input", () => {
        const match = text.value.match(/^(?:(\d{2}):(\d{2}) )?(\d{2})\/(\d{2})\/(\d{4})$/);
        input.value = "";
        if (match && Boolean(match[1]) === withTime) {
            const [, hour, minute, day, month, year] = match;
            input.value = year + "-" + month + "-" + day + (withTime ? "T" + hour + ":" + minute : "");
        }
        text.setCustomValidity(text.value && !input.value ? "Nhập đúng định dạng " + text.placeholder : "");
    });
    sync();
}
