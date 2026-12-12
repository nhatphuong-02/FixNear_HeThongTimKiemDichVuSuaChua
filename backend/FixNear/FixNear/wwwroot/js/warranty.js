(() => {
    'use strict';

    const app = document.getElementById('warrantyApp');
    if (!app) return;

    const { root, kind, mode, id } = app.dataset;
    const role = Number(app.dataset.role);
    const csrf = app.querySelector('[name="__RequestVerificationToken"]').value;
    const content = document.getElementById('warrantyContent');
    const actions = document.getElementById('warrantyActions');
    const message = document.getElementById('warrantyMessage');
    const progressHost = document.getElementById('warrantyProgress');
    const primaryHost = document.getElementById('warrantyPrimary');
    const statuses = ['', 'Chờ tiếp nhận', 'Đã phân công', 'Đang bảo hành', 'Chờ nghiệm thu', 'Đã nghiệm thu', 'Từ chối', 'Đã hủy'];
    const params = new URLSearchParams(location.search);
    let generation = 0;

    // Không đưa dữ liệu API vào innerHTML: nội dung do người dùng nhập luôn là text.
    function el(tag, className = '', text = null) {
        const node = document.createElement(tag);
        node.className = className;
        if (text !== null) node.textContent = text;
        return node;
    }

    function link(text, path, style = 'secondary') {
        const node = el('a', style === 'primary' ? 'btn btn-fixnear' : `btn btn-${style}-fixnear`, text);
        node.href = root + path;
        return node;
    }

    function notify(text, error = false) {
        message.className = text ? `alert alert-${error ? 'danger' : 'success'} mb-3` : '';
        message.textContent = text;
    }

    async function api(path, method = 'GET', body) {
        const response = await fetch(root + path, {
            method,
            cache: 'no-store',
            headers: { 'X-FixNear-CSRF': csrf, 'Content-Type': 'application/json' },
            ...(body === undefined ? {} : { body: JSON.stringify(body) })
        });
        const data = await response.json().catch(() => null);
        if (!data) throw Error('Không nhận được dữ liệu hợp lệ. Hãy đăng nhập lại hoặc tải lại trang.');
        if (!response.ok) {
            const validation = Object.values(data.errors || {}).flat().join(' · ');
            throw new Error(data.message || validation || (response.status === 401 ? 'Phiên đăng nhập đã hết hạn.' : `Không thể thực hiện (${response.status}).`));
        }
        return data;
    }

    function query(values) {
        return new URLSearchParams(Object.entries(values).filter(([, v]) => v !== '' && v !== null && v !== undefined));
    }

    const data = values => api('WarrantyWeb/Data?' + query({ kind, ...values }));
    const lookup = (key, shopId) => api('Lookup/Index?' + query({ key, shopId }));
    const pathFor = (type, value) => `WarrantyWeb/${type}/${value}`;
    const requestPath = `api/warranty-requests/${id}`;

    // API lưu UTC; ngày bảo hành là DateOnly, không dịch múi giờ.
    function utc(value) {
        if (!value) return null;
        return new Date(/[zZ]$|[+-]\d{2}:\d{2}$/.test(value) ? value : value + 'Z');
    }

    function time(value) {
        const date = utc(value);
        return date && !isNaN(date) ? window.FixNearDisplay.dateTime(value) : 'Chưa có thông tin';
    }

    function day(value) {
        return value ? value.slice(0, 10).split('-').reverse().join('/') : '—';
    }

    function method(value) {
        return value === 1 ? 'Tại nhà' : value === 2 ? 'Tại cửa hàng' : 'Hồ sơ trước V13';
    }

    function panel(parent, title) {
        const card = el('section', 'fixnear-card warranty-panel');
        card.append(el('h2', 'h5', title));
        parent.append(card);
        return card;
    }

    function facts(parent, entries) {
        const list = el('dl', 'profile-dl mb-0');
        for (const [label, value] of entries) {
            list.append(el('dt', '', label), el('dd', 'warranty-note', value ?? '—'));
        }
        parent.append(list);
    }

    function badge(text) { return el('span', 'warranty-state', text); }

    function field(parent, label, name, type, options = {}) {
        const wrapper = el('div', options.column || 'mb-3');
        const input = el(type === 'select' ? 'select' : type === 'textarea' ? 'textarea' : 'input', type === 'select' ? 'form-select' : 'form-control');
        input.name = name;
        input.id = `w-${name}-${++field.sequence}`;
        const caption = el('label', 'form-label fw-semibold', label);
        caption.htmlFor = input.id;
        if (type !== 'textarea' && type !== 'select') input.type = type;
        if (type === 'textarea') input.rows = options.rows || 4;
        if (type === 'select') {
            for (const [value, text] of options.choices || []) input.add(new Option(text, value));
        }
        if (options.value !== undefined && options.value !== null) input.value = options.value;
        input.required = options.required !== false;
        for (const [attr, value] of Object.entries(options.attrs || {})) input.setAttribute(attr, value);
        wrapper.append(caption, input);
        parent.append(wrapper);
        return input;
    }
    field.sequence = 0;

    function note(form, label = 'Ghi chú', required = true, max = 500) {
        return field(form, label, 'note', 'textarea', { required, attrs: { maxlength: max, ...(required ? { minlength: 3 } : {}) } });
    }

    function submit(form, text, handler, refresh = true, footer = form) {
        const button = el('button', 'btn btn-fixnear', text);
        button.type = 'submit';
        const local = el('div', 'small mt-2');
        local.setAttribute('role', 'alert');
        footer.append(button, local);
        form.addEventListener('submit', async event => {
            event.preventDefault();
            if (button.disabled || !await window.fixnearConfirm('Xác nhận: ' + text + '?')) return;
            button.disabled = true;
            local.textContent = '';
            try {
                await handler(new FormData(form));
                if (refresh) {
                    notify('');
                    await loadDetail();
                }
            } catch (error) {
                local.className = 'alert alert-danger mt-2';
                local.textContent = error.message;
            } finally {
                button.disabled = false;
            }
        });
    }

    function actionForm(parent, title, build, handler, button = title) {
        const details = el('details');
        const form = el('form', 'warranty-form');
        details.append(el('summary', '', title), form);
        build(form);
        submit(form, button, handler);
        parent.append(details);
        return form;
    }

    function statusAction(parent, title, suffix, label = 'Ghi chú') {
        actionForm(parent, title, form => note(form, label), fd => api(`${requestPath}/${suffix}`, 'POST', { note: fd.get('note').trim() }));
    }

    async function initList() {
        const form = document.getElementById('warrantyFilters');
        const fields = document.getElementById('warrantyFilterFields');
        if (role === 2 || role === 4) {
            const shops = await lookup('shopId');
            field(fields, 'Cửa hàng', 'shopId', 'select', {
                required: kind === 'policies', column: 'col-md',
                choices: [['', kind === 'policies' ? 'Chọn cửa hàng' : 'Tất cả cửa hàng'], ...shops.map(s => [s.value, s.name])],
                value: params.get('shopId') || (kind === 'policies' ? String(shops[0]?.value || '') : '')
            });
        }
        if (kind === 'policies') {
            field(fields, 'Nhóm chính sách', 'policyKind', 'select', { column: 'col-md', choices: [[1, 'Dịch vụ'], [2, 'Hạng mục sửa chữa'], [3, 'Linh kiện']], value: params.get('policyKind') || '1' });
        } else if (kind === 'warranties') {
            field(fields, 'Hiệu lực', 'active', 'select', { required: false, column: 'col-md', choices: [['', 'Tất cả'], ['true', 'Còn hiệu lực'], ['false', 'Không còn hiệu lực']], value: params.get('active') || '' });
        } else {
            field(fields, 'Trạng thái', 'status', 'select', { required: false, column: 'col-md', choices: [['', 'Tất cả'], ...statuses.slice(1).map((s, i) => [i + 1, s])], value: params.get('status') || '' });
        }
        const buttons = el('div', 'col-md-auto');
        const button = el('button', 'btn btn-fixnear', 'Tìm kiếm');
        button.type = 'submit';
        buttons.append(button);
        fields.append(buttons);
        form.addEventListener('submit', event => { event.preventDefault(); loadList(1); });
        if (kind === 'policies' && !form.elements.shopId.value) {
            content.append(el('div', 'fixnear-card', 'Chọn cửa hàng để xem chính sách bảo hành.'));
        } else await loadList(1);
    }

    async function loadList(page) {
        const stamp = ++generation;
        const form = document.getElementById('warrantyFilters');
        const values = Object.fromEntries(new FormData(form));
        if (kind === 'policies' && !values.shopId) {
            content.replaceChildren(el('div', 'fixnear-card', 'Chọn cửa hàng để xem chính sách bảo hành.'));
            return;
        }
        if (kind === 'policies') {
            const related = document.getElementById('policyTravelLink');
            if (related) {
                const url = new URL(related.href);
                url.searchParams.set('shopId', values.shopId);
                related.href = url.href;
            }
        }
        if (kind === 'warranties' && params.get('requestId')) values.requestId = params.get('requestId');
        const nav = document.getElementById('warrantyPagination');
        notify('');
        content.replaceChildren(el('div', 'fixnear-card', 'Đang tải dữ liệu…'));
        nav.replaceChildren();
        try {
            const result = await data({ ...values, page });
            if (stamp !== generation) return;
            content.replaceChildren();
            if (values.requestId) {
                const filter = el('div', 'fixnear-card mb-3 d-flex align-items-center justify-content-between gap-2 flex-wrap', 'Đang xem phiếu của yêu cầu đã chọn.');
                filter.append(link('Xem tất cả phiếu', 'WarrantyWeb'));
                content.append(filter);
            }
            if (!result.items?.length) content.append(el('div', 'fixnear-card text-center py-5', kind === 'warranties' && values.requestId && !values.active ? 'Chưa có phiếu bảo hành cho yêu cầu này. Phiếu được cấp tự động sau khi xác nhận thanh toán nếu báo giá đã duyệt có thời hạn bảo hành lớn hơn 0 ngày.' : 'Không có dữ liệu phù hợp.'));
            const grid = el('div', 'row g-3');
            content.append(grid);
            for (const row of result.items || []) {
                const col = el('div', kind === 'policies' ? 'col-12' : 'col-md-6 col-xl-4');
                grid.append(col);
                const card = panel(col, kind === 'policies' ? row.name : row.coveredName || (kind === 'requests' ? 'Yêu cầu bảo hành' : 'Phiếu bảo hành'));
                if (kind === 'policies') {
                    card.append(badge(row.isActive ? 'Đang sử dụng' : 'Ngừng sử dụng'));
                    facts(card, [['Thời hạn', `${row.warrantyDays ?? 0} ngày`], ['Điều khoản', row.warrantyTerms]]);
                    if (role === 2 && row.isActive) {
                        const group = el('div', 'warranty-actions mt-3');
                        card.append(group);
                        const details = el('details');
                        const edit = el('form', 'warranty-form');
                        details.append(el('summary', '', 'Cập nhật chính sách'), edit);
                        field(edit, 'Thời hạn (ngày)', 'days', 'number', { value: row.warrantyDays ?? 0, attrs: { min: 0, max: 3650, step: 1 } });
                        field(edit, 'Điều khoản bảo hành', 'terms', 'textarea', { required: false, value: row.warrantyTerms || '', attrs: { maxlength: 2000 } });
                        submit(edit, 'Lưu chính sách', async fd => {
                            const days = Number(fd.get('days'));
                            const terms = fd.get('terms').trim();
                            if (days > 0 && !terms) throw Error('Nhập điều khoản khi có thời hạn bảo hành.');
                            await api(`api/shops/${values.shopId}/warranty-policies/${values.policyKind}/${row.catalogId}`, 'PUT', { days, terms: days ? terms : null });
                            await loadList(page);
                            notify('Đã lưu chính sách.');
                        }, false);
                        group.append(details);
                    }
                } else {
                    card.append(badge(kind === 'warranties' ? (row.isActive ? 'Còn hiệu lực' : 'Không còn hiệu lực') : statuses[row.status] || 'Khác'));
                    facts(card, kind === 'warranties' ? [['Cửa hàng', row.shopName], ['Thời hạn', `${day(row.startDate)} – ${day(row.endDate)}`]] : [['Cửa hàng', row.shopName], ['Tình trạng', row.issueDescription], ['Hình thức', method(row.repairMethod)], ['Ngày gửi', time(row.createdAt)]]);
                    card.append(link(kind === 'requests' && role === 2 && row.status === 1 ? 'Tiếp nhận bảo hành' : 'Xem chi tiết', pathFor(kind === 'warranties' ? 'Detail' : 'RequestDetail', kind === 'warranties' ? row.warrantyId : row.warrantyRequestId), 'primary'));
                    card.lastChild.className = 'btn btn-fixnear w-100 mt-3';
                }
            }
            const pages = Math.max(1, Math.ceil((result.total || 0) / (result.pageSize || 20)));
            for (const [label, next, disabled] of [['Trang trước', page - 1, page <= 1], ['Trang sau', page + 1, page >= pages]]) {
                const b = el('button', 'btn btn-outline-fixnear', label);
                b.disabled = disabled;
                b.onclick = () => loadList(next);
                nav.append(b);
                if (next < page) nav.append(el('span', 'align-self-center', `${page} / ${pages}`));
            }
        } catch (error) {
            if (stamp === generation) { content.replaceChildren(); notify(error.message, true); }
        }
    }

    function showWarranty(result) {
        const w = result.warranty;
        const subtitle = document.getElementById('warrantySubtitle');
        if (subtitle) subtitle.textContent = w.shopName || '';
        const card = panel(content, w.coveredName || 'Phạm vi bảo hành');
        card.append(badge(w.isActive ? 'Còn hiệu lực' : 'Không còn hiệu lực'));
        facts(card, [['Cửa hàng', w.shopName], ['Ngày bắt đầu', day(w.startDate)], ['Hạn bảo hành', day(w.endDate)], ['Số ngày cam kết', result.covered?.warrantyDays], ['Số lượng', result.covered?.quantity], ['Điều khoản', w.terms]]);
        const history = result.requests?.length ? panel(content, 'Yêu cầu bảo hành đã gửi') : null;
        for (const r of result.requests || []) {
            const row = el('div', 'border-bottom py-3');
            row.append(badge(statuses[r.status] || 'Chưa xác định'), el('p', 'warranty-note mt-2', r.issueDescription), link('Xem yêu cầu', pathFor('RequestDetail', r.warrantyRequestId)));
            history?.append(row);
        }
        const side = panel(actions, 'Hồ sơ liên quan');
        if (role === 1 && w.isActive && !result.requests?.some(r => r.status >= 1 && r.status <= 4)) {
            const claim = link('Gửi yêu cầu bảo hành', pathFor('Claim', w.warrantyId));
            claim.className = 'btn btn-fixnear w-100 mb-2';
            const primary = panel(primaryHost || side, 'Yêu cầu hỗ trợ bảo hành');
            primary.append(el('p', '', 'Thiết bị gặp lại sự cố? Gửi yêu cầu để cửa hàng kiểm tra.'), claim);
        }
        side.append(link('Xem yêu cầu sửa chữa gốc', `Records/Detail/${w.repairRequestId}`));
        if (w.invoiceId) side.append(link('Xem hóa đơn', `Ledger?kind=invoices&requestId=${w.repairRequestId}`));
    }

    async function showClaim(result) {
        const w = result.warranty;
        const side = panel(actions, 'Phiếu bảo hành');
        side.classList.add('warranty-claim-summary');
        side.append(badge(w.isActive ? 'Còn hiệu lực' : 'Không còn hiệu lực'));
        facts(side, [['Cửa hàng', w.shopName], ['Hạng mục', w.coveredName], ['Hạn bảo hành', day(w.endDate)], ['Điều khoản', w.terms]]);
        if (!w.isActive || result.requests?.some(r => r.status >= 1 && r.status <= 4)) {
            content.append(el('div', 'fixnear-card', 'Phiếu không đủ điều kiện tạo yêu cầu mới.'));
            return;
        }
        const card = panel(content, 'Thông tin yêu cầu');
        const form = el('form', 'warranty-form warranty-claim-form');
        card.classList.add('warranty-claim-card');
        card.append(form);
        field(form, 'Mô tả sự cố (10–2000 ký tự)', 'issueDescription', 'textarea', { rows: 5, attrs: { minlength: 10, maxlength: 2000, placeholder: 'Mô tả tình trạng thiết bị và lỗi gặp phải…' } });
        const location = field(form, 'Hình thức bảo hành', 'repairMethod', 'select', { choices: [[2, 'Tại cửa hàng'], [1, 'Tại nhà']] });
        const addressBox = el('div', 'warranty-claim-address');
        form.append(addressBox);
        const addresses = await lookup('addressId');
        const address = field(addressBox, 'Địa chỉ bảo hành', 'addressId', 'select', { choices: [['', 'Chọn địa chỉ đã lưu'], ...addresses.map(a => [a.value, a.name])] });
        const addressLink = link('Quản lý địa chỉ', 'Addresses');
        addressLink.className = 'warranty-claim-address-link';
        addressBox.append(addressLink);
        function toggle() {
            const atHome = location.value === '1';
            addressBox.hidden = !atHome;
            address.disabled = !atHome;
            address.required = atHome;
        }
        location.addEventListener('change', toggle);
        toggle();
        const footer = el('div', 'warranty-claim-footer');
        form.append(footer);
        submit(form, 'Gửi yêu cầu bảo hành', async fd => {
            const repairMethod = Number(fd.get('repairMethod'));
            const result = await api(`api/warranties/${id}/requests`, 'POST', { issueDescription: fd.get('issueDescription').trim(), repairMethod, addressId: repairMethod === 1 ? Number(fd.get('addressId')) : null });
            locationHref(pathFor('RequestDetail', result.warrantyRequestId));
        }, false, footer);
    }

    function locationHref(path) { window.location.assign(root + path); }

    async function showRequest(result) {
        const r = result.request;
        const subtitle = document.getElementById('warrantySubtitle');
        if (subtitle) subtitle.textContent = [r.shopName, statuses[r.status]].filter(Boolean).join(' · ');
        const current = result.schedules?.find(s => s.isCurrent);
        const now = Date.now();
        const card = panel(content, r.coveredName || 'Thông tin bảo hành');
        card.append(badge(statuses[r.status] || 'Khác'));
        facts(card, [['Cửa hàng', r.shopName], ['Khách hàng', r.customerName], ['Kỹ thuật viên', r.technicianName || 'Chưa phân công']]);
        const locationCard = panel(content, 'Địa chỉ và hình thức bảo hành');
        facts(locationCard, [['Hình thức', method(r.repairMethod)], ['Địa chỉ', result.address ? [result.address.addressLine, result.address.wardName, result.address.provinceName].filter(Boolean).join(', ') : null]]);
        const issue = panel(content, 'Sự cố và phạm vi bảo hành');
        facts(issue, [['Mô tả sự cố', r.issueDescription], ['Hạn bảo hành', day(r.endDate)], ['Điều khoản đã cam kết', r.terms]]);
        const schedule = panel(content, 'Lịch hẹn bảo hành hiện tại');
        const previous = panel(content, 'Lịch hẹn trước đây');
        if (!current) schedule.append(el('p', '', 'Chưa có lịch hẹn hiện tại.'));
        if (!(result.schedules || []).some(s => !s.isCurrent)) previous.append(el('p', '', 'Chưa có lịch hẹn trước đó.'));
        for (const s of result.schedules || []) {
            const item = el('article', 'warranty-highlight');
            item.append(badge(s.completedAt ? 'Đã hoàn thành' : s.cancelledAt || !s.isCurrent ? 'Đã hủy' : s.customerConfirmedAt ? 'Đã xác nhận' : 'Chờ khách xác nhận'));
            facts(item, [['Bắt đầu', time(s.startTime)], ['Kết thúc', time(s.endTime)], ['Lý do hủy', s.cancelReason]]);
            (s.isCurrent ? schedule : previous).append(item);
        }
        const inspection = panel(content, 'Kết quả kiểm tra');
        facts(inspection, [['Phạm vi bảo hành', r.inspectionCovered === true ? 'Đủ điều kiện' : r.inspectionCovered === false ? 'Không đủ điều kiện' : 'Chưa kiểm tra'], ['Kết quả', r.inspectionNote], ['Thời điểm', time(r.inspectedAt)]]);
        if (r.status === 5 || r.customerRespondedAt) {
            const feedback = panel(content, 'Phản hồi của khách hàng');
            facts(feedback, [['Kết quả', r.customerAccepted === true ? 'Đồng ý' : r.customerAccepted === false ? 'Không đồng ý' : 'Chưa phản hồi'], ['Nội dung', r.customerFeedback], ['Thời điểm', time(r.customerRespondedAt)]]);
        }
        const history = panel(progressHost || content, 'Tiến trình bảo hành');
        const track = el('ol', 'repair-step-track compact-step-track');
        const stages = [[1,'Chờ tiếp nhận'],[2,'Đã phân công'],[3,'Đang bảo hành'],[4,'Chờ nghiệm thu'],[5,'Đã nghiệm thu']];
        if (r.status >= 6) stages.push([r.status, statuses[r.status]]);
        const observed = new Set((result.history || []).map(h => Number(h.newStatus)));
        for (const [stage, label] of stages) {
            const tone = stage === r.status ? (r.status >= 6 ? 'stopped' : r.status === 5 ? 'done' : 'current') : r.status < 6 && stage < r.status || observed.has(stage) ? 'done' : 'future';
            const item = el('li', 'repair-step ' + tone);
            if (tone === 'current') item.setAttribute('aria-current','step');
            item.append(el('span','repair-step-number',tone === 'done' ? '✓' : tone === 'stopped' ? '×' : String(stage)), el('strong','',label));
            track.append(item);
        }
        history.classList.add('repair-stepper');
        const scroll = el('div','repair-step-scroll'); scroll.append(track); history.append(scroll);
        for (const card of [...content.children]) {
            const heading = card.querySelector('h2'); if (!heading) continue;
            const fold = el('details','fixnear-card repair-fold warranty-fold');
            const summary = el('summary'); summary.append(el('span','',heading.textContent),el('i','bi bi-chevron-down fold-chevron'));
            heading.remove(); const body = el('div','repair-fold-body'); body.append(...card.childNodes); fold.append(summary,body); card.replaceWith(fold);
        }
        const side = panel(actions, 'Hồ sơ và tùy chọn khác');
        side.classList.add('warranty-actions');
        const primary = panel(primaryHost || actions, 'Xử lý bảo hành');
        primary.classList.add('warranty-actions','warranty-primary');
        let primaryTitle = '';
        if (role === 2) primaryTitle = r.status === 1 ? 'Phân công kỹ thuật viên' : r.status === 2 && !current ? 'Đề xuất lịch bảo hành' : r.status === 2 && current && utc(current.endTime) <= now ? 'Hủy lịch / đề xuất lại' : r.status === 4 ? 'Nghiệm thu' : r.status === 3 && r.inspectionCovered === false ? 'Từ chối bảo hành' : '';
        if (role === 1) primaryTitle = r.status === 2 && current && !current.customerConfirmedAt ? 'Phản hồi lịch hẹn' : r.status === 5 && !r.customerRespondedAt ? 'Phản hồi kết quả bảo hành' : '';
        if (role === 3) primaryTitle = r.status === 2 ? 'Bắt đầu bảo hành' : r.status === 3 && r.inspectionCovered == null && !r.inspectedAt ? 'Báo cáo kiểm tra' : r.status === 3 && r.inspectionCovered === true ? 'Hoàn thành bảo hành' : '';
        if (role === 1) {
            if (r.status === 1) statusAction(side, 'Hủy yêu cầu', 'cancel', 'Lý do hủy');
            if (r.status === 2 && current && !current.customerConfirmedAt) {
                actionForm(side, 'Phản hồi lịch hẹn', form => {
                    field(form, 'Lựa chọn', 'accept', 'select', { choices: utc(current.startTime) > now ? [['true', 'Xác nhận lịch'], ['false', 'Từ chối lịch']] : [['false', 'Từ chối lịch đã quá hạn']] });
                    field(form, 'Lý do (nếu từ chối)', 'reason', 'textarea', { required: false, attrs: { maxlength: 500 } });
                }, fd => {
                    const accept = fd.get('accept') === 'true';
                    const reason = fd.get('reason').trim();
                    if (!accept && !reason) throw Error('Nhập lý do từ chối lịch.');
                    return api(`${requestPath}/schedules/${current.warrantyScheduleId}/respond`, 'POST', { accept, reason: reason || null });
                }, 'Gửi phản hồi lịch');
            }
            if (r.status === 5 && !r.customerRespondedAt) {
                actionForm(side, 'Phản hồi kết quả bảo hành', form => {
                    field(form, 'Kết quả', 'accepted', 'select', { choices: [['true', 'Đồng ý'], ['false', 'Không đồng ý']] });
                    note(form, 'Nội dung phản hồi', false);
                }, fd => {
                    const accepted = fd.get('accepted') === 'true';
                    const text = fd.get('note').trim();
                    if (!accepted && !text) throw Error('Nhập lý do không đồng ý.');
                    return api(`${requestPath}/feedback`, 'POST', { accepted, note: text || null });
                });
            }
        } else if (role === 2) {
            if ([1, 2, 3].includes(r.status)) {
                // Danh sách kỹ thuật viên chỉ gồm người đang hợp tác và đủ điều kiện.
                try {
                    const technicians = await lookup('technicianId', r.shopId);
                    actionForm(side, r.status === 1 ? 'Phân công kỹ thuật viên' : 'Đổi kỹ thuật viên', form => {
                        field(form, 'Kỹ thuật viên', 'technicianId', 'select', { choices: [['', 'Chọn kỹ thuật viên'], ...technicians.filter(t => Number(t.value) !== Number(r.technicianId)).map(t => [t.value, t.name])], value: '' });
                        note(form);
                    }, fd => api(`${requestPath}/assign`, 'POST', { technicianId: Number(fd.get('technicianId')), note: fd.get('note').trim() }));
                } catch (error) { side.append(el('p', 'text-danger', error.message)); }
            }
            if (r.status === 2 && !current) {
                actionForm(side, 'Đề xuất lịch bảo hành', form => {
                    const start = field(form, 'Bắt đầu (giờ Việt Nam)', 'start', 'datetime-local');
                    const end = field(form, 'Kết thúc (giờ Việt Nam)', 'end', 'datetime-local');
                    start.addEventListener('change', () => { if (start.value) { const finish = new Date(start.value + ':00+07:00'); finish.setTime(finish.getTime() + 60 * 60 * 1000); end.value = new Date(finish.getTime() + 7 * 3600000).toISOString().slice(0,16); end.min = start.value; } });
                    form.append(el('p','small','Chọn khung giờ phù hợp. Nếu ngày này có ca làm việc, lịch phải nằm trong ca của kỹ thuật viên.'));
                }, fd => {
                    const startTime = fd.get('start') + ':00+07:00';
                    const endTime = fd.get('end') + ':00+07:00';
                    const duration = new Date(endTime) - new Date(startTime);
                    if (new Date(startTime) <= new Date() || duration <= 0 || duration > 86400000) throw Error('Chọn lịch tương lai, tối đa 24 giờ.');
                    return api(`${requestPath}/schedules`, 'POST', { startTime, endTime });
                });
            }
            if (r.status === 2 && current) statusAction(side, 'Hủy lịch / đề xuất lại', `schedules/${current.warrantyScheduleId}/cancel`, 'Lý do hủy lịch');
            if (r.status === 4) statusAction(side, 'Nghiệm thu', 'resolve', 'Kết quả nghiệm thu');
            if ([1, 2].includes(r.status) || (r.status === 3 && r.inspectionCovered === false)) statusAction(side, 'Từ chối bảo hành', 'reject', 'Lý do từ chối');
        } else if (role === 3) {
            const canStart = current ? current.customerConfirmedAt && utc(current.startTime) <= now && utc(current.endTime) > now : r.repairMethod == null && !result.schedules?.length;
            if (r.status === 2 && canStart) statusAction(side, 'Bắt đầu bảo hành', 'start');
            
            if (r.status === 3 && r.inspectionCovered == null && !r.inspectedAt) {
                actionForm(side, 'Báo cáo kiểm tra', form => {
                    field(form, 'Kết luận', 'isCovered', 'select', { choices: [['true', 'Đủ điều kiện bảo hành'], ['false', 'Ngoài phạm vi bảo hành']] });
                    note(form, 'Kết quả kiểm tra');
                }, fd => api(`${requestPath}/inspection`, 'POST', { isCovered: fd.get('isCovered') === 'true', note: fd.get('note').trim() }));
            }
            if (r.status === 3 && (r.inspectionCovered === true || (r.repairMethod == null && r.inspectionCovered !== false))) statusAction(side, 'Hoàn thành bảo hành', 'complete', 'Báo cáo kết quả');
            if (r.status === 3 && r.inspectionCovered === false) primaryTitle = '';
        } else {
            side.append(el('p', '', 'Chế độ giám sát, không thay đổi hồ sơ.'));
        }
        const next = [...side.querySelectorAll('details')].find(d => d.querySelector('summary')?.textContent === primaryTitle);
        if (next) { next.open = true; primary.append(next); }
        else if (r.status >= 6 || (r.status === 5 && (role !== 1 || r.customerRespondedAt))) primary.remove();
        else {
            const waiting = r.status === 1 ? 'Cửa hàng đang tiếp nhận yêu cầu.' : r.status === 2 ? (!current ? 'Chờ cửa hàng đề xuất lịch bảo hành.' : !current.customerConfirmedAt ? 'Chờ khách hàng xác nhận lịch hẹn.' : utc(current.endTime) <= now ? 'Lịch hẹn đã hết hạn. Cửa hàng cần đề xuất lại.' : 'Lịch đã xác nhận. Kỹ thuật viên bắt đầu trong khung giờ hẹn.') : r.status === 3 ? (r.inspectionCovered === false ? 'Kết quả kiểm tra ngoài phạm vi bảo hành. Chờ cửa hàng xem xét.' : 'Đang kiểm tra và xử lý bảo hành.') : 'Chờ cửa hàng nghiệm thu kết quả.';
            primary.append(el('p','mb-0',waiting));
        }
        if (r.status === 2 && current && primary.parentNode) primary.append(el('p', 'small mt-3 mb-0', 'Lịch hẹn: ' + time(current.startTime) + ' – ' + time(current.endTime)));
        if (role !== 3) side.append(link('Xem phiếu bảo hành', pathFor('Detail', r.warrantyId)));
        if (role === 1 && r.status === 5 && r.customerAccepted === false && r.repairRequestId) {
            side.append(link('Hỗ trợ / khiếu nại', `V8/Index/complaints?requestId=${r.repairRequestId}&create=true`));
        }
        side.append(link('Xem lịch sửa chữa và bảo hành', 'ScheduleWeb'));
    }

    // Lịch sử hệ thống có chứa mã nội bộ ở một số sự kiện cũ.
    function cleanHistory(value) {
        return (value || '').replace(/Phân công:\s*(?:chưa có|\d+)\s*→\s*\d+\.?\s*/gi, 'Cập nhật phân công. ').replace(/\s*#\d+/g, '');
    }

    async function loadDetail() {
        content.replaceChildren(el('div', 'fixnear-card', 'Đang tải dữ liệu…'));
        actions.replaceChildren();
        progressHost?.replaceChildren(); primaryHost?.replaceChildren();
        try {
            const result = await data({ id });
            content.replaceChildren();
            if (mode === 'claim') await showClaim(result);
            else if (kind === 'warranties') showWarranty(result);
            else await showRequest(result);
        } catch (error) {
            content.replaceChildren();
            actions.replaceChildren();
            notify(error.message, true);
        }
    }

    (mode === 'list' ? initList() : loadDetail()).catch(error => notify(error.message, true));
})();
