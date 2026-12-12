(() => {
    'use strict';
    const person = document.getElementById('teamPerson');
    const invitation = document.getElementById('teamInvitation');
    const app = person || invitation;
    if (!app) return;
    const $ = id => document.getElementById(id);
    const base = app.dataset.root + 'api/shops/' + encodeURIComponent(app.dataset.shop) + '/';
    const roles = { 1: 'Chủ cửa hàng', 2: 'Quản lý', 3: 'Nhân viên', Owner: 'Chủ cửa hàng', Manager: 'Quản lý', Staff: 'Nhân viên' };
    function node(tag, text, cls) {
        const e = document.createElement(tag);
        e.textContent = text ?? '';
        if (cls) e.className = cls;
        return e;
    }
    async function api(path, method = 'GET', body) {
        const token = app.querySelector('[name="__RequestVerificationToken"]')?.value;
        const response = await fetch(base + path, { method, cache: 'no-store', headers: { 'Content-Type': 'application/json', ...(token ? { 'X-FixNear-CSRF': token } : {}) }, ...(body ? { body: JSON.stringify(body) } : {}) });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(data.message || 'Không thể thực hiện. Kiểm tra quyền và dữ liệu.');
        return data.data ?? data;
    }
    if (person) {
        (async () => {
            try {
                const row = await api(app.dataset.kind + '/' + encodeURIComponent(app.dataset.id));
                const name = row.fullName || 'Chi tiết nhân sự';
                $('personName').textContent = name;
                const facts = [['Họ tên', name], ['Email', row.email], ['Ngày tham gia', window.FixNearDisplay.dateTime(row.joinedAt)]];
                if (app.dataset.kind === 'members') facts.push(['Vai trò', roles[row.shopRole] || 'Chưa xác định']);
                else facts.push(['Kinh nghiệm', row.experienceYears == null ? null : row.experienceYears + ' năm'], ['Giới thiệu', row.introduction], ['Cửa hàng chính', row.isPrimary ? 'Có' : 'Không']);
                for (const [label, value] of facts) $('personFacts').append(node('dt', label), node('dd', value || 'Chưa có thông tin'));
                if (app.dataset.kind === 'technicians') {
                    const link = node('a', 'Ca làm việc', 'btn btn-fixnear');
                    link.href = app.dataset.root + 'MyShops/Shifts?' + new URLSearchParams({ shopId: app.dataset.shop, technicianId: row.technicianId });
                    $('personActions').append(link);
                }
                const back = node('a', 'Danh sách nhân sự', 'btn btn-secondary-fixnear');
                back.href = app.dataset.root + 'MyShops/Team?' + new URLSearchParams({ shopId: app.dataset.shop, tab: app.dataset.kind });
                $('personActions').append(back);
            } catch (error) { $('personStatus').textContent = error.message; }
        })();
    } else {
        $('inviteForm').onsubmit = async event => {
            event.preventDefault();
            const button = event.target.querySelector('[type=submit]');
            button.disabled = true;
            try {
                if (!await window.fixnearConfirm('Gửi lời mời hợp tác đến kỹ thuật viên này?')) return;
                await api('technician-invitations', 'POST', { email: $('inviteEmail').value.trim() });
                $('inviteStatus').className = 'alert alert-success';
                $('inviteStatus').textContent = 'Đã gửi lời mời.';
                event.target.reset();
            } catch (error) {
                $('inviteStatus').className = 'alert alert-danger';
                $('inviteStatus').textContent = error.message;
            } finally { button.disabled = false; }
        };
    }
})();
