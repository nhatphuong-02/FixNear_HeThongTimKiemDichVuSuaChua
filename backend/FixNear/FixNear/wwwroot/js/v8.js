(() => {
    'use strict';
    const app = document.getElementById('v8Portal');
    if (!app)
        return;
    const root = app.dataset.root, role = Number(app.dataset.role), module = app.dataset.module, csrf = app.querySelector('[name="__RequestVerificationToken"]').value;
    const $ = x => document.getElementById(x), rows = $('v8Rows'), detail = $('v8DetailBody'), actions = $('v8Actions'), filters = $('v8FilterForm'), buttons = $('v8FilterButtons');
    let page = 1, current = null, selectedId = Number(app.dataset.record) || 0, queryShop = Number(app.dataset.shop) || 0, initialRequest = Number(app.dataset.request) || 0;
    const states = { complaints: ['', 'Mới mở', 'Đang xử lý', 'Đã giải quyết', 'Từ chối'], proposals: ['', 'Chờ duyệt', 'Cần bổ sung', 'Đã duyệt', 'Từ chối', 'Đã hủy'], 'warranty-requests': ['', 'Chờ tiếp nhận', 'Đã phân công', 'Đang thực hiện', 'Chờ nghiệm thu', 'Hoàn tất', 'Từ chối', 'Đã hủy'] };
    const moneyKeys = /^(amount|price|suggestedPrice|received|travelFee[s]?|platformFee[s]?|shopAmountAfterPlatformFee|totalAmount|unitPrice)$/i;
    const display = window.FixNearDisplay;
    const skip = k => display.hidden(k) || /token|password|hash|binary|registrationData|avatarUrl|logoUrl|imageUrl|path|queryString/i.test(k);
    function el(t, text, cls) {
        let n = document.createElement(t);
        if (text !== undefined)
            n.textContent = text;
        if (cls)
            n.className = cls;
        return n;
    }
    function msg(t, bad = false) { const n = $('v8Message'); n.textContent = t; n.className = t ? 'alert ' + (bad ? 'alert-danger' : 'alert-success') : ''; }
    async function api(path, method = 'GET', body) {
        const headers = { 'X-FixNear-CSRF': csrf };
        if (body !== undefined && !(body instanceof FormData))
            headers['Content-Type'] = 'application/json';
        const r = await fetch(root + path, { method, headers, cache: 'no-store', body: body instanceof FormData ? body : body === undefined ? undefined : JSON.stringify(body) });
        if (!r.ok) {
            let e = await r.json().catch(() => ({}));
            throw Error(e.message || e.title || ({ 401: 'Phiên đăng nhập hết hạn.', 403: 'Không có quyền thực hiện.', 404: 'Không tìm thấy dữ liệu trong phạm vi quyền.', 409: 'Trạng thái hoặc dữ liệu đã thay đổi.' }[r.status] || 'Thao tác thất bại (' + r.status + ').'));
        }
        return r.status === 204 ? null : await r.json().catch(() => null);
    }
    async function lookup(key, shop) { return await api('Lookup?key=' + encodeURIComponent(key) + (shop ? '&shopId=' + encodeURIComponent(shop) : '')); }
    const choices = a => a.map((x, i) => [i + 1, x]);
    const arr = x => Array.isArray(x) ? x : x?.items || x?.data || [];
    const get = (x, k) => x?.[k] ?? x?.[k[0].toUpperCase() + k.slice(1)];
    function format(k, v, ctx = display.operationContext(module), row = {}) {
        return display.format(k, v, ctx, row);
    }
    function render(obj, parent, depth = 0, inherited = display.operationContext(module), group = '') {
        if (!obj || depth > 5)
            return;
        if (Array.isArray(obj)) {
            if (!obj.length) {
                parent.append(el('p', 'Chưa có dữ liệu.', 'text-muted'));
                return;
            }
            const grid = el('div', undefined, 'v8-card-grid');
            for (const row of obj) {
                const box = el('article', undefined, 'v8-record');
                if (typeof row === 'object')
                    render(row, box, depth + 1, inherited, group);
                else
                    box.textContent = display.format(group, row, inherited);
                grid.append(box);
            }
            parent.append(grid);
            return;
        }
        if (typeof obj !== 'object') {
            parent.append(el('p', display.format(group, obj, inherited)));
            return;
        }
        const ctx = display.contextFor(obj, inherited, group);
        const dl = el('dl', undefined, 'v8-data');
        parent.append(dl);
        for (const [key, val] of Object.entries(obj)) {
            let k = key[0].toLowerCase() + key.slice(1);
            if (skip(k) || !display.label(k))
                continue;
            if (val && typeof val === 'object') {
                const sec = el('section', undefined, 'v8-nested');
                sec.append(el('h4', display.label(k)));
                render(val, sec, depth + 1, ctx, k);
                parent.append(sec);
            }
            else {
                const field = el('dd', ['note', 'reason', 'changeNote'].includes(k) && /history|snapshot|events/i.test(group)
                    ? display.systemText(val)
                    : format(k, val, ctx, obj));
                if (/^(rating|ratingAverage|averageRating)$/i.test(k))
                    field.dataset.rating = val ?? '';
                if (/^(status|state)$/i.test(k))
                    field.classList.add('detail-status');
                if (moneyKeys.test(k) && typeof val === 'number')
                    field.classList.add('fw-bold');
                dl.append(el('dt', display.label(k)), field);
            }
        }
        if (!dl.children.length)
            dl.remove();
    }
    function button(parent, text, fn, cls = 'btn btn-fixnear') {
        const b = el('button', text, cls);
        b.type = 'button';
        b.onclick = async () => {
            b.disabled = true;
            try {
                await fn();
            }
            catch (e) {
                msg(e.message, true);
            }
            finally {
                b.disabled = false;
            }
        };
        parent.append(b);
        return b;
    }
    function addField(parent, name, title, type = 'text', options = [], value = '', required = true) {
        const wrap = el('div', undefined, type === 'textarea' ? 'col-12' : 'col-md-6'), lab = el('label', title, 'form-label');
        let input = el(type === 'select' ? 'select' : type === 'textarea' ? 'textarea' : 'input', undefined, type === 'select' ? 'form-select' : 'form-control');
        input.name = name;
        input.required = required;
        if (type === 'select') {
            input.add(new Option('Chọn…', ''));
            for (const [v, t] of options)
                input.add(new Option(t, v));
        }
        else if (type === 'textarea')
            input.rows = 5;
        else {
            input.type = type;
            if (type === 'number') {
                input.step = 'any';
                input.min = '0';
            }
            if (type === 'file')
                input.accept = 'image/png,image/jpeg';
        }
        if (value !== null && value !== undefined)
            input.value = value;
        lab.className = 'form-label d-block';
        lab.append(input);
        wrap.append(lab);
        parent.append(wrap);
        return input;
    }
    const f = (name, title, type = 'text', options = [], value = '', required = true) => [name, title, type, options, value, required];
    function form(parent, title, fields, submit) {
        const d = el('details', undefined, 'v8-action');
        d.append(el('summary', title));
        const fm = el('form', undefined, 'row g-3');
        for (const a of fields)
            addField(fm, ...a);
        const col = el('div', undefined, 'col-12');
        const b = el('button', title, 'btn btn-fixnear');
        b.type = 'submit';
        col.append(b);
        fm.append(col);
        d.append(fm);
        parent.append(d);
        fm.onsubmit = async (e) => {
            e.preventDefault();
            if (b.disabled || !await window.fixnearConfirm('Xác nhận: ' + title + '?')) return;
            b.disabled = true;
            try {
                await submit(new FormData(fm), fm);
                msg('Đã thực hiện thành công.');
                if (current?.reload)
                    await current.reload();
                else
                    await load();
            }
            catch (e) {
                msg(e.message, true);
            }
            finally {
                b.disabled = false;
            }
        };
        return d;
    }
    const txt = (fd, k) => String(fd.get(k) || '').trim(), num = (fd, k) => Number(fd.get(k)), opt = (fd, k) => txt(fd, k) ? num(fd, k) : null;
    function showDetail(title, data, reload) { current = { reload }; $('v8List').hidden = true; $('v8Filters').hidden = true; $('v8Detail').hidden = false; $('v8DetailTitle').textContent = title; window.fixnearBreadcrumbDetail?.(title, location.href, () => $('v8Back').click()); detail.replaceChildren(); actions.replaceChildren(); render(data, detail); }
    function link(parent, text, url) { const a = el('a', text, 'btn btn-secondary-fixnear me-2 mb-2'); a.href = root + url; parent.append(a); }
    const shopOptions = async () => (await lookup('shopId')).map(r => [r.value, r.name]);
    const techOptions = async (shop) => (await lookup('technicianId', shop)).map(r => [r.value, r.name]);
    function values() { return new FormData(filters); }
    function qs(extra = {}) {
        const p = new URLSearchParams();
        for (const [k, v] of values())
            if (v)
                p.set(k, module === 'activity' && ['from', 'to'].includes(k) ? v + 'T00:00:00+07:00' : v);
        for (const [k, v] of Object.entries(extra))
            if (v !== undefined && v !== null)
                p.set(k, v);
        return p.toString();
    }
    // Trang quản lý: chỉ hiển thị cột cần thiết; nội dung đầy đủ nằm ở chi tiết.
    function cardList(items, titleFn, open) {
        rows.replaceChildren();
        if (!items.length) {
            rows.append(el('p', 'Không có bản ghi phù hợp.', 'text-muted'));
            return;
        }
        const wrap = el('div', undefined, 'table-responsive');
        const table = el('table', undefined, 'table management-table align-middle');
        const head = el('thead'), headings = el('tr');
        const perModule = {
            'admin-users': ['email', 'phone', 'roleType', 'status', 'createdAt'],
            'admin-technicians': ['email', 'experienceYears', 'isVerified', 'accountStatus', 'technicianStatus'],
            catalog: ['code', 'price', 'unit', 'isActive'],
            activity: ['statusCode', 'createdAt'],
            audit: ['action', 'createdAt'],
            settlements: ['shopName', 'platformFee', 'settled', 'paidAt']
        };
        const candidates = perModule[module] || ['shopName', 'status', 'state', 'isActive', 'createdAt', 'updatedAt', 'totalAmount', 'amount'];
        const columns = candidates.filter(key => display.label(key) && items.some(row => row[key] !== undefined)).slice(0, 5);
        headings.append(el('th', 'Nội dung'));
        for (const key of columns) headings.append(el('th', display.label(key)));
        if (open) headings.append(el('th', 'Thao tác'));
        head.append(headings); table.append(head);
        const body = el('tbody');
        for (const row of items) {
            const tr = el('tr');
            tr.append(el('td', titleFn(row) || 'Bản ghi', 'fw-semibold'));
            const ctx = display.contextFor(row, display.operationContext(module), '');
            for (const key of columns) {
                const cell = el('td', key === 'isVerified' ? (row[key] ? 'Đã xác minh' : 'Chưa xác minh') : display.format(key, row[key], ctx, row));
                if (['status', 'state', 'isActive'].includes(key)) cell.classList.add('fw-medium');
                tr.append(cell);
            }
            if (open) {
                const cell = el('td');
                const directory = { 'admin-users': ['users', 'userId'], 'admin-technicians': ['technicians', 'technicianId'] }[module];
                if (role === 4 && directory) {
                    const a = el('a', 'Xem chi tiết', 'btn btn-sm btn-fixnear');
                    a.href = root + 'Admin/Directory/Detail?' + new URLSearchParams({ section: directory[0], id: row[directory[1]] });
                    cell.append(a);
                } else {
                    button(cell, 'Xem chi tiết', () => open(row), 'btn btn-sm btn-fixnear');
                }
                tr.append(cell);
            }
            body.append(tr);
        }
        table.append(body); wrap.append(table); rows.append(wrap);
    }
    function pager(data, count) { $('v8Pager').hidden = false; $('v8Prev').disabled = page <= 1; $('v8Next').disabled = data?.total !== undefined ? page * (data.pageSize || 20) >= data.total : count < 30; $('v8Page').textContent = 'Trang ' + page + (data?.total !== undefined ? ' · ' + data.total + ' bản ghi' : ''); }
    function filter(name, title, options, value = '') { addField(filters, name, title, 'select', options, value, false); }
    function dateFilter() { const day = new Date(Date.now() + 7 * 3600000).toISOString().slice(0, 10); const end = new Date(Date.now() + 8 * 86400000).toISOString().slice(0, 10); addField(filters, 'from', 'Từ ngày', 'date', [], day); addField(filters, 'to', 'Đến trước ngày', 'date', [], end); }
    const cfg = { complaints: ['api/complaints', 'id', 'complaint', r => r.subject], warranties: ['api/warranties', 'warrantyId', 'warranty', r => r.warrantyCode || 'Phiếu bảo hành'], 'warranty-requests': ['api/warranty-requests', 'warrantyRequestId', 'request', r => r.warrantyCode || 'Yêu cầu bảo hành'], proposals: ['api/catalog-proposals', 'id', 'proposal', r => r.name], 'admin-technicians': ['api/admin/technicians', 'technicianId', null, r => r.fullName], 'admin-users': ['api/admin/users', 'userId', null, r => r.fullName], activity: ['api/admin/activity-logs', 'id', null, r => 'Hoạt động hệ thống'], audit: ['api/admin/catalog/audit/logs', 'id', null, r => 'Nhật ký quản trị'], devices: ['api/push/devices', 'id', null, r => 'Thiết bị ' + display.format('platform', r.platform)], settlements: ['api/fees/settlements', 'invoiceId', null, r => r.invoiceNumber] };
    async function openRecord(r) {
        const c = cfg[module], id = r[c[1]], path = c[0] + '/' + id;
        let d = ['settlements', 'devices', 'activity', 'audit', 'admin-users'].includes(module) ? r : await api(path);
        const item = c[2] ? d[c[2]] : d;
        showDetail(c[3](item) || 'Chi tiết', d, () => openRecord(r));
        if (item?.repairRequestId)
            link(actions, 'Xem yêu cầu sửa chữa', 'Records/Detail/' + item.repairRequestId);
        if (module === 'complaints' && item.isOpen) {
            form(actions, 'Gửi phản hồi', [f('note', 'Nội dung phản hồi', 'textarea')], fd => api(path + '/reply', 'POST', { note: txt(fd, 'note') }));
            if (role === 4)
                form(actions, 'Xử lý khiếu nại', [f('state', 'Quyết định', 'select', [[2, 'Đang xử lý'], [3, 'Giải quyết'], [4, 'Từ chối']]), f('note', 'Nội dung xử lý', 'textarea')], fd => api(path + '/resolve', 'POST', { state: num(fd, 'state'), note: txt(fd, 'note') }));
        }
        if (module === 'warranties' && role === 1 && item.isActive)
            form(actions, 'Gửi yêu cầu bảo hành', [f('issueDescription', 'Mô tả sự cố (ít nhất 10 ký tự)', 'textarea')], async (fd) => {
                if (txt(fd, 'issueDescription').length < 10)
                    throw Error('Mô tả cần ít nhất 10 ký tự.');
                await api(path + '/requests', 'POST', { issueDescription: txt(fd, 'issueDescription') });
            });
        if (module === 'warranties' && d.requests?.length)
            for (const w of d.requests)
                link(actions, 'Xem yêu cầu bảo hành', 'V8/Index/warranty-requests?recordId=' + w.warrantyRequestId);
        if (module === 'warranty-requests') {
            const s = item.status;
            const note = f('note', 'Ghi chú / kết quả', 'textarea');
            if (role === 2 && [1, 2, 3].includes(s))
                form(actions, 'Phân công / đổi kỹ thuật viên', [f('technicianId', 'Kỹ thuật viên', 'select', await techOptions(item.shopId)), note], fd => api(path + '/assign', 'POST', { note: txt(fd, 'note'), technicianId: num(fd, 'technicianId') }));
            for (const [r, ss, op, title] of [[3, [2], 'start', 'Bắt đầu bảo hành'], [3, [3], 'complete', 'Báo cáo hoàn thành'], [2, [4], 'resolve', 'Nghiệm thu và kết thúc'], [2, [1, 2], 'reject', 'Từ chối yêu cầu'], [1, [1], 'cancel', 'Hủy yêu cầu']])
                if (role === r && ss.includes(s))
                    form(actions, title, [note], fd => api(path + '/' + op, 'POST', { note: txt(fd, 'note') }));
        }
        if (module === 'proposals') {
            if (role === 2 && [1, 2].includes(item.state))
                button(actions, 'Hủy đề xuất', async () => {
                    if (await window.fixnearConfirm('Hủy đề xuất này?')) {
                        await api(path + '/cancel', 'POST');
                        await openRecord(r);
                    }
                }, 'btn btn-outline-danger');
            if (role === 2 && item.state === 2)
                await proposalForm(actions, 'Bổ sung và gửi lại', item, fd => api(path, 'PUT', proposalBody(fd)));
            if (role === 4 && [1, 2].includes(item.state)) {
                const k = ['', 'services', 'items', 'parts'][item.kind];
                let opts = [];
                try {
                    let records = await api('api/admin/catalog/' + k);
                    opts = arr(records).filter(x => x.isActive).map(x => [x.id, x.name]);
                }
                catch { }
                form(actions, 'Xét duyệt đề xuất', [f('state', 'Kết quả', 'select', [[2, 'Yêu cầu bổ sung'], [3, 'Phê duyệt'], [4, 'Từ chối']]), f('existingCatalogId', 'Liên kết mục đã có (để trống để tạo mới khi duyệt)', 'select', opts, '', false), f('note', 'Ghi chú', 'textarea')], fd => api(path + '/review', 'POST', { state: num(fd, 'state'), note: txt(fd, 'note'), existingCatalogId: opt(fd, 'existingCatalogId') }));
            }
        }
        if (module === 'settlements' && role === 4 && !r.settlement)
            form(actions, 'Xác nhận đã thực nhận phí', [f('reference', 'Mã tham chiếu giao dịch')], fd => api(path + '/confirm', 'POST', { reference: txt(fd, 'reference') }));
        if (module === 'devices')
            button(actions, 'Hủy đăng ký thiết bị', async () => {
                if (await window.fixnearConfirm('Ngừng nhận thông báo trên thiết bị này?')) {
                    await api(path, 'DELETE');
                    await load();
                }
            }, 'btn btn-outline-danger');
    }
    function proposalBody(fd) { let kind = num(fd, 'kind'); return { kind, categoryId: kind === 1 ? opt(fd, 'categoryId') : null, name: txt(fd, 'name'), code: txt(fd, 'code') || null, unit: txt(fd, 'unit') || null, description: txt(fd, 'description'), suggestedPrice: num(fd, 'suggestedPrice') }; }
    async function proposalForm(parent, title, item, submit) { let cats = (await lookup('categoryId')).map(r => [r.value, r.name]); const d = form(parent, title, [f('kind', 'Loại đề xuất', 'select', choices(['Dịch vụ', 'Hạng mục', 'Linh kiện']), item?.kind || 1), f('categoryId', 'Nhóm dịch vụ', 'select', cats, item?.categoryId, false), f('name', 'Tên', 'text', [], item?.name), f('code', 'Mã danh mục (hạng mục/linh kiện)', 'text', [], item?.code, false), f('unit', 'Đơn vị', 'text', [], item?.unit, false), f('description', 'Mô tả', 'textarea', [], item?.description), f('suggestedPrice', 'Giá đề xuất', 'number', [], item?.suggestedPrice || 0)], submit); const fm = d.querySelector('form'), sync = () => { let service = fm.elements.kind.value === '1'; fm.elements.categoryId.disabled = !service; fm.elements.categoryId.required = service; fm.elements.code.required = !service; }; fm.elements.kind.onchange = sync; sync(); return d; }
    // Chọn yêu cầu theo tên, không yêu cầu khách hàng nhập mã hệ thống.
    async function createComplaint() {
        const opts = (await lookup('repairRequestId')).map(r => [r.value, r.name]);
        showDetail('Tạo khiếu nại', {}, null);
        form(actions, 'Gửi khiếu nại', [
            f('repairRequestId', 'Yêu cầu sửa chữa', 'select', opts, initialRequest || ''),
            f('subject', 'Tiêu đề'),
            f('description', 'Nội dung khiếu nại', 'textarea')
        ], async fd => {
            await api('api/complaints', 'POST', {
                repairRequestId: num(fd, 'repairRequestId'),
                subject: txt(fd, 'subject'),
                description: txt(fd, 'description')
            });
        }).open = true;
    }
    async function createProposal() {
        const shop = Number(values().get('shopId')) || queryShop;
        if (!shop)
            throw Error('Chọn cửa hàng trước.');
        showDetail('Đề xuất bổ sung danh mục', {}, null);
        (await proposalForm(actions, 'Gửi đề xuất', null, fd => api('api/catalog-proposals/shops/' + shop, 'POST', proposalBody(fd)))).open = true;
    }
    async function openPolicy(r) {
        const shop = num(values(), 'shopId'), kind = num(values(), 'kind');
        showDetail(r.name, r, () => load());
        if (role === 2 && r.isActive)
            form(actions, 'Cập nhật chính sách', [f('days', 'Thời hạn (ngày)', 'number', [], r.warrantyDays), f('terms', 'Điều khoản', 'textarea', [], r.warrantyTerms, false)], fd => api('api/shops/' + shop + '/warranty-policies/' + kind + '/' + r.catalogId, 'PUT', { days: num(fd, 'days'), terms: txt(fd, 'terms') || null })).open = true;
    }
    async function catalogForm(r) {
        const kind = values().get('kind') || 'categories', cats = (await lookup('categoryId')).map(r => [r.value, r.name]);
        showDetail(r ? 'Chỉnh sửa ' + r.name : 'Thêm mục danh mục', r || {}, null);
        let fields = [f('name', 'Tên', 'text', [], r?.name), f('description', 'Mô tả', 'textarea', [], r?.description, false), f('isActive', 'Trạng thái', 'select', [['true', 'Hoạt động'], ['false', 'Ngừng hoạt động']], String(r?.isActive ?? true))];
        if (kind === 'services')
            fields.push(f('categoryId', 'Nhóm dịch vụ', 'select', cats, r?.categoryId));
        if (['items', 'parts'].includes(kind))
            fields.push(f('code', 'Mã danh mục', 'text', [], r?.code), f('unit', 'Đơn vị', 'text', [], r?.unit, false), f('price', 'Giá tham khảo', 'number', [], r?.price || 0));
        form(actions, r ? 'Lưu thay đổi' : 'Tạo mục', fields, fd => api('api/admin/catalog/' + kind + (r ? '/' + r.id : ''), r ? 'PUT' : 'POST', { name: txt(fd, 'name'), description: txt(fd, 'description') || null, isActive: txt(fd, 'isActive') === 'true', categoryId: opt(fd, 'categoryId'), code: txt(fd, 'code') || null, unit: txt(fd, 'unit') || null, price: num(fd, 'price') })).open = true;
    }
    function dateQuery() {
        const fd = values(), p = new URLSearchParams({ from: txt(fd, 'from') + 'T00:00:00+07:00', to: txt(fd, 'to') + 'T00:00:00+07:00' });
        if (fd.get('shopId'))
            p.set('shopId', fd.get('shopId'));
        return p;
    }
    function revenueRange(period) {
        const day = new Date(Date.now() + 7 * 3600000);
        const y = day.getUTCFullYear(), m = day.getUTCMonth(), d = day.getUTCDate();
        const iso = dt => dt.toISOString().slice(0, 10);
        const today = new Date(Date.UTC(y, m, d));
        if (period === 'year') return [iso(new Date(Date.UTC(y, 0, 1))), iso(new Date(Date.UTC(y + 1, 0, 1)))];
        if (period === 'week') {
            const start = new Date(+today - ((today.getUTCDay() + 6) % 7) * 86400000);
            return [iso(start), iso(new Date(+start + 7 * 86400000))];
        }
        if (period === 'day') return [iso(today), iso(new Date(+today + 86400000))];
        return [iso(new Date(Date.UTC(y, m, 1))), iso(new Date(Date.UTC(y, m + 1, 1)))];
    }
    function revenueChart(data, from, to, parent) {
        const days = Math.round((Date.parse(to) - Date.parse(from)) / 86400000);
        const sums = new Map();
        for (const r of data.daily || []) {
            const key = String(r.date).slice(0, 10);
            sums.set(key, (sums.get(key) || 0) + Number(r.received || 0));
        }
        const buckets = new Map();
        const mode = days > 62 ? 'month' : days > 14 ? 'week' : 'day';
        for (let i = 0; i < days; i++) {
            const key = new Date(Date.parse(from) + i * 86400000).toISOString().slice(0, 10);
            const bucket = mode === 'month' ? key.slice(0, 7) : mode === 'week' ? String(Math.floor(i / 7)) : key;
            if (!buckets.has(bucket)) buckets.set(bucket, { first: key, last: key, amount: 0 });
            const b = buckets.get(bucket); b.last = key; b.amount += sums.get(key) || 0;
        }
        const panel = el('section', undefined, 'fn-revenue-report');
        panel.append(el('h3', 'Doanh thu thực nhận', 'h5'), el('strong', format('received', data.received), 'fn-report-total'));
        const chart = el('div', undefined, 'fn-report-chart');
        const max = Math.max(1, ...Array.from(buckets.values(), b => b.amount));
        const short = k => k.slice(8, 10) + '/' + k.slice(5, 7);
        for (const b of buckets.values()) {
            const label = mode === 'month' ? b.first.slice(5, 7) + '/' + b.first.slice(0, 4) : mode === 'week' ? short(b.first) + '–' + short(b.last) : short(b.first);
            const col = el('div', undefined, 'fn-report-column');
            const track = el('div', undefined, 'fn-report-track'), bar = el('span');
            bar.style.height = (b.amount / max * 100) + '%';
            track.append(bar); col.title = label + ': ' + format('received', b.amount);
            col.append(el('small', format('received', b.amount), 'fn-report-value'), track, el('small', label)); chart.append(col);
        }
        panel.append(chart); parent.append(panel);
    }
    function revenueTable(parent, title, data, daily = false) {
        parent.append(el('h3', title, 'h5 mt-4'));
        if (!data?.length) { parent.append(el('p', 'Chưa có giao dịch trong kỳ này.')); return; }
        const wrap = el('div', undefined, 'table-responsive');
        const table = el('table', undefined, 'table management-table align-middle');
        const head = el('thead'), tr = el('tr');
        for (const label of [...(daily ? ['Ngày'] : []), 'Cửa hàng', 'Thực nhận', 'Phí nền tảng', 'Số giao dịch']) tr.append(el('th', label));
        head.append(tr); table.append(head);
        const body = el('tbody');
        for (const r of data) {
            const row = el('tr');
            if (daily) { const day = String(r.date).slice(0, 10).split('-').reverse().join('/'); row.append(el('td', day)); }
            row.append(el('td', r.shopName), el('td', format('received', r.received)), el('td', format('platformFees', r.platformFees)), el('td', String(daily ? r.payments : r.paymentCount)));
            body.append(row);
        }
        table.append(body); wrap.append(table); parent.append(wrap);
    }
    async function load() {
        current = null;
        selectedId = 0;
        $('v8List').hidden = false;
        $('v8Filters').hidden = !(filters.querySelector('input,select') || buttons.children.length > 1);
        $('v8Detail').hidden = true;
        $('v8Pager').hidden = true;
        rows.replaceChildren();
        if (cfg[module]) {
            const c = cfg[module];
            const data = await api(c[0] + '?' + qs({ page }));
            const a = arr(data);
            cardList(a, c[3], openRecord);
            if (module !== 'devices')
                pager(data, a.length);
            return;
        }
        if (module === 'policies') {
            const shop = num(values(), 'shopId');
            if (!shop) {
                rows.append(el('p', 'Chọn cửa hàng.'));
                return;
            }
            const d = await api('api/shops/' + shop + '/warranty-policies?' + qs({ page }));
            cardList(d.items, r => r.name, openPolicy);
            pager(d, d.items.length);
            return;
        }
        if (module === 'catalog') {
            const d = await api('api/admin/catalog/' + (values().get('kind') || 'categories') + '?' + qs({ page }));
            cardList(d, r => r.name, catalogForm);
            pager(d, d.length);
            return;
        }
        if (module === 'travel' || module === 'platform') {
            const shop = num(values(), 'shopId');
            if (module === 'travel' && !shop) {
                rows.append(el('p', 'Chọn cửa hàng.'));
                return;
            }
            const path = module === 'travel' ? 'api/fees/shops/' + shop : 'api/fees/platform', d = await api(path);
            showDetail(module === 'travel' ? 'Mức phí di chuyển' : 'Mức phí sử dụng nền tảng', d, null);
            if (role === 2 || module === 'platform')
                form(actions, 'Điều chỉnh mức phí', [f('amount', 'Mức phí (đồng)', 'number', [], d.travelFee ?? d.amount)], fd => api(path, 'PUT', { amount: num(fd, 'amount') })).open = true;
            return;
        }
        if (module === 'revenue') {
            const d = await api('api/revenue?' + dateQuery());
            $('v8ListTitle').textContent = 'Kết quả thống kê';
            revenueChart(d, txt(values(), 'from'), txt(values(), 'to'), rows);
            rows.append(el('p', 'Doanh thu thực nhận, không phải lợi nhuận.', 'text-muted mt-3'));
            const grid = el('div', undefined, 'v8-card-grid');
            for (const k of ['received', 'travelFees', 'platformFees', 'shopAmountAfterPlatformFee', 'paymentCount']) {
                const box = el('div', display.label(k), 'v8-stat');
                box.append(el('strong', format(k, d[k])));
                grid.append(box);
            }
            rows.append(grid);
            revenueTable(rows, "Doanh thu theo cửa hàng", d.shops);
            revenueTable(rows, "Chi tiết theo ngày", d.daily, true);
            return;
        }
        if (module === 'shifts') {
            const shop = num(values(), 'shopId');
            if (role === 2 && !shop) {
                rows.append(el('p', 'Chọn cửa hàng.'));
                return;
            }
            const d = await api('api/work-shifts?' + dateQuery());
            const techs = role === 2 ? await techOptions(shop) : [];
            const names = new Map(techs.map(([i, n]) => [i, n]));
            const requestedTech = Number(new URLSearchParams(location.search).get('technicianId'));
            const selectedTech = role === 2 && techs.some(([id]) => Number(id) === requestedTech) ? requestedTech : null;
            const a = d.shifts.filter(s => !selectedTech || Number(s.technicianId) === selectedTech).map(s => ({ ...s, technicianName: names.get(s.technicianId) || 'Kỹ thuật viên' }));
            cardList(a, r => r.technicianName, async (r) => {
                showDetail('Chi tiết ca làm việc', r, null);
                if (role === 2)
                    button(actions, 'Hủy ca làm việc', async () => {
                        if (await window.fixnearConfirm('Xác nhận hủy ca?')) {
                            await api('api/work-shifts/shops/' + shop + '/' + r.id, 'DELETE');
                            await load();
                        }
                    }, 'btn btn-outline-danger');
            });
            rows.append(el('h3', 'Lịch hẹn trong khoảng thời gian', 'h5 mt-4'));
            render(d.appointments, rows);
            if (role === 2)
                form(rows, 'Tạo ca làm việc', [f('technicianId', 'Kỹ thuật viên', 'select', techs, selectedTech || ''), f('start', 'Bắt đầu (giờ Việt Nam)', 'datetime-local'), f('end', 'Kết thúc (giờ Việt Nam)', 'datetime-local')], fd => api('api/work-shifts/shops/' + shop, 'POST', { technicianId: num(fd, 'technicianId'), start: txt(fd, 'start') + ':00+07:00', end: txt(fd, 'end') + ':00+07:00' }));
            return;
        }
        if (module === 'admin-dashboard') {
            const d = await api('api/admin/dashboard');
            const grid = el('div', undefined, 'v8-card-grid');
            for (const [k, v] of Object.entries(d)) {
                if (typeof v === 'number' && !skip(k) && display.label(k)) {
                    const b = el('div', display.label(k), 'v8-stat');
                    b.append(el('strong', display.format(k, v)));
                    grid.append(b);
                }
            }
            rows.append(grid);
            render(d, rows);
            return;
        }
        if (module === 'media') {
            const shop = num(values(), 'shopId');
            if (!shop) {
                rows.append(el('p', 'Chọn cửa hàng.'));
                return;
            }
            const path = 'api/shops/' + shop, d = await api(path + '/media');
            function image(url, caption, remove) {
                const card = el('article', undefined, 'v8-record');
                if (typeof url === 'string' && url.startsWith('/api/shops/media/')) {
                    const img = el('img', undefined, 'v8-media');
                    img.alt = caption;
                    card.append(img);
                    fetch(root + url.slice(1), { headers: { 'X-FixNear-CSRF': csrf } }).then(r => {
                        if (!r.ok)
                            throw Error();
                        return r.blob();
                    }).then(b => { img.src = URL.createObjectURL(b); }).catch(() => { img.alt = 'Không thể tải ảnh'; });
                }
                card.append(el('p', caption));
                button(card, 'Xóa ảnh', async () => {
                    if (await window.fixnearConfirm('Xóa hình ảnh này?')) {
                        await api(remove, 'DELETE');
                        await load();
                    }
                }, 'btn btn-outline-danger');
                rows.append(card);
            }
            if (d.logoUrl)
                image(d.logoUrl, 'Logo cửa hàng', path + '/logo');
            for (const r of d.images || [])
                image(r.imageUrl, r.caption || 'Ảnh cửa hàng', path + '/images/' + r.shopImageId);
            form(rows, 'Tải logo', [f('file', 'Ảnh logo', 'file')], fd => api(path + '/logo', 'POST', fd));
            form(rows, 'Thêm ảnh cửa hàng', [f('file', 'Tệp ảnh', 'file'), f('caption', 'Chú thích', 'text', [], '', false)], fd => api(path + '/images', 'POST', fd));
            return;
        }
    }
    async function quotePage(id) {
        if (!id) throw Error('Mở báo giá từ danh sách trước.');
        const quoteDisplay = window.FixNearQuoteDisplay;
        const presentation = await api('Records/QuotePresentation/' + id);
        if (module === 'quote-versions') {
            const d = await api('api/quotes/' + id + '/versions?page=' + page);
            const items = d.items || [];
            $('v8ListTitle').textContent = 'Các phiên bản đã lưu';
            rows.replaceChildren();
            if (!items.length) rows.append(el('p', 'Chưa có phiên bản báo giá.', 'text-muted'));
            else {
                const wrap = el('div', undefined, 'table-responsive');
                const table = el('table', undefined, 'table records-table align-middle');
                const head = el('thead'), headings = el('tr');
                for (const label of ['Phiên bản', 'Ngày lưu', 'Trạng thái', 'Tổng tiền', 'Thao tác']) headings.append(el('th', label));
                head.append(headings); table.append(head);
                const body = el('tbody');
                for (const version of items) {
                    const tr = el('tr'), snapshot = version.snapshot || {};
                    const action = el('td');
                    button(action, 'Xem chi tiết', async () => {
                        showDetail('Phiên bản ' + version.versionNo, null, null);
                        quoteDisplay.render(detail, snapshot, presentation, {historical: true, version});
                        link(actions, 'Về chi tiết báo giá', 'Records/QuoteDetail/' + id);
                    }, 'btn btn-sm btn-fixnear');
                    tr.append(el('td', 'Phiên bản ' + version.versionNo, 'fw-semibold'), el('td', display.dateTime(version.createdAt)),
                        el('td', quoteDisplay.status(snapshot.status)), el('td', quoteDisplay.money(quoteDisplay.totals(snapshot).total)), action);
                    body.append(tr);
                }
                table.append(body); wrap.append(table); rows.append(wrap);
            }
            pager(d, items.length);
            return;
        }
        const response = await api('api/quotes/' + id), q = response.data || response;
        if (q.status !== 1) throw Error('Chỉ được chỉnh sửa báo giá nháp.');
        showDetail(q.quoteNumber, null, null);
        quoteDisplay.render(detail, q, presentation);
        const panel = el('section', undefined, 'fixnear-card');
        panel.append(el('h3', 'Chỉnh sửa các hạng mục', 'h5 mb-3'));
        const fm = el('form', undefined, 'row g-3');
        const fields = [];
        for (const line of q.details) {
            const info = quoteDisplay.lineDisplay(line, presentation, true, false);
            const col = el('div', undefined, 'col-12');
            const card = el('div', undefined, 'v8-record');
            card.append(el('small', info.type, 'text-fixnear-brown'), el('h3', info.name));
            if (info.description) card.append(el('p', info.description, 'small mb-2'));
            card.append(el('p', 'Bảo hành dự kiến: ' + info.warranty.label, 'small mb-2 text-fixnear-brown'));
            const grid = el('div', undefined, 'row g-2');
            const qty = addField(grid, 'quantity', 'Số lượng', 'number', [], line.quantity);
            qty.min = '0.01'; qty.step = '0.01';
            if (line.itemType === 1) { qty.value = '1'; qty.readOnly = true; }
            const price = addField(grid, 'unitPrice', 'Đơn giá (đ)', 'number', [], line.unitPrice);
            price.step = '0.01';
            card.append(grid); col.append(card); fm.append(col);
            fields.push({ line, qty, price });
        }
        const originalExpiry = quoteDisplay.toLocalInput(q.validUntil);
        const expiry = addField(fm, 'validUntil', 'Hiệu lực đến (giờ Việt Nam, tùy chọn)', 'datetime-local', [], originalExpiry, false);
        const reason = addField(fm, 'reason', 'Lý do chỉnh sửa', 'textarea');
        reason.maxLength = 350;
        const buttonRow = el('div', undefined, 'col-12 d-flex justify-content-end gap-2');
        const b = el('button', 'Lưu phiên bản mới', 'btn btn-fixnear');
        b.type = 'submit'; buttonRow.append(b); fm.append(buttonRow);
        panel.append(fm); actions.append(panel);
        fm.onsubmit = async (e) => {
            e.preventDefault();
            if (b.disabled || !await window.fixnearConfirm('Bạn có muốn lưu phiên bản báo giá mới?')) return;
            b.disabled = true;
            try {
                const validUntil = expiry.value === originalExpiry && q.validUntil
                    ? (/(?:Z|[+-]\d{2}:?\d{2})$/i.test(q.validUntil) ? q.validUntil : q.validUntil + 'Z')
                    : quoteDisplay.toUtc(expiry.value);
                if (validUntil && new Date(validUntil) <= new Date()) throw Error('Hiệu lực báo giá phải ở thời điểm trong tương lai.');
                await api('api/quotes/' + id, 'PUT', { expectedUpdatedAt: q.updatedAt, validUntil, reason: reason.value.trim(), details: fields.map(({ line, qty, price }) => ({ itemType: line.itemType, serviceRefId: line.serviceRefId, repairItemRefId: line.repairItemRefId, repairPartRefId: line.repairPartRefId, description: line.description, quantity: Number(qty.value), unitPrice: Number(price.value) })) });
                location.href = root + 'Records/QuoteDetail/' + id;
            }
            catch (e) {
                msg(e.message, true);
                b.disabled = false;
            }
        };
    }
    async function refresh() {
        window.fixnearBreadcrumbReset?.();
        if (module.startsWith('quote-')) {
            $('v8Detail').hidden = true;
            $('v8List').hidden = false;
            await quotePage(Number(app.dataset.record));
        }
        else
            await load();
    }
    $('v8Back').onclick = () => {
        if (module === 'quote-edit') {
            location.href = root + 'Records/QuoteDetail/' + app.dataset.record;
            return;
        }
        refresh().catch(e => msg(e.message, true));
    };
    $('v8Prev').onclick = () => {
        if (page > 1) {
            page--;
            refresh().catch(e => msg(e.message, true));
        }
    };
    $('v8Next').onclick = () => { page++; refresh().catch(e => msg(e.message, true)); };
    filters.onsubmit = e => { e.preventDefault(); page = 1; refresh().catch(e => msg(e.message, true)); };
    (async () => {
        if (['policies', 'travel', 'media', 'shifts', 'revenue', 'settlements', 'proposals'].includes(module) && role !== 3)
            filter('shopId', 'Cửa hàng', await shopOptions(), queryShop || '');
        if (states[module])
            filter(module === 'warranty-requests' ? 'status' : 'state', 'Trạng thái', choices(states[module].slice(1)));
        if (module === 'catalog')
            filter('kind', 'Loại danh mục', [['categories', 'Nhóm dịch vụ'], ['services', 'Dịch vụ'], ['items', 'Hạng mục'], ['parts', 'Linh kiện']], 'categories');
        if (module === 'policies')
            filter('kind', 'Loại chính sách', choices(['Dịch vụ', 'Hạng mục', 'Linh kiện']), 1);
        if (module === 'settlements')
            filter('settled', 'Đối soát', [['true', 'Đã đối soát'], ['false', 'Chưa đối soát']]);
        if (['shifts', 'revenue'].includes(module)) dateFilter();
        if (module === 'revenue') {
            const period = addField(filters, 'period', 'Khoảng thời gian', 'select', [['day','Hôm nay'],['week','Tuần này'],['month','Tháng này'],['year','Năm nay'],['custom','Tùy chọn']], 'month', false);
            const setRange = () => {
                if (period.value === 'custom' || !period.value) return;
                const [from, to] = revenueRange(period.value);
                filters.elements.from.value = from; filters.elements.to.value = to;
            };
            setRange();
            period.onchange = setRange;
            filters.elements.from.onchange = filters.elements.to.onchange = () => { period.value = 'custom'; };
            // Quản lý thuê cần chọn cửa hàng được phân công; API không trả tổng chuỗi cho quản lý.
            if (role === 2 && app.dataset.partner !== 'true' && !filters.elements.shopId.value && filters.elements.shopId.options.length > 1)
                filters.elements.shopId.selectedIndex = 1;
        }
        if (['catalog', 'admin-technicians', 'admin-users'].includes(module))
            addField(filters, 'keyword', 'Từ khóa', 'text', [], '', false);
        if (module === 'admin-users') {
            const params = new URLSearchParams(location.search);
            filter('roleType', 'Vai trò', [[1, 'Khách hàng'], [2, 'Đối tác / Quản lý'], [3, 'Kỹ thuật viên'], [4, 'Quản trị viên']], params.get('roleType') || '');
            filter('isPartner', 'Loại tài khoản đối tác', [['true', 'Đối tác'], ['false', 'Quản lý']], params.get('isPartner') || '');
            filter('status', 'Trạng thái', display.choices('status', 'user'));
        }
        if (['admin-technicians'].includes(module))
            filter('isVerified', 'Xác minh', [['true', 'Đã xác minh'], ['false', 'Chưa xác minh']]);
        if (module === 'activity') {
            dateFilter();
            // API nhận tên thao tác kỹ thuật; chỉ dùng làm từ khóa tra cứu.
            addField(filters, 'operation', 'Từ khóa thao tác', 'text', [], '', false);
        }
        if (module === 'proposals' && role === 4 && new URLSearchParams(location.search).get('state') === '1') filters.elements.state.value = '1';
        if (module === 'warranties')
            filter('active', 'Hiệu lực', [['true', 'Còn hiệu lực'], ['false', 'Hết hiệu lực']]);
        if (module === 'complaints' && role === 1)
            button(buttons, 'Tạo khiếu nại', createComplaint, 'btn btn-secondary-fixnear');
        if (module === 'proposals' && role === 2)
            button(buttons, 'Gửi đề xuất mới', createProposal, 'btn btn-secondary-fixnear');
        if (module === 'catalog')
            button(buttons, 'Thêm danh mục', () => catalogForm(null), 'btn btn-secondary-fixnear');
        const id = selectedId;
        if (module.startsWith('quote-'))
            await quotePage(id);
        else if (module === 'complaints' && app.dataset.create === 'true' && role === 1)
            await createComplaint();
        else if (id && cfg[module] && !['settlements', 'devices', 'activity', 'audit', 'admin-users'].includes(module)) {
            await openRecord({ [cfg[module][1]]: id });
        }
        else {
            await load();
            if (module === 'complaints' && role === 1)
                $('v8Filters').hidden = false;
        }
    })().catch(e => msg(e.message, true));
})();
