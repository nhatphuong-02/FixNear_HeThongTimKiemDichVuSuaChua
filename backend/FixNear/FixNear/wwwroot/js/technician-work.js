(() => {
    'use strict';
    const part = document.getElementById('part');
    const quantity = document.getElementById('quantity');
    if (part && quantity) {
        const limit = () => {
            const remaining = part.selectedOptions[0]?.dataset.remaining;
            if (remaining) quantity.max = remaining;
            else quantity.removeAttribute('max');
        };
        part.addEventListener('change', limit);
        limit();
    }

    const list = document.getElementById('quoteLines');
    if (!list) return;
    const prices = JSON.parse(document.getElementById('technician-price-data').textContent);
    const initial = JSON.parse(document.getElementById('technician-line-data').textContent);
    const addButton = document.getElementById('addQuoteLine');
    const submit = document.getElementById('technicianSubmit');
    const rows = [];
    const types = { 1: 'Dịch vụ', 2: 'Hạng mục sửa chữa', 3: 'Linh kiện' };
    const refs = { 1: 'ServiceRefId', 2: 'RepairItemRefId', 3: 'RepairPartRefId' };
    const money = value => Number(value).toLocaleString('vi-VN', { maximumFractionDigits: 2 }) + ' đ';
    function element(tag, className, content) {
        const item = document.createElement(tag);
        if (className) item.className = className;
        if (content !== undefined) item.textContent = content;
        return item;
    }
    function field(parent, title, control, className) {
        const box = element('div', className);
        const label = element('label', 'form-label fw-semibold', title);
        label.htmlFor = control.id;
        box.append(label, control);
        parent.append(box);
    }
    // Mỗi dòng chỉ submit một khóa tham chiếu, không gửi các trường không dùng.
    function update() {
        let total = 0;
        const used = new Set();
        let duplicate = false;
        let incomplete = false;
        rows.forEach((row, i) => {
            const prefix = `Details[${i}].`;
            row.heading.textContent = `Dòng ${i + 1}`;
            row.type.name = prefix + 'ItemType';
            row.item.name = prefix + refs[row.type.value];
            row.quantity.name = prefix + 'Quantity';
            row.note.name = prefix + 'Description';
            const selected = prices.find(p => p.type === Number(row.type.value) && p.id === Number(row.item.value));
            if (!selected || !row.quantity.checkValidity()) incomplete = true;
            const sum = selected ? Number(selected.price) * Number(row.quantity.value || 0) : 0;
            row.amount.textContent = selected ? `Đơn giá: ${money(selected.price)} · Thành tiền: ${money(sum)}` : 'Chọn một mục để xem giá';
            row.item.setCustomValidity('');
            if (selected) {
                const key = `${selected.type}:${selected.id}`;
                if (used.has(key)) {
                    row.item.setCustomValidity('Mục này đã được chọn ở dòng khác.');
                    duplicate = true;
                }
                used.add(key);
            }
            total += sum;
        });
        document.getElementById('quoteTotal').textContent = money(total);
        addButton.disabled = rows.length >= 100 || !prices.length;
        if (submit) submit.disabled = rows.length === 0 || duplicate || incomplete;
    }
    function addLine(saved = {}) {
        if (rows.length >= 100) return;
        const card = element('section', 'technician-quote-line');
        const header = element('div', 'd-flex justify-content-between align-items-center mb-3');
        const heading = element('h3', 'h6 mb-0');
        const remove = element('button', 'btn btn-sm btn-outline-danger', 'Bỏ dòng');
        remove.type = 'button';
        header.append(heading, remove);
        const fields = element('div', 'row g-3');
        const unique = `quote-${globalThis.crypto?.randomUUID?.() || Math.random().toString(36).slice(2)}`;
        const type = element('select', 'form-select');
        type.id = unique + '-type';
        Object.entries(types).forEach(([value, text]) => {
            const choice = new Option(text + (prices.some(p => p.type === Number(value)) ? '' : ' (chưa có giá)'), value);
            choice.disabled = !prices.some(p => p.type === Number(value));
            type.add(choice);
        });
        type.value = String(saved.itemType || (prices[0]?.type ?? 1));
        if (type.selectedOptions[0]?.disabled) type.value = String(prices[0]?.type ?? 1);
        const item = element('select', 'form-select');
        item.id = unique + '-item';
        item.required = true;
        const qty = element('input', 'form-control');
        qty.id = unique + '-quantity';
        qty.type = 'number';
        qty.min = '0.01';
        qty.step = '0.01';
        qty.required = true;
        qty.value = saved.quantity || 1;
        const note = element('textarea', 'form-control');
        note.id = unique + '-note';
        note.rows = 2;
        note.maxLength = 500;
        note.value = saved.description || '';
        const amount = element('div', 'small text-fixnear-brown fw-semibold mt-3');
        field(fields, 'Loại mục', type, 'col-md-4');
        field(fields, 'Tên mục', item, 'col-md-8');
        field(fields, 'Số lượng', qty, 'col-md-4');
        field(fields, 'Ghi chú (tùy chọn)', note, 'col-md-8');
        card.append(header, fields, amount);
        const row = { card, heading, type, item, quantity: qty, note, amount };
        rows.push(row);
        list.append(card);
        function loadItems(value) {
            item.replaceChildren(new Option('Chọn ' + (types[type.value] || 'mục').toLowerCase(), ''));
            prices.filter(p => p.type === Number(type.value)).forEach(p => item.add(new Option(p.name + ' · ' + money(p.price), p.id)));
            item.value = value ? String(value) : '';
            qty.readOnly = type.value === '1';
            if (qty.readOnly) qty.value = '1';
            update();
        }
        type.addEventListener('change', () => { qty.value = '1'; loadItems(); });
        item.addEventListener('change', update);
        qty.addEventListener('input', update);
        remove.addEventListener('click', () => { rows.splice(rows.indexOf(row), 1); card.remove(); update(); });
        loadItems(saved.serviceRefId || saved.repairItemRefId || saved.repairPartRefId);
    }
    addButton.addEventListener('click', () => addLine());
    if (!prices.length) {
        list.append(element('div', 'technician-notice', 'Chưa có mục báo giá có hiệu lực. Hãy liên hệ quản lý cửa hàng để thiết lập danh mục và giá trước khi lập báo giá.'));
        update();
    } else {
        (initial.length ? initial : [{}]).forEach(addLine);
    }
})();
