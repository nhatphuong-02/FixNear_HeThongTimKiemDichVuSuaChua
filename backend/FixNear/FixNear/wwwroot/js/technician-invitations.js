(() => {
    'use strict';
    const app = document.getElementById('myInvitations');
    if (!app) return;
    const $ = id => document.getElementById(id);
    const root = app.dataset.root, token = app.querySelector('[name="__RequestVerificationToken"]').value;
    const base = root + 'api/technician/me/invitations';
    const states = { 1: 'Chờ phản hồi', 2: 'Đã chấp nhận', 3: 'Đã từ chối', 4: 'Hết hạn', 5: 'Đã hủy' };
    let page = 1, pages = 1, busy = false;
    function node(tag, text, cls) { const e = document.createElement(tag); e.textContent = text ?? ''; if (cls) e.className = cls; return e; }
    function status(text, error = false) { $('invStatus').className = text ? 'alert alert-' + (error ? 'danger' : 'success') : ''; $('invStatus').textContent = text; }
    async function api(suffix = '', method = 'GET') {
        const response = await fetch(base + suffix, { method, cache: 'no-store', headers: { 'X-FixNear-CSRF': token } });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) throw Error(result.message || 'Không thể tải lời mời.');
        return result;
    }
    const fmt = value => value ? window.FixNearDisplay.dateTime(value) : 'Chưa phản hồi';
    function state(row) { return states[row.status] || 'Chưa xác định'; }
    async function load() {
        if (busy) return; busy = true;
        try {
            const data = await api('?' + new URLSearchParams({ page, pageSize: 15 }));
            pages = Math.max(1, data.totalPages || 1);
            $('invRows').replaceChildren();
            for (const row of data.data || []) {
                const tr = node('tr'), st = node('td'), td = node('td');
                st.append(node('span', state(row), 'fn-record-tag ' + (row.status === 2 ? 'done' : row.status === 1 ? 'current' : 'cancelled')));
                const link = node('a', 'Xem chi tiết', 'btn btn-sm btn-fixnear');
                link.href = root + 'MyShops/Invitations?' + new URLSearchParams({ id: row.invitationId }); td.append(link);
                tr.append(node('td', row.shopName, 'fw-semibold'), st, node('td', fmt(row.createdAt)), node('td', fmt(row.expiresAt)), td); $('invRows').append(tr);
            }
            if (!data.data?.length) { const tr = node('tr'), td = node('td', 'Chưa có lời mời hợp tác.', 'text-center py-4'); td.colSpan = 5; tr.append(td); $('invRows').append(tr); }
            $('invPage').textContent = `Trang ${page} / ${pages}`; $('invPrev').disabled = page <= 1; $('invNext').disabled = page >= pages;
        } catch (error) { status(error.message, true); } finally { busy = false; }
    }
    async function detail() {
        // API chưa có GET theo ID; chỉ tìm trong danh sách đã được cấp quyền của chính KTV.
        let row;
        for (let n = 1; ; n++) {
            const data = await api('?' + new URLSearchParams({ page: n, pageSize: 50 }));
            row = (data.data || []).find(item => Number(item.invitationId) === Number(app.dataset.id));
            if (row || n >= (data.totalPages || 1)) break;
        }
        if (!row) throw Error('Không tìm thấy lời mời của bạn.');
        $('invFacts').replaceChildren(); $('invActions').replaceChildren();
        for (const [label, value] of [['Cửa hàng', row.shopName], ['Email', row.email], ['Trạng thái', state(row)], ['Ngày gửi', fmt(row.createdAt)], ['Hạn phản hồi', fmt(row.expiresAt)], ['Ngày phản hồi', fmt(row.respondedAt)]]) $('invFacts').append(node('dt', label), node('dd', value || 'Chưa có thông tin'));
        const shop = node('a', 'Xem cửa hàng', 'btn btn-secondary-fixnear'); shop.href = root + 'ShopWeb/Detail/' + encodeURIComponent(row.shopId); $('invActions').append(shop);
        if (Number(row.status) === 1) for (const [action, text] of [['accept', 'Chấp nhận lời mời'], ['reject', 'Từ chối lời mời']]) {
            const b = node('button', text, action === 'accept' ? 'btn btn-fixnear' : 'btn btn-outline-danger');
            b.onclick = async () => {
                if (busy) return; busy = true;
                try { if (!await window.fixnearConfirm(text + '?')) return; await api('/' + row.invitationId + '/' + action, 'POST'); await detail(); status('Đã phản hồi lời mời.'); }
                catch (error) { status(error.message, true); } finally { busy = false; }
            }; $('invActions').append(b);
        }
    }
    if (app.dataset.id) detail().catch(error => status(error.message, true));
    else { $('invPrev').onclick = () => { if (!busy && page > 1) { page--; load(); } }; $('invNext').onclick = () => { if (!busy && page < pages) { page++; load(); } }; load(); }
})();
