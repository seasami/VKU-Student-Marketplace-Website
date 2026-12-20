function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text) node.textContent = text;
    return node;
}

export function createCategoryPicker(control) {
    const field = control.querySelector("input");
    const picker = control.querySelector("[data-category-picker]");
    const summary = picker.querySelector("summary");
    const value = picker.querySelector("[data-category-value]");
    const options = picker.querySelector("[data-category-options]");
    const error = control.querySelector("[data-category-error]");
    const emptyOption = { id: "", name: value.textContent };
    const collator = new Intl.Collator("vi");
    const byId = new Map();
    const branches = new Map();

    function close() {
        picker.open = false;
    }

    document.addEventListener("click", event => {
        if (picker.open && !event.composedPath().includes(picker)) close();
    });
    picker.addEventListener("keydown", event => {
        if (event.key !== "Escape" || !picker.open) return;
        event.preventDefault();
        close();
        summary.focus();
    });

    function selectedPath(id) {
        const names = [];
        const visited = new Set();
        let category = byId.get(id);
        while (category && !visited.has(category.id)) {
            visited.add(category.id);
            names.unshift(category.name);
            category = byId.get(category.parentId);
        }
        return names.join(" › ") || emptyOption.name;
    }

    function setValue(id) {
        field.value = id ?? "";
        value.textContent = selectedPath(field.value);
        if (error) {
            error.hidden = true;
            summary.removeAttribute("aria-invalid");
        }
        close();
        renderLevel([]);
    }

    function makeOption(category, path) {
        const item = element("li");
        const row = element("div", "category-option-row");
        const choose = element("button", "secondary category-option", category.name);
        choose.type = "button";
        choose.setAttribute("aria-pressed", String(field.value === category.id));
        choose.addEventListener("click", () => {
            setValue(category.id);
            summary.focus();
        });
        row.append(choose);
        item.append(row);
        if (branches.has(category.id)) {
            const expand = element("button", "secondary category-expand");
            expand.type = "button";
            expand.setAttribute("aria-label", `Danh mục con của ${category.name}`);
            expand.setAttribute("aria-controls", options.id);
            expand.dataset.categoryBranch = category.id;
            expand.addEventListener("click", () => {
                renderLevel([...path, category.id]);
                options.querySelector(".category-back").focus();
            });
            row.append(expand);
        }
        return item;
    }

    function renderLevel(path) {
        const parentId = path.at(-1);
        const rows = (branches.get(parentId ?? null) || []).map(category => makeOption(category, path));
        if (parentId === undefined) {
            if (!error) rows.unshift(makeOption(emptyOption, path));
        } else {
            const item = element("li");
            const back = element("button", "secondary category-back", "Quay lại");
            back.type = "button";
            back.addEventListener("click", () => {
                renderLevel(path.slice(0, -1));
                options.querySelector(`[data-category-branch="${CSS.escape(parentId)}"]`).focus();
            });
            item.append(back);
            rows.unshift(item);
        }
        options.replaceChildren(...rows);
        options.scrollTop = 0;
    }

    function setCategories(categories, selected = field.value) {
        byId.clear();
        branches.clear();
        for (const category of categories) byId.set(category.id, category);
        for (const category of categories.toSorted((left, right) => collator.compare(left.name, right.name))) {
            const parentId = byId.has(category.parentId) ? category.parentId : null;
            if (!branches.has(parentId)) branches.set(parentId, []);
            branches.get(parentId).push(category);
        }
        setValue(selected);
    }

    function reportValidity() {
        if (!error || byId.has(field.value)) return true;
        error.hidden = false;
        summary.setAttribute("aria-invalid", "true");
        summary.focus();
        return false;
    }

    return { close, setCategories, setValue, reportValidity, nameFor: id => byId.get(id)?.name };
}
