(() => {
    'use strict';

    const app = document.getElementById('teamManagement');
    const content = document.getElementById('teamContent');
    if (!app || !content) return;

    const $ = id => document.getElementById(id);
    const root = app.dataset.root;
    const path = `api/shops/${encodeURIComponent(content.dataset.shop)}/`;
    const owner = content.dataset.owner === 'true';
    const csrf = app.querySelector('[name="__RequestVerificationToken"]').value;
    const tabs = [...content.querySelectorAll('[data-team-tab]')];
    const roles = { 1: 'Chủ cửa hàng', 2: 'Quản lý', 3: 'Nhân viên', Owner: 'Chủ cửa hàng', Manager: 'Quản lý', Staff: 'Nhân viên' };
    const invitationStatuses = { 1: 'Chờ phản hồi', 2: 'Đã chấp nhận', 3: 'Đã từ chối', 4: 'Hết hạn', 5: 'Đã hủy' };
    const columns = {
        technicians: ['Kỹ thuật viên', 'Kinh nghiệm', 'Đánh giá', 'Ngày tham gia', 'Thao tác'],
        members: ['Thành viên', 'Vai trò', 'Ngày tham gia', 'Thao tác'],
        'technician-invitations': ['Người được mời', 'Trạng thái', 'Ngày gửi', 'Hết hạn', 'Thao tác']
    };
    let current = new URLSearchParams(location.search).get('tab');
    if (!Object.hasOwn(columns, current)) current = 'technicians';
    let rows = [];
    let busy = false;
    let revision = 0;

    function el(tag, cls, text) {
        const node = document.createElement(tag);
        if (cls) node.className = cls;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function notify(text, error = false) {
        const status = $('teamStatus');
        status.className = text ? `alert alert-${error ? 'danger' : 'info'}` : '';
        status.textContent = text || '';
    }

    async function api(endpoint, method = 'GET', data) {
        const response = await fetch(root + path + endpoint, {
            method,
            credentials: 'same-origin',
            cache: 'no-store',
            headers: { 'Content-Type': 'application/json', 'X-FixNear-CSRF': csrf },
            ...(data === undefined ? {} : { body: JSON.stringify(data) })
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(result.message || 'Không thể thực hiện thao tác. Vui lòng kiểm tra quyền và trạng thái hồ sơ.');
        return result.data ?? result;
    }

    function date(value) {
        if (!value) return 'Chưa có thông tin';
        const raw = String(value);
        const parsed = new Date(/(?:Z|[+-]\d\d:\d\d)$/i.test(raw) ? raw : raw + 'Z');
        return Number.isNaN(parsed.getTime()) ? 'Chưa có thông tin' : new Intl.DateTimeFormat('vi-VN', {
            timeZone: 'Asia/Ho_Chi_Minh', day: '2-digit', month: '2-digit', year: 'numeric'
        }).format(parsed);
    }

    function action(text, handler, danger = false) {
        const button = el('button', `btn btn-sm ${danger ? 'btn-outline-danger' : 'btn-secondary-fixnear'}`, text);
        button.type = 'button';
        button.disabled = busy;
        button.addEventListener('click', handler);
        return button;
    }

    function nameCell(row) {
        const td = el('td');
        const name = el('div', 'fw-semibold', row.fullName || row.technicianName || row.email || 'Chưa có thông tin');
        td.append(name);
        if (row.email && row.email !== name.textContent) td.append(el('div', 'small team-muted', row.email));
        return td;
    }

    function normalize(value) {
        return String(value || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/đ/g, 'd');
    }

    function render() {
        const header = el('tr');
        for (const label of columns[current]) header.append(el('th', '', label));
        $('teamHead').replaceChildren(header);
        const body = $('teamRows');
        body.replaceChildren();
        const term = normalize($('teamSearch').value.trim());
        const filtered = rows.filter(row => normalize([row.fullName, row.technicianName, row.email].join(' ')).includes(term));
        for (const row of filtered) {
            const tr = el('tr');
            const actions = el('td');
            const group = el('div', 'd-flex flex-wrap gap-2');
            tr.append(nameCell(row));
            if (current === 'technicians') {
                tr.append(el('td', '', row.experienceYears == null ? 'Chưa có thông tin' : `${row.experienceYears} năm`),
                    el('td', '', Number(row.ratingAverage) > 0 ? `${Number(row.ratingAverage).toLocaleString('vi-VN')} / 5` : 'Chưa có đánh giá'),
                    el('td', '', date(row.joinedAt)));
                const shift = el('a', 'btn btn-sm btn-secondary-fixnear', 'Ca làm việc');
                shift.href = root + 'MyShops/Shifts?' + new URLSearchParams({ shopId: content.dataset.shop, technicianId: row.technicianId });
                group.append(detailLink(row), shift,
                    action('Gỡ khỏi cửa hàng', () => change(`technicians/${row.technicianShopId}`, 'DELETE', undefined, 'Gỡ kỹ thuật viên này khỏi cửa hàng?'), true));
            } else if (current === 'members') {
                tr.append(el('td', '', roles[row.shopRole] || 'Chưa xác định'), el('td', '', date(row.joinedAt)));
                group.append(detailLink(row));
                if (owner && ![1, '1', 'Owner'].includes(row.shopRole)) {
                    group.append(action('Cập nhật', () => editMember(row)),
                        action('Xóa', () => change(`members/${row.shopMemberId}`, 'DELETE', undefined, 'Loại thành viên này khỏi cửa hàng?'), true));
                }
            } else {
                tr.append(el('td', '', invitationStatuses[row.status] || 'Chưa xác định'), el('td', '', date(row.createdAt)), el('td', '', date(row.expiresAt)));
                if (Number(row.status) === 1) group.append(action('Hủy lời mời', () => change(`technician-invitations/${row.invitationId}`, 'DELETE', undefined, 'Hủy lời mời hợp tác này?'), true));
            }
            if (!group.children.length) group.append(el('span', 'small team-muted', 'Không có thao tác'));
            actions.append(group);
            tr.append(actions);
            body.append(tr);
        }
        if (!filtered.length) {
            const tr = el('tr');
            const td = el('td', 'text-center py-4 team-muted', busy ? 'Đang tải dữ liệu…' : 'Không có bản ghi phù hợp.');
            td.colSpan = columns[current].length;
            tr.append(td);
            body.append(tr);
        }
    }

    function showDetail(title) {
        const section = $('teamDetail');
        section.hidden = false;
        const heading = el('div', 'd-flex align-items-center justify-content-between gap-2 mb-3');
        heading.append(el('h2', 'h5 mb-0', title), action('Đóng', () => { section.hidden = true; }));
        section.replaceChildren(heading);
        return section;
    }

    function detailLink(row) {
        const link = el('a', 'btn btn-sm btn-secondary-fixnear', 'Chi tiết');
        link.href = root + 'MyShops/TeamDetail?' + new URLSearchParams({ shopId: content.dataset.shop, kind: current, id: current === 'members' ? row.shopMemberId : row.technicianShopId });
        return link;
    }

    function editMember(row) {
        const section = showDetail(`Cập nhật vai trò · ${row.fullName}`);
        const form = el('form');
        const label = el('label', 'form-label', 'Vai trò tại cửa hàng');
        label.htmlFor = 'memberRole';
        const select = el('select', 'form-select mb-3');
        select.id = 'memberRole';
        select.add(new Option('Quản lý', '2'));
        select.add(new Option('Nhân viên', '3'));
        select.value = [3, '3', 'Staff'].includes(row.shopRole) ? '3' : '2';
        const save = el('button', 'btn btn-fixnear', 'Lưu thay đổi');
        form.append(label, select, save);
        form.addEventListener('submit', async event => {
            event.preventDefault();
            await change(`members/${row.shopMemberId}`, 'PUT', { shopRole: Number(select.value) }, 'Cập nhật vai trò thành viên này?');
        });
        section.append(form);
    }

    async function change(endpoint, method, data, question) {
        if (busy) return;
        busy = true;
        try {
            if (!await window.fixnearConfirm(question)) return;
            await api(endpoint, method, data);
            $('teamDetail').hidden = true;
            await load(current, 'Đã thực hiện thành công.');
        } catch (error) { notify(error.message, true); }
        finally { busy = false; render(); }
    }

    async function load(tab, success = '') {
        const ticket = ++revision;
        current = tab;
        rows = [];
        $('teamDetail').hidden = true;
        $('teamInvite').hidden = tab === 'members';
        if ($('teamAddMember')) $('teamAddMember').hidden = tab !== 'members';
        for (const button of tabs) {
            const active = button.dataset.teamTab === tab;
            button.className = `btn ${active ? 'btn-fixnear' : 'btn-secondary-fixnear'}`;
            button.setAttribute('aria-pressed', String(active));
        }
        notify('Đang tải dữ liệu…');
        render();
        try {
            const data = await api(tab);
            if (ticket !== revision) return;
            rows = Array.isArray(data) ? data : [];
            notify(success);
            render();
        } catch (error) { if (ticket === revision) notify(error.message, true); }
    }

    tabs.forEach(button => button.addEventListener('click', () => { if (!busy) load(button.dataset.teamTab); }));
    $('teamSearch').addEventListener('input', render);
    load(current);
})();
