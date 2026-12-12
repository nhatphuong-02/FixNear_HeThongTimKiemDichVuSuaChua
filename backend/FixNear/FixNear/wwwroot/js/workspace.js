(() => {
    'use strict';
    const app = document.getElementById('workspace');
    if (!app)
        return;
    const root = app.dataset.root, csrf = app.querySelector('[name=__RequestVerificationToken]').value;
    const operations = JSON.parse(document.getElementById('operations-data').textContent);
    const $ = id => document.getElementById(id), form = $('operationForm'), fields = $('operationFields'), result = $('operationResult');
    let active = null, readers = [], context = {}, records = [], lastObjectUrl = null, generation = 0;
    const related = JSON.parse(document.getElementById('related-data')?.textContent || '[]');
    const display = window.FixNearDisplay;
    const label = n => display.label(n) || "Thông tin bổ sung";
    const lookupName = (o) => o.shopName || o.serviceName || o.categoryName || o.fullName || o.technicianName || o.customerName || o.recipientName || o.itemName || o.partName || o.addressLine || o.title || o.name || o.description || o.content || 'Bản ghi';
    const el = (tag, cls, text) => {
        const x = document.createElement(tag);
        if (cls)
            x.className = cls;
        if (text !== undefined)
            x.textContent = text;
        return x;
    };
    const status = (text, error = false) => { $('operationStatus').textContent = text; $('operationStatus').className = text ? 'alert mt-3 ' + (error ? 'alert-danger' : 'alert-info') : 'mt-3'; };
    const option = (text, value) => new Option(text, String(value));
    const idField = n => /(?:Id|Ids)$/.test(n) || n === 'id' || n === 'ids';
    const routeId = op => op.id.startsWith('Manager.GetRepairRequest') || op.id.startsWith('Manager.AcceptRepairRequest') || op.id.startsWith('Manager.RejectRepairRequest') ? 'repairRequestId' : op.id.includes('Reassign') ? 'assignmentId' : op.id.startsWith('Invoice.') ? 'invoiceId' : op.id.startsWith('Payment.') ? 'paymentId' : op.id.startsWith('Quote.') ? 'quoteId' : op.id.startsWith('Notification.') ? 'userNotificationId' : op.id.startsWith('Review.') ? 'reviewId' : op.id.startsWith('ShopRepairPart.') ? 'shopRepairPartId' : null;
    function setContext(o) {
        const fresh = {};
        for (const [k, v] of Object.entries(o)) {
            if (idField(k) && Number.isSafeInteger(Number(v)) && Number(v) > 0)
                fresh[k] = Number(v);
        }
        context = fresh;
        if (o.id && active) {
            const k = routeId(active);
            if (k)
                context[k] = o.id;
        }
        if (o.messageAttachmentId)
            context.attachmentId = o.messageAttachmentId;
        $('contextBox').hidden = false;
        $('contextText').textContent = 'Đã chọn: ' + String(lookupName(o)).slice(0, 100);
        if (active)
            fillContext();
        updateLinks();
    }
    function fillContext() {
        for (const input of fields.querySelectorAll('[data-key]')) {
            const k = input.dataset.key;
            const v = k === 'id' && active && routeId(active) ? context[routeId(active)] : context[k];
            if (v !== undefined && v !== null) {
                if (input.tagName === 'SELECT' && ![...input.options].some(o => o.value === String(v)))
                    input.add(option(label(k) + ' #' + v, v));
                input.value = String(v);
                if (input.tagName === 'INPUT' && idField(k))
                    input.readOnly = true;
            }
        }
    }
    function needed(op) {
        const keys = new Set();
        function walk(f) {
            if (idField(f.name))
                keys.add(f.name === 'id' ? (routeId(op) || 'id') : f.name);
            for (const child of f.fields || [])
                walk(child);
            if (f.item)
                walk(f.item);
        }
        for (const p of op.parameters)
            walk(p.field);
        return keys;
    }
    function opUrl(op) {
        const q = new URLSearchParams();
        for (const k of needed(op)) {
            if (Number.isInteger(Number(context[k])) && Number(context[k]) > 0)
                q.set(k, context[k]);
        }
        return root + 'Work/Operation/' + encodeURIComponent(op.id) + (q.size ? '?' + q : '');
    }
    function updateLinks() {
        for (const a of document.querySelectorAll('[data-related]')) {
            const op = related.find(o => o.id === a.dataset.related);
            if (op)
                a.href = opUrl(op);
        }
        const links = $('recordActions');
        if (!links)
            return;
        links.replaceChildren();
        if (!Object.keys(context).length)
            return;
        const inGroup = new Set([...document.querySelectorAll('[data-related]')].map(a => a.dataset.related));
        for (const op of related) {
            if (op.id === active?.id || inGroup.has(op.id))
                continue;
            const keys = [...needed(op)];
            // Khi đã chọn hồ sơ cụ thể, không gợi ý chức năng chung chỉ vì cùng cửa hàng.
            const specific = Object.keys(context).filter(k => k !== 'shopId' && k !== 'id' && /Id$/i.test(k));
            if (specific.length && !keys.some(k => specific.includes(k)))
                continue;
            if (!keys.some(k => context[k] > 0))
                continue;
            const routeKeys = op.parameters.filter(p => p.source === 'route').map(p => p.field.name === 'id' ? (routeId(op) || 'id') : p.field.name);
            if (routeKeys.some(k => !context[k]))
                continue;
            const a = el('a', 'btn btn-outline-fixnear btn-sm', op.title);
            a.href = opUrl(op);
            links.append(a);
        }
    }
    function collect(o) {
        if (!o || typeof o !== 'object')
            return;
        if (Array.isArray(o)) {
            o.forEach(collect);
            return;
        }
        if (Object.keys(o).some(idField))
            records.push(o);
        Object.values(o).forEach(collect);
    }
    function field(spec, parent, override) {
        const key = spec.name, box = el('div', spec.kind === 'object' || spec.kind === 'array' || ['description', 'content', 'note', 'notes', 'introduction', 'reason'].includes(key) ? 'col-12' : 'col-md-6');
        parent.append(box);
        if (spec.kind === 'object') {
            const group = el('fieldset', 'web-fieldset');
            const legend = el('legend', 'h6', override || label(key));
            group.append(legend);
            const inner = el('div', 'row g-3');
            group.append(inner);
            box.append(group);
            const reads = (spec.fields || []).map(x => [x.name, field(x, inner)]);
            return () => Object.fromEntries(reads.map(([k, r]) => [k, r()]).filter(([, v]) => v !== undefined));
        }
        if (spec.kind === 'array') {
            const fs = el('fieldset', 'web-fieldset');
            fs.append(el('legend', 'h6', override || label(key)));
            const list = el('div', 'd-grid gap-2');
            fs.append(list);
            const add = el('button', 'btn btn-sm btn-secondary-fixnear mt-2', '+ Thêm dòng');
            add.type = 'button';
            fs.append(add);
            box.append(fs);
            const rows = [];
            add.addEventListener('click', () => { const row = el('div', 'array-row'); const content = el('div', 'row g-2'); row.append(content); const read = field(idField(key) && spec.item.kind === 'number' ? { ...spec.item, name: key.replace(/Ids$/, 'Id') } : spec.item, content, idField(key) ? label(key) : 'Giá trị'); const remove = el('button', 'btn btn-sm btn-outline-danger mt-2', 'Bỏ dòng'); remove.type = 'button'; row.append(remove); const entry = { row, read }; rows.push(entry); list.append(row); remove.onclick = () => { rows.splice(rows.indexOf(entry), 1); row.remove(); }; });
            return () => rows.map(r => r.read()).filter(v => v !== undefined);
        }
        let input;
        const caption = el('label', 'form-label', (override || label(key)) + (spec.required ? ' *' : ''));
        box.append(caption);
        const inputId = 'field-' + Math.random().toString(36).slice(2);
        caption.htmlFor = inputId;
        if (spec.kind === 'boolean' || spec.kind === 'enum') {
            input = el('select', 'form-select');
            input.add(option('Chọn / giữ mặc định', ''));
            if (spec.kind === 'boolean') {
                input.add(option('Có', 'true'));
                input.add(option('Không', 'false'));
            }
            else {
                for (const c of spec.choices || [])
                    input.add(option(display.enumValue(key, c.value, display.operationContext(active?.id)) !== "Chưa xác định"
                        ? display.enumValue(key, c.value, display.operationContext(active?.id))
                        : display.enumValue(key, c.label, display.operationContext(active?.id)), c.value));
            }
        }
        else if (['description', 'content', 'note', 'notes', 'introduction', 'reason'].includes(key)) {
            input = el('textarea', 'form-control');
            input.rows = 3;
        }
        else {
            input = el('input', 'form-control');
            input.type = ({ number: 'number', decimal: 'number', date: 'date', time: 'time', 'datetime-local': 'datetime-local', password: 'password', email: 'email', file: 'file' })[spec.kind] || 'text';
            if (spec.kind === 'decimal')
                input.step = 'any';
            if (spec.kind === 'file')
                input.accept = 'image/png,image/jpeg';
            if (spec.kind === 'time')
                input.step = '1';
        }
        input.id = inputId;
        input.dataset.key = key;
        input.required = !!spec.required;
        if (spec.minLength)
            input.minLength = spec.minLength;
        if (spec.maxLength)
            input.maxLength = spec.maxLength;
        if (spec.min !== null && spec.min !== undefined)
            input.min = spec.min;
        if (spec.max !== null && spec.max !== undefined)
            input.max = spec.max;
        if (spec.defaultValue !== null && spec.defaultValue !== undefined) {
            let v = String(spec.defaultValue);
            if (spec.kind === 'boolean')
                v = v.toLowerCase();
            input.value = v;
        }
        if (active?.id === 'BillingWorkflow.UpdateBank' && key === 'bankBin') {
            caption.textContent = 'Ngân hàng *';
            const banks = [['970422','MB Bank'],['970436','Vietcombank'],['970415','VietinBank'],['970407','Techcombank'],['970418','BIDV'],['970416','ACB'],['970403','Sacombank'],['970425','ABBank'],['970432','VPBank'],['970423','TPBank'],['970405','Agribank'],['970448','OCB'],['970441','VIB'],['970437','HDBank']];
            const picker = el('select', 'form-select mb-2');
            picker.id = inputId + '-bank'; picker.required = true;
            caption.htmlFor = picker.id;
            picker.add(option('Chọn ngân hàng nhận tiền', ''));
            for (const [bin, name] of banks) picker.add(option(name, bin));
            picker.add(option('Ngân hàng khác (nhập mã BIN)', 'other'));
            input.pattern = '[0-9]{6}'; input.inputMode = 'numeric'; input.maxLength = 6;
            input.placeholder = 'Mã BIN 6 chữ số';
            const initial = input.value;
            picker.value = banks.some(b => b[0] === initial) ? initial : initial ? 'other' : '';
            function syncBank() {
                const other = picker.value === 'other';
                input.hidden = !other;
                input.type = other ? "text" : "hidden";
                input.required = other;
                if (!other) input.value = picker.value;
            }
            picker.addEventListener('change', () => { input.value = ''; syncBank(); });
            syncBank(); box.append(picker);
        }
        const translatedChoices = display.choices(key, display.operationContext(active?.id));
        const choices = translatedChoices.length ? translatedChoices : null;
        if (choices && spec.kind === 'number') {
            const replacement = el('select', 'form-select');
            replacement.id = inputId;
            replacement.dataset.key = key;
            replacement.required = input.required;
            replacement.add(option('Chọn', ''));
            for (const [v, t] of choices)
                replacement.add(option(t, v));
            replacement.value = input.value;
            input = replacement;
        }
        if (idField(key) && spec.kind === 'number' && !choices) {
            // Internal keys are carried in option values, never in visible number inputs.
            const lookupKey = key === 'id' ? (routeId(active) || key) : key;
            const pick = el('select', 'form-select');
            pick.id = inputId;
            pick.dataset.key = key;
            pick.required = !!spec.required;
            pick.add(option('Chọn ' + label(lookupKey).toLowerCase(), ''));
            input = pick;
            box.append(pick);
            const hint = el('small', 'text-muted d-block mt-1', 'Đang tải danh sách lựa chọn…');
            box.append(hint);
            let requestSequence = 0;
            let search = null;
            if (!['provinceId', 'wardId'].includes(lookupKey)) {
                search = el('input', 'form-control form-control-sm mt-2');
                search.type = 'search';
                search.placeholder = 'Tìm theo tên';
                search.maxLength = 100;
                search.setAttribute('aria-label', 'Tìm ' + label(lookupKey).toLowerCase());
                box.append(search);
            }
            const deps = ['shopId', 'repairRequestId', 'provinceId'].filter(k => k !== lookupKey);
            const chosen = k => fields.querySelector('[data-key="' + k + '"]')?.value || context[k];
            const load = async () => {
                const stamp = ++requestSequence;
                const prior = pick.value || context[lookupKey];
                const query = new URLSearchParams({ key: lookupKey });
                if (search?.value.trim())
                    query.set('keyword', search.value.trim());
                for (const k of deps) {
                    const v = chosen(k);
                    if (v)
                        query.set(k, v);
                }
                if (lookupKey === 'wardId' && !chosen('provinceId')) {
                    pick.replaceChildren(option('Chọn tỉnh/thành trước', ''));
                    hint.textContent = 'Chọn tỉnh/thành phố để tải phường/xã.';
                    return;
                }
                try {
                    const resp = await fetch(root + 'Lookup?' + query, { cache: 'no-store' });
                    if (!resp.ok)
                        throw Error('Không tải được danh sách.');
                    const rows = await resp.json();
                    if (stamp !== requestSequence || !pick.isConnected)
                        return;
                    pick.replaceChildren(option('Chọn ' + label(lookupKey).toLowerCase(), ''));
                    const seen = new Set();
                    for (const row of rows) {
                        if (row.value == null || !row.name || seen.has(String(row.value)))
                            continue;
                        seen.add(String(row.value));
                        pick.add(option(row.name, row.value));
                    }
                    for (const row of records) {
                        const v = row[lookupKey];
                        if (v != null && !seen.has(String(v)) && lookupName(row) !== 'Bản ghi') {
                            seen.add(String(v));
                            pick.add(option(String(lookupName(row)).slice(0, 130), v));
                        }
                    }
                    // Carry a previously selected record if the lookup has no adapter. API still validates ownership.
                    if (prior && context[lookupKey] && String(prior) === String(context[lookupKey]) && !seen.has(String(prior)) && lookupKey !== 'wardId')
                        pick.add(option('Đã chọn ' + label(lookupKey).toLowerCase() + ' #' + prior, prior));
                    pick.value = prior == null ? '' : String(prior);
                    hint.textContent = pick.options.length > 1 ? 'Chọn theo tên.' : 'Chưa có thông tin phù hợp. Hãy chọn từ danh sách hoặc kiểm tra lại yêu cầu.';
                }
                catch (e) {
                    if (stamp === requestSequence)
                        hint.textContent = 'Không tải được dữ liệu. Hãy thử làm mới hoặc mở từ danh sách.';
                }
            };
            if (search) {
                let timer;
                search.addEventListener('input', () => { clearTimeout(timer); timer = setTimeout(load, 300); });
                search.addEventListener('keydown', e => {
                    if (e.key === 'Enter') {
                        e.preventDefault();
                        load();
                    }
                });
            }
            // Delay until all fields exist, so parent selections can constrain the options.
            queueMicrotask(() => {
                if (!pick.isConnected)
                    return;
                for (const k of deps) {
                    const parent = fields.querySelector('[data-key="' + k + '"]');
                    if (parent)
                        parent.addEventListener('change', () => {
                            pick.value = '';
                            if (lookupKey === 'wardId')
                                delete context.wardId;
                            load();
                        });
                }
                load();
            });
        }
        else
            box.append(input);
        return () => {
            if (spec.kind === 'file')
                return input.files[0];
            const value = input.value;
            if (value === '')
                return undefined;
            if (spec.kind === 'number' || spec.kind === 'decimal' || spec.kind === 'enum')
                return Number(value);
            if (spec.kind === 'boolean')
                return value === 'true';
            if (spec.kind === 'time' && value.length === 5)
                return value + ':00';
            if (spec.kind === 'datetime-local' && active?.id === 'Manager.CreateManagerRepairSchedule' && ['startTime', 'endTime'].includes(key))
                return value + (value.length === 16 ? ':00' : '') + '+07:00';
            return value;
        };
    }
    function open(op, auto = false) {
        active = op;
        generation++;
        $('operationSubmit').disabled = false;
        fields.replaceChildren();
        result.replaceChildren();
        status('');
        readers = [];
        form.hidden = false;
        $('operationTitle').textContent = op.title;
        $('operationHint').textContent = op.method === 'GET' ? 'Chọn bộ lọc nếu cần, sau đó tra cứu.' : 'Điền thông tin, kiểm tra kỹ trước khi xác nhận.';
        $('operationSubmit').textContent = op.method === 'GET' ? 'Tra cứu' : 'Xác nhận ' + op.title.toLowerCase();
        $('useGps').hidden = !op.parameters.some(p => p.field.name === 'latitude');
        for (const p of op.parameters) {
            if (p.source === 'body' && p.field.kind === 'object') {
                const rr = (p.field.fields || []).map(f => [f.name, field(f, fields)]);
                readers.push([p, () => Object.fromEntries(rr.map(([k, r]) => [k, r()]).filter(([, v]) => v !== undefined))]);
            }
            else
                readers.push([p, field(p.field, fields)]);
        }
        fillContext();
        for (const b of app.querySelectorAll('[data-operation]'))
            b.classList.toggle('selected', b.dataset.operation === op.id);
        if (auto && op.method === 'GET' && form.checkValidity() && !fields.querySelector('select[data-key]'))
            run();
        else if (auto && op.method === 'GET' && form.checkValidity() && [...fields.querySelectorAll('select[data-key]')].every(x => !idField(x.dataset.key) || !!x.value))
            run();
    }
    function render(value, parent, depth = 0, inherited = display.operationContext(active?.id), group = '') {
        if (depth > 9)
            return;
        if (value === null || value === undefined) {
            parent.append(el('p', 'text-muted', 'Không có dữ liệu.'));
            return;
        }
        if (Array.isArray(value)) {
            if (!value.length) {
                parent.append(el('p', 'text-muted', 'Không có dữ liệu.'));
                return;
            }
            const grid = el('div', 'result-grid');
            parent.append(grid);
            for (const v of value) {
                const card = el('div', 'result-card');
                grid.append(card);
                render(v, card, depth + 1, inherited, group);
            }
            return;
        }
        if (typeof value !== 'object') {
            parent.append(el('span', '', display.format(group, value, inherited)));
            return;
        }
        const ctx = display.contextFor(value, inherited, group);
        const scalar = el('dl', 'result-dl');
        parent.append(scalar);
        for (const [key, val] of Object.entries(value)) {
            if (idField(key) || display.hidden(key) || !display.label(key))
                continue;
            if (val && typeof val === 'object') {
                const section = el('section', 'result-nested');
                section.append(el('h5', 'h6', label(key)));
                render(val, section, depth + 1, ctx, key);
                parent.append(section);
            }
            else {
                const field = el('dd', '', ['note', 'reason', 'changeNote', 'body'].includes(key) && /history/i.test(group)
                    ? display.systemText(val)
                    : display.format(key, val, ctx, value));
                if (/^(rating|ratingAverage|averageRating)$/i.test(key))
                    field.dataset.rating = val ?? '';
                if (/status|state/i.test(key)) field.classList.add('detail-status');
                scalar.append(el('dt', '', label(key)), field);
            }
        }
        if (!scalar.children.length)
            scalar.remove();
        if (value.qrUrl) {
            try {
                const u = new URL(value.qrUrl);
                if (u.protocol === 'https:' && u.hostname === 'img.vietqr.io') {
                    const b = el('button', 'btn btn-fixnear my-2', 'Hiển thị mã QR chuyển khoản');
                    b.type = 'button';
                    b.onclick = () => { const img = el('img', 'img-fluid d-block rounded my-2'); img.alt = 'Mã VietQR của hóa đơn'; img.src = u.href; img.referrerPolicy = 'no-referrer'; img.style.maxWidth = '300px'; b.replaceWith(img); };
                    parent.append(b);
                }
            }
            catch { }
        }
        if (value.repairRequestId && ['Customer', 'Manager', 'Technician'].includes(app.dataset.role)) {
            const a = el('a', 'btn btn-sm btn-fixnear mt-2 me-2', 'Trao đổi về yêu cầu');
            a.href = root + 'Chat/Create?repairRequestId=' + encodeURIComponent(value.repairRequestId);
            parent.append(a);
        }
        if (value.conversationId && ['Customer', 'Manager', 'Technician'].includes(app.dataset.role)) {
            const a = el('a', 'btn btn-sm btn-fixnear mt-2 me-2', 'Mở tin nhắn');
            a.href = root + 'Chat?conversationId=' + encodeURIComponent(value.conversationId);
            parent.append(a);
        }
        if (Object.keys(value).some(idField)) {
            const btn = el('button', 'btn btn-sm btn-secondary-fixnear mt-2', 'Xem thao tác của bản ghi');
            btn.type = 'button';
            btn.onclick = () => { setContext(value); status('Đã chọn thông tin. Bạn có thể tiếp tục với các thao tác bên cạnh.'); $('recordActions')?.scrollIntoView({ behavior: 'smooth', block: 'center' }); };
            parent.append(btn);
        }
    }
    // Các API danh sách chưa có Razor View riêng được trình bày dạng bảng thay cho JSON thô.
    // Chọn dòng để xem đầy đủ dữ liệu và các thao tác được cấp quyền.
    function renderList(payload) {
        const items = Array.isArray(payload) ? payload : (payload?.data || payload?.items);
        if (active?.method !== 'GET' || !Array.isArray(items) || items.some(row => !row || typeof row !== 'object' || Array.isArray(row))) return false;
        const ctx = display.operationContext(active.id);
        const candidates = ['shopName', 'fullName', 'technicianName', 'customerName', 'serviceName', 'itemName', 'partName', 'status', 'state', 'isActive', 'createdAt', 'startTime', 'amount', 'price'];
        const columns = candidates.filter(key => display.label(key) && items.some(row => row[key] != null)).slice(0, 4);
        const wrap = el('div', 'table-responsive');
        const table = el('table', 'table management-table align-middle');
        const head = el('thead'), headings = el('tr');
        headings.append(el('th', '', 'Nội dung'));
        for (const key of columns) headings.append(el('th', '', display.label(key)));
        headings.append(el('th', '', 'Thao tác'));
        head.append(headings); table.append(head);
        const body = el('tbody');
        for (const row of items) {
            const tr = el('tr');
            tr.append(el('td', 'fw-semibold', display.systemText(lookupName(row))));
            const rowContext = display.contextFor(row, ctx, '');
            for (const key of columns) tr.append(el('td', '', display.format(key, row[key], rowContext, row)));
            const cell = el('td');
            const b = el('button', 'btn btn-sm btn-fixnear', 'Xem chi tiết'); b.type = 'button';
            b.onclick = () => {
                setContext(row);
                result.replaceChildren();
                const section = el('section', 'record-detail-stack');
                section.append(el('h3', 'h5', 'Chi tiết bản ghi'));
                render(row, section);
                const back = el('button', 'btn btn-secondary-fixnear mt-3', 'Về danh sách'); back.type = 'button';
                const reset = () => { result.replaceChildren(); result.append(wrap); window.fixnearBreadcrumbReset?.(); };
                back.onclick = reset;
                result.append(section, back);
                window.fixnearBreadcrumbDetail?.('Chi tiết', location.href, reset);
            };
            cell.append(b); tr.append(cell); body.append(tr);
        }
        if (!items.length) { const tr = el('tr'); const td = el('td', 'text-center py-4', 'Không có bản ghi phù hợp.'); td.colSpan = columns.length + 2; tr.append(td); body.append(tr); }
        table.append(body); wrap.append(table);
        if (payload?.totalPages > 1) wrap.append(el('p', 'small mb-0', `Trang ${payload.page || 1} / ${payload.totalPages} · Dùng bộ lọc để chuyển trang.`));
        result.append(wrap);
        return true;
    }
    async function run() {
        if (!active || !form.reportValidity())
            return;
        const op = active, stamp = ++generation;
        window.fixnearBreadcrumbReset?.();
        if (op.method !== 'GET' && !await window.fixnearConfirm('Xác nhận: ' + op.title + '?'))
            return;
        let path = op.path, query = new URLSearchParams(), body, file;
        for (const [p, read] of readers) {
            const value = read();
            if (p.source === 'route') {
                if (value === undefined) {
                    status('Vui lòng chọn ' + label(p.field.name), true);
                    return;
                }
                path = path.replace('{' + p.field.name + '}', encodeURIComponent(value));
            }
            else if (p.source === 'query' && value !== undefined)
                query.set(p.field.name, String(value));
            else if (p.source === 'body')
                body = value;
            else if (p.source === 'file')
                file = value;
        }
        const headers = { 'X-FixNear-CSRF': csrf };
        const opts = { method: op.method, headers, cache: 'no-store' };
        if (file) {
            const data = new FormData();
            data.append('file', file);
            opts.body = data;
        }
        else if (body !== undefined) {
            headers['Content-Type'] = 'application/json';
            opts.body = JSON.stringify(body);
        }
        $('operationSubmit').disabled = true;
        status('Đang xử lý…');
        result.replaceChildren();
        if (lastObjectUrl) {
            URL.revokeObjectURL(lastObjectUrl);
            lastObjectUrl = null;
        }
        let completedWorkflow = false;
        try {
            const resp = await fetch(root + path + (query.size ? '?' + query : ''), opts);
            const ct = resp.headers.get('content-type') || '';
            if (stamp !== generation)
                return;
            if (!resp.ok) {
                const payload = ct.includes('json') ? await resp.json() : {};
                throw Error([payload.message || payload.title, ...Object.values(payload.errors || {}).flat()].filter(Boolean).join(' — ') || ({ 401: 'Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại.', 403: 'Bạn không có quyền thực hiện thao tác.', 404: 'Không tìm thấy hoặc không có quyền truy cập bản ghi.' }[resp.status] || 'Yêu cầu thất bại (' + resp.status + ').'));
            }
            if (ct.includes('json')) {
                const payload = await resp.json();
                if (stamp !== generation)
                    return;
                collect(payload);
                if (records.length > 1500)
                    records = records.slice(-1500);
                if (!renderList(payload)) render(payload, result);
            }
            else if (ct.startsWith('image/')) {
                const blob = await resp.blob();
                lastObjectUrl = URL.createObjectURL(blob);
                const img = el('img', 'img-fluid rounded');
                img.src = lastObjectUrl;
                img.alt = 'Ảnh đính kèm';
                result.append(img);
                const a = el('a', 'btn btn-secondary-fixnear d-block mt-2', 'Tải ảnh');
                a.href = lastObjectUrl;
                a.download = 'fixnear-image';
                result.append(a);
            }
            else if (resp.status !== 204) {
                const t = await resp.text();
                if (t)
                    result.append(el('p', '', t));
            }
            status('Thao tác thành công.');
            if (['Manager.AcceptRepairRequest', 'Manager.AssignRepairTechnician', 'Manager.ReassignRepairTechnician', 'Manager.CreateManagerRepairSchedule', 'Manager.CancelRepairSchedule', 'Quote.SendQuote'].includes(op.id)) {
                const requestId = Number(body?.repairRequestId || context.repairRequestId || (op.id === 'Manager.AcceptRepairRequest' ? path.match(/\/(\d+)(?:\/|$)/)?.[1] : 0));
                const shopId = Number(query.get('shopId') || context.shopId);
                const next = el('div', 'repair-next-actions mt-3 d-flex flex-wrap gap-2');
                if (Number.isSafeInteger(requestId) && requestId > 0) {
                    const detail = el('a', 'btn btn-fixnear', 'Chi tiết yêu cầu');
                    detail.href = root + 'Records/Detail/' + requestId;
                    if (op.id !== 'Manager.AcceptRepairRequest') { window.location.assign(detail.href); return; }
                    next.append(detail);
                    if (op.id === 'Manager.AcceptRepairRequest' && shopId > 0) {
                        const assign = el('a', 'btn btn-secondary-fixnear', 'Phân công kỹ thuật viên');
                        assign.href = root + 'Work/Operation/Manager.AssignRepairTechnician?' + new URLSearchParams({ repairRequestId: requestId, shopId });
                        window.location.assign(assign.href);
                        return;
                    }
                }
                if (op.id === 'Quote.SendQuote') {
                    const quoteId = Number(context.quoteId || path.match(/quotes\/(\d+)(?:\/|$)/i)?.[1]);
                    if (Number.isSafeInteger(quoteId) && quoteId > 0) {
                        const quoteLink = el('a', 'btn btn-fixnear', 'Theo dõi báo giá');
                        quoteLink.href = root + 'Records/QuoteDetail/' + quoteId;
                        next.append(quoteLink);
                    }
                }
                const all = el('a', 'btn btn-outline-fixnear', 'Xử lý yêu cầu khác');
                all.href = root + 'Records' + (shopId > 0 ? '?shopId=' + shopId : '');
                next.append(all);
                result.append(next);
                completedWorkflow = true;
            }
        }
        catch (e) {
            if (stamp === generation)
                status(display.systemText(e.message), true);
        }
        finally {
            if (stamp === generation)
                $('operationSubmit').disabled = completedWorkflow;
        }
    }
    form.addEventListener('submit', e => { e.preventDefault(); run(); });
    $('resetForm').onclick = () => {
        if (active)
            open(active);
    };
    $('clearContext').onclick = () => {
        context = {};
        $('contextBox').hidden = true;
        if (active)
            open(active);
        updateLinks();
    };
    $('useGps').onclick = () => {
        if (!navigator.geolocation) {
            status('Trình duyệt không hỗ trợ vị trí.', true);
            return;
        }
        navigator.geolocation.getCurrentPosition(p => {
            for (const [k, v] of Object.entries({ latitude: p.coords.latitude, longitude: p.coords.longitude })) {
                const i = fields.querySelector(`[data-key="${k}"]`);
                if (i)
                    i.value = v;
            }
        }, () => status('Không lấy được vị trí. Nhập tọa độ thủ công.', true));
    };
    const params = new URLSearchParams(location.search);
    for (const [key, value] of params) {
        if (idField(key) && /^\d+$/.test(value) && Number.isSafeInteger(Number(value)) && Number(value) > 0)
            context[key] = Number(value);
    }
    const initial = operations.find(x => x.id === app.dataset.selected) || operations[0];
    if (initial) {
        open(initial, true);
        if (Object.keys(context).length) {
            $('contextBox').hidden = false;
            $('contextText').textContent = 'Thông tin đã được điền sẵn từ yêu cầu bạn đang xử lý. Hãy kiểm tra trước khi tiếp tục.';
        }
        updateLinks();
    }
})();
